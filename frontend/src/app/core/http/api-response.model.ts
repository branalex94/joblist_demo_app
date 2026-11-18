/** Detalle de un error de validación tal como lo envía el backend. */
export interface ApiResponseDetail {
  readonly field: string;
  readonly code: string;
  readonly msg: string;
}

/**
 * Sobre de toda respuesta de la API, de éxito o de error. El estado viaja en la cabecera HTTP; el cuerpo trae
 * siempre estos seis campos. En un éxito `code` es `OK`, `details` está vacío y `data` es el recurso, una página
 * o `null`; en un error `data` es `null` y `code` es el identificador estable del catálogo.
 */
export interface ApiResponse<T> {
  readonly data: T;
  readonly code: string;
  readonly msg: string;
  readonly details: readonly ApiResponseDetail[];
  readonly timestamp: string;
  readonly path: string;
}
