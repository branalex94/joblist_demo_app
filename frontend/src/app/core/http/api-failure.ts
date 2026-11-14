/** Detalle de un error de validación: el campo o parámetro afectado, un código estable y un mensaje legible. */
export interface ApiErrorDetail {
  readonly field: string;
  readonly code: string;
  readonly message: string;
}

/**
 * Error normalizado de la API. `code` es el identificador estable del backend (por ejemplo
 * `PHONE_ALREADY_REGISTERED`) y es lo que las pantallas deben usar para ramificar; `details` trae el error de
 * cada campo en las respuestas 400 de validación. `code` es `undefined` cuando no hubo respuesta del backend
 * (fallo de red) o su cuerpo no tenía la forma esperada.
 */
export class ApiFailure extends Error {
  constructor(
    message: string,
    readonly status: number,
    readonly path?: string,
    readonly code?: string,
    readonly details: readonly ApiErrorDetail[] = [],
  ) {
    super(message);
    this.name = 'ApiFailure';
  }

  /** Mensaje del primer detalle del campo indicado, si el backend lo reportó. */
  fieldMessage(field: string): string | undefined {
    return this.details.find((detail) => detail.field === field)?.message;
  }
}
