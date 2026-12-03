package guidaz_api.controller.usuario;

import guidaz_api.exception.AcessoNegadoException;
import guidaz_api.exception.DadoInvalidoException;
import guidaz_api.exception.RecursoNaoEncontradoException;
import guidaz_api.exception.RegraNegocioException;
import guidaz_api.model.aula.Avaliacao;
import guidaz_api.model.aula.Aula;
import guidaz_api.model.aula.StatusAula;
import guidaz_api.model.aula.TipoAvaliador;
import guidaz_api.model.pedido.PedidoPacote;
import guidaz_api.model.pedido.StatusPedido;
import guidaz_api.model.usuario.Aluno;
import guidaz_api.model.usuario.Instrutor;
import guidaz_api.repository.aula.AulaRepository;
import guidaz_api.repository.aula.AvaliacaoRepository;
import guidaz_api.repository.pedido.PedidoPacoteRepository;
import guidaz_api.repository.usuario.AlunoRepository;
import guidaz_api.repository.usuario.InstrutorRepository;
import guidaz_api.security.JwtService;
import guidaz_api.security.UsuarioAutenticado;
import guidaz_api.util.SenhaService;
import guidaz_api.util.ValidadorCadastro;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

@RestController
@RequestMapping("/api/instrutores")
public class InstrutorController {

    private static final DateTimeFormatter FORMATO = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    private final InstrutorRepository instrutorRepository;
    private final AlunoRepository alunoRepository;
    private final AulaRepository aulaRepository;
    private final PedidoPacoteRepository pedidoPacoteRepository;
    private final AvaliacaoRepository avaliacaoRepository;
    private final SenhaService senhaService;
    private final JwtService jwtService;

    public InstrutorController(InstrutorRepository instrutorRepository, AlunoRepository alunoRepository,
                               AulaRepository aulaRepository, PedidoPacoteRepository pedidoPacoteRepository,
                               AvaliacaoRepository avaliacaoRepository, SenhaService senhaService,
                               JwtService jwtService) {
        this.instrutorRepository = instrutorRepository;
        this.alunoRepository = alunoRepository;
        this.aulaRepository = aulaRepository;
        this.pedidoPacoteRepository = pedidoPacoteRepository;
        this.avaliacaoRepository = avaliacaoRepository;
        this.senhaService = senhaService;
        this.jwtService = jwtService;
    }

    public record SenhaRequest(String senhaAtual, String novaSenha) {}

    @PostMapping("/cadastrar")
    @Transactional
    public ResponseEntity<?> cadastrar(@RequestBody Instrutor instrutor) {
        ValidadorCadastro.validar(instrutor);
        if (ValidadorCadastro.vazio(instrutor.getCategoriasLecionadas())) {
            throw new DadoInvalidoException("Informe as categorias que você leciona.");
        }
        String email = instrutor.getEmail().trim().toLowerCase(Locale.ROOT);
        exigirEmailLivre(email, null);
        if (instrutorRepository.existsByCpf(instrutor.getCpf().trim())) {
            throw new RegraNegocioException("CPF já cadastrado.");
        }

        instrutor.setId(null);
        instrutor.setEmail(email);
        instrutor.setCpf(instrutor.getCpf().trim());
        instrutor.setPerfil("instrutor");
        instrutor.setFotoUrl(null);
        instrutor.setFotoData(null);
        instrutor.setFotoType(null);
        instrutor.setSenha(senhaService.codificar(instrutor.getSenha()));

        Instrutor salvo = instrutorRepository.save(instrutor);
        return ResponseEntity.status(HttpStatus.CREATED).body(jwtService.respostaAuth(salvo, "instrutor"));
    }

    @GetMapping
    @Transactional(readOnly = true)
    public ResponseEntity<?> listarTodos() {
        Map<Long, double[]> medias = new HashMap<>();
        for (Object[] linha : avaliacaoRepository.mediasPorInstrutor(TipoAvaliador.ALUNO)) {
            medias.put((Long) linha[0], new double[]{((Number) linha[1]).doubleValue(), ((Number) linha[2]).longValue()});
        }
        List<Map<String, Object>> resposta = new ArrayList<>();
        for (Instrutor i : instrutorRepository.findAll()) {
            double[] m = medias.get(i.getId());
            resposta.add(mapaPublico(i, m == null ? null : arredondar(m[0]), m == null ? 0 : (long) m[1]));
        }
        return ResponseEntity.ok(resposta);
    }

    @GetMapping("/{id}")
    @Transactional(readOnly = true)
    public ResponseEntity<?> buscarPorId(@PathVariable Long id, @AuthenticationPrincipal UsuarioAutenticado user) {
        Optional<Instrutor> opt = instrutorRepository.findById(id);
        if (opt.isEmpty()) return ResponseEntity.notFound().build();
        Instrutor i = opt.get();

        List<Avaliacao> avaliacoes = avaliacaoRepository.avaliacoesDoInstrutor(id, TipoAvaliador.ALUNO);
        Double media = avaliacoes.isEmpty() ? null
                : arredondar(avaliacoes.stream().mapToInt(Avaliacao::getNota).average().orElse(0));

        Map<String, Object> m = mapaPublico(i, media, avaliacoes.size());
        if (user.ehInstrutor() && id.equals(user.id())) acrescentarDadosPrivados(m, i);

        List<Map<String, Object>> lista = new ArrayList<>();
        for (Avaliacao a : avaliacoes) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("id", a.getId());
            item.put("nomeAluno", a.getAula().getAluno().getNome());
            item.put("nota", a.getNota());
            item.put("comentario", a.getComentario());
            item.put("data", a.getCriadoEm());
            lista.add(item);
        }
        m.put("avaliacoes", lista);
        return ResponseEntity.ok(m);
    }

    @GetMapping("/{id}/alunos")
    @Transactional(readOnly = true)
    public ResponseEntity<?> listarAlunosDoInstrutor(@PathVariable Long id, @AuthenticationPrincipal UsuarioAutenticado user) {
        user.exigirInstrutor(id);
        if (!instrutorRepository.existsById(id)) return ResponseEntity.notFound().build();

        List<Aula> aulas = aulaRepository.buscarPorInstrutorComAluno(id);
        List<PedidoPacote> pedidos = pedidoPacoteRepository.buscarPorInstrutorComAluno(id);

        Map<Long, Aluno> alunos = new LinkedHashMap<>();
        for (PedidoPacote p : pedidos) alunos.putIfAbsent(p.getAluno().getId(), p.getAluno());
        for (Aula a : aulas) alunos.putIfAbsent(a.getAluno().getId(), a.getAluno());

        LocalDateTime agora = LocalDateTime.now();
        List<Map<String, Object>> resultado = new ArrayList<>();

        for (Aluno aluno : alunos.values()) {
            Long alunoId = aluno.getId();
            List<Aula> deste = aulas.stream().filter(a -> a.getAluno().getId().equals(alunoId)).toList();
            List<PedidoPacote> pedidosDeste = pedidos.stream().filter(p -> p.getAluno().getId().equals(alunoId)).toList();

            long concluidas = deste.stream().filter(a -> a.getStatus() == StatusAula.CONCLUIDA).count();
            long faltas = deste.stream().filter(a -> a.getStatus() == StatusAula.FALTA_ALUNO).count();
            long agendadas = deste.stream().filter(a -> a.getStatus() == StatusAula.AGENDADA).count();
            long naoCanceladas = deste.stream().filter(a -> a.getStatus() != StatusAula.CANCELADA).count();

            long contratadasPedidos = pedidosDeste.stream()
                    .filter(p -> p.getStatus() == StatusPedido.APROVADO)
                    .mapToLong(PedidoPacote::getQuantidadeAulas).sum();
            long contratadas = Math.max(contratadasPedidos, naoCanceladas);
            long consumidas = concluidas + faltas;
            long restantes = Math.max(contratadas - consumidas, 0);
            int progresso = contratadas > 0 ? (int) Math.min(100, consumidas * 100 / contratadas) : 0;

            boolean temPedidoAberto = pedidosDeste.stream().anyMatch(p ->
                    p.getStatus() == StatusPedido.EM_ANALISE || p.getStatus() == StatusPedido.PENDENTE_PAGAMENTO);
            String status;
            if (contratadas > 0 && restantes == 0 && agendadas == 0) status = "Concluído";
            else if (contratadas > 0) status = "Ativo";
            else if (temPedidoAberto) status = "Pendente";
            else status = "Inativo";

            String proxima = deste.stream()
                    .filter(a -> a.getStatus() == StatusAula.AGENDADA)
                    .map(a -> LocalDateTime.of(a.getDataAula(), a.getHoraInicio()))
                    .filter(d -> !d.isBefore(agora))
                    .min(Comparator.naturalOrder())
                    .map(FORMATO::format).orElse(null);

            Map<String, Object> item = new LinkedHashMap<>();
            item.put("id", alunoId);
            item.put("nome", aluno.getNome() != null ? aluno.getNome() : "Aluno #" + alunoId);
            item.put("email", aluno.getEmail() != null ? aluno.getEmail() : "");
            item.put("telefone", aluno.getTelefone() != null ? aluno.getTelefone() : "");
            item.put("fotoUrl", aluno.getFotoUrl() != null ? aluno.getFotoUrl() : "");
            item.put("categoria", aluno.getCategoriaPretendida() != null ? aluno.getCategoriaPretendida() : "B");
            item.put("status", status);
            item.put("aulasConcluidas", consumidas);
            item.put("aulasAgendadas", agendadas);
            item.put("aulasContratadas", contratadas);
            item.put("aulasRestantes", restantes);
            item.put("progressoPercentual", progresso);
            item.put("proximaAula", proxima);
            resultado.add(item);
        }
        return ResponseEntity.ok(resultado);
    }

    @PutMapping("/{id}")
    @Transactional
    public ResponseEntity<?> atualizar(@PathVariable Long id, @RequestBody Instrutor dados,
                                       @AuthenticationPrincipal UsuarioAutenticado user) {
        user.exigirInstrutor(id);
        Instrutor i = instrutorRepository.findById(id)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Instrutor não encontrado."));

        if (preenchido(dados.getNome())) i.setNome(dados.getNome().trim());
        if (preenchido(dados.getEmail())) {
            String email = dados.getEmail().trim().toLowerCase(Locale.ROOT);
            if (!email.equalsIgnoreCase(i.getEmail())) {
                exigirEmailLivre(email, id);
                i.setEmail(email);
            }
        }
        if (preenchido(dados.getTelefone())) i.setTelefone(dados.getTelefone().trim());
        if (dados.getCep() != null) i.setCep(dados.getCep().trim());
        if (dados.getLogradouro() != null) i.setLogradouro(dados.getLogradouro().trim());
        if (dados.getNumero() != null) i.setNumero(dados.getNumero().trim());
        if (dados.getComplemento() != null) i.setComplemento(dados.getComplemento().trim());
        if (dados.getBairro() != null) i.setBairro(dados.getBairro().trim());
        if (dados.getCidade() != null) i.setCidade(dados.getCidade().trim());
        if (dados.getGenero() != null) i.setGenero(dados.getGenero());
        if (dados.getMostrarTelefone() != null) i.setMostrarTelefone(dados.getMostrarTelefone());
        if (preenchido(dados.getCategoriasLecionadas())) i.setCategoriasLecionadas(dados.getCategoriasLecionadas());
        if (dados.getBiografia() != null) i.setBiografia(dados.getBiografia());
        if (dados.getVeiculoModelo() != null) i.setVeiculoModelo(dados.getVeiculoModelo().trim());
        if (dados.getVeiculoAno() != null) i.setVeiculoAno(dados.getVeiculoAno());
        if (dados.getVeiculoPlaca() != null) i.setVeiculoPlaca(dados.getVeiculoPlaca().trim());
        if (dados.getCnh() != null) i.setCnh(dados.getCnh().trim());
        if (dados.getCredencial() != null) i.setCredencial(dados.getCredencial().trim());
        if (dados.getChavePix() != null) i.setChavePix(dados.getChavePix().trim());
        if (dados.getValorHora() != null) {
            if (dados.getValorHora().signum() < 0) throw new DadoInvalidoException("Valor/hora inválido.");
            i.setValorHora(dados.getValorHora());
        }

        instrutorRepository.save(i);
        Map<String, Object> m = mapaPublico(i, null, 0);
        acrescentarDadosPrivados(m, i);
        return ResponseEntity.ok(m);
    }

    @PutMapping("/alterar-senha")
    @Transactional
    public ResponseEntity<?> alterarSenha(@RequestBody SenhaRequest req, @AuthenticationPrincipal UsuarioAutenticado user) {
        if (!user.ehInstrutor()) throw new AcessoNegadoException("Você não tem permissão para esta operação.");
        Instrutor i = instrutorRepository.findById(user.id())
                .orElseThrow(() -> new RecursoNaoEncontradoException("Instrutor não encontrado."));
        senhaService.trocar(i, req == null ? null : req.senhaAtual(), req == null ? null : req.novaSenha());
        instrutorRepository.save(i);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{id}/foto")
    @Transactional
    public ResponseEntity<?> uploadFoto(@PathVariable Long id, @RequestParam("foto") MultipartFile foto,
                                        @AuthenticationPrincipal UsuarioAutenticado user) throws IOException {
        user.exigirInstrutor(id);
        Instrutor i = instrutorRepository.findById(id)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Instrutor não encontrado."));
        if (foto == null || foto.isEmpty()) throw new DadoInvalidoException("Arquivo de foto não fornecido.");
        String tipo = foto.getContentType();
        if (tipo == null || !tipo.startsWith("image/")) throw new DadoInvalidoException("Envie um arquivo de imagem.");

        i.setFotoData(foto.getBytes());
        i.setFotoType(tipo);
        i.setFotoUrl("/api/instrutores/" + id + "/foto");
        instrutorRepository.save(i);

        Map<String, Object> m = mapaPublico(i, null, 0);
        acrescentarDadosPrivados(m, i);
        return ResponseEntity.ok(m);
    }

    @GetMapping("/{id}/foto")
    public ResponseEntity<?> buscarFoto(@PathVariable Long id) {
        Optional<Instrutor> opt = instrutorRepository.findById(id);
        if (opt.isEmpty() || opt.get().getFotoData() == null) return ResponseEntity.notFound().build();

        MediaType mediaType = MediaType.IMAGE_JPEG;
        String tipo = opt.get().getFotoType();
        if (tipo != null && !tipo.isEmpty()) {
            try { mediaType = MediaType.parseMediaType(tipo); } catch (Exception ignored) {}
        }
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noCache())
                .contentType(mediaType)
                .header(HttpHeaders.CONTENT_DISPOSITION, "inline")
                .body(opt.get().getFotoData());
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<?> deletar(@PathVariable Long id, @AuthenticationPrincipal UsuarioAutenticado user) {
        user.exigirInstrutor(id);
        if (!instrutorRepository.existsById(id)) return ResponseEntity.notFound().build();
        instrutorRepository.deleteById(id);
        return ResponseEntity.ok(Map.of("mensagem", "Conta de instrutor excluída com sucesso."));
    }

    private void exigirEmailLivre(String email, Long ignorarInstrutorId) {
        boolean noutroInstrutor = instrutorRepository.findByEmail(email)
                .filter(x -> !x.getId().equals(ignorarInstrutorId)).isPresent();
        if (noutroInstrutor || alunoRepository.findByEmail(email).isPresent()) {
            throw new RegraNegocioException("E-mail já cadastrado.");
        }
    }

    private boolean preenchido(String s) {
        return s != null && !s.isBlank();
    }

    private double arredondar(double v) {
        return Math.round(v * 10.0) / 10.0;
    }

    private Map<String, Object> mapaPublico(Instrutor i, Double media, long totalAvaliacoes) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", i.getId());
        m.put("nome", i.getNome());
        m.put("perfil", "instrutor");
        m.put("fotoUrl", i.getFotoUrl());
        m.put("fotoType", i.getFotoType());
        m.put("bairro", i.getBairro());
        m.put("cidade", i.getCidade());
        m.put("categoriasLecionadas", i.getCategoriasLecionadas());
        m.put("veiculoModelo", i.getVeiculoModelo());
        m.put("veiculoAno", i.getVeiculoAno());
        m.put("veiculoPlaca", i.getVeiculoPlaca());
        m.put("biografia", i.getBiografia());
        m.put("valorHora", i.getValorHora());
        m.put("precoAulaAvulsa", i.getValorHora());
        m.put("chavePix", i.getChavePix());
        m.put("notaMedia", media);
        m.put("totalAvaliacoes", totalAvaliacoes);
        return m;
    }

    private void acrescentarDadosPrivados(Map<String, Object> m, Instrutor i) {
        m.put("email", i.getEmail());
        m.put("telefone", i.getTelefone());
        m.put("nascimento", i.getNascimento());
        m.put("genero", i.getGenero());
        m.put("mostrarTelefone", i.getMostrarTelefone());
        m.put("cnh", i.getCnh());
        m.put("credencial", i.getCredencial());
        m.put("cep", i.getCep());
        m.put("logradouro", i.getLogradouro());
        m.put("numero", i.getNumero());
        m.put("complemento", i.getComplemento());
    }
}
