package co.brandon.bolsatrabajo.auth.persistence;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import co.brandon.bolsatrabajo.auth.domain.VerificationCode;
import co.brandon.bolsatrabajo.auth.domain.VerificationPurpose;

public interface VerificationCodeRepository extends JpaRepository<VerificationCode, Long> {
    Optional<VerificationCode> findByPhoneAndPurpose(String phone, VerificationPurpose purpose);
}
