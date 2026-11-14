package co.brandon.bolsatrabajo.common.error;

/** Detalle de un error de validación: el campo o parámetro afectado, un código y un mensaje legible. */
public record ApiErrorDetail(String field, String code, String message) {}
