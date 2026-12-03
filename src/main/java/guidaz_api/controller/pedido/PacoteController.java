package guidaz_api.controller.pedido;

import guidaz_api.dto.pedido.PacoteDTO;
import guidaz_api.dto.pedido.SalvarPacoteRequest;
import guidaz_api.exception.AcessoNegadoException;
import guidaz_api.exception.DadoInvalidoException;
import guidaz_api.security.UsuarioAutenticado;
import guidaz_api.service.pedido.PedidoPacoteService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/pacotes")
public class PacoteController {

    private final PedidoPacoteService service;

    public PacoteController(PedidoPacoteService service) {
        this.service = service;
    }

    @GetMapping
    public ResponseEntity<List<PacoteDTO>> listar(@RequestParam(required = false) Long instrutorId) {
        return ResponseEntity.ok(service.listarPacotes(instrutorId));
    }

    @PostMapping
    public ResponseEntity<PacoteDTO> salvarPersonalizado(@RequestBody SalvarPacoteRequest r, @AuthenticationPrincipal UsuarioAutenticado user) {
        return ResponseEntity.ok(service.salvarPacoteInstrutor(doInstrutor(r, user)));
    }

    @PutMapping("/{id}")
    public ResponseEntity<PacoteDTO> atualizar(@PathVariable Long id, @RequestBody SalvarPacoteRequest r,
                                               @AuthenticationPrincipal UsuarioAutenticado user) {
        return ResponseEntity.ok(service.atualizarPacoteInstrutor(id, doInstrutor(r, user)));
    }

    /** Garante que o pacote é do instrutor logado, ignorando o instrutorId enviado no corpo. */
    private SalvarPacoteRequest doInstrutor(SalvarPacoteRequest r, UsuarioAutenticado user) {
        if (!user.ehInstrutor()) throw new AcessoNegadoException("Apenas instrutores podem editar pacotes.");
        if (r == null) throw new DadoInvalidoException("Dados do pacote não informados.");
        return new SalvarPacoteRequest(user.id(), r.nome(), r.categoria(), r.quantidadeAulas(), r.preco());
    }
}
