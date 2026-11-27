package co.brandon.bolsatrabajo.applications.persistence;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import co.brandon.bolsatrabajo.applications.domain.ApplicationStatus;
import co.brandon.bolsatrabajo.applications.domain.JobApplication;

public interface JobApplicationRepository extends JpaRepository<JobApplication, Long> {
    boolean existsByOffer_IdAndApplicant_Id(Long offerId, Long applicantId);
    Page<JobApplication> findAllByApplicant_Id(Long applicantId, Pageable pageable);
    /** Las postulaciones de una persona a una oferta (0 o 1 por la restricción única); ambos parámetros siempre llevan valor. */
    Page<JobApplication> findAllByApplicant_IdAndOffer_Id(Long applicantId, Long offerId, Pageable pageable);
    Page<JobApplication> findAllByOffer_IdAndOffer_Author_Id(Long offerId, Long authorId, Pageable pageable);
    Optional<JobApplication> findByIdAndOffer_Author_Id(Long id, Long authorId);

    /** Las postulaciones de una oferta que están en alguno de los estados dados; ambos parámetros siempre llevan valor. */
    List<JobApplication> findAllByOffer_IdAndStatusIn(Long offerId, Collection<ApplicationStatus> statuses);
}
