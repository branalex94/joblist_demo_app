package co.brandon.bolsatrabajo.moderation.domain;

import java.time.Instant;
import jakarta.persistence.*;

@Entity
@Table(name = "moderation_actions")
public class ModerationAction {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @Column(name = "actor_id", nullable = false, length = 36) private String actorId;
    @Column(name = "target_type", nullable = false, length = 24) private String targetType;
    @Column(name = "target_id", nullable = false, length = 64) private String targetId;
    @Column(nullable = false, length = 40) private String action;
    @Column(nullable = false, length = 1000) private String reason;
    @Column(name = "suspension_until") private Instant suspensionUntil;
    @Column(name = "created_at", nullable = false, updatable = false) private Instant createdAt;
    protected ModerationAction() {}
    public ModerationAction(String actorId, String targetType, String targetId, String action, String reason, Instant createdAt) {
        this.actorId=actorId; this.targetType=targetType; this.targetId=targetId; this.action=action; this.reason=reason; this.createdAt=createdAt;
    }
    public ModerationAction(String actorId, String targetType, String targetId, String action, String reason, Instant createdAt, Instant suspensionUntil) {
        this(actorId,targetType,targetId,action,reason,createdAt); this.suspensionUntil=suspensionUntil;
    }
    public Long getId(){return id;} public String getActorId(){return actorId;} public String getTargetType(){return targetType;}
    public String getTargetId(){return targetId;} public String getAction(){return action;} public String getReason(){return reason;} public Instant getCreatedAt(){return createdAt;} public Instant getSuspensionUntil(){return suspensionUntil;}
}
