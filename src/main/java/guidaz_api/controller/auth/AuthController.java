package guidaz_api.controller.auth;

import guidaz_api.model.usuario.Aluno;
import guidaz_api.model.usuario.Instrutor;
import guidaz_api.repository.usuario.AlunoRepository;
import guidaz_api.repository.usuario.InstrutorRepository;
import guidaz_api.security.JwtService;
import guidaz_api.util.SenhaService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.util.Locale;
import java.util.Map;
import java.util.Optional;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private static final String MENSAGEM_INVALIDO = "E-mail ou senha incorretos.";

    private final AlunoRepository alunoRepository;
    private final InstrutorRepository instrutorRepository;
    private final SenhaService senhaService;
    private final JwtService jwtService;

    public AuthController(AlunoRepository alunoRepository, InstrutorRepository instrutorRepository,
                          SenhaService senhaService, JwtService jwtService) {
        this.alunoRepository = alunoRepository;
        this.instrutorRepository = instrutorRepository;
        this.senhaService = senhaService;
        this.jwtService = jwtService;
    }

    public record LoginRequest(String email, String senha) {}

    @PostMapping("/login")
    @Transactional
    public ResponseEntity<?> login(@RequestBody(required = false) LoginRequest request) {
        if (request == null || vazio(request.email()) || vazio(request.senha())) {
            return ResponseEntity.badRequest().body(Map.of("erro", "Informe e-mail e senha."));
        }

        String email = request.email().trim().toLowerCase(Locale.ROOT);
        String senha = request.senha();

        Optional<Aluno> aluno = alunoRepository.findByEmail(email);
        if (aluno.isPresent() && senhaService.confere(aluno.get(), senha)) {
            alunoRepository.save(aluno.get());
            return ResponseEntity.ok(jwtService.respostaAuth(aluno.get(), "aluno"));
        }

        Optional<Instrutor> instrutor = instrutorRepository.findByEmail(email);
        if (instrutor.isPresent() && senhaService.confere(instrutor.get(), senha)) {
            instrutorRepository.save(instrutor.get());
            return ResponseEntity.ok(jwtService.respostaAuth(instrutor.get(), "instrutor"));
        }

        return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("erro", MENSAGEM_INVALIDO));
    }

    public record RedefinirSenhaRequest(String email, String cpf, String nascimento, String novaSenha) {}

    @PostMapping("/redefinir-senha")
    @Transactional
    public ResponseEntity<?> redefinirSenha(@RequestBody(required = false) RedefinirSenhaRequest r) {
        if (r == null || vazio(r.email()) || vazio(r.cpf()) || vazio(r.nascimento()) || vazio(r.novaSenha())) {
            throw new guidaz_api.exception.DadoInvalidoException("Preencha todos os campos.");
        }
        String email = r.email().trim().toLowerCase(Locale.ROOT);
        String cpf = r.cpf().replaceAll("\\D", "");
        String nascimento = r.nascimento().trim();

        Optional<Aluno> aluno = alunoRepository.findByEmail(email).filter(u -> confere(u.getCpf(), u.getNascimento(), cpf, nascimento));
        if (aluno.isPresent()) {
            senhaService.definir(aluno.get(), r.novaSenha());
            alunoRepository.save(aluno.get());
            return ResponseEntity.noContent().build();
        }
        Optional<Instrutor> instrutor = instrutorRepository.findByEmail(email).filter(u -> confere(u.getCpf(), u.getNascimento(), cpf, nascimento));
        if (instrutor.isPresent()) {
            senhaService.definir(instrutor.get(), r.novaSenha());
            instrutorRepository.save(instrutor.get());
            return ResponseEntity.noContent().build();
        }
        throw new guidaz_api.exception.DadoInvalidoException("Os dados informados não conferem.");
    }

    private boolean confere(String cpfGuardado, String nascGuardado, String cpf, String nasc) {
        return cpfGuardado != null && nascGuardado != null
                && cpfGuardado.replaceAll("\\D", "").equals(cpf) && nascGuardado.trim().equals(nasc);
    }

    private boolean vazio(String valor) {
        return valor == null || valor.isBlank();
    }
}