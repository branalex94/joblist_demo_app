package co.brandon.bolsatrabajo.moderation.dto;
import java.time.Instant;
public record ModerationActionResponse(Long id,String actorId,String targetType,String targetId,String action,String reason,Instant createdAt) {}
