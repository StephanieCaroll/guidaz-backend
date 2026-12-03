package guidaz_api.controller.pedido;

import guidaz_api.dto.pedido.*;
import guidaz_api.exception.AcessoNegadoException;
import guidaz_api.exception.DadoInvalidoException;
import guidaz_api.model.pedido.StatusPedido;
import guidaz_api.security.UsuarioAutenticado;
import guidaz_api.service.pedido.PedidoPacoteService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.net.URI;
import java.util.List;

/** O aluno/instrutor da operação vem sempre do token, nunca do corpo da requisição. */
@RestController
@RequestMapping("/api/pedidos-pacote")
public class PedidoPacoteController {

    private final PedidoPacoteService service;

    public PedidoPacoteController(PedidoPacoteService service) {
        this.service = service;
    }

    @PostMapping
    public ResponseEntity<PedidoPacoteDTO> criar(@RequestBody CriarPedidoRequest r, @AuthenticationPrincipal UsuarioAutenticado user) {
        exigirAluno(user);
        if (r == null) throw new DadoInvalidoException("Dados do pedido não informados.");
        PedidoPacoteDTO pedido = service
                .criar(new CriarPedidoRequest(user.id(), r.instrutorId(), r.pacoteId(), r.dataPrimeiraAula(), r.horaInicio()))
                .semComprovante();
        return ResponseEntity.created(URI.create("/api/pedidos-pacote/" + pedido.id())).body(pedido);
    }

    @GetMapping("/{id}")
    public ResponseEntity<PedidoPacoteDTO> buscar(@PathVariable Long id, @AuthenticationPrincipal UsuarioAutenticado user) {
        PedidoPacoteDTO p = service.buscar(id);
        boolean participa = user.ehAluno() ? p.alunoId().equals(user.id())
                : user.ehInstrutor() && p.instrutorId().equals(user.id());
        if (!participa) throw new AcessoNegadoException("Você não participa deste pedido.");
        return ResponseEntity.ok(user.ehAluno() ? p.semComprovante() : p);
    }

    @GetMapping("/aluno/{alunoId}")
    public ResponseEntity<List<PedidoPacoteDTO>> aluno(@PathVariable Long alunoId, @AuthenticationPrincipal UsuarioAutenticado user) {
        user.exigirAluno(alunoId);
        return ResponseEntity.ok(service.listarAluno(alunoId).stream().map(PedidoPacoteDTO::semComprovante).toList());
    }

    @GetMapping("/instrutor/{instrutorId}")
    public ResponseEntity<List<PedidoPacoteDTO>> instrutor(@PathVariable Long instrutorId,
                                                           @RequestParam(required = false) StatusPedido status,
                                                           @AuthenticationPrincipal UsuarioAutenticado user) {
        user.exigirInstrutor(instrutorId);
        return ResponseEntity.ok(service.listarInstrutor(instrutorId, status));
    }

    @PostMapping("/{id}/comprovante-informado")
    public ResponseEntity<PedidoPacoteDTO> comprovante(@PathVariable Long id, @RequestBody InformarComprovanteRequest r,
                                                       @AuthenticationPrincipal UsuarioAutenticado user) {
        exigirAluno(user);
        if (r == null) throw new DadoInvalidoException("Anexe o comprovante do pagamento.");
        return ResponseEntity.ok(service
                .informarComprovante(id, new InformarComprovanteRequest(user.id(), r.comprovanteUrl(), r.comprovanteNome()))
                .semComprovante());
    }

    @PostMapping("/{id}/cancelar")
    public ResponseEntity<PedidoPacoteDTO> cancelar(@PathVariable Long id, @AuthenticationPrincipal UsuarioAutenticado user) {
        exigirAluno(user);
        return ResponseEntity.ok(service.cancelar(id, new CancelarPedidoRequest(user.id())).semComprovante());
    }

    @PostMapping("/{id}/aprovar")
    public ResponseEntity<PedidoPacoteDTO> aprovar(@PathVariable Long id, @AuthenticationPrincipal UsuarioAutenticado user) {
        exigirInstrutor(user);
        return ResponseEntity.ok(service.aprovar(id, new AprovarPedidoRequest(user.id())));
    }

    @PostMapping("/{id}/rejeitar")
    public ResponseEntity<PedidoPacoteDTO> rejeitar(@PathVariable Long id, @RequestBody RejeitarPedidoRequest r,
                                                    @AuthenticationPrincipal UsuarioAutenticado user) {
        exigirInstrutor(user);
        return ResponseEntity.ok(service.rejeitar(id, new RejeitarPedidoRequest(user.id(), r == null ? null : r.motivo())));
    }

    private void exigirAluno(UsuarioAutenticado user) {
        if (!user.ehAluno()) throw new AcessoNegadoException("Apenas alunos podem realizar esta operação.");
    }

    private void exigirInstrutor(UsuarioAutenticado user) {
        if (!user.ehInstrutor()) throw new AcessoNegadoException("Apenas instrutores podem realizar esta operação.");
    }
}
