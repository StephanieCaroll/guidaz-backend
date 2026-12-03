package guidaz_api.repository.documento;

import guidaz_api.model.documento.DocumentoInstrutor;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface DocumentoInstrutorRepository extends JpaRepository<DocumentoInstrutor, Long> {

    Optional<DocumentoInstrutor> findByInstrutorIdAndTipo(Long instrutorId, String tipo);

    /** Linhas: [tipo, nomeArquivo, enviadoEm] — sem carregar o conteúdo dos arquivos. */
    @Query("select d.tipo, d.nomeArquivo, d.enviadoEm from DocumentoInstrutor d where d.instrutor.id = :instrutorId")
    List<Object[]> resumoDoInstrutor(@Param("instrutorId") Long instrutorId);
}
