package guidaz_api.controller.agenda;

import guidaz_api.dto.agenda.DisponibilidadeInstrutorDTO;
import guidaz_api.dto.agenda.SlotDisponivelDTO;
import guidaz_api.security.UsuarioAutenticado;
import guidaz_api.service.agenda.DisponibilidadeInstrutorService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/disponibilidades")
public class DisponibilidadeInstrutorController {

    private final DisponibilidadeInstrutorService service;

    public DisponibilidadeInstrutorController(DisponibilidadeInstrutorService service) {
        this.service = service;
    }

    @GetMapping("/instrutor/{instrutorId}")
    public ResponseEntity<List<DisponibilidadeInstrutorDTO>> obter(@PathVariable Long instrutorId,
                                                                   @AuthenticationPrincipal UsuarioAutenticado user) {
        user.exigirInstrutor(instrutorId);
        return ResponseEntity.ok(service.buscarPorInstrutor(instrutorId));
    }

    @PostMapping("/instrutor/{instrutorId}")
    public ResponseEntity<List<DisponibilidadeInstrutorDTO>> salvar(@PathVariable Long instrutorId,
                                                                    @RequestBody List<DisponibilidadeInstrutorDTO> dtos,
                                                                    @AuthenticationPrincipal UsuarioAutenticado user) {
        user.exigirInstrutor(instrutorId);
        return ResponseEntity.ok(service.salvarDisponibilidades(instrutorId, dtos));
    }

    /** Qualquer usuário logado pode consultar os horários livres de um instrutor. */
    @GetMapping("/instrutor/{instrutorId}/slots")
    public ResponseEntity<List<SlotDisponivelDTO>> slots(@PathVariable Long instrutorId,
                                                         @RequestParam("data") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate data) {
        return ResponseEntity.ok(service.gerarSlotsDoDia(instrutorId, data));
    }
}
