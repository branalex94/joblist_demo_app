/**
 * Mensaje único de la recuperación de contraseña. El backend responde igual exista o no la cuenta y aun cuando
 * se alcanzó el límite de envíos, así que la interfaz no afirma que un código fue enviado.
 */
export const RECOVERY_GENERIC_MESSAGE =
  'Si el número está registrado, recibirás un código. Puede tardar unos minutos; si no llega, espera antes de intentarlo de nuevo.';

/** Espera, en segundos, antes de permitir otro reenvío (la misma que aplica el backend entre envíos). */
export const RECOVERY_RESEND_SECONDS = 60;

export const PHONE_PATTERN = /^\+?[1-9]\d{7,14}$/;
export const CODE_PATTERN = /^\d{6}$/;

/** Clave del estado de navegación con el que la solicitud entrega el teléfono a la confirmación. */
export interface RecoveryNavigationState {
  phone?: string;
  /** `true` cuando la persona llega desde la solicitud: el código se acaba de pedir. */
  fromRequest?: boolean;
}

/** Clave del estado de navegación con el que la confirmación avisa al login de que la contraseña cambió. */
export interface LoginNavigationState {
  passwordRecovered?: boolean;
}
