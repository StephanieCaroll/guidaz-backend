package guidaz_api.dto.pedido;

import guidaz_api.model.pedido.PedidoPacote;
import guidaz_api.model.pedido.StatusPedido;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public record PedidoPacoteDTO(
        Long id,
        Long alunoId,
        String alunoNome,
        Long instrutorId,
        String instrutorNome,
        Long pacoteId,
        String nomePacote,
        String categoria,
        Integer quantidadeAulas,
        BigDecimal precoTotal,
        StatusPedido status,
        LocalDateTime criadoEm,
        LocalDateTime comprovanteInformadoEm,
        boolean temComprovante,
        String comprovanteUrl,
        String comprovanteNome,
        LocalDateTime analisadoEm,
        LocalDateTime canceladoEm,
        String motivoRejeicao,
        List<HorarioPedidoDTO> horarios
) {
    public static PedidoPacoteDTO de(PedidoPacote p) {
        String comprovante = p.getComprovanteUrl();
        return new PedidoPacoteDTO(
                p.getId(),
                p.getAluno().getId(),
                p.getAluno().getNome(),
                p.getInstrutor().getId(),
                p.getInstrutor().getNome(),
                p.getPacoteId(),
                p.getNomePacote(),
                p.getCategoria(),
                p.getQuantidadeAulas(),
                p.getPrecoTotal(),
                p.getStatus(),
                p.getCriadoEm(),
                p.getComprovanteInformadoEm(),
                comprovante != null && !comprovante.isBlank(),
                comprovante,
                p.getComprovanteNome(),
                p.getAnalisadoEm(),
                p.getCanceladoEm(),
                p.getMotivoRejeicao(),
                p.getHorarios().stream().map(HorarioPedidoDTO::de).toList()
        );
    }

    public PedidoPacoteDTO semComprovante() {
        return new PedidoPacoteDTO(id, alunoId, alunoNome, instrutorId, instrutorNome, pacoteId, nomePacote,
                categoria, quantidadeAulas, precoTotal, status, criadoEm, comprovanteInformadoEm, temComprovante,
                null, comprovanteNome, analisadoEm, canceladoEm, motivoRejeicao, horarios);
    }
}
