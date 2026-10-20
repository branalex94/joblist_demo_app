package co.brandon.bolsatrabajo.auth.persistence;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import co.brandon.bolsatrabajo.auth.domain.UserAccount;

public interface UserAccountRepository extends JpaRepository<UserAccount, Long> {
    Optional<UserAccount> findByPhone(String phone);
    boolean existsByPhone(String phone);
}
