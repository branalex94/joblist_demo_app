package co.brandon.bolsatrabajo.applications.dto;

import co.brandon.bolsatrabajo.applications.domain.ApplicationStatus;
import jakarta.validation.constraints.NotNull;

public record UpdateApplicationStatusRequest(@NotNull ApplicationStatus status) {}
