package guidaz_api.controller.agenda;

import guidaz_api.dto.agenda.BloqueioAgendaDTO;
import guidaz_api.exception.AcessoNegadoException;
import guidaz_api.security.UsuarioAutenticado;
import guidaz_api.service.agenda.BloqueioAgendaService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/bloqueios")
public class BloqueioAgendaController {

    private final BloqueioAgendaService bloqueioService;

    public BloqueioAgendaController(BloqueioAgendaService bloqueioService) {
        this.bloqueioService = bloqueioService;
    }

    @GetMapping("/instrutor/{instrutorId}")
    public ResponseEntity<List<BloqueioAgendaDTO>> obterBloqueios(@PathVariable Long instrutorId,
                                                                  @AuthenticationPrincipal UsuarioAutenticado user) {
        user.exigirInstrutor(instrutorId);
        return ResponseEntity.ok(bloqueioService.buscarPorInstrutor(instrutorId));
    }

    @PostMapping("/instrutor/{instrutorId}")
    public ResponseEntity<BloqueioAgendaDTO> criarBloqueio(@PathVariable Long instrutorId, @RequestBody BloqueioAgendaDTO dto,
                                                           @AuthenticationPrincipal UsuarioAutenticado user) {
        user.exigirInstrutor(instrutorId);
        return ResponseEntity.ok(bloqueioService.criarBloqueio(instrutorId, dto));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> removerBloqueio(@PathVariable Long id, @AuthenticationPrincipal UsuarioAutenticado user) {
        if (!user.ehInstrutor()) throw new AcessoNegadoException("Apenas instrutores podem remover bloqueios.");
        bloqueioService.removerBloqueio(id, user.id());
        return ResponseEntity.noContent().build();
    }
}
