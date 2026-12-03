package guidaz_api.controller.notificacao;

import guidaz_api.model.notificacao.Notificacao;
import guidaz_api.security.UsuarioAutenticado;
import guidaz_api.service.notificacao.NotificacaoService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/notificacoes")
public class NotificacaoController {

    private final NotificacaoService service;

    public NotificacaoController(NotificacaoService service) {
        this.service = service;
    }

    /** usuarioId/perfil da query string são ignorados: vale sempre o usuário do token. */
    @GetMapping
    public ResponseEntity<List<Notificacao>> listar(@RequestParam(required = false) Long usuarioId,
                                                    @RequestParam(required = false) String perfil,
                                                    @AuthenticationPrincipal UsuarioAutenticado user) {
        return ResponseEntity.ok(service.listar(user.id(), user.perfil()));
    }

    @PutMapping("/{id}/lida")
    public ResponseEntity<Void> marcarComoLida(@PathVariable Long id, @AuthenticationPrincipal UsuarioAutenticado user) {
        service.marcarComoLida(id, user.id(), user.perfil());
        return ResponseEntity.noContent().build();
    }
}
