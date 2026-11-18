package co.brandon.bolsatrabajo.common.error;

import java.time.Clock;
import java.time.temporal.ChronoUnit;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

import co.brandon.bolsatrabajo.common.web.ApiResponse;
import jakarta.servlet.RequestDispatcher;
import jakarta.servlet.http.HttpServletRequest;

/** Único constructor del error: lo usan el manejador global y los filtros de seguridad. */
@Component
public class ApiErrorFactory {
    private final Clock clock;

    public ApiErrorFactory(Clock clock) {
        this.clock = clock;
    }

    public ErrorOutcome create(HttpServletRequest request, ErrorCode code) {
        return create(request, code, code.defaultMessage(), List.of());
    }

    public ErrorOutcome create(HttpServletRequest request, ApiException exception) {
        return create(request, exception.errorCode(), exception.getMessage(), exception.details());
    }

    public ErrorOutcome create(HttpServletRequest request, ErrorCode code, String msg, List<ApiErrorDetail> details) {
        return build(pathOf(request), code.status(), code.name(), msg, details);
    }

    /** Para respuestas cuyo estado viene del framework y no tiene constante propia en el catálogo. */
    public ErrorOutcome create(HttpServletRequest request, HttpStatus status, ErrorCode code) {
        return build(pathOf(request), status, code.name(), code.defaultMessage(), List.of());
    }

    /** En un despacho de error del contenedor la ruta original viaja en un atributo, no en la URI actual. */
    private static String pathOf(HttpServletRequest request) {
        Object original = request.getAttribute(RequestDispatcher.ERROR_REQUEST_URI);
        return original instanceof String path ? path : request.getRequestURI();
    }

    private ErrorOutcome build(String path, HttpStatus status, String code, String msg, List<ApiErrorDetail> details) {
        return new ErrorOutcome(status,
                ApiResponse.error(code, msg, details, clock.instant().truncatedTo(ChronoUnit.MILLIS), path));
    }
}
