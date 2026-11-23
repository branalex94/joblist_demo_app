package co.brandon.bolsatrabajo.moderation.dto;

import java.time.Instant;

import co.brandon.bolsatrabajo.moderation.domain.ReportAction;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Cuerpo de {@code PATCH /admin/reports/{id}/resolution}. {@code action} es opcional y solo vale con {@code RESOLVE};
 * {@code suspendedUntil} solo con {@code SUSPEND} (nulo es una suspensión permanente). No lleva {@code @Future}: una
 * fecha pasada la rechaza el servicio con {@code SUSPENSION_END_INVALID}, igual que en la suspensión directa.
 */
public record ReportResolutionRequest(@NotBlank String decision, @NotBlank @Size(max = 1000) String reason,
        ReportAction action, Instant suspendedUntil) {}
