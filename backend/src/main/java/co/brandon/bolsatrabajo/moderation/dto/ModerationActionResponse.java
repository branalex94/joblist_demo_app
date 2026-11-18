package co.brandon.bolsatrabajo.moderation.dto;

import java.time.Instant;

import co.brandon.bolsatrabajo.moderation.domain.ModerationTargetType;

/** {@code actorId} es texto porque puede ser el identificador de una cuenta o {@code SYSTEM}/{@code SYSTEM_BOOTSTRAP}. */
public record ModerationActionResponse(long id, String actorId, ModerationTargetType targetType, long targetId,
        String action, String reason, Instant createdAt) {}
