package co.brandon.bolsatrabajo.common.web;

import java.time.Instant;
import java.util.List;

import com.fasterxml.jackson.annotation.JsonInclude;

import co.brandon.bolsatrabajo.common.error.ApiErrorDetail;

/**
 * Sobre único de toda respuesta de la API, de éxito o de error (contrato {@code api-contract}). Los seis campos
 * están siempre presentes: un {@code data} ausente sale como {@code null} y {@code details} nunca es nulo. El
 * estado HTTP viaja solo en la cabecera, por eso el cuerpo no lleva {@code status}.
 *
 * <p>Los controladores lo construyen con las fábricas {@link #ok(Object)}, {@link #created(Object)} y
 * {@link #empty()}, que dejan {@code timestamp} y {@code path} nulos; {@link ApiResponseContextAdvice} los
 * completa antes de escribir la respuesta. Los errores los construye {@code ApiErrorFactory} ya completos.
 */
@JsonInclude(JsonInclude.Include.ALWAYS)
public record ApiResponse<T>(T data, String code, String msg, List<ApiErrorDetail> details, Instant timestamp,
        String path) {
    /** {@code code} de toda respuesta exitosa. */
    public static final String OK = "OK";
    static final String OK_MESSAGE = "Operación exitosa.";
    static final String CREATED_MESSAGE = "Recurso creado.";

    public ApiResponse {
        details = details == null ? List.of() : List.copyOf(details);
    }

    public static <T> ApiResponse<T> ok(T data) {
        return ok(data, OK_MESSAGE);
    }

    public static <T> ApiResponse<T> ok(T data, String msg) {
        return new ApiResponse<>(data, OK, msg, List.of(), null, null);
    }

    /** Para un {@code POST} que crea un recurso; el estado 201 lo declara el controlador. */
    public static <T> ApiResponse<T> created(T data) {
        return ok(data, CREATED_MESSAGE);
    }

    /** Para una acción que no afecta a un recurso direccionable: {@code data} es {@code null}. */
    public static ApiResponse<Void> empty() {
        return ok(null);
    }

    /** Respuesta de error: {@code data} nulo y el contexto ya completo. */
    public static ApiResponse<Void> error(String code, String msg, List<ApiErrorDetail> details, Instant timestamp,
            String path) {
        return new ApiResponse<>(null, code, msg, details, timestamp, path);
    }

    boolean hasContext() {
        return timestamp != null && path != null;
    }

    ApiResponse<T> withContext(Instant contextTimestamp, String contextPath) {
        return new ApiResponse<>(data, code, msg, details, contextTimestamp, contextPath);
    }
}
