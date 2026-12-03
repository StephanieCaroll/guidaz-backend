package guidaz_api.service.pedido;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class PedidoExpiracaoJob {

    private final PedidoPacoteService service;

    public PedidoExpiracaoJob(PedidoPacoteService service) {
        this.service = service;
    }

    @Scheduled(fixedDelay = 300_000, initialDelay = 60_000)
    public void expirarPedidosSemComprovante() {
        service.expirarPendentes();
    }
}
