package co.brandon.bolsatrabajo.moderation.dto;

import java.time.Instant;

import co.brandon.bolsatrabajo.moderation.domain.ModerationTargetType;

public record ModerationNoticeResponse(long id, ModerationTargetType targetType, long targetId, String action,
        String reason, Instant createdAt, Instant readAt) {}
