package co.brandon.bolsatrabajo.applications.application;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import co.brandon.bolsatrabajo.applications.domain.ApplicationStatus;
import co.brandon.bolsatrabajo.applications.domain.JobApplication;
import co.brandon.bolsatrabajo.applications.persistence.JobApplicationRepository;

/**
 * Cierra las postulaciones abiertas de una oferta que acaba de cerrarse. Es el único punto que aplica esa regla: lo
 * invocan el cierre del autor y el de la moderación, y lo reutilizará el cierre automático de ofertas.
 *
 * <p>Solo puede ejecutarse dentro de la transacción que cierra la oferta ({@link Propagation#MANDATORY}), de modo
 * que el cierre de la oferta y el de sus postulaciones son atómicos.
 */
@Service
public class ApplicationClosureService {
    private static final List<ApplicationStatus> OPEN = List.of(ApplicationStatus.SUBMITTED, ApplicationStatus.IN_REVIEW);

    private final JobApplicationRepository applications;

    public ApplicationClosureService(JobApplicationRepository applications) {
        this.applications = applications;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public int closeOpenApplications(long offerId) {
        List<JobApplication> open = applications.findAllByOffer_IdAndStatusIn(offerId, OPEN);
        open.forEach(JobApplication::closeWithOffer);
        return open.size();
    }
}
