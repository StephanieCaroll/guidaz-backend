package guidaz_api.repository.aula;

import guidaz_api.model.aula.Avaliacao;
import guidaz_api.model.aula.TipoAvaliador;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface AvaliacaoRepository extends JpaRepository<Avaliacao, Long> {
    List<Avaliacao> findByAulaId(Long aulaId);

    Optional<Avaliacao> findByAulaIdAndTipoAvaliador(Long aulaId, TipoAvaliador tipoAvaliador);

    @Query("select a from Avaliacao a where a.aula.id in :ids and a.tipoAvaliador = :tipo")
    List<Avaliacao> buscarPorAulasETipo(@Param("ids") Collection<Long> ids, @Param("tipo") TipoAvaliador tipo);

    @Query("""
        select a from Avaliacao a join fetch a.aula au join fetch au.aluno
        where au.instrutor.id = :instrutorId and a.tipoAvaliador = :tipo
        order by a.criadoEm desc
    """)
    List<Avaliacao> avaliacoesDoInstrutor(@Param("instrutorId") Long instrutorId, @Param("tipo") TipoAvaliador tipo);

    /** Linhas: [instrutorId, média, quantidade] */
    @Query("""
        select au.instrutor.id, avg(a.nota), count(a) from Avaliacao a join a.aula au
        where a.tipoAvaliador = :tipo group by au.instrutor.id
    """)
    List<Object[]> mediasPorInstrutor(@Param("tipo") TipoAvaliador tipo);
}
