package co.brandon.bolsatrabajo.auth.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record ConfirmPasswordRecoveryRequest(
        @NotBlank @Pattern(regexp = "\\+?[1-9]\\d{7,14}") String phone,
        @NotBlank @Pattern(regexp = "\\d{6}") String code,
        @NotBlank @Size(min = 12, max = 72) String newPassword) {}
