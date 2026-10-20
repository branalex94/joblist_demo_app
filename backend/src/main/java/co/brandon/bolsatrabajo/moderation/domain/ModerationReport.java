package co.brandon.bolsatrabajo.moderation.domain;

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
@Table(name = "moderation_reports")
public class ModerationReport {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "reporter_id", nullable = false)
    private UserAccount reporter;

    @Enumerated(EnumType.STRING)
    @Column(name = "target_type", nullable = false, length = 16)
    private ReportTargetType targetType;

    @Column(name = "target_id", nullable = false)
    private Long targetId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 24)
    private ReportCategory category;

    @Column(length = 1000)
    private String explanation;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private ReportStatus status;

    @Column(name = "current_deduplication_key", unique = true, length = 120)
    private String currentDeduplicationKey;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "reviewed_at")
    private Instant reviewedAt;

    @Column(name = "reviewed_by", length = 36)
    private String reviewedBy;

    @Column(name = "resolution_reason", length = 1000)
    private String resolutionReason;

    @Version
    private long version;

    protected ModerationReport() {}

    public ModerationReport(UserAccount reporter, ReportTargetType targetType, Long targetId,
            ReportCategory category, String explanation, Instant now) {
        this.reporter = reporter;
        this.targetType = targetType;
        this.targetId = targetId;
        this.category = category;
        this.explanation = explanation;
        this.status = ReportStatus.OPEN;
        this.createdAt = now;
        this.currentDeduplicationKey = targetType.name() + ":" + targetId + ":" + reporter.getId();
    }

    public void resolve(ReportStatus result, String reviewerId, String reason, Instant now) {
        if (status != ReportStatus.OPEN || result == ReportStatus.OPEN) {
            throw new IllegalStateException("Only open reports can be resolved or dismissed");
        }
        status = result;
        reviewedBy = reviewerId;
        resolutionReason = reason;
        reviewedAt = now;
        currentDeduplicationKey = null;
    }

    public Long getId() { return id; }
    public UserAccount getReporter() { return reporter; }
    public ReportTargetType getTargetType() { return targetType; }
    public Long getTargetId() { return targetId; }
    public ReportCategory getCategory() { return category; }
    public String getExplanation() { return explanation; }
    public ReportStatus getStatus() { return status; }
    public String getCurrentDeduplicationKey() { return currentDeduplicationKey; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getReviewedAt() { return reviewedAt; }
    public String getReviewedBy() { return reviewedBy; }
    public String getResolutionReason() { return resolutionReason; }
}
