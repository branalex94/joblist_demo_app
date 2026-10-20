package co.brandon.bolsatrabajo.moderation.dto;

import co.brandon.bolsatrabajo.moderation.domain.ReportTargetType;

public record ModerationQueueItem(ReportTargetType targetType, long targetId, long reportCount,
        boolean reviewRequired) {}
