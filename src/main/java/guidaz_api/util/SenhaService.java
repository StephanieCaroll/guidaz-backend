package guidaz_api.util;

import guidaz_api.exception.DadoInvalidoException;
import guidaz_api.model.usuario.Usuario;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

@Service
public class SenhaService {

    private final PasswordEncoder encoder;

    public SenhaService(PasswordEncoder encoder) {
        this.encoder = encoder;
    }

    public String codificar(String senha) {
        return encoder.encode(senha);
    }

    /**
     * Confere a senha digitada. Contas antigas ainda guardam a senha em texto:
     * se ela confere, já é trocada pelo hash BCrypt.
     */
    public boolean confere(Usuario usuario, String digitada) {
        String guardada = usuario.getSenha();
        if (guardada == null || guardada.isBlank() || digitada == null) return false;
        if (ehBcrypt(guardada)) return encoder.matches(digitada, guardada);
        if (guardada.equals(digitada)) {
            usuario.setSenha(encoder.encode(digitada));
            return true;
        }
        return false;
    }

    public void trocar(Usuario usuario, String atual, String nova) {
        if (!confere(usuario, atual)) throw new DadoInvalidoException("Senha atual incorreta.");
        if (nova == null || nova.length() < 6) {
            throw new DadoInvalidoException("A nova senha deve ter ao menos 6 caracteres.");
        }
        usuario.setSenha(encoder.encode(nova));
    }

    public void definir(Usuario usuario, String nova) {
        if (nova == null || nova.length() < 6) {
            throw new DadoInvalidoException("A nova senha deve ter ao menos 6 caracteres.");
        }
        usuario.setSenha(encoder.encode(nova));
    }

    private boolean ehBcrypt(String s) {
        return s.startsWith("$2a$") || s.startsWith("$2b$") || s.startsWith("$2y$");
    }
}
