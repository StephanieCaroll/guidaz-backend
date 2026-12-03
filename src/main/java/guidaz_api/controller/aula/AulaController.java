package guidaz_api.controller.aula;

import guidaz_api.dto.agenda.aula.AgendarAulaRequest;
import guidaz_api.dto.agenda.aula.AulaHistoricoDTO;
import guidaz_api.dto.agenda.aula.AvaliacaoRequest;
import guidaz_api.dto.agenda.aula.ResumoHorasDTO;
import guidaz_api.dto.agenda.aula.ResumoInstrutorDTO;
import guidaz_api.exception.DadoInvalidoException;
import guidaz_api.security.UsuarioAutenticado;
import guidaz_api.service.agenda.aula.AulaService;
import guidaz_api.service.agenda.aula.HorasService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
public class AulaController {

    private final AulaService aulaService;
    private final HorasService horasService;

    public AulaController(AulaService aulaService, HorasService horasService) {
        this.aulaService = aulaService;
        this.horasService = horasService;
    }

    @PostMapping("/api/aulas")
    public ResponseEntity<AulaHistoricoDTO> agendar(@RequestBody AgendarAulaRequest request,
                                                    @AuthenticationPrincipal UsuarioAutenticado user) {
        if (request == null) throw new DadoInvalidoException("Dados da aula não informados.");
        user.exigirInstrutor(request.getInstrutorId());
        return ResponseEntity.ok(aulaService.agendar(request));
    }

    @GetMapping("/api/aulas/{id}")
    public ResponseEntity<AulaHistoricoDTO> buscarPorId(@PathVariable Long id, @AuthenticationPrincipal UsuarioAutenticado user) {
        return ResponseEntity.ok(aulaService.buscarPorId(id, user));
    }

    @PutMapping("/api/aulas/{id}")
    public ResponseEntity<AulaHistoricoDTO> editarAula(@PathVariable Long id, @RequestBody AgendarAulaRequest request,
                                                       @AuthenticationPrincipal UsuarioAutenticado user) {
        return ResponseEntity.ok(aulaService.editarAula(id, request, user));
    }

    @GetMapping("/api/aulas/aluno/{alunoId}")
    public ResponseEntity<List<AulaHistoricoDTO>> historicoAluno(@PathVariable Long alunoId,
                                                                 @AuthenticationPrincipal UsuarioAutenticado user) {
        user.exigirAluno(alunoId);
        return ResponseEntity.ok(aulaService.historicoAluno(alunoId));
    }

    @GetMapping("/api/aulas/aluno/{alunoId}/proximas")
    public ResponseEntity<List<AulaHistoricoDTO>> proximasAluno(@PathVariable Long alunoId,
                                                                @RequestParam(defaultValue = "3") int limite,
                                                                @AuthenticationPrincipal UsuarioAutenticado user) {
        user.exigirAluno(alunoId);
        return ResponseEntity.ok(aulaService.proximasAluno(alunoId, limite));
    }

    @GetMapping("/api/aulas/instrutor/{instrutorId}")
    public ResponseEntity<List<AulaHistoricoDTO>> historicoInstrutor(@PathVariable Long instrutorId,
                                                                     @AuthenticationPrincipal UsuarioAutenticado user) {
        user.exigirInstrutor(instrutorId);
        return ResponseEntity.ok(aulaService.historicoInstrutor(instrutorId));
    }

    @GetMapping("/api/aulas/instrutor/{instrutorId}/proximas")
    public ResponseEntity<List<AulaHistoricoDTO>> proximasInstrutor(@PathVariable Long instrutorId,
                                                                    @RequestParam(defaultValue = "3") int limite,
                                                                    @AuthenticationPrincipal UsuarioAutenticado user) {
        user.exigirInstrutor(instrutorId);
        return ResponseEntity.ok(aulaService.proximasInstrutor(instrutorId, limite));
    }

    @GetMapping("/api/aulas/instrutor/{instrutorId}/resumo")
    public ResponseEntity<ResumoInstrutorDTO> resumoInstrutor(@PathVariable Long instrutorId,
                                                              @AuthenticationPrincipal UsuarioAutenticado user) {
        user.exigirInstrutor(instrutorId);
        return ResponseEntity.ok(aulaService.obterResumoInstrutor(instrutorId));
    }

    @GetMapping("/api/horas/aluno/{alunoId}")
    public ResponseEntity<ResumoHorasDTO> resumoHoras(@PathVariable Long alunoId,
                                                      @AuthenticationPrincipal UsuarioAutenticado user) {
        user.exigirAluno(alunoId);
        return ResponseEntity.ok(horasService.calcularResumoAluno(alunoId));
    }

    @PatchMapping("/api/aulas/{id}/concluir")
    public ResponseEntity<AulaHistoricoDTO> concluirAula(@PathVariable Long id, @AuthenticationPrincipal UsuarioAutenticado user) {
        return ResponseEntity.ok(aulaService.concluirAula(id, user));
    }

    @PatchMapping("/api/aulas/{id}/cancelar")
    public ResponseEntity<AulaHistoricoDTO> cancelarAula(@PathVariable Long id, @AuthenticationPrincipal UsuarioAutenticado user) {
        return ResponseEntity.ok(aulaService.cancelarAula(id, user));
    }

    @PostMapping("/api/aulas/{id}/avaliacoes")
    public ResponseEntity<Void> avaliar(@PathVariable Long id, @RequestBody AvaliacaoRequest request,
                                        @AuthenticationPrincipal UsuarioAutenticado user) {
        aulaService.avaliar(id, request, user);
        return ResponseEntity.ok().build();
    }
}
