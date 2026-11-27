package co.brandon.bolsatrabajo.common.error;

import org.springframework.http.HttpStatus;

/**
 * Catálogo único de errores de la API. El {@code code} público es el nombre de la constante y no debe
 * cambiarse ni reutilizarse. El mensaje por defecto está en español y nunca incluye texto de excepciones
 * internas.
 */
public enum ErrorCode {
    // Genéricos
    UNAUTHENTICATED(HttpStatus.UNAUTHORIZED, "Debes iniciar sesión para continuar."),
    ACCESS_DENIED(HttpStatus.FORBIDDEN, "No tienes permiso para realizar esta acción."),
    VALIDATION_FAILED(HttpStatus.BAD_REQUEST, "Hay datos inválidos en la solicitud."),
    MALFORMED_REQUEST(HttpStatus.BAD_REQUEST, "No se pudo interpretar el cuerpo de la solicitud."),
    INVALID_PARAMETER(HttpStatus.BAD_REQUEST, "Un parámetro de la solicitud no es válido."),
    RESOURCE_NOT_FOUND(HttpStatus.NOT_FOUND, "El recurso solicitado no existe."),
    METHOD_NOT_ALLOWED(HttpStatus.METHOD_NOT_ALLOWED, "El método HTTP no está permitido para este recurso."),
    NOT_ACCEPTABLE(HttpStatus.NOT_ACCEPTABLE, "El servidor no puede responder en el formato solicitado."),
    UNSUPPORTED_MEDIA_TYPE(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "El tipo de contenido de la solicitud no está soportado."),
    INTERNAL_ERROR(HttpStatus.INTERNAL_SERVER_ERROR, "Ocurrió un error inesperado. Intenta de nuevo más tarde."),

    // Cuentas y sesión
    PHONE_ALREADY_REGISTERED(HttpStatus.CONFLICT, "Ese teléfono ya está registrado."),
    INVALID_CREDENTIALS(HttpStatus.UNAUTHORIZED, "Teléfono o contraseña incorrectos."),
    INVALID_REFRESH_TOKEN(HttpStatus.UNAUTHORIZED, "La sesión no es válida o ya venció. Inicia sesión de nuevo."),
    VERIFICATION_CODE_INVALID(HttpStatus.BAD_REQUEST, "El código de verificación es inválido o venció."),
    VERIFICATION_RESEND_WAIT(HttpStatus.TOO_MANY_REQUESTS, "Espera un momento antes de pedir otro código."),
    VERIFICATION_RESEND_LIMIT(HttpStatus.TOO_MANY_REQUESTS,
            "Alcanzaste el límite de reenvíos de código. Intenta más tarde."),
    ACCOUNT_NOT_FOUND(HttpStatus.NOT_FOUND, "La cuenta no existe."),
    VERIFIED_ACCOUNT_REQUIRED(HttpStatus.FORBIDDEN, "Se requiere una cuenta activa y verificada."),

    // Verificación de empresa
    VERIFICATION_REQUEST_NOT_FOUND(HttpStatus.NOT_FOUND, "La solicitud de verificación no existe."),
    VERIFICATION_REQUEST_ACTIVE(HttpStatus.CONFLICT, "Ya tienes una solicitud de verificación activa."),
    VERIFICATION_REQUEST_NOT_PENDING(HttpStatus.CONFLICT, "Solo se pueden revisar solicitudes pendientes."),
    VERIFICATION_NOT_REVOCABLE(HttpStatus.CONFLICT, "Solo se puede revocar una verificación vigente."),
    REJECTION_REASON_REQUIRED(HttpStatus.BAD_REQUEST, "Indica el motivo del rechazo."),

    // Ofertas y categorías
    OFFER_NOT_FOUND(HttpStatus.NOT_FOUND, "La oferta no existe."),
    OFFER_NOT_EDITABLE(HttpStatus.CONFLICT, "La oferta ya no se puede editar."),
    OFFER_STATE_INVALID(HttpStatus.CONFLICT, "El estado actual de la oferta no permite esta acción."),
    ACCOUNT_NOT_ELIGIBLE_TO_PUBLISH(HttpStatus.FORBIDDEN,
            "Necesitas una cuenta activa, con teléfono verificado y términos aceptados para publicar."),
    VERIFIED_COMPANY_REQUIRED_TO_PUBLISH_JOB(HttpStatus.FORBIDDEN,
            "Para publicar ofertas de empleo verifica tu empresa con NIT o RUT."),
    CONTACT_EMAIL_NOT_ALLOWED(HttpStatus.BAD_REQUEST,
            "El correo empresarial solo se admite en las ofertas de empleo."),
    OFFER_CONTACT_NOT_AVAILABLE(HttpStatus.CONFLICT,
            "El contacto solo está disponible en las ofertas de servicio; para un empleo, postúlate."),
    CANNOT_CONTACT_OWN_OFFER(HttpStatus.CONFLICT, "No puedes consultar el contacto de tu propia oferta."),
    CONTACT_REVEAL_LIMIT(HttpStatus.TOO_MANY_REQUESTS,
            "Alcanzaste el límite diario de contactos consultados. Intenta de nuevo más tarde."),
    SALARY_RANGE_INVALID(HttpStatus.BAD_REQUEST, "El salario mínimo no puede superar al máximo."),
    CATEGORY_NOT_FOUND(HttpStatus.NOT_FOUND, "La categoría no existe."),
    CATEGORY_ALREADY_EXISTS(HttpStatus.CONFLICT, "Ya existe una categoría con ese nombre."),
    CATEGORY_UNAVAILABLE(HttpStatus.BAD_REQUEST, "La categoría no está disponible."),

    // Postulaciones
    APPLICATION_NOT_FOUND(HttpStatus.NOT_FOUND, "La postulación no existe."),
    ALREADY_APPLIED(HttpStatus.CONFLICT, "Ya te postulaste a esta oferta."),
    CANNOT_APPLY_TO_OWN_OFFER(HttpStatus.CONFLICT, "No puedes postularte a tu propia oferta."),
    OFFER_NOT_AVAILABLE(HttpStatus.CONFLICT, "La oferta no está disponible para postulaciones."),
    EMPLOYER_CANNOT_APPLY(HttpStatus.FORBIDDEN, "Una cuenta de empresa no puede postularse a ofertas."),
    ACCOUNT_NOT_ELIGIBLE_TO_APPLY(HttpStatus.FORBIDDEN,
            "Necesitas una cuenta activa con teléfono verificado para postularte."),
    VERIFIED_COMPANY_REQUIRED(HttpStatus.FORBIDDEN,
            "Necesitas una cuenta de empresa verificada vigente para ver el contacto del postulante."),
    APPLICATION_STATUS_INVALID(HttpStatus.CONFLICT, "El estado de la postulación no permite este cambio."),

    // Moderación
    REPORT_NOT_FOUND(HttpStatus.NOT_FOUND, "El reporte no existe."),
    REPORTED_USER_NOT_FOUND(HttpStatus.NOT_FOUND, "La persona reportada no existe."),
    REPORTED_OFFER_NOT_FOUND(HttpStatus.NOT_FOUND, "La oferta reportada no existe."),
    REPORT_NOT_OPEN(HttpStatus.CONFLICT, "Solo se pueden resolver o descartar reportes abiertos."),
    REPORT_ALREADY_OPEN(HttpStatus.CONFLICT, "Ya tienes un reporte activo sobre este objetivo."),
    CANNOT_REPORT_OWN_ACCOUNT(HttpStatus.BAD_REQUEST, "No puedes reportar tu propia cuenta."),
    REPORT_DECISION_INVALID(HttpStatus.BAD_REQUEST, "La decisión debe ser RESOLVE o DISMISS."),
    REPORT_ACTION_NOT_ALLOWED(HttpStatus.BAD_REQUEST, "La acción no corresponde a la decisión ni al tipo de objetivo del reporte."),
    REPORT_CATEGORY_NOT_ALLOWED(HttpStatus.BAD_REQUEST, "La categoría no corresponde al tipo de objetivo reportado."),
    REPORT_EXPLANATION_REQUIRED(HttpStatus.BAD_REQUEST, "Explica el motivo del reporte cuando la categoría es «Otro»."),
    REASON_REQUIRED(HttpStatus.BAD_REQUEST, "Indica el motivo."),
    SUSPENSION_END_INVALID(HttpStatus.BAD_REQUEST, "La fecha de fin de la suspensión debe ser futura."),
    ADMIN_SUSPENSION_FORBIDDEN(HttpStatus.FORBIDDEN, "Solo un administrador puede suspender a otro administrador."),
    ADMIN_WARNING_FORBIDDEN(HttpStatus.FORBIDDEN, "Solo un administrador puede advertir a otro administrador."),
    LAST_ACTIVE_ADMIN(HttpStatus.CONFLICT, "No se puede suspender a la última cuenta administradora activa."),
    NOTICE_NOT_FOUND(HttpStatus.NOT_FOUND, "El aviso no existe."),
    APPEAL_NOT_FOUND(HttpStatus.NOT_FOUND, "La apelación no existe."),
    APPEAL_NOT_ALLOWED(HttpStatus.FORBIDDEN, "No puedes apelar este objetivo."),
    APPEAL_NOT_OPEN(HttpStatus.CONFLICT, "La apelación ya fue resuelta."),
    APPEAL_ALREADY_OPEN(HttpStatus.CONFLICT, "Ya existe una apelación abierta."),
    APPEAL_TARGET_INVALID(HttpStatus.BAD_REQUEST, "Solo se puede apelar sobre una cuenta o una oferta."),
    APPEAL_DECISION_INVALID(HttpStatus.BAD_REQUEST, "La decisión debe ser ACCEPT o REJECT.");

    private final HttpStatus status;
    private final String defaultMessage;

    ErrorCode(HttpStatus status, String defaultMessage) {
        this.status = status;
        this.defaultMessage = defaultMessage;
    }

    public HttpStatus status() {
        return status;
    }

    public String defaultMessage() {
        return defaultMessage;
    }
}
