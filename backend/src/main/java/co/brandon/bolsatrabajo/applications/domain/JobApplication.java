package co.brandon.bolsatrabajo.applications.domain;

import java.time.Instant;

import co.brandon.bolsatrabajo.auth.domain.UserAccount;
import co.brandon.bolsatrabajo.offers.domain.JobOffer;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import jakarta.persistence.Version;

@Entity
@Table(name = "job_applications", uniqueConstraints = @UniqueConstraint(
        name = "uk_job_application_offer_applicant", columnNames = {"offer_id", "applicant_id"}))
public class JobApplication {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "offer_id", nullable = false)
    private JobOffer offer;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "applicant_id", nullable = false)
    private UserAccount applicant;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ApplicationStatus status;

    @Column(name = "applied_at", nullable = false, updatable = false)
    private Instant appliedAt;

    @Version
    private long version;

    protected JobApplication() {}

    public JobApplication(JobOffer offer, UserAccount applicant, Instant now) {
        this.offer = offer;
        this.applicant = applicant;
        this.status = ApplicationStatus.SUBMITTED;
        this.appliedAt = now;
    }

    public Long getId() { return id; }
    public JobOffer getOffer() { return offer; }
    public UserAccount getApplicant() { return applicant; }
    public ApplicationStatus getStatus() { return status; }
    public Instant getAppliedAt() { return appliedAt; }

    /**
     * Cierra una postulación abierta porque su oferta se cerró. Las que ya tienen un resultado o ya están cerradas
     * no cambian, de modo que repetir el cierre es inofensivo.
     */
    public void closeWithOffer() {
        if (status == ApplicationStatus.SUBMITTED || status == ApplicationStatus.IN_REVIEW) {
            this.status = ApplicationStatus.CLOSED;
        }
    }

    public void updateStatus(ApplicationStatus nextStatus) {
        boolean allowed = status == ApplicationStatus.SUBMITTED
                && (nextStatus == ApplicationStatus.IN_REVIEW || nextStatus == ApplicationStatus.ACCEPTED
                        || nextStatus == ApplicationStatus.REJECTED)
                || status == ApplicationStatus.IN_REVIEW
                        && (nextStatus == ApplicationStatus.ACCEPTED || nextStatus == ApplicationStatus.REJECTED);
        if (!allowed) throw new IllegalStateException("This application status transition is not allowed");
        this.status = nextStatus;
    }
}
