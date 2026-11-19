package co.brandon.bolsatrabajo.auth.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record CompanyVerificationRequest(
        @NotBlank @Size(min = 2, max = 160) String companyName,
        @NotBlank @Pattern(regexp = "[0-9]{5,15}") String taxId,
        @NotBlank @Pattern(regexp = "[0-9]") String checkDigit) {}
