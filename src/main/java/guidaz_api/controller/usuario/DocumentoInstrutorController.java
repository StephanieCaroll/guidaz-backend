package guidaz_api.controller.usuario;

import guidaz_api.exception.DadoInvalidoException;
import guidaz_api.exception.RecursoNaoEncontradoException;
import guidaz_api.model.documento.DocumentoInstrutor;
import guidaz_api.model.usuario.Instrutor;
import guidaz_api.repository.documento.DocumentoInstrutorRepository;
import guidaz_api.repository.usuario.InstrutorRepository;
import guidaz_api.security.UsuarioAutenticado;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.time.LocalDateTime;
import java.util.*;

/** Documentos exigidos do instrutor (CNH, credencial, certidão). Só o próprio instrutor acessa. */
@RestController
@RequestMapping("/api/instrutores/{instrutorId}/documentos")
public class DocumentoInstrutorController {

    private static final Set<String> TIPOS = Set.of("CNH", "CREDENCIAL", "CERTIDAO");
    private static final long TAMANHO_MAX = 10L * 1024 * 1024;

    private final DocumentoInstrutorRepository documentoRepository;
    private final InstrutorRepository instrutorRepository;

    public DocumentoInstrutorController(DocumentoInstrutorRepository documentoRepository,
                                        InstrutorRepository instrutorRepository) {
        this.documentoRepository = documentoRepository;
        this.instrutorRepository = instrutorRepository;
    }

    @GetMapping
    @Transactional(readOnly = true)
    public ResponseEntity<?> listar(@PathVariable Long instrutorId, @AuthenticationPrincipal UsuarioAutenticado user) {
        user.exigirInstrutor(instrutorId);
        List<Map<String, Object>> lista = new ArrayList<>();
        for (Object[] l : documentoRepository.resumoDoInstrutor(instrutorId)) {
            lista.add(resumo((String) l[0], (String) l[1], (LocalDateTime) l[2]));
        }
        return ResponseEntity.ok(lista);
    }

    @PostMapping("/{tipo}")
    @Transactional
    public ResponseEntity<?> enviar(@PathVariable Long instrutorId, @PathVariable String tipo,
                                    @RequestParam("arquivo") MultipartFile arquivo,
                                    @AuthenticationPrincipal UsuarioAutenticado user) throws IOException {
        user.exigirInstrutor(instrutorId);
        String t = tipo.toUpperCase(Locale.ROOT);
        if (!TIPOS.contains(t)) throw new DadoInvalidoException("Tipo de documento inválido.");
        if (arquivo == null || arquivo.isEmpty()) throw new DadoInvalidoException("Arquivo não fornecido.");
        if (arquivo.getSize() > TAMANHO_MAX) throw new DadoInvalidoException("O arquivo deve ter no máximo 10 MB.");
        String contentType = arquivo.getContentType();
        if (contentType == null || !(contentType.startsWith("image/") || contentType.equals("application/pdf"))) {
            throw new DadoInvalidoException("Envie uma imagem ou um PDF.");
        }

        Instrutor instrutor = instrutorRepository.findById(instrutorId)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Instrutor não encontrado."));
        DocumentoInstrutor doc = documentoRepository.findByInstrutorIdAndTipo(instrutorId, t).orElseGet(DocumentoInstrutor::new);
        doc.setInstrutor(instrutor);
        doc.setTipo(t);
        String nome = arquivo.getOriginalFilename() == null ? t.toLowerCase() : arquivo.getOriginalFilename();
        doc.setNomeArquivo(nome.length() > 255 ? nome.substring(0, 255) : nome);
        doc.setContentType(contentType);
        doc.setDados(arquivo.getBytes());
        doc.setEnviadoEm(LocalDateTime.now());
        documentoRepository.save(doc);
        return ResponseEntity.ok(resumo(t, doc.getNomeArquivo(), doc.getEnviadoEm()));
    }

    @GetMapping("/{tipo}")
    @Transactional(readOnly = true)
    public ResponseEntity<?> baixar(@PathVariable Long instrutorId, @PathVariable String tipo,
                                    @AuthenticationPrincipal UsuarioAutenticado user) {
        user.exigirInstrutor(instrutorId);
        DocumentoInstrutor doc = documentoRepository.findByInstrutorIdAndTipo(instrutorId, tipo.toUpperCase(Locale.ROOT))
                .orElseThrow(() -> new RecursoNaoEncontradoException("Documento não encontrado."));
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(doc.getContentType()))
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + doc.getNomeArquivo().replace("\"", "") + "\"")
                .body(doc.getDados());
    }

    private Map<String, Object> resumo(String tipo, String nomeArquivo, LocalDateTime enviadoEm) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("tipo", tipo);
        m.put("nomeArquivo", nomeArquivo);
        m.put("enviadoEm", enviadoEm);
        return m;
    }
}
