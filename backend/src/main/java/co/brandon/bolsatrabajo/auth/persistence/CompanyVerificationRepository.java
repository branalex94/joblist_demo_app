package co.brandon.bolsatrabajo.auth.persistence;

import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import co.brandon.bolsatrabajo.auth.domain.CompanyVerification;
import co.brandon.bolsatrabajo.auth.domain.CompanyVerificationStatus;

public interface CompanyVerificationRepository extends JpaRepository<CompanyVerification, Long> {
    Optional<CompanyVerification> findByAccount_Id(Long accountId);
    @EntityGraph(attributePaths = "account")
    Page<CompanyVerification> findAllByStatus(CompanyVerificationStatus status, Pageable pageable);
}
