package co.brandon.bolsatrabajo.moderation.dto;

import java.time.Instant;

import co.brandon.bolsatrabajo.moderation.domain.AppealStatus;
import co.brandon.bolsatrabajo.moderation.domain.ModerationTargetType;

public record ModerationAppealResponse(long id, long appellantId, ModerationTargetType targetType, long targetId,
        String explanation, AppealStatus status, Instant createdAt, Instant reviewedAt, String resolutionReason) {}
