package co.brandon.bolsatrabajo.moderation.dto;

import java.time.Instant;

import co.brandon.bolsatrabajo.moderation.domain.ModerationAction;
import co.brandon.bolsatrabajo.moderation.domain.ModerationTargetType;

/** {@code actorId} es texto porque puede ser el identificador de una cuenta o {@code SYSTEM}/{@code SYSTEM_BOOTSTRAP}. */
public record ModerationActionResponse(long id, String actorId, ModerationTargetType targetType, long targetId,
        String action, String reason, Instant createdAt) {

    /** La acción tal como la ve la administración: la misma al registrarla y al consultar el historial. */
    public static ModerationActionResponse of(ModerationAction action) {
        return new ModerationActionResponse(action.getId(), action.getActorId(),
                ModerationTargetType.valueOf(action.getTargetType()), Long.parseLong(action.getTargetId()),
                action.getAction(), action.getReason(), action.getCreatedAt());
    }
}
