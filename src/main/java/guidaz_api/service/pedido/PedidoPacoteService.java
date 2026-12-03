package guidaz_api.service.pedido;

import guidaz_api.dto.pedido.*;
import guidaz_api.exception.DadoInvalidoException;
import guidaz_api.exception.RecursoNaoEncontradoException;
import guidaz_api.exception.RegraNegocioException;
import guidaz_api.model.aula.Aula;
import guidaz_api.model.aula.StatusAula;
import guidaz_api.model.pedido.*;
import guidaz_api.model.usuario.Aluno;
import guidaz_api.model.usuario.Instrutor;
import guidaz_api.repository.agenda.BloqueioAgendaRepository;
import guidaz_api.repository.agenda.DisponibilidadeInstrutorRepository;
import guidaz_api.repository.aula.AulaRepository;
import guidaz_api.repository.pedido.PacoteCatalogoRepository;
import guidaz_api.repository.pedido.PedidoPacoteHorarioRepository;
import guidaz_api.repository.pedido.PedidoPacoteRepository;
import guidaz_api.repository.usuario.AlunoRepository;
import guidaz_api.repository.usuario.InstrutorRepository;
import guidaz_api.service.agenda.aula.AulaService;
import guidaz_api.service.notificacao.NotificacaoService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.text.Normalizer;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.*;
import java.util.regex.Pattern;

@Service
public class PedidoPacoteService {
    private static final Integer RESERVA_ATIVA = 1;
    private static final long HORAS_PARA_CANCELAR_EM_ANALISE = 72;
    private static final int MAX_PEDIDOS_PENDENTES_POR_ALUNO = 3;
    private static final int SEMANAS_EXTRAS_PARA_PULAR_CONFLITOS = 12;
    private static final int TAMANHO_MAX_COMPROVANTE = 14_000_000; 
    private static final Pattern ACENTOS = Pattern.compile("\\p{M}+");

    private final PedidoPacoteRepository pedidoRepository;
    private final PedidoPacoteHorarioRepository horarioRepository;
    private final PacoteCatalogoRepository pacoteRepository;
    private final AlunoRepository alunoRepository;
    private final InstrutorRepository instrutorRepository;
    private final DisponibilidadeInstrutorRepository disponibilidadeRepository;
    private final BloqueioAgendaRepository bloqueioRepository;
    private final AulaRepository aulaRepository;
    private final AulaService aulaService;
    private final NotificacaoService notificacaoService;
    private final long expiracaoMinutos;

    public PedidoPacoteService(PedidoPacoteRepository pedidoRepository,
            PedidoPacoteHorarioRepository horarioRepository,
            PacoteCatalogoRepository pacoteRepository,
            AlunoRepository alunoRepository,
            InstrutorRepository instrutorRepository,
            DisponibilidadeInstrutorRepository disponibilidadeRepository,
            BloqueioAgendaRepository bloqueioRepository,
            AulaRepository aulaRepository,
            AulaService aulaService,
            NotificacaoService notificacaoService,
            @Value("${guidaz.pedido.expiracao-minutos:120}") long expiracaoMinutos) {
        this.pedidoRepository = pedidoRepository;
        this.horarioRepository = horarioRepository;
        this.pacoteRepository = pacoteRepository;
        this.alunoRepository = alunoRepository;
        this.instrutorRepository = instrutorRepository;
        this.disponibilidadeRepository = disponibilidadeRepository;
        this.bloqueioRepository = bloqueioRepository;
        this.aulaRepository = aulaRepository;
        this.aulaService = aulaService;
        this.notificacaoService = notificacaoService;
        this.expiracaoMinutos = expiracaoMinutos;
    }

 
    @Transactional(readOnly = true)
    public List<PacoteDTO> listarPacotes(Long instrutorId) {
        List<PacoteCatalogo> globais = pacoteRepository.findByInstrutorIdIsNullAndAtivoTrueOrderByIdAsc();
        if (instrutorId == null) {
            return globais.stream().map(PacoteDTO::de).toList();
        }

        Map<String, PacoteCatalogo> porCategoria = new LinkedHashMap<>();
        for (PacoteCatalogo p : globais) porCategoria.put(p.getCategoria().toUpperCase(Locale.ROOT), p);
        for (PacoteCatalogo p : pacoteRepository.findByInstrutorIdAndAtivoTrueOrderByIdAsc(instrutorId)) {
            porCategoria.put(p.getCategoria().toUpperCase(Locale.ROOT), p);
        }
        List<PacoteCatalogo> todos = new ArrayList<>(porCategoria.values());

        Optional<Instrutor> instrutor = instrutorRepository.findById(instrutorId);
        if (instrutor.isPresent()) {
            Set<String> categorias = normalizarCategorias(instrutor.get().getCategoriasLecionadas());
            List<PacoteCatalogo> filtrados = todos.stream()
                    .filter(p -> atendeCategoria(categorias, p.getCategoria().toUpperCase(Locale.ROOT)))
                    .toList();
            if (!filtrados.isEmpty()) todos = filtrados;
        }
        return todos.stream().map(PacoteDTO::de).toList();
    }

    @Transactional
    public PacoteDTO salvarPacoteInstrutor(SalvarPacoteRequest request) {
        validarRequestPacote(request);
        if (!instrutorRepository.existsById(request.instrutorId())) {
            throw new RecursoNaoEncontradoException("Instrutor não encontrado.");
        }

        String categoria = request.categoria().trim().toUpperCase(Locale.ROOT);
        PacoteCatalogo pacote = pacoteRepository
                .findByInstrutorIdAndCategoriaAndAtivoTrue(request.instrutorId(), categoria)
                .orElseGet(() -> new PacoteCatalogo(request.nome().trim(), categoria,
                        request.quantidadeAulas(), request.preco(), request.instrutorId()));

        pacote.setNome(request.nome().trim());
        pacote.setQuantidadeAulas(request.quantidadeAulas());
        pacote.setPreco(request.preco());
        pacote.setInstrutorId(request.instrutorId());
        pacote.setAtivo(true);
        return PacoteDTO.de(pacoteRepository.save(pacote));
    }

    @Transactional
    public PacoteDTO atualizarPacoteInstrutor(Long id, SalvarPacoteRequest request) {
        validarRequestPacote(request);
        PacoteCatalogo existente = pacoteRepository.findById(id)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Pacote não encontrado."));

        if (existente.getInstrutorId() == null) {
            return salvarPacoteInstrutor(new SalvarPacoteRequest(
                    request.instrutorId(),
                    request.nome() != null && !request.nome().isBlank() ? request.nome() : existente.getNome(),
                    existente.getCategoria(), request.quantidadeAulas(), request.preco()));
        }
        if (!existente.getInstrutorId().equals(request.instrutorId())) {
            throw new RegraNegocioException("Você só pode editar seus próprios pacotes.");
        }
        if (request.nome() != null && !request.nome().isBlank()) existente.setNome(request.nome().trim());
        existente.setQuantidadeAulas(request.quantidadeAulas());
        existente.setPreco(request.preco());
        return PacoteDTO.de(pacoteRepository.save(existente));
    }

    private void validarRequestPacote(SalvarPacoteRequest request) {
        if (request == null || request.instrutorId() == null || request.categoria() == null || request.categoria().isBlank()) {
            throw new DadoInvalidoException("Informe instrutorId e categoria do pacote.");
        }
        if (request.nome() == null || request.nome().isBlank()) {
            throw new DadoInvalidoException("Informe um nome para o pacote.");
        }
        if (request.quantidadeAulas() == null || request.quantidadeAulas() < 1 || request.quantidadeAulas() > 50) {
            throw new DadoInvalidoException("A quantidade de aulas deve ser entre 1 e 50.");
        }
        if (request.preco() == null || request.preco().compareTo(BigDecimal.ZERO) <= 0) {
            throw new DadoInvalidoException("Informe um preço maior que zero.");
        }
    }

    @Transactional
    public PedidoPacoteDTO criar(CriarPedidoRequest request) {
        if (request == null || request.alunoId() == null || request.instrutorId() == null || request.pacoteId() == null
                || request.dataPrimeiraAula() == null || request.horaInicio() == null)
            throw new DadoInvalidoException("Informe alunoId, instrutorId, pacoteId, dataPrimeiraAula e horaInicio.");

        Aluno aluno = alunoRepository.findById(request.alunoId())
                .orElseThrow(() -> new RecursoNaoEncontradoException("Aluno não encontrado."));
        // Trava o instrutor para que duas reservas simultâneas não ocupem o mesmo horário.
        Instrutor instrutor = instrutorRepository.buscarParaAtualizacao(request.instrutorId())
                .orElseThrow(() -> new RecursoNaoEncontradoException("Instrutor não encontrado."));
        PacoteCatalogo pacote = pacoteRepository.findById(request.pacoteId())
                .orElseThrow(() -> new RecursoNaoEncontradoException("Pacote não encontrado."));

        if (!Boolean.TRUE.equals(pacote.getAtivo())
                || (pacote.getInstrutorId() != null && !pacote.getInstrutorId().equals(instrutor.getId()))) {
            throw new DadoInvalidoException("Este pacote não está disponível para o instrutor escolhido.");
        }

        long pendentes = pedidoRepository.findByAlunoIdOrderByCriadoEmDesc(aluno.getId()).stream()
                .filter(p -> p.getStatus() == StatusPedido.PENDENTE_PAGAMENTO).count();
        if (pendentes >= MAX_PEDIDOS_PENDENTES_POR_ALUNO) {
            throw new RegraNegocioException("Você já tem " + MAX_PEDIDOS_PENDENTES_POR_ALUNO
                    + " pedidos aguardando pagamento. Pague ou cancele algum antes de criar outro.");
        }

        validarCategoriaInstrutor(instrutor, pacote.getCategoria());

        int meta = pacote.getQuantidadeAulas();
        List<HorarioGerado> horarios = new ArrayList<>();
        Set<String> vistos = new HashSet<>();
        for (int semana = 0; horarios.size() < meta && semana < meta + SEMANAS_EXTRAS_PARA_PULAR_CONFLITOS; semana++) {
            HorarioGerado h = new HorarioGerado(request.dataPrimeiraAula().plusWeeks(semana), request.horaInicio());
            if (semana == 0) {
                validarHorario(instrutor, aluno, h, vistos);
                horarios.add(h);
                continue;
            }
            try {
                validarHorario(instrutor, aluno, h, vistos);
                horarios.add(h);
            } catch (RegraNegocioException | DadoInvalidoException ignorado) {
                // semana indisponível: tenta a próxima
            }
        }
        if (horarios.size() < meta) {
            throw new RegraNegocioException("Não foi possível reservar as " + meta
                    + " aulas do pacote nesse dia e horário. Escolha outro horário.");
        }

        PedidoPacote pedido = new PedidoPacote();
        pedido.setAluno(aluno);
        pedido.setInstrutor(instrutor);
        pedido.setPacoteId(pacote.getId());
        pedido.setNomePacote(pacote.getNome());
        pedido.setCategoria(pacote.getCategoria());
        pedido.setQuantidadeAulas(pacote.getQuantidadeAulas());
        pedido.setPrecoTotal(pacote.getPreco());
        pedido.setStatus(StatusPedido.PENDENTE_PAGAMENTO);
        pedido.setCriadoEm(LocalDateTime.now());
        pedido = pedidoRepository.saveAndFlush(pedido);

        for (HorarioGerado h : horarios) {
            PedidoPacoteHorario slot = new PedidoPacoteHorario();
            slot.setPedido(pedido);
            slot.setAluno(aluno);
            slot.setInstrutor(instrutor);
            slot.setData(h.data());
            slot.setHoraInicio(h.horaInicio());
            slot.setHoraFim(h.horaInicio().plusHours(1));
            slot.setReservaAtiva(RESERVA_ATIVA);
            pedido.getHorarios().add(slot);
        }
        pedido = pedidoRepository.saveAndFlush(pedido);

        notificacaoService.criar(aluno.getId(), "ALUNO", "agendada", "Pedido de pacote criado",
                "Seu pedido do pacote " + pacote.getNome() + " foi criado. Envie o comprovante Pix em até "
                        + (expiracaoMinutos / 60.0 >= 1 ? (expiracaoMinutos / 60) + "h" : expiracaoMinutos + " min")
                        + " ou os horários serão liberados.",
                "PEDIDO", pedido.getId());
        notificacaoService.criar(instrutor.getId(), "INSTRUTOR", "agendada", "Novo pedido de pacote",
                "O aluno " + aluno.getNome() + " solicitou o pacote " + pacote.getNome() + ". Toque para acompanhar.",
                "PEDIDO", pedido.getId());

        return PedidoPacoteDTO.de(pedido);
    }

    private void validarHorario(Instrutor instrutor, Aluno aluno, HorarioGerado h, Set<String> vistos) {
        if (h == null || h.data() == null || h.horaInicio() == null)
            throw new DadoInvalidoException("Cada horário precisa ter data e horaInicio.");
        if (h.data().isBefore(LocalDate.now())) throw new DadoInvalidoException("Não é possível selecionar uma data passada.");
        if (h.horaInicio().getMinute() != 0 || h.horaInicio().getSecond() != 0 || h.horaInicio().getNano() != 0)
            throw new DadoInvalidoException("Os horários devem começar em hora cheia, por exemplo 09:00.");
        String chave = h.data() + "T" + h.horaInicio();
        if (!vistos.add(chave)) throw new DadoInvalidoException("O pedido contém horário duplicado: " + chave);

        LocalTime fim = h.horaInicio().plusHours(1);
        DayOfWeek dia = h.data().getDayOfWeek();
        boolean dentro = disponibilidadeRepository.findByInstrutorIdAndDiaSemanaAndAtivoTrue(instrutor.getId(), dia)
                .stream().anyMatch(d -> !h.horaInicio().isBefore(d.getHoraInicio()) && !fim.isAfter(d.getHoraFim()));
        if (!dentro) throw new DadoInvalidoException("Horário fora da disponibilidade do instrutor: " + chave);

        boolean bloqueado = bloqueioRepository.findByInstrutorIdAndData(instrutor.getId(), h.data()).stream()
                .anyMatch(b -> h.horaInicio().isBefore(b.getHoraFim()) && fim.isAfter(b.getHoraInicio()));
        if (bloqueado) throw new RegraNegocioException("Horário bloqueado pelo instrutor: " + chave);

        if (horarioRepository.existsByInstrutorIdAndDataAndHoraInicioAndReservaAtiva(instrutor.getId(), h.data(), h.horaInicio(), RESERVA_ATIVA))
            throw new RegraNegocioException("Horário ocupado: " + chave);
        if (horarioRepository.existsByAlunoIdAndDataAndHoraInicioAndReservaAtiva(aluno.getId(), h.data(), h.horaInicio(), RESERVA_ATIVA))
            throw new RegraNegocioException("Você já tem uma aula nesse horário: " + chave);

        // Também considera aulas já marcadas diretamente (fora de pacote).
        if (temAulaSobreposta(aulaRepository.findByInstrutorIdAndStatusOrderByDataAulaAscHoraInicioAsc(
                instrutor.getId(), StatusAula.AGENDADA), h.data(), h.horaInicio(), fim))
            throw new RegraNegocioException("Horário ocupado por outra aula: " + chave);
        if (temAulaSobreposta(aulaRepository.findByAlunoIdAndStatusOrderByDataAulaAscHoraInicioAsc(
                aluno.getId(), StatusAula.AGENDADA), h.data(), h.horaInicio(), fim))
            throw new RegraNegocioException("Você já tem uma aula nesse horário: " + chave);
    }

    private boolean temAulaSobreposta(List<Aula> aulas, LocalDate data, LocalTime inicio, LocalTime fim) {
        return aulas.stream().anyMatch(a -> data.equals(a.getDataAula()) && a.getHoraInicio() != null
                && inicio.isBefore(a.getHoraFim() != null ? a.getHoraFim() : a.getHoraInicio().plusHours(1))
                && fim.isAfter(a.getHoraInicio()));
    }

    private void validarCategoriaInstrutor(Instrutor instrutor, String categoriaPacote) {
        Set<String> categorias = normalizarCategorias(instrutor.getCategoriasLecionadas());
        if (!atendeCategoria(categorias, categoriaPacote.toUpperCase(Locale.ROOT))) {
            throw new DadoInvalidoException("O instrutor não atende à categoria " + categoriaPacote + ".");
        }
    }

    private boolean atendeCategoria(Set<String> categorias, String categoriaPacote) {
        return "AB".equals(categoriaPacote) ? categorias.containsAll(Set.of("A", "B")) : categorias.contains(categoriaPacote);
    }

    private Set<String> normalizarCategorias(String texto) {
        if (texto == null || texto.isBlank()) return Set.of();
        String semAcentos = ACENTOS.matcher(Normalizer.normalize(texto, Normalizer.Form.NFD)).replaceAll("");
        String separado = semAcentos.replaceAll("(?i)\\s+E\\s+", ",").replace('/', ',').replace(';', ',').replace('|', ',');
        Set<String> resultado = new HashSet<>();
        for (String item : separado.split(",|\\s+")) {
            String token = item.trim().toUpperCase(Locale.ROOT);
            switch (token) {
                case "A", "MOTO" -> resultado.add("A");
                case "B", "CARRO" -> resultado.add("B");
                case "C", "CAMINHAO" -> resultado.add("C");
                case "D", "ONIBUS" -> resultado.add("D");
                case "E", "CARRETA" -> resultado.add("E");
                case "AB" -> resultado.addAll(Set.of("A", "B"));
                default -> { }
            }
        }
        return resultado;
    }

    @Transactional(readOnly = true)
    public PedidoPacoteDTO buscar(Long id) { return PedidoPacoteDTO.de(obter(id)); }

    @Transactional(readOnly = true)
    public List<PedidoPacoteDTO> listarAluno(Long alunoId) {
        if (!alunoRepository.existsById(alunoId)) throw new RecursoNaoEncontradoException("Aluno não encontrado.");
        return pedidoRepository.findByAlunoIdOrderByCriadoEmDesc(alunoId).stream().map(PedidoPacoteDTO::de).toList();
    }

    @Transactional(readOnly = true)
    public List<PedidoPacoteDTO> listarInstrutor(Long instrutorId, StatusPedido status) {
        if (!instrutorRepository.existsById(instrutorId)) throw new RecursoNaoEncontradoException("Instrutor não encontrado.");
        List<PedidoPacote> pedidos = status == null
                ? pedidoRepository.findByInstrutorIdOrderByCriadoEmDesc(instrutorId)
                : pedidoRepository.findByInstrutorIdAndStatusOrderByCriadoEmDesc(instrutorId, status);
        return pedidos.stream().map(PedidoPacoteDTO::de).toList();
    }

   
    @Transactional
    public PedidoPacoteDTO informarComprovante(Long id, InformarComprovanteRequest request) {
        PedidoPacote p = obter(id);
        exigirAluno(p, request == null ? null : request.alunoId());
        exigirStatus(p, StatusPedido.PENDENTE_PAGAMENTO);
        validarComprovante(request.comprovanteUrl());

        p.setStatus(StatusPedido.EM_ANALISE);
        p.setComprovanteInformadoEm(LocalDateTime.now());
        p.setComprovanteUrl(request.comprovanteUrl().trim());
        if (request.comprovanteNome() != null && !request.comprovanteNome().isBlank()) {
            String nome = request.comprovanteNome().trim();
            p.setComprovanteNome(nome.length() > 255 ? nome.substring(0, 255) : nome);
        }
        PedidoPacote salvo = pedidoRepository.save(p);

        notificacaoService.criar(p.getInstrutor().getId(), "INSTRUTOR", "pagamento", "Comprovante Pix recebido",
                "O aluno " + p.getAluno().getNome() + " enviou o comprovante do pacote " + p.getNomePacote()
                        + ". Toque para aprovar ou rejeitar.", "PEDIDO", salvo.getId());
        return PedidoPacoteDTO.de(salvo);
    }

    private void validarComprovante(String url) {
        if (url == null || url.isBlank()) throw new DadoInvalidoException("Anexe o comprovante do pagamento.");
        String u = url.trim();
        if (!(u.startsWith("data:image/") || u.startsWith("data:application/pdf"))) {
            throw new DadoInvalidoException("O comprovante deve ser uma imagem ou um PDF.");
        }
        if (u.length() > TAMANHO_MAX_COMPROVANTE) {
            throw new DadoInvalidoException("O comprovante deve ter no máximo 10 MB.");
        }
    }

    @Transactional
    public PedidoPacoteDTO cancelar(Long id, CancelarPedidoRequest request) {
        PedidoPacote p = obter(id);
        exigirAluno(p, request == null ? null : request.alunoId());
        boolean pendente = p.getStatus() == StatusPedido.PENDENTE_PAGAMENTO;
        boolean analiseExpirada = p.getStatus() == StatusPedido.EM_ANALISE
                && p.getComprovanteInformadoEm() != null
                && !LocalDateTime.now().isBefore(p.getComprovanteInformadoEm().plusHours(HORAS_PARA_CANCELAR_EM_ANALISE));
        if (!pendente && !analiseExpirada)
            throw new RegraNegocioException("O pedido só pode ser cancelado enquanto aguarda pagamento ou após 72 horas sem análise.");

        p.setStatus(StatusPedido.CANCELADO);
        p.setCanceladoEm(LocalDateTime.now());
        liberarHorarios(p);
        PedidoPacote salvo = pedidoRepository.save(p);

        notificacaoService.criar(p.getInstrutor().getId(), "INSTRUTOR", "cancelada", "Pedido de pacote cancelado",
                "O aluno " + p.getAluno().getNome() + " cancelou o pedido do pacote " + p.getNomePacote()
                        + ". Os horários reservados foram liberados na sua agenda.", "PEDIDO", salvo.getId());
        return PedidoPacoteDTO.de(salvo);
    }

    /** Cancela pedidos que ficaram sem comprovante além do prazo e libera os horários reservados. */
    @Transactional
    public int expirarPendentes() {
        LocalDateTime limite = LocalDateTime.now().minusMinutes(expiracaoMinutos);
        List<PedidoPacote> vencidos = pedidoRepository.findByStatusAndCriadoEmBefore(StatusPedido.PENDENTE_PAGAMENTO, limite);
        for (PedidoPacote p : vencidos) {
            p.setStatus(StatusPedido.CANCELADO);
            p.setCanceladoEm(LocalDateTime.now());
            liberarHorarios(p);
            pedidoRepository.save(p);
            notificacaoService.criar(p.getAluno().getId(), "ALUNO", "cancelada", "Pedido expirado",
                    "Seu pedido do pacote " + p.getNomePacote()
                            + " expirou por falta de comprovante e os horários foram liberados.", "PEDIDO", p.getId());
        }
        return vencidos.size();
    }

    @Transactional
    public PedidoPacoteDTO aprovar(Long id, AprovarPedidoRequest request) {
        PedidoPacote p = obter(id);
        exigirInstrutor(p, request == null ? null : request.instrutorId());
        exigirStatus(p, StatusPedido.EM_ANALISE);
        p.setStatus(StatusPedido.APROVADO);
        p.setAnalisadoEm(LocalDateTime.now());
        PedidoPacote salvo = pedidoRepository.save(p);
        aulaService.gerarAulasDePacoteAprovado(salvo);

        notificacaoService.criar(p.getAluno().getId(), "ALUNO", "pagamento", "Pagamento confirmado!",
                "Seu pacote " + p.getNomePacote() + " foi aprovado por " + p.getInstrutor().getNome()
                        + " e suas aulas já estão agendadas.", "PEDIDO", salvo.getId());
        return PedidoPacoteDTO.de(salvo);
    }

    @Transactional
    public PedidoPacoteDTO rejeitar(Long id, RejeitarPedidoRequest request) {
        PedidoPacote p = obter(id);
        exigirInstrutor(p, request == null ? null : request.instrutorId());
        exigirStatus(p, StatusPedido.EM_ANALISE);
        String motivo = request == null ? null : request.motivo();
        if (motivo == null || motivo.isBlank() || motivo.trim().length() > 200)
            throw new DadoInvalidoException("Informe um motivo de rejeição com até 200 caracteres.");

        p.setStatus(StatusPedido.REJEITADO);
        p.setMotivoRejeicao(motivo.trim());
        p.setAnalisadoEm(LocalDateTime.now());
        liberarHorarios(p);
        PedidoPacote salvo = pedidoRepository.save(p);

        notificacaoService.criar(p.getAluno().getId(), "ALUNO", "cancelada", "Pedido de pacote rejeitado",
                "Seu pedido do pacote " + p.getNomePacote() + " foi rejeitado. Motivo: " + motivo.trim(),
                "PEDIDO", salvo.getId());
        return PedidoPacoteDTO.de(salvo);
    }

    private PedidoPacote obter(Long id) {
        return pedidoRepository.findById(id).orElseThrow(() -> new RecursoNaoEncontradoException("Pedido não encontrado."));
    }
    private void exigirAluno(PedidoPacote p, Long id) {
        if (id == null || !p.getAluno().getId().equals(id)) throw new RegraNegocioException("O aluno informado não é o associado a este pedido.");
    }
    private void exigirInstrutor(PedidoPacote p, Long id) {
        if (id == null || !p.getInstrutor().getId().equals(id)) throw new RegraNegocioException("O instrutor informado não é o associado a este pedido.");
    }
    private void exigirStatus(PedidoPacote p, StatusPedido esperado) {
        if (p.getStatus() != esperado) throw new RegraNegocioException("A operação não é permitida para o status " + p.getStatus() + ".");
    }
    private void liberarHorarios(PedidoPacote p) { p.getHorarios().forEach(h -> h.setReservaAtiva(null)); }

    private record HorarioGerado(LocalDate data, LocalTime horaInicio) {}
}
