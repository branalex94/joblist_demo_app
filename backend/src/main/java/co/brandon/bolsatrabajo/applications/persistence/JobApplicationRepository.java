package co.brandon.bolsatrabajo.applications.persistence;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

import co.brandon.bolsatrabajo.applications.domain.JobApplication;

public interface JobApplicationRepository extends JpaRepository<JobApplication, Long> {
    boolean existsByOffer_IdAndApplicant_Id(Long offerId, Long applicantId);
    List<JobApplication> findAllByApplicant_IdOrderByAppliedAtDesc(Long applicantId);
    List<JobApplication> findAllByOffer_IdAndOffer_Author_IdOrderByAppliedAtDesc(Long offerId, Long authorId);
    Optional<JobApplication> findByIdAndOffer_Author_Id(Long id, Long authorId);
}
