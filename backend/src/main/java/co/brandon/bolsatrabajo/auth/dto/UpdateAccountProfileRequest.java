package co.brandon.bolsatrabajo.auth.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record UpdateAccountProfileRequest(@NotBlank @Size(min = 2, max = 120) String fullName) {}
