package co.brandon.bolsatrabajo.common.error;

import org.springframework.http.HttpStatus;

import co.brandon.bolsatrabajo.common.web.ApiResponse;

/**
 * Resultado de construir un error: el estado HTTP, que viaja en la cabecera, y el sobre {@link ApiResponse} del
 * cuerpo, que ya no lo incluye.
 */
public record ErrorOutcome(HttpStatus status, ApiResponse<Void> body) {}
