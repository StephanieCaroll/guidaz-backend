package guidaz_api.service.agenda.aula;

import guidaz_api.dto.agenda.aula.AgendarAulaRequest;
import guidaz_api.dto.agenda.aula.AulaHistoricoDTO;
import guidaz_api.dto.agenda.aula.AvaliacaoRequest;
import guidaz_api.dto.agenda.aula.ResumoInstrutorDTO;
import guidaz_api.exception.AcessoNegadoException;
import guidaz_api.exception.DadoInvalidoException;
import guidaz_api.exception.RecursoNaoEncontradoException;
import guidaz_api.exception.RegraNegocioException;
import guidaz_api.model.aula.Aula;
import guidaz_api.model.aula.Avaliacao;
import guidaz_api.model.aula.StatusAula;
import guidaz_api.model.aula.TipoAvaliador;
import guidaz_api.model.pedido.PedidoPacote;
import guidaz_api.model.pedido.PedidoPacoteHorario;
import guidaz_api.model.pedido.StatusPedido;
import guidaz_api.model.usuario.Aluno;
import guidaz_api.model.usuario.Instrutor;
import guidaz_api.repository.agenda.BloqueioAgendaRepository;
import guidaz_api.repository.agenda.DisponibilidadeInstrutorRepository;
import guidaz_api.repository.aula.AulaRepository;
import guidaz_api.repository.aula.AvaliacaoRepository;
import guidaz_api.repository.pedido.PedidoPacoteHorarioRepository;
import guidaz_api.repository.pedido.PedidoPacoteRepository;
import guidaz_api.repository.usuario.AlunoRepository;
import guidaz_api.repository.usuario.InstrutorRepository;
import guidaz_api.security.UsuarioAutenticado;
import guidaz_api.service.notificacao.NotificacaoService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class AulaService {

    private static final long PRAZO_CANCELAMENTO_HORAS = 24;
    private static final long DURACAO_PADRAO_MIN = 60;
    private static final DateTimeFormatter FORMATO_DATA_HORA = DateTimeFormatter.ofPattern("dd/MM/yyyy 'às' HH:mm");

    private final AulaRepository aulaRepository;
    private final AlunoRepository alunoRepository;
    private final InstrutorRepository instrutorRepository;
    private final BloqueioAgendaRepository bloqueioAgendaRepository;
    private final DisponibilidadeInstrutorRepository disponibilidadeInstrutorRepository;
    private final PedidoPacoteHorarioRepository pedidoHorarioRepository;
    private final PedidoPacoteRepository pedidoPacoteRepository;
    private final AvaliacaoRepository avaliacaoRepository;
    private final NotificacaoService notificacaoService;

    @Transactional
    public AulaHistoricoDTO agendar(AgendarAulaRequest request) {
        if (request.getAlunoId() == null || request.getInstrutorId() == null) {
            throw new RegraNegocioException("Informe o aluno e o instrutor da aula.");
        }

        Aluno aluno = alunoRepository.findById(request.getAlunoId())
                .orElseThrow(() -> new RecursoNaoEncontradoException("Aluno não encontrado"));
        // Trava o instrutor: duas reservas simultâneas no mesmo horário são serializadas.
        Instrutor instrutor = instrutorRepository.buscarParaAtualizacao(request.getInstrutorId())
                .orElseThrow(() -> new RecursoNaoEncontradoException("Instrutor não encontrado"));

        LocalDate data = request.getDataAula();
        LocalTime inicio = request.getHoraInicio();
        if (data == null || inicio == null) {
            throw new RegraNegocioException("Informe a data e o horário de início da aula.");
        }
        LocalTime fim = request.getHoraFim() != null ? request.getHoraFim() : inicio.plusMinutes(DURACAO_PADRAO_MIN);

        validarHorario(data, inicio, fim);
        validarDisponibilidadeEConflitos(instrutor.getId(), aluno.getId(), data, inicio, fim, null, true, null);

        Aula aula = new Aula();
        aula.setAluno(aluno);
        aula.setInstrutor(instrutor);
        aula.setDataAula(data);
        aula.setHoraInicio(inicio);
        aula.setHoraFim(fim);
        aula.setCategoria(request.getCategoria() != null ? request.getCategoria() : "B");
        aula.setLocalEncontro(request.getLocalEncontro());
        aula.setObservacoes(request.getObservacoes());
        aula.setStatus(StatusAula.AGENDADA);

        Aula salva = aulaRepository.save(aula);
        notificarAluno(salva, "AULA_AGENDADA", "Nova aula agendada",
                "Seu instrutor agendou uma aula para " + descreverHorario(salva) + ".");
        return AulaHistoricoDTO.fromEntity(salva, false, null);
    }

    @Transactional
    public List<AulaHistoricoDTO> gerarAulasDePacoteAprovado(PedidoPacote pedido) {
        if (pedido == null || pedido.getAluno() == null || pedido.getInstrutor() == null) {
            throw new RegraNegocioException("Dados do pedido de pacote inválidos para gerar aulas.");
        }
        List<PedidoPacoteHorario> horarios = pedido.getHorarios();
        if (horarios == null || horarios.isEmpty()) {
            throw new RegraNegocioException("O pedido aprovado não possui horários para gerar aulas.");
        }

        Aluno aluno = pedido.getAluno();
        Instrutor instrutor = instrutorRepository.buscarParaAtualizacao(pedido.getInstrutor().getId())
                .orElseThrow(() -> new RecursoNaoEncontradoException("Instrutor não encontrado"));
        String categoria = pedido.getCategoria() != null && !pedido.getCategoria().isBlank()
                ? pedido.getCategoria().trim().toUpperCase() : "B";
        String observacaoPadrao = "Pacote: " + (pedido.getNomePacote() != null ? pedido.getNomePacote() : ("Categoria " + categoria));

        List<AulaHistoricoDTO> aulasCriadas = new ArrayList<>();
        for (PedidoPacoteHorario slot : horarios) {
            LocalDate data = slot.getData();
            LocalTime inicio = slot.getHoraInicio();
            LocalTime fim = slot.getHoraFim() != null ? slot.getHoraFim()
                    : (inicio != null ? inicio.plusMinutes(DURACAO_PADRAO_MIN) : null);
            if (data == null || inicio == null || fim == null) {
                throw new RegraNegocioException("Horário inválido no pedido #" + pedido.getId() + ".");
            }
            if (LocalDateTime.of(data, inicio).isBefore(LocalDateTime.now())) {
                throw new RegraNegocioException("O horário de " + data.format(DateTimeFormatter.ofPattern("dd/MM")) + " às "
                        + inicio + " já passou. Rejeite o pedido para que o aluno reagende.");
            }

            validarDisponibilidadeEConflitos(instrutor.getId(), aluno.getId(), data, inicio, fim, null, true, pedido.getId());

            Aula aula = new Aula();
            aula.setAluno(aluno);
            aula.setInstrutor(instrutor);
            aula.setDataAula(data);
            aula.setHoraInicio(inicio);
            aula.setHoraFim(fim);
            aula.setCategoria(categoria);
            aula.setObservacoes(observacaoPadrao);
            aula.setStatus(StatusAula.AGENDADA);

            Aula salva = aulaRepository.save(aula);
            slot.setReservaAtiva(null);
            aulasCriadas.add(AulaHistoricoDTO.fromEntity(salva, false, null));
        }
        return aulasCriadas;
    }

    @Transactional
    public AulaHistoricoDTO editarAula(Long id, AgendarAulaRequest request, UsuarioAutenticado user) {
        Aula aula = buscarEntidade(id);
        exigirParticipante(aula, user);
        exigirAgendada(aula, "editadas");
        instrutorRepository.buscarParaAtualizacao(aula.getInstrutor().getId());

        LocalDate novaData = request.getDataAula() != null ? request.getDataAula() : aula.getDataAula();
        LocalTime novoInicio = request.getHoraInicio() != null ? request.getHoraInicio() : aula.getHoraInicio();
        LocalTime novoFim = request.getHoraFim() != null ? request.getHoraFim() : fimEfetivo(aula);
        if (novoInicio != null && novoFim == null) novoFim = novoInicio.plusMinutes(DURACAO_PADRAO_MIN);

        boolean horarioAlterado = !Objects.equals(novaData, aula.getDataAula())
                || !Objects.equals(novoInicio, aula.getHoraInicio())
                || !Objects.equals(novoFim, fimEfetivo(aula));

        if (horarioAlterado) {
            if (novaData == null || novoInicio == null || novoFim == null) {
                throw new RegraNegocioException("Informe a data e os horários de início e término da aula.");
            }
            if (user.ehAluno() && dentroDoPrazoCritico(aula)) {
                throw new RegraNegocioException("Reagendamentos feitos pelo aluno exigem no mínimo "
                        + PRAZO_CANCELAMENTO_HORAS + " horas de antecedência. Fale com o seu instrutor.");
            }
            validarHorario(novaData, novoInicio, novoFim);
            validarDisponibilidadeEConflitos(aula.getInstrutor().getId(), aula.getAluno().getId(),
                    novaData, novoInicio, novoFim, aula.getId(), false, null);
            aula.setDataAula(novaData);
            aula.setHoraInicio(novoInicio);
            aula.setHoraFim(novoFim);
        }

        if (request.getLocalEncontro() != null) aula.setLocalEncontro(request.getLocalEncontro());
        if (request.getObservacoes() != null) aula.setObservacoes(request.getObservacoes());

        Aula atualizada = aulaRepository.save(aula);
        if (horarioAlterado) {
            String quando = descreverHorario(atualizada);
            if (user.ehAluno()) {
                notificarInstrutor(atualizada, "AULA_REAGENDADA", "Aula reagendada", "O aluno reagendou a aula para " + quando + ".");
            } else {
                notificarAluno(atualizada, "AULA_REAGENDADA", "Aula reagendada", "Seu instrutor reagendou a aula para " + quando + ".");
            }
        }
        return AulaHistoricoDTO.fromEntity(atualizada, user.ehAluno(), minhaNota(atualizada, user));
    }

    @Transactional(readOnly = true)
    public AulaHistoricoDTO buscarPorId(Long id, UsuarioAutenticado user) {
        Aula aula = buscarEntidade(id);
        exigirParticipante(aula, user);
        return AulaHistoricoDTO.fromEntity(aula, user.ehAluno(), minhaNota(aula, user));
    }

    @Transactional(readOnly = true)
    public List<AulaHistoricoDTO> historicoAluno(Long alunoId) {
        return paraDTOs(aulaRepository.findByAlunoIdOrderByDataAulaAscHoraInicioAsc(alunoId), true);
    }

    @Transactional(readOnly = true)
    public List<AulaHistoricoDTO> proximasAluno(Long alunoId, int limite) {
        List<Aula> aulas = aulaRepository.findByAlunoIdAndStatusOrderByDataAulaAscHoraInicioAsc(alunoId, StatusAula.AGENDADA)
                .stream().limit(limiteSeguro(limite)).toList();
        return paraDTOs(aulas, true);
    }

    @Transactional(readOnly = true)
    public List<AulaHistoricoDTO> historicoInstrutor(Long instrutorId) {
        return paraDTOs(aulaRepository.buscarPorInstrutorComAluno(instrutorId), false);
    }

    @Transactional(readOnly = true)
    public List<AulaHistoricoDTO> proximasInstrutor(Long instrutorId, int limite) {
        List<Aula> aulas = aulaRepository.findByInstrutorIdAndStatusOrderByDataAulaAscHoraInicioAsc(instrutorId, StatusAula.AGENDADA)
                .stream().limit(limiteSeguro(limite)).toList();
        return paraDTOs(aulas, false);
    }

    @Transactional(readOnly = true)
    public ResumoInstrutorDTO obterResumoInstrutor(Long instrutorId) {
        List<Aula> aulas = aulaRepository.buscarPorInstrutorComAluno(instrutorId);

        long realizadas = aulas.stream().filter(a -> a.getStatus() == StatusAula.CONCLUIDA).count();
        long canceladas = aulas.stream().filter(a -> a.getStatus() == StatusAula.CANCELADA).count();
        long agendadas = aulas.stream().filter(a -> a.getStatus() == StatusAula.AGENDADA).count();
        long faltas = aulas.stream().filter(a -> a.getStatus() == StatusAula.FALTA_ALUNO).count();

        long minutosRealizados = minutos(aulas, StatusAula.CONCLUIDA);
        long minutosPendentes = minutos(aulas, StatusAula.AGENDADA);

        List<Avaliacao> avaliacoes = avaliacaoRepository.avaliacoesDoInstrutor(instrutorId, TipoAvaliador.ALUNO);
        Double media = avaliacoes.isEmpty() ? null
                : Math.round(avaliacoes.stream().mapToInt(Avaliacao::getNota).average().orElse(0) * 10.0) / 10.0;

        long pedidosPendentes = pedidoPacoteRepository
                .findByInstrutorIdAndStatusOrderByCriadoEmDesc(instrutorId, StatusPedido.EM_ANALISE).size();

        return ResumoInstrutorDTO.builder()
                .totalAulas(aulas.size())
                .realizadas(realizadas)
                .canceladas(canceladas)
                .faltas(faltas)
                .agendadas(agendadas)
                .horasRealizadas(minutosRealizados / 60.0)
                .horasPendentes(minutosPendentes / 60.0)
                .mediaAvaliacoes(media)
                .totalAlunos(aulas.stream().map(a -> a.getAluno().getId()).distinct().count())
                .pedidosPendentes(pedidosPendentes)
                .build();
    }

    @Transactional
    public AulaHistoricoDTO concluirAula(Long id, UsuarioAutenticado user) {
        Aula aula = buscarEntidade(id);
        if (!user.ehInstrutor()) throw new AcessoNegadoException("Apenas o instrutor pode concluir a aula.");
        exigirParticipante(aula, user);
        exigirAgendada(aula, "concluídas");

        LocalDateTime inicio = inicioDaAula(aula);
        if (inicio != null && LocalDateTime.now().isBefore(inicio)) {
            throw new RegraNegocioException("A aula só pode ser concluída após o horário de início.");
        }

        aula.setStatus(StatusAula.CONCLUIDA);
        Aula salva = aulaRepository.save(aula);
        notificarAluno(salva, "AULA_CONCLUIDA", "Aula concluída",
                "Sua aula de " + descreverHorario(salva) + " foi concluída. Avalie o seu instrutor!");
        return AulaHistoricoDTO.fromEntity(salva, false, minhaNota(salva, user));
    }

    @Transactional
    public AulaHistoricoDTO cancelarAula(Long id, UsuarioAutenticado user) {
        Aula aula = buscarEntidade(id);
        exigirParticipante(aula, user);
        exigirAgendada(aula, "canceladas");

        boolean porAluno = user.ehAluno();
        boolean tardio = porAluno && dentroDoPrazoCritico(aula);

        aula.setStatus(tardio ? StatusAula.FALTA_ALUNO : StatusAula.CANCELADA);
        Aula salva = aulaRepository.save(aula);

        String quando = descreverHorario(salva);
        if (porAluno) {
            String complemento = tardio
                    ? " com menos de " + PRAZO_CANCELAMENTO_HORAS + "h de antecedência e foi registrada como falta."
                    : ". O horário foi liberado.";
            notificarInstrutor(salva, "AULA_CANCELADA", "Aula cancelada", "O aluno cancelou a aula de " + quando + complemento);
        } else {
            notificarAluno(salva, "AULA_CANCELADA", "Aula cancelada",
                    "Seu instrutor cancelou a aula de " + quando + ". O crédito foi devolvido e o horário liberado.");
        }
        return AulaHistoricoDTO.fromEntity(salva, porAluno, minhaNota(salva, user));
    }

    @Transactional
    public void avaliar(Long id, AvaliacaoRequest request, UsuarioAutenticado user) {
        Aula aula = buscarEntidade(id);
        exigirParticipante(aula, user);
        if (aula.getStatus() != StatusAula.CONCLUIDA) {
            throw new RegraNegocioException("Só é possível avaliar aulas concluídas.");
        }
        if (request == null || request.getNota() == null || request.getNota() < 1 || request.getNota() > 5) {
            throw new DadoInvalidoException("A nota deve ser entre 1 e 5.");
        }

        TipoAvaliador tipo = tipoDe(user);
        Avaliacao avaliacao = avaliacaoRepository.findByAulaIdAndTipoAvaliador(id, tipo)
                .orElseGet(() -> Avaliacao.builder().aula(aula).tipoAvaliador(tipo).build());
        avaliacao.setNota(request.getNota());
        String comentario = request.getComentario() == null ? null : request.getComentario().trim();
        if (comentario != null && comentario.length() > 500) comentario = comentario.substring(0, 500);
        avaliacao.setComentario(comentario == null || comentario.isEmpty() ? null : comentario);
        avaliacaoRepository.save(avaliacao);
    }

    private List<AulaHistoricoDTO> paraDTOs(List<Aula> aulas, boolean visaoAluno) {
        Map<Long, Integer> notas = new HashMap<>();
        if (!aulas.isEmpty()) {
            List<Long> ids = aulas.stream().map(Aula::getId).toList();
            TipoAvaliador tipo = visaoAluno ? TipoAvaliador.ALUNO : TipoAvaliador.INSTRUTOR;
            for (Avaliacao a : avaliacaoRepository.buscarPorAulasETipo(ids, tipo)) {
                notas.putIfAbsent(a.getAula().getId(), a.getNota());
            }
        }
        return aulas.stream()
                .map(a -> AulaHistoricoDTO.fromEntity(a, visaoAluno, notas.get(a.getId())))
                .collect(Collectors.toList());
    }

    private Integer minhaNota(Aula aula, UsuarioAutenticado user) {
        return avaliacaoRepository.findByAulaIdAndTipoAvaliador(aula.getId(), tipoDe(user))
                .map(Avaliacao::getNota).orElse(null);
    }

    private TipoAvaliador tipoDe(UsuarioAutenticado user) {
        return user.ehAluno() ? TipoAvaliador.ALUNO : TipoAvaliador.INSTRUTOR;
    }

    private int limiteSeguro(int limite) {
        return Math.max(1, Math.min(limite, 50));
    }

    private long minutos(List<Aula> aulas, StatusAula status) {
        return aulas.stream()
                .filter(a -> a.getStatus() == status && a.getHoraInicio() != null && a.getHoraFim() != null)
                .mapToLong(a -> Duration.between(a.getHoraInicio(), a.getHoraFim()).toMinutes())
                .sum();
    }

    private void exigirParticipante(Aula aula, UsuarioAutenticado user) {
        boolean participa = user.ehAluno()
                ? aula.getAluno().getId().equals(user.id())
                : user.ehInstrutor() && aula.getInstrutor().getId().equals(user.id());
        if (!participa) throw new AcessoNegadoException("Você não participa desta aula.");
    }

    private Aula buscarEntidade(Long id) {
        return aulaRepository.findById(id).orElseThrow(() -> new RecursoNaoEncontradoException("Aula não encontrada"));
    }

    private void exigirAgendada(Aula aula, String acao) {
        if (aula.getStatus() != StatusAula.AGENDADA) {
            throw new RegraNegocioException("Apenas aulas com status Agendada podem ser " + acao + ".");
        }
    }

    private void validarHorario(LocalDate data, LocalTime inicio, LocalTime fim) {
        if (!fim.isAfter(inicio)) throw new RegraNegocioException("O horário de término deve ser posterior ao de início.");
        if (LocalDateTime.of(data, inicio).isBefore(LocalDateTime.now())) {
            throw new RegraNegocioException("Não é possível marcar a aula para um horário que já passou.");
        }
    }

    private void validarDisponibilidadeEConflitos(Long instrutorId, Long alunoId, LocalDate data,
                                                  LocalTime inicio, LocalTime fim, Long aulaIgnoradaId,
                                                  boolean considerarReservasDePedido, Long pedidoIgnoradoId) {
        boolean dentro = disponibilidadeInstrutorRepository
                .findByInstrutorIdAndDiaSemanaAndAtivoTrue(instrutorId, data.getDayOfWeek()).stream()
                .anyMatch(d -> !inicio.isBefore(d.getHoraInicio()) && !fim.isAfter(d.getHoraFim()));
        if (!dentro) throw new RegraNegocioException("O instrutor não possui disponibilidade neste dia e horário.");

        boolean bloqueado = bloqueioAgendaRepository.findByInstrutorIdAndData(instrutorId, data).stream()
                .anyMatch(b -> sobrepoe(inicio, fim, b.getHoraInicio(), b.getHoraFim()));
        if (bloqueado) throw new RegraNegocioException("O instrutor bloqueou este horário na agenda.");

        List<Aula> aulasInstrutor = aulaRepository
                .findByInstrutorIdAndStatusOrderByDataAulaAscHoraInicioAsc(instrutorId, StatusAula.AGENDADA);
        if (existeAulaSobreposta(aulasInstrutor, data, inicio, fim, aulaIgnoradaId)) {
            throw new RegraNegocioException("O instrutor já possui uma aula neste horário.");
        }

        List<Aula> aulasAluno = aulaRepository
                .findByAlunoIdAndStatusOrderByDataAulaAscHoraInicioAsc(alunoId, StatusAula.AGENDADA);
        if (existeAulaSobreposta(aulasAluno, data, inicio, fim, aulaIgnoradaId)) {
            throw new RegraNegocioException("O aluno já possui uma aula neste horário.");
        }

        if (considerarReservasDePedido) {
            boolean reservado = pedidoHorarioRepository.findByInstrutorIdAndDataAndReservaAtiva(instrutorId, data, 1).stream()
                    .filter(r -> pedidoIgnoradoId == null || r.getPedido() == null
                            || !Objects.equals(r.getPedido().getId(), pedidoIgnoradoId))
                    .anyMatch(r -> sobrepoe(inicio, fim, r.getHoraInicio(), r.getHoraInicio().plusMinutes(DURACAO_PADRAO_MIN)));
            if (reservado) throw new RegraNegocioException("Este horário está reservado por outro aluno.");
        }
    }

    private boolean existeAulaSobreposta(List<Aula> aulas, LocalDate data, LocalTime inicio, LocalTime fim, Long ignorarId) {
        return aulas.stream()
                .filter(a -> !Objects.equals(a.getId(), ignorarId))
                .filter(a -> data.equals(a.getDataAula()) && a.getHoraInicio() != null)
                .anyMatch(a -> sobrepoe(inicio, fim, a.getHoraInicio(), fimEfetivo(a)));
    }

    private static boolean sobrepoe(LocalTime i1, LocalTime f1, LocalTime i2, LocalTime f2) {
        return i1.isBefore(f2) && f1.isAfter(i2);
    }

    private LocalTime fimEfetivo(Aula aula) {
        if (aula.getHoraFim() != null) return aula.getHoraFim();
        return aula.getHoraInicio() != null ? aula.getHoraInicio().plusMinutes(DURACAO_PADRAO_MIN) : null;
    }

    private LocalDateTime inicioDaAula(Aula aula) {
        if (aula.getDataAula() == null || aula.getHoraInicio() == null) return null;
        return LocalDateTime.of(aula.getDataAula(), aula.getHoraInicio());
    }

    private boolean dentroDoPrazoCritico(Aula aula) {
        LocalDateTime inicio = inicioDaAula(aula);
        return inicio != null && LocalDateTime.now().plusHours(PRAZO_CANCELAMENTO_HORAS).isAfter(inicio);
    }

    private String descreverHorario(Aula aula) {
        LocalDateTime inicio = inicioDaAula(aula);
        return inicio != null ? FORMATO_DATA_HORA.format(inicio) : "data a confirmar";
    }

    private void notificarAluno(Aula aula, String tipo, String titulo, String descricao) {
        if (aula.getAluno() != null) {
            notificacaoService.criar(aula.getAluno().getId(), "ALUNO", tipo, titulo, descricao, "AULA", aula.getId());
        }
    }

    private void notificarInstrutor(Aula aula, String tipo, String titulo, String descricao) {
        if (aula.getInstrutor() != null) {
            notificacaoService.criar(aula.getInstrutor().getId(), "INSTRUTOR", tipo, titulo, descricao, "AULA", aula.getId());
        }
    }
}
