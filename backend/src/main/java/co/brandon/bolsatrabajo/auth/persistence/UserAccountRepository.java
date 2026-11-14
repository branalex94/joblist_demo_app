package co.brandon.bolsatrabajo.auth.persistence;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import co.brandon.bolsatrabajo.auth.domain.AccountRole;
import co.brandon.bolsatrabajo.auth.domain.AccountStatus;
import co.brandon.bolsatrabajo.auth.domain.UserAccount;
import jakarta.persistence.LockModeType;

public interface UserAccountRepository extends JpaRepository<UserAccount, Long> {
    @EntityGraph(attributePaths = "roles")
    Optional<UserAccount> findByPhone(String phone);
    @EntityGraph(attributePaths = "roles")
    Optional<UserAccount> findWithRolesById(long id);
    boolean existsByPhone(String phone);

    /**
     * Cuentas con el rol y el estado indicados, ordenadas por id y bloqueadas para escritura hasta el fin de
     * la transacción. Sirve para decidir de forma atómica si una cuenta es la última administradora activa:
     * dos transacciones que lo consulten a la vez se serializan, y el orden fijo evita interbloqueos. Debe
     * llamarse dentro de una transacción.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select a from UserAccount a join a.roles r where r = :role and a.status = :status order by a.id")
    List<UserAccount> findAllByRoleAndStatusForUpdate(@Param("role") AccountRole role,
            @Param("status") AccountStatus status);
}
