package guidaz_api.service.agenda.aula;

import guidaz_api.dto.agenda.aula.ResumoHorasDTO;
import guidaz_api.model.aula.Aula;
import guidaz_api.model.aula.StatusAula;
import guidaz_api.model.pedido.StatusPedido;
import guidaz_api.repository.aula.AulaRepository;
import guidaz_api.repository.pedido.PedidoPacoteRepository;
import guidaz_api.repository.usuario.AlunoRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.util.List;

/** Saldo de aulas do aluno: contratadas (pedidos aprovados) x realizadas x agendadas. */
@Service
@RequiredArgsConstructor
public class HorasService {

    private final AulaRepository aulaRepository;
    private final AlunoRepository alunoRepository;
    private final PedidoPacoteRepository pedidoPacoteRepository;

    @Transactional(readOnly = true)
    public ResumoHorasDTO calcularResumoAluno(Long alunoId) {
        List<Aula> aulas = aulaRepository.findByAlunoIdOrderByDataAulaAscHoraInicioAsc(alunoId);

        // Concluída ou falta do aluno (cancelamento tardio) consomem o crédito.
        double realizadas = horas(aulas, StatusAula.CONCLUIDA) + horas(aulas, StatusAula.FALTA_ALUNO);
        double agendadas = horas(aulas, StatusAula.AGENDADA);

        double contratadasPedidos = pedidoPacoteRepository.findByAlunoIdOrderByCriadoEmDesc(alunoId).stream()
                .filter(p -> p.getStatus() == StatusPedido.APROVADO)
                .mapToInt(p -> p.getQuantidadeAulas() == null ? 0 : p.getQuantidadeAulas())
                .sum();
        // Aulas marcadas direto pelo instrutor, sem pacote, também contam como contratadas.
        double contratadas = Math.max(contratadasPedidos, realizadas + agendadas);
        int percentual = contratadas > 0 ? (int) Math.min(100, Math.round(realizadas / contratadas * 100.0)) : 0;

        String categoria = alunoRepository.findById(alunoId)
                .map(a -> "Categoria " + a.getCategoriaPretendida()).orElse("Categoria B");

        return ResumoHorasDTO.builder()
                .horasContratadas(arred(contratadas))
                .horasRealizadas(arred(realizadas))
                .horasPendentes(arred(agendadas))
                .percentualConcluido(percentual)
                .categoriaPrincipal(categoria)
                .build();
    }

    private double horas(List<Aula> aulas, StatusAula status) {
        return aulas.stream()
                .filter(a -> a.getStatus() == status && a.getHoraInicio() != null && a.getHoraFim() != null)
                .mapToDouble(a -> Duration.between(a.getHoraInicio(), a.getHoraFim()).toMinutes() / 60.0)
                .sum();
    }

    private double arred(double v) {
        return Math.round(v * 10.0) / 10.0;
    }
}
