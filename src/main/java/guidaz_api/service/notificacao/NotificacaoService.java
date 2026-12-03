package guidaz_api.service.notificacao;

import guidaz_api.model.notificacao.Notificacao;
import guidaz_api.repository.notificacao.NotificacaoRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class NotificacaoService {

    private final NotificacaoRepository repository;

    public NotificacaoService(NotificacaoRepository repository) {
        this.repository = repository;
    }

    @Transactional
    public void criar(Long destinatarioId, String perfilDestinatario, String tipo, String titulo, String descricao) {
        criar(destinatarioId, perfilDestinatario, tipo, titulo, descricao, null, null);
    }

    @Transactional
    public void criar(Long destinatarioId, String perfilDestinatario, String tipo, String titulo, String descricao,
                      String referenciaTipo, Long referenciaId) {
        if (destinatarioId == null || perfilDestinatario == null) return;
        repository.save(new Notificacao(destinatarioId, perfilDestinatario.toUpperCase(), normalizarTipo(tipo),
                titulo, descricao, referenciaTipo, referenciaId));
    }

    /** O app só conhece 'cancelada', 'agendada' e 'pagamento' (define o ícone do card). */
    private String normalizarTipo(String tipo) {
        String t = tipo == null ? "" : tipo.toLowerCase();
        if (t.contains("cancel")) return "cancelada";
        if (t.contains("pagamento") || t.contains("conclu")) return "pagamento";
        return "agendada";
    }

    @Transactional(readOnly = true)
    public List<Notificacao> listar(Long destinatarioId, String perfil) {
        return repository.findByDestinatarioIdAndPerfilDestinatarioIgnoreCaseOrderByCriadaEmDesc(destinatarioId, perfil);
    }

    /** Só o dono da notificação pode marcá-la como lida. */
    @Transactional
    public void marcarComoLida(Long id, Long usuarioId, String perfil) {
        repository.findById(id)
                .filter(n -> n.getDestinatarioId().equals(usuarioId) && n.getPerfilDestinatario().equalsIgnoreCase(perfil))
                .ifPresent(n -> {
                    n.setLida(true);
                    repository.save(n);
                });
    }
}
