package co.brandon.bolsatrabajo.offers.domain;

import java.math.BigDecimal;
import java.time.Instant;

import co.brandon.bolsatrabajo.auth.domain.UserAccount;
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
import jakarta.persistence.Version;

@Entity
@Table(name = "job_offers")
public class JobOffer {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "author_id", nullable = false)
    private UserAccount author;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "category_id", nullable = false)
    private OfferCategory category;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private OfferType type;

    @Column(nullable = false, length = 120)
    private String title;

    @Column(nullable = false, length = 5000)
    private String description;

    @Column(nullable = false, length = 10000)
    private String responsibilities;

    @Column(nullable = false, length = 80)
    private String municipality;

    @Column(name = "salary_min", precision = 14, scale = 2)
    private BigDecimal salaryMin;

    @Column(name = "salary_max", precision = 14, scale = 2)
    private BigDecimal salaryMax;

    @Column(length = 240)
    private String address;

    @Column(name = "contact_email", length = 254)
    private String contactEmail;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 24)
    private OfferStatus status;

    @Column(name = "review_reason", length = 1000)
    private String reviewReason;

    @Column(name = "flagged_for_review", nullable = false)
    private boolean flaggedForReview;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Version
    private long version;

    protected JobOffer() {}

    public JobOffer(UserAccount author, OfferCategory category, OfferType type, String title,
            String description, String responsibilities, String municipality, BigDecimal salaryMin,
            BigDecimal salaryMax, String address, Instant now) {
        this(author, category, type, title, description, responsibilities, municipality, salaryMin, salaryMax,
                address, null, now);
    }

    public JobOffer(UserAccount author, OfferCategory category, OfferType type, String title,
            String description, String responsibilities, String municipality, BigDecimal salaryMin,
            BigDecimal salaryMax, String address, String contactEmail, Instant now) {
        this.author = author;
        this.category = category;
        this.type = type;
        this.title = title;
        this.description = description;
        this.responsibilities = responsibilities;
        this.municipality = municipality;
        this.salaryMin = salaryMin;
        this.salaryMax = salaryMax;
        this.address = address;
        this.contactEmail = contactEmail;
        this.status = OfferStatus.PENDING_REVIEW;
        this.createdAt = now;
        this.updatedAt = now;
    }

    public void update(OfferCategory category, OfferType type, String title, String description,
            String responsibilities, String municipality, BigDecimal salaryMin, BigDecimal salaryMax,
            String address, String contactEmail, Instant now) {
        this.category = category;
        this.type = type;
        this.title = title;
        this.description = description;
        this.responsibilities = responsibilities;
        this.municipality = municipality;
        this.salaryMin = salaryMin;
        this.salaryMax = salaryMax;
        this.address = address;
        this.contactEmail = contactEmail;
        if (status == OfferStatus.ACTIVE || status == OfferStatus.INACTIVE) {
            this.status = OfferStatus.PENDING_REVIEW;
        }
        this.updatedAt = now;
    }

    public void close(Instant now) {
        if (status != OfferStatus.ACTIVE) {
            throw new IllegalStateException("Only active offers can be closed");
        }
        this.status = OfferStatus.CLOSED;
        this.updatedAt = now;
    }

    public void activate(Instant now) { this.status = OfferStatus.ACTIVE; this.updatedAt = now; }
    /**
     * Envía a revisión una oferta activa porque alcanzó el umbral de reportes: pasa a {@code PENDING_REVIEW}, queda
     * marcada como reportada y con el motivo. Devuelve {@code false}, sin cambiar nada, si no estaba {@code ACTIVE}.
     */
    public boolean sendToReview(String reason, Instant now) {
        if (status != OfferStatus.ACTIVE) return false;
        status = OfferStatus.PENDING_REVIEW; flaggedForReview = true; reviewReason = reason; updatedAt = now;
        return true;
    }
    /**
     * Deja inactiva una oferta activa (por ejemplo, porque se revocó la verificación de su empresa): no es pública ni
     * recibe postulaciones, y el motivo queda como motivo de la oferta. Devuelve {@code false}, sin cambiar nada, si
     * no estaba {@code ACTIVE}.
     */
    public boolean inactivate(String reason, Instant now) {
        if (status != OfferStatus.ACTIVE) return false;
        status = OfferStatus.INACTIVE; reviewReason = reason; updatedAt = now;
        return true;
    }
    public void approve(Instant now) {
        if (status != OfferStatus.PENDING_REVIEW) throw new IllegalStateException("Only pending offers can be approved");
        status = OfferStatus.ACTIVE; reviewReason = null; flaggedForReview = false; updatedAt = now;
    }
    public void reject(String reason, Instant now) {
        if (status != OfferStatus.PENDING_REVIEW) throw new IllegalStateException("Only pending offers can be rejected");
        status = OfferStatus.REJECTED; reviewReason = reason; flaggedForReview = false; updatedAt = now;
    }
    public void moderate(String action, String reason, Instant now) {
        switch (action) {
            case "APPROVE" -> { if (status != OfferStatus.PENDING_REVIEW) throw new IllegalStateException("Only pending offers can be approved"); status=OfferStatus.ACTIVE; }
            case "REJECT" -> { if (status != OfferStatus.PENDING_REVIEW) throw new IllegalStateException("Only pending offers can be rejected"); status=OfferStatus.REJECTED; }
            case "HIDE" -> { if (status == OfferStatus.CLOSED || status == OfferStatus.WITHDRAWN) throw new IllegalStateException("Offer cannot be hidden"); status=OfferStatus.HIDDEN; }
            case "RESTORE" -> { if (status != OfferStatus.HIDDEN && status != OfferStatus.REJECTED) throw new IllegalStateException("Offer cannot be restored"); status=OfferStatus.ACTIVE; }
            case "CLOSE" -> { if (status == OfferStatus.CLOSED || status == OfferStatus.WITHDRAWN) throw new IllegalStateException("Offer is already closed"); status=OfferStatus.CLOSED; }
            default -> throw new IllegalArgumentException("Unsupported moderation action");
        }
        reviewReason=reason; flaggedForReview=false; updatedAt=now;
        if ("APPROVE".equals(action) || "RESTORE".equals(action)) reviewReason=null;
    }
    public Long getId() { return id; }
    public UserAccount getAuthor() { return author; }
    public OfferCategory getCategory() { return category; }
    public OfferType getType() { return type; }
    public String getTitle() { return title; }
    public String getDescription() { return description; }
    public String getResponsibilities() { return responsibilities; }
    public String getMunicipality() { return municipality; }
    public BigDecimal getSalaryMin() { return salaryMin; }
    public BigDecimal getSalaryMax() { return salaryMax; }
    public String getAddress() { return address; }
    public String getContactEmail() { return contactEmail; }
    public OfferStatus getStatus() { return status; }
    public String getReviewReason() { return reviewReason; }
    public boolean isFlaggedForReview() { return flaggedForReview; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}
