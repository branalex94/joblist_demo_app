package co.brandon.bolsatrabajo.moderation.dto;
import java.time.Instant;
public record ModerationNoticeResponse(Long id, String targetType, String targetId, String action, String reason, Instant createdAt, Instant readAt) {}
