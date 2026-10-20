package co.brandon.bolsatrabajo.moderation.dto;
import java.time.Instant;
public record ModerationAppealResponse(Long id, Long appellantId, String targetType, String targetId, String explanation, String status, Instant createdAt, Instant reviewedAt, String resolutionReason) {}
