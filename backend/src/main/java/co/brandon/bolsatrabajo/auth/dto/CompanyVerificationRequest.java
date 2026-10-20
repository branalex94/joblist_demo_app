package co.brandon.bolsatrabajo.auth.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record CompanyVerificationRequest(
        @NotBlank @Size(min = 2, max = 160) String companyName,
        @NotBlank @Pattern(regexp = "[A-Za-z0-9.-]{5,30}") String taxId) {}
