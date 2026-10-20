package co.brandon.bolsatrabajo.moderation.dto;

import java.time.Instant;

import co.brandon.bolsatrabajo.moderation.domain.ReportCategory;
import co.brandon.bolsatrabajo.moderation.domain.ReportStatus;
import co.brandon.bolsatrabajo.moderation.domain.ReportTargetType;

public record ReportResponse(long id, ReportTargetType targetType, long targetId, ReportCategory category,
        ReportStatus status, Instant createdAt) {}
