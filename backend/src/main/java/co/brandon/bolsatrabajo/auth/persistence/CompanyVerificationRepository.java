package co.brandon.bolsatrabajo.auth.persistence;

import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import co.brandon.bolsatrabajo.auth.domain.CompanyVerification;
import co.brandon.bolsatrabajo.auth.domain.CompanyVerificationStatus;
import jakarta.persistence.LockModeType;

public interface CompanyVerificationRepository extends JpaRepository<CompanyVerification, Long> {
    Optional<CompanyVerification> findByAccount_Id(Long accountId);
    @EntityGraph(attributePaths = "account")
    Page<CompanyVerification> findAllByStatus(CompanyVerificationStatus status, Pageable pageable);

    /**
     * La verificación con bloqueo de escritura: serializa la revocación, de modo que dos moderadores que revocan a la
     * vez lo hagan una sola vez y el segundo vea el estado ya cambiado.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select v from CompanyVerification v where v.id = :id")
    Optional<CompanyVerification> findByIdForUpdate(@Param("id") Long id);
}
