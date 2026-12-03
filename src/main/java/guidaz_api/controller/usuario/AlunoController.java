package guidaz_api.controller.usuario;

import guidaz_api.exception.AcessoNegadoException;
import guidaz_api.exception.DadoInvalidoException;
import guidaz_api.exception.RecursoNaoEncontradoException;
import guidaz_api.exception.RegraNegocioException;
import guidaz_api.model.usuario.Aluno;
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
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

@RestController
@RequestMapping("/api/alunos")
public class AlunoController {

    private final AlunoRepository alunoRepository;
    private final InstrutorRepository instrutorRepository;
    private final SenhaService senhaService;
    private final JwtService jwtService;

    public AlunoController(AlunoRepository alunoRepository, InstrutorRepository instrutorRepository,
                           SenhaService senhaService, JwtService jwtService) {
        this.alunoRepository = alunoRepository;
        this.instrutorRepository = instrutorRepository;
        this.senhaService = senhaService;
        this.jwtService = jwtService;
    }

    public record SenhaRequest(String senhaAtual, String novaSenha) {}

    @PostMapping("/cadastrar")
    @Transactional
    public ResponseEntity<?> cadastrar(@RequestBody Aluno aluno) {
        ValidadorCadastro.validar(aluno);
        if (ValidadorCadastro.vazio(aluno.getCategoriaPretendida())) {
            throw new DadoInvalidoException("Informe a categoria pretendida.");
        }
        String email = aluno.getEmail().trim().toLowerCase(Locale.ROOT);
        exigirEmailLivre(email, null);
        if (alunoRepository.existsByCpf(aluno.getCpf().trim())) {
            throw new RegraNegocioException("CPF já cadastrado.");
        }

        aluno.setId(null);
        aluno.setEmail(email);
        aluno.setCpf(aluno.getCpf().trim());
        aluno.setPerfil("aluno");
        aluno.setFotoUrl(null);
        aluno.setFotoData(null);
        aluno.setFotoType(null);
        aluno.setSenha(senhaService.codificar(aluno.getSenha()));

        Aluno salvo = alunoRepository.save(aluno);
        return ResponseEntity.status(HttpStatus.CREATED).body(jwtService.respostaAuth(salvo, "aluno"));
    }

    @GetMapping("/{id}")
    public ResponseEntity<?> buscarPorId(@PathVariable Long id, @AuthenticationPrincipal UsuarioAutenticado user) {
        return alunoRepository.findById(id)
                .<ResponseEntity<?>>map(a -> ResponseEntity.ok(mapa(a, user.ehAluno() && id.equals(user.id()))))
                .orElseGet(() -> ResponseEntity.notFound().build());
    }

    @PutMapping("/{id}")
    @Transactional
    public ResponseEntity<?> atualizar(@PathVariable Long id, @RequestBody Aluno dados,
                                       @AuthenticationPrincipal UsuarioAutenticado user) {
        user.exigirAluno(id);
        Aluno a = alunoRepository.findById(id)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Aluno não encontrado."));

        if (preenchido(dados.getNome())) a.setNome(dados.getNome().trim());
        if (preenchido(dados.getEmail())) {
            String email = dados.getEmail().trim().toLowerCase(Locale.ROOT);
            if (!email.equalsIgnoreCase(a.getEmail())) {
                exigirEmailLivre(email, id);
                a.setEmail(email);
            }
        }
        if (preenchido(dados.getTelefone())) a.setTelefone(dados.getTelefone().trim());
        if (dados.getCep() != null) a.setCep(dados.getCep().trim());
        if (dados.getLogradouro() != null) a.setLogradouro(dados.getLogradouro().trim());
        if (dados.getNumero() != null) a.setNumero(dados.getNumero().trim());
        if (dados.getComplemento() != null) a.setComplemento(dados.getComplemento().trim());
        if (dados.getBairro() != null) a.setBairro(dados.getBairro().trim());
        if (dados.getCidade() != null) a.setCidade(dados.getCidade().trim());
        if (dados.getGenero() != null) a.setGenero(dados.getGenero());
        if (dados.getMostrarTelefone() != null) a.setMostrarTelefone(dados.getMostrarTelefone());
        if (preenchido(dados.getCategoriaPretendida())) a.setCategoriaPretendida(dados.getCategoriaPretendida());

        alunoRepository.save(a);
        return ResponseEntity.ok(mapa(a, true));
    }

    @PutMapping("/alterar-senha")
    @Transactional
    public ResponseEntity<?> alterarSenha(@RequestBody SenhaRequest req, @AuthenticationPrincipal UsuarioAutenticado user) {
        if (!user.ehAluno()) throw new AcessoNegadoException("Você não tem permissão para esta operação.");
        Aluno a = alunoRepository.findById(user.id())
                .orElseThrow(() -> new RecursoNaoEncontradoException("Aluno não encontrado."));
        senhaService.trocar(a, req == null ? null : req.senhaAtual(), req == null ? null : req.novaSenha());
        alunoRepository.save(a);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{id}/foto")
    @Transactional
    public ResponseEntity<?> uploadFoto(@PathVariable Long id, @RequestParam("foto") MultipartFile foto,
                                        @AuthenticationPrincipal UsuarioAutenticado user) throws IOException {
        user.exigirAluno(id);
        Aluno a = alunoRepository.findById(id)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Aluno não encontrado."));
        if (foto == null || foto.isEmpty()) throw new DadoInvalidoException("Arquivo de foto não fornecido.");
        String tipo = foto.getContentType();
        if (tipo == null || !tipo.startsWith("image/")) throw new DadoInvalidoException("Envie um arquivo de imagem.");

        a.setFotoData(foto.getBytes());
        a.setFotoType(tipo);
        a.setFotoUrl("/api/alunos/" + id + "/foto");
        alunoRepository.save(a);
        return ResponseEntity.ok(mapa(a, true));
    }

    @GetMapping("/{id}/foto")
    public ResponseEntity<?> buscarFoto(@PathVariable Long id) {
        var opt = alunoRepository.findById(id);
        if (opt.isEmpty() || opt.get().getFotoData() == null) return ResponseEntity.notFound().build();

        MediaType mediaType = MediaType.IMAGE_JPEG;
        String tipo = opt.get().getFotoType();
        if (tipo != null && !tipo.isEmpty()) {
            try { mediaType = MediaType.parseMediaType(tipo); } catch (Exception ignored) {}
        }
        // noCache: depois de trocar a foto, o navegador revalida em vez de mostrar a antiga.
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noCache())
                .contentType(mediaType)
                .header(HttpHeaders.CONTENT_DISPOSITION, "inline")
                .body(opt.get().getFotoData());
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<?> deletar(@PathVariable Long id, @AuthenticationPrincipal UsuarioAutenticado user) {
        user.exigirAluno(id);
        if (!alunoRepository.existsById(id)) return ResponseEntity.notFound().build();
        alunoRepository.deleteById(id);
        return ResponseEntity.ok(Map.of("mensagem", "Conta de aluno excluída com sucesso."));
    }

    private void exigirEmailLivre(String email, Long ignorarAlunoId) {
        boolean noutroAluno = alunoRepository.findByEmail(email)
                .filter(x -> !x.getId().equals(ignorarAlunoId)).isPresent();
        if (noutroAluno || instrutorRepository.findByEmail(email).isPresent()) {
            throw new RegraNegocioException("E-mail já cadastrado.");
        }
    }

    private boolean preenchido(String s) {
        return s != null && !s.isBlank();
    }

    private Map<String, Object> mapa(Aluno a, boolean completo) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", a.getId());
        m.put("nome", a.getNome());
        m.put("perfil", "aluno");
        m.put("fotoUrl", a.getFotoUrl());
        m.put("fotoType", a.getFotoType());
        m.put("bairro", a.getBairro());
        m.put("cidade", a.getCidade());
        m.put("categoriaPretendida", a.getCategoriaPretendida());
        if (completo) {
            m.put("email", a.getEmail());
            m.put("telefone", a.getTelefone());
            m.put("nascimento", a.getNascimento());
            m.put("genero", a.getGenero());
            m.put("mostrarTelefone", a.getMostrarTelefone());
            m.put("cep", a.getCep());
            m.put("logradouro", a.getLogradouro());
            m.put("numero", a.getNumero());
            m.put("complemento", a.getComplemento());
        } else if (Boolean.TRUE.equals(a.getMostrarTelefone())) {
            m.put("telefone", a.getTelefone());
        }
        return m;
    }
}
