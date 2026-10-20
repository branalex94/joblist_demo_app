package co.brandon.bolsatrabajo.applications.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record CreateApplicationRequest(@NotNull @Positive Long offerId) {}
