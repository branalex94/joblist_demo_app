package co.brandon.bolsatrabajo.auth.domain;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;

@Entity
@Table(name = "company_verifications")
public class CompanyVerification {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "account_id", nullable = false, unique = true)
    private UserAccount account;

    @Column(name = "company_name", nullable = false, length = 160)
    private String companyName;

    @Column(name = "tax_id", nullable = false, length = 30)
    private String taxId;

    @Column(name = "check_digit", nullable = false, length = 1)
    private String checkDigit;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 24)
    private CompanyVerificationStatus status;

    @Column(name = "review_reason", length = 500)
    private String reviewReason;

    @Column(name = "submitted_at", nullable = false)
    private Instant submittedAt;

    @Column(name = "reviewed_at")
    private Instant reviewedAt;

    @Column(name = "reviewed_by", length = 36)
    private String reviewedBy;

    protected CompanyVerification() {}

    public CompanyVerification(UserAccount account, String companyName, String taxId, String checkDigit,
            Instant now) {
        this.account = account;
        this.companyName = companyName;
        this.taxId = taxId;
        this.checkDigit = checkDigit;
        this.status = CompanyVerificationStatus.PENDING;
        this.submittedAt = now;
    }

    public void resubmit(String companyName, String taxId, String checkDigit, Instant now) {
        this.companyName = companyName;
        this.taxId = taxId;
        this.checkDigit = checkDigit;
        this.status = CompanyVerificationStatus.PENDING;
        this.reviewReason = null;
        this.reviewedAt = null;
        this.reviewedBy = null;
        this.submittedAt = now;
    }

    public void approve(String reviewerId, String reason, Instant now) {
        this.status = CompanyVerificationStatus.VERIFIED;
        this.reviewReason = reason;
        this.reviewedAt = now;
        this.reviewedBy = reviewerId;
    }

    public void reject(String reviewerId, String reason, Instant now) {
        this.status = CompanyVerificationStatus.REJECTED;
        this.reviewReason = reason;
        this.reviewedAt = now;
        this.reviewedBy = reviewerId;
    }

    /** Retira una verificación vigente; la fila conserva el motivo, quién y cuándo, y la cuenta puede volver a solicitar. */
    public void revoke(String reviewerId, String reason, Instant now) {
        if (status != CompanyVerificationStatus.VERIFIED) {
            throw new IllegalStateException("Only a verified company can be revoked");
        }
        this.status = CompanyVerificationStatus.REVOKED;
        this.reviewReason = reason;
        this.reviewedAt = now;
        this.reviewedBy = reviewerId;
    }

    public Long getId() { return id; }
    public UserAccount getAccount() { return account; }
    public String getCompanyName() { return companyName; }
    public String getTaxId() { return taxId; }
    public String getCheckDigit() { return checkDigit; }
    public CompanyVerificationStatus getStatus() { return status; }
    public String getReviewReason() { return reviewReason; }
    public Instant getSubmittedAt() { return submittedAt; }
    public Instant getReviewedAt() { return reviewedAt; }
    public String getReviewedBy() { return reviewedBy; }
}
