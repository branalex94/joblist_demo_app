package co.brandon.bolsatrabajo.moderation.domain;

import java.time.Instant;
import co.brandon.bolsatrabajo.auth.domain.UserAccount;
import jakarta.persistence.*;

@Entity
@Table(name = "moderation_notices")
public class ModerationNotice {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "recipient_id", nullable = false) private UserAccount recipient;
    @Column(name = "target_type", nullable = false, length = 24) private String targetType;
    @Column(name = "target_id", nullable = false, length = 64) private String targetId;
    @Column(nullable = false, length = 40) private String action;
    @Column(nullable = false, length = 1000) private String reason;
    @Column(name = "created_at", nullable = false, updatable = false) private Instant createdAt;
    @Column(name = "read_at") private Instant readAt;
    protected ModerationNotice() {}
    public ModerationNotice(UserAccount recipient, String targetType, String targetId, String action, String reason, Instant createdAt) {
        this.recipient=recipient; this.targetType=targetType; this.targetId=targetId; this.action=action; this.reason=reason; this.createdAt=createdAt;
    }
    /** Fija la fecha de lectura solo la primera vez: repetir la operación conserva la original. */
    public void markRead(Instant now) { if (readAt == null) readAt = now; }
    public Long getId(){return id;} public UserAccount getRecipient(){return recipient;} public String getTargetType(){return targetType;}
    public String getTargetId(){return targetId;} public String getAction(){return action;} public String getReason(){return reason;}
    public Instant getCreatedAt(){return createdAt;} public Instant getReadAt(){return readAt;}
}
