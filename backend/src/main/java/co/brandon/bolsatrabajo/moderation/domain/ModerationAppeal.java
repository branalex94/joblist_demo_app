package co.brandon.bolsatrabajo.moderation.domain;

import java.time.Instant;
import co.brandon.bolsatrabajo.auth.domain.UserAccount;
import jakarta.persistence.*;

@Entity
@Table(name = "moderation_appeals")
public class ModerationAppeal {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "appellant_id", nullable = false) private UserAccount appellant;
    @Column(name = "target_type", nullable = false, length = 24) private String targetType;
    @Column(name = "target_id", nullable = false, length = 64) private String targetId;
    @Column(nullable = false, length = 2000) private String explanation;
    @Column(nullable = false, length = 16) private String status;
    @Column(name = "created_at", nullable = false, updatable = false) private Instant createdAt;
    @Column(name = "reviewed_at") private Instant reviewedAt;
    @Column(name = "reviewed_by", length = 36) private String reviewedBy;
    @Column(name = "resolution_reason", length = 1000) private String resolutionReason;
    protected ModerationAppeal() {}
    public ModerationAppeal(UserAccount appellant, String targetType, String targetId, String explanation, Instant now) {
        this.appellant=appellant; this.targetType=targetType; this.targetId=targetId; this.explanation=explanation; this.status="OPEN"; this.createdAt=now;
    }
    public void resolve(String status, String reviewer, String reason, Instant now) { if (!"OPEN".equals(this.status)) throw new IllegalStateException("Appeal is already resolved"); this.status=status; this.reviewedBy=reviewer; this.resolutionReason=reason; this.reviewedAt=now; }
    public Long getId(){return id;} public UserAccount getAppellant(){return appellant;} public String getTargetType(){return targetType;}
    public String getTargetId(){return targetId;} public String getExplanation(){return explanation;} public String getStatus(){return status;}
    public Instant getCreatedAt(){return createdAt;} public Instant getReviewedAt(){return reviewedAt;} public String getReviewedBy(){return reviewedBy;} public String getResolutionReason(){return resolutionReason;}
}
