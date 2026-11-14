package co.brandon.bolsatrabajo.common.error;

import java.time.Instant;
import java.util.List;

/** Cuerpo único de todo error de la API (contrato {@code api-contract}). {@code details} nunca es nulo. */
public record ApiErrorResponse(
        Instant timestamp,
        int status,
        String error,
        String code,
        String message,
        String path,
        List<ApiErrorDetail> details) {
    public ApiErrorResponse {
        details = details == null ? List.of() : List.copyOf(details);
    }
}
