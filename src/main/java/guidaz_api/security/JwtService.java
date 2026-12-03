package guidaz_api.security;

import guidaz_api.model.usuario.Usuario;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

@Service
public class JwtService {

    private final SecretKey chave;
    private final long expiracaoMs;

    public JwtService(@Value("${guidaz.jwt.secret}") String segredo,
                      @Value("${guidaz.jwt.expiracao-horas}") long expiracaoHoras) {
        byte[] bytes = segredo.getBytes(StandardCharsets.UTF_8);
        if (bytes.length < 32) {
            throw new IllegalStateException("guidaz.jwt.secret precisa ter pelo menos 32 caracteres.");
        }
        this.chave = Keys.hmacShaKeyFor(bytes);
        this.expiracaoMs = expiracaoHoras * 60 * 60 * 1000;
    }

    public String gerar(Long id, String perfil) {
        Date agora = new Date();
        return Jwts.builder()
                .subject(String.valueOf(id))
                .claim("perfil", perfil.toLowerCase())
                .issuedAt(agora)
                .expiration(new Date(agora.getTime() + expiracaoMs))
                .signWith(chave)
                .compact();
    }

    public Optional<UsuarioAutenticado> validar(String token) {
        try {
            Claims c = Jwts.parser().verifyWith(chave).build().parseSignedClaims(token).getPayload();
            return Optional.of(new UsuarioAutenticado(Long.valueOf(c.getSubject()), c.get("perfil", String.class)));
        } catch (JwtException | IllegalArgumentException e) {
            return Optional.empty();
        }
    }

    public Map<String, Object> respostaAuth(Usuario usuario, String perfil) {
        Map<String, Object> corpo = new LinkedHashMap<>();
        corpo.put("token", gerar(usuario.getId(), perfil));
        corpo.put("perfil", perfil);
        corpo.put("usuario", usuario);
        return corpo;
    }
}
