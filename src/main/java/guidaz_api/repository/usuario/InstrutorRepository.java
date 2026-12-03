package guidaz_api.repository.usuario;

import guidaz_api.model.usuario.Instrutor;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface InstrutorRepository extends JpaRepository<Instrutor, Long> {
    Optional<Instrutor> findByEmail(String email);
    boolean existsByCpf(String cpf);

    /** Trava a linha do instrutor até o fim da transação para serializar reservas e evitar horário duplicado. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select i from Instrutor i where i.id = :id")
    Optional<Instrutor> buscarParaAtualizacao(@Param("id") Long id);
}
