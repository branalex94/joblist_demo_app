package co.brandon.bolsatrabajo.common.error;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.annotation.Order;
import org.springframework.core.Ordered;
import org.springframework.dao.InvalidDataAccessApiUsageException;
import org.springframework.data.core.PropertyReferenceException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.validation.FieldError;
import org.springframework.validation.ObjectError;
import org.springframework.web.HttpMediaTypeNotAcceptableException;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.ServletRequestBindingException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.ServletWebRequest;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.NoHandlerFoundException;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;
import org.springframework.web.servlet.resource.NoResourceFoundException;
import org.springframework.beans.TypeMismatchException;
import org.springframework.http.converter.HttpMessageNotReadableException;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.ConstraintViolationException;

/**
 * Manejo global de errores: todo fallo de controlador, de validación o inesperado sale con el cuerpo único
 * {@link co.brandon.bolsatrabajo.common.web.ApiResponse}. El {@code msg} nunca se toma de excepciones del framework.
 */
@RestControllerAdvice
@Order(Ordered.HIGHEST_PRECEDENCE)
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {
    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);
    private static final MediaType JSON_UTF8 = new MediaType("application", "json", StandardCharsets.UTF_8);

    private static final Map<String, String> CONSTRAINT_MESSAGES = Map.ofEntries(
            Map.entry("NOT_BLANK", "No debe estar vacío."),
            Map.entry("NOT_EMPTY", "No debe estar vacío."),
            Map.entry("NOT_NULL", "Es obligatorio."),
            Map.entry("SIZE", "La longitud no es válida."),
            Map.entry("PATTERN", "El formato no es válido."),
            Map.entry("ASSERT_TRUE", "Debe aceptarse."),
            Map.entry("POSITIVE", "Debe ser mayor que cero."),
            Map.entry("MIN", "Es menor que el mínimo permitido."),
            Map.entry("MAX", "Es mayor que el máximo permitido."),
            Map.entry("DECIMAL_MIN", "Es menor que el mínimo permitido."),
            Map.entry("DECIMAL_MAX", "Es mayor que el máximo permitido."),
            Map.entry("FUTURE", "Debe ser una fecha futura."),
            Map.entry("EMAIL", "El correo no es válido."));

    private final ApiErrorFactory errors;

    public GlobalExceptionHandler(ApiErrorFactory errors) {
        this.errors = errors;
    }

    @ExceptionHandler(ApiException.class)
    ResponseEntity<Object> handleApiException(ApiException exception, HttpServletRequest request) {
        return respond(errors.create(request, exception));
    }

    @ExceptionHandler(AccessDeniedException.class)
    ResponseEntity<Object> handleAccessDenied(AccessDeniedException exception, HttpServletRequest request) {
        return respond(errors.create(request, ErrorCode.ACCESS_DENIED));
    }

    @ExceptionHandler(AuthenticationException.class)
    ResponseEntity<Object> handleAuthentication(AuthenticationException exception, HttpServletRequest request) {
        return respond(errors.create(request, ErrorCode.UNAUTHENTICATED));
    }

    @ExceptionHandler(ConstraintViolationException.class)
    ResponseEntity<Object> handleConstraintViolation(ConstraintViolationException exception,
            HttpServletRequest request) {
        List<ApiErrorDetail> details = exception.getConstraintViolations().stream()
                .map(violation -> detailOf(lastNode(violation.getPropertyPath().toString()),
                        violation.getConstraintDescriptor().getAnnotation().annotationType().getSimpleName(),
                        violation.getMessage()))
                .toList();
        return respond(errors.create(request, ErrorCode.VALIDATION_FAILED,
                ErrorCode.VALIDATION_FAILED.defaultMessage(), details));
    }

    /** Un {@code sort} desconocido llega hasta la capa de datos: es entrada inválida, no un fallo del servidor. */
    @ExceptionHandler({PropertyReferenceException.class, InvalidDataAccessApiUsageException.class})
    ResponseEntity<Object> handleUnknownProperty(Exception exception, HttpServletRequest request) {
        if (hasCause(exception, PropertyReferenceException.class)) {
            return respond(errors.create(request, ErrorCode.INVALID_PARAMETER, "El orden solicitado no es válido.",
                    List.of(new ApiErrorDetail("sort", "UNKNOWN_PROPERTY", "El orden solicitado no es válido."))));
        }
        return handleUnexpected(exception, request);
    }

    @ExceptionHandler(Exception.class)
    ResponseEntity<Object> handleUnexpected(Exception exception, HttpServletRequest request) {
        log.error("Unexpected error on {} {}", request.getMethod(), request.getRequestURI(), exception);
        return respond(errors.create(request, ErrorCode.INTERNAL_ERROR));
    }

    @Override
    protected ResponseEntity<Object> handleExceptionInternal(Exception exception, Object body, HttpHeaders headers,
            HttpStatusCode statusCode, WebRequest webRequest) {
        HttpServletRequest request = ((ServletWebRequest) webRequest).getRequest();
        ErrorOutcome outcome = classify(exception, statusCode, request);
        if (outcome.status().is5xxServerError()) {
            log.error("Unexpected error on {} {}", request.getMethod(), request.getRequestURI(), exception);
        }
        return ResponseEntity.status(outcome.status()).headers(headers).contentType(JSON_UTF8).body(outcome.body());
    }

    private ErrorOutcome classify(Exception exception, HttpStatusCode statusCode, HttpServletRequest request) {
        if (exception instanceof MethodArgumentNotValidException invalid) {
            List<ApiErrorDetail> details = new ArrayList<>();
            invalid.getBindingResult().getFieldErrors().forEach(error -> details.add(detail(error)));
            invalid.getBindingResult().getGlobalErrors().forEach(error -> details.add(detail(error)));
            return errors.create(request, ErrorCode.VALIDATION_FAILED, ErrorCode.VALIDATION_FAILED.defaultMessage(),
                    details);
        }
        if (exception instanceof HandlerMethodValidationException invalid) {
            List<ApiErrorDetail> details = new ArrayList<>();
            invalid.getParameterValidationResults().forEach(result -> {
                String parameter = result.getMethodParameter().getParameterName();
                result.getResolvableErrors().forEach(error -> details.add(detailOf(
                        error instanceof FieldError field ? field.getField() : parameter,
                        error.getCodes() == null || error.getCodes().length == 0 ? null
                                : error.getCodes()[error.getCodes().length - 1],
                        error.getDefaultMessage())));
            });
            return errors.create(request, ErrorCode.VALIDATION_FAILED, ErrorCode.VALIDATION_FAILED.defaultMessage(),
                    details);
        }
        if (exception instanceof HttpMessageNotReadableException) {
            return errors.create(request, ErrorCode.MALFORMED_REQUEST);
        }
        if (exception instanceof MethodArgumentTypeMismatchException mismatch) {
            return parameterError(request, mismatch.getName());
        }
        if (exception instanceof TypeMismatchException mismatch) {
            return parameterError(request, mismatch.getPropertyName());
        }
        if (exception instanceof MissingServletRequestParameterException missing) {
            return parameterError(request, missing.getParameterName());
        }
        if (exception instanceof ServletRequestBindingException) {
            return errors.create(request, ErrorCode.INVALID_PARAMETER);
        }
        if (exception instanceof NoResourceFoundException || exception instanceof NoHandlerFoundException) {
            return errors.create(request, ErrorCode.RESOURCE_NOT_FOUND);
        }
        if (exception instanceof HttpRequestMethodNotSupportedException) {
            return errors.create(request, ErrorCode.METHOD_NOT_ALLOWED);
        }
        if (exception instanceof HttpMediaTypeNotSupportedException) {
            return errors.create(request, ErrorCode.UNSUPPORTED_MEDIA_TYPE);
        }
        if (exception instanceof HttpMediaTypeNotAcceptableException) {
            return errors.create(request, ErrorCode.NOT_ACCEPTABLE);
        }
        HttpStatus status = HttpStatus.resolve(statusCode.value());
        if (status == null) {
            status = HttpStatus.INTERNAL_SERVER_ERROR;
        }
        return errors.create(request, status,
                status.is4xxClientError() ? ErrorCode.INVALID_PARAMETER : ErrorCode.INTERNAL_ERROR);
    }

    private ErrorOutcome parameterError(HttpServletRequest request, String parameter) {
        return errors.create(request, ErrorCode.INVALID_PARAMETER, ErrorCode.INVALID_PARAMETER.defaultMessage(),
                List.of(new ApiErrorDetail(parameter, "INVALID_VALUE", "El valor del parámetro no es válido.")));
    }

    private static ApiErrorDetail detail(ObjectError error) {
        String field = error instanceof FieldError fieldError ? fieldError.getField() : error.getObjectName();
        return detailOf(field, error.getCode(), error.getDefaultMessage());
    }

    /** El código es el nombre de la restricción; el mensaje sale en español aunque el validador use otro idioma. */
    private static ApiErrorDetail detailOf(String field, String constraint, String fallbackMessage) {
        String code = constraintName(constraint);
        return new ApiErrorDetail(field, code, CONSTRAINT_MESSAGES.getOrDefault(code, fallbackMessage));
    }

    private static String constraintName(String name) {
        if (name == null || name.isBlank()) {
            return "INVALID";
        }
        return name.replaceAll("([a-z0-9])([A-Z])", "$1_$2").toUpperCase(Locale.ROOT);
    }

    private static String lastNode(String path) {
        int dot = path.lastIndexOf('.');
        return dot < 0 ? path : path.substring(dot + 1);
    }

    private static boolean hasCause(Throwable throwable, Class<? extends Throwable> type) {
        for (Throwable current = throwable; current != null; current = current.getCause()) {
            if (type.isInstance(current)) {
                return true;
            }
            if (current.getCause() == current) {
                break;
            }
        }
        return false;
    }

    private static ResponseEntity<Object> respond(ErrorOutcome outcome) {
        return ResponseEntity.status(outcome.status()).contentType(JSON_UTF8).body(outcome.body());
    }
}
