package co.brandon.bolsatrabajo.moderation.dto;

import co.brandon.bolsatrabajo.moderation.domain.ReportCategory;
import co.brandon.bolsatrabajo.moderation.domain.ReportTargetType;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public record CreateReportRequest(@NotNull ReportTargetType targetType, @NotNull @Positive Long targetId,
        @NotNull ReportCategory category, @Size(max = 1000) String explanation) {}
