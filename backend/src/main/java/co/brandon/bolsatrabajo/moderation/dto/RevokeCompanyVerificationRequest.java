package co.brandon.bolsatrabajo.moderation.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** El motivo de la revocación es obligatorio: queda como motivo de la verificación, del aviso y del historial. */
public record RevokeCompanyVerificationRequest(@NotBlank @Size(max = 500) String reason) {}
