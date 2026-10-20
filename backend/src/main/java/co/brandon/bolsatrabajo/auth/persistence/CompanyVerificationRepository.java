package co.brandon.bolsatrabajo.auth.persistence;

import java.util.Optional;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import co.brandon.bolsatrabajo.auth.domain.CompanyVerification;
import co.brandon.bolsatrabajo.auth.domain.CompanyVerificationStatus;

public interface CompanyVerificationRepository extends JpaRepository<CompanyVerification, Long> {
    Optional<CompanyVerification> findByAccount_Id(Long accountId);
    List<CompanyVerification> findAllByStatusOrderBySubmittedAtAsc(CompanyVerificationStatus status);
}
