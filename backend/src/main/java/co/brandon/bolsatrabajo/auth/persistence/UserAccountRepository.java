package co.brandon.bolsatrabajo.auth.persistence;

import java.util.Optional;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import co.brandon.bolsatrabajo.auth.domain.UserAccount;

public interface UserAccountRepository extends JpaRepository<UserAccount, Long> {
    @EntityGraph(attributePaths = "roles")
    Optional<UserAccount> findByPhone(String phone);
    @EntityGraph(attributePaths = "roles")
    Optional<UserAccount> findWithRolesById(long id);
    boolean existsByPhone(String phone);
}
