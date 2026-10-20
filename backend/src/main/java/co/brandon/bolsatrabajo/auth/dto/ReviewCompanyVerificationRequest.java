package co.brandon.bolsatrabajo.auth.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record ReviewCompanyVerificationRequest(@NotNull Boolean approved, @Size(max = 500) String reason) {}
