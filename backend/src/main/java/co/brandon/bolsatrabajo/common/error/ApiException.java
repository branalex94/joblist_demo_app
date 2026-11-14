package co.brandon.bolsatrabajo.common.error;

import java.util.List;

/** Error de negocio con estado HTTP y código estable tomados del catálogo {@link ErrorCode}. */
public class ApiException extends RuntimeException {
    private final ErrorCode errorCode;
    private final List<ApiErrorDetail> details;

    public ApiException(ErrorCode errorCode) {
        this(errorCode, errorCode.defaultMessage(), List.of());
    }

    public ApiException(ErrorCode errorCode, String message) {
        this(errorCode, message, List.of());
    }

    public ApiException(ErrorCode errorCode, String message, List<ApiErrorDetail> details) {
        super(message);
        this.errorCode = errorCode;
        this.details = details == null ? List.of() : List.copyOf(details);
    }

    public ErrorCode errorCode() {
        return errorCode;
    }

    public List<ApiErrorDetail> details() {
        return details;
    }
}
