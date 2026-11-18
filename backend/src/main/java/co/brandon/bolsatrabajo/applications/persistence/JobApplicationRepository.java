package co.brandon.bolsatrabajo.applications.persistence;

import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import co.brandon.bolsatrabajo.applications.domain.JobApplication;

public interface JobApplicationRepository extends JpaRepository<JobApplication, Long> {
    boolean existsByOffer_IdAndApplicant_Id(Long offerId, Long applicantId);
    Page<JobApplication> findAllByApplicant_Id(Long applicantId, Pageable pageable);
    Page<JobApplication> findAllByOffer_IdAndOffer_Author_Id(Long offerId, Long authorId, Pageable pageable);
    Optional<JobApplication> findByIdAndOffer_Author_Id(Long id, Long authorId);
}
