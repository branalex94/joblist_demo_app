/** Rótulo para un aviso cuyo objetivo o acción la interfaz aún no conoce (por ejemplo, las apelaciones). */
export const GENERIC_NOTICE_LABEL = 'Aviso de moderación';

/**
 * Lo que ocurrió, dicho a quien recibe el aviso, por objetivo y acción. Cubre lo que hoy emite el backend; las
 * acciones de apelación (`APPEAL_*`) llegan con el rótulo genérico hasta `add-appeal-ui`.
 */
const NOTICE_LABELS: Readonly<Record<string, Readonly<Record<string, string>>>> = {
  OFFER: {
    APPROVE: 'Tu oferta fue aprobada',
    REJECT: 'Tu oferta fue rechazada',
    HIDE: 'Tu oferta fue ocultada',
    RESTORE: 'Tu oferta fue restaurada',
    CLOSE: 'Tu oferta fue cerrada',
    SENT_TO_REVIEW: 'Tu oferta pasó a revisión',
  },
  USER: {
    SUSPENDED: 'Tu cuenta fue suspendida',
    SUSPENDED_PERMANENT: 'Tu cuenta fue suspendida de forma permanente',
    RESTORED: 'Tu cuenta fue restaurada',
    COMPANY_VERIFICATION_REVOKED: 'Se revocó la verificación de tu empresa',
    WARN: 'Recibiste una advertencia de moderación',
  },
  REPORT: {
    RESOLVE: 'Tu reporte fue atendido',
    DISMISS: 'Tu reporte fue descartado',
  },
};

/** Rótulo en español de un aviso según su objetivo y su acción; si no lo conoce, el genérico. */
export function noticeLabel(targetType: string, action: string): string {
  const byAction = ownValue(NOTICE_LABELS, targetType);
  return (byAction && ownValue(byAction, action)) || GENERIC_NOTICE_LABEL;
}

/** Lee solo claves propias: un objetivo o acción como `constructor` no debe resolver a lo heredado del objeto. */
function ownValue<T>(record: Readonly<Record<string, T>>, key: string): T | undefined {
  return Object.prototype.hasOwnProperty.call(record, key) ? record[key] : undefined;
}

/** `true` si el aviso es sobre una oferta de la persona, que se ve en «Mis ofertas». */
export function isOfferNotice(targetType: string): boolean {
  return targetType === 'OFFER';
}
