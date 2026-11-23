import { OfferStatus } from '../offers/offers-api.service';

/** Acciones de moderación que acepta `PATCH /admin/offers/{id}/moderation?action=`. */
export type OfferModerationAction = 'APPROVE' | 'REJECT' | 'HIDE' | 'RESTORE' | 'CLOSE';

export interface OfferModerationOption {
  action: OfferModerationAction;
  label: string;
  variant: 'primary' | 'secondary' | 'danger';
}

/** Estados por los que el panel de moderación permite filtrar, en el orden del selector. */
export const MODERATION_STATUS_FILTERS: readonly { status: OfferStatus; label: string }[] = [
  { status: 'PENDING_REVIEW', label: 'Pendientes de revisión' },
  { status: 'ACTIVE', label: 'Activas' },
  { status: 'HIDDEN', label: 'Ocultas' },
  { status: 'REJECTED', label: 'Rechazadas' },
  { status: 'INACTIVE', label: 'Inactivas' },
  { status: 'CLOSED', label: 'Cerradas' },
];

/** Rótulo de cada estado en la tarjeta de una oferta del panel. */
export const OFFER_STATUS_LABELS: Readonly<Record<OfferStatus, string>> = {
  PENDING_REVIEW: 'Pendiente de revisión',
  ACTIVE: 'Activa',
  INACTIVE: 'Inactiva',
  REJECTED: 'Rechazada',
  WITHDRAWN: 'Retirada',
  HIDDEN: 'Oculta',
  CLOSED: 'Cerrada',
};

/** Tono de color del bloque de la decisión: uno por tipo de decisión, para distinguirlas de un vistazo. */
export type DecisionTone = 'rejected' | 'hidden' | 'closed' | 'neutral';

/** El bloque que la tarjeta muestra sobre la última decisión tomada sobre una oferta. */
export interface OfferDecisionNote {
  tone: DecisionTone;
  /** Qué ocurrió, para completar con la fecha: «Rechazada el», «Ocultada el»… */
  heading: string;
  /** Etiqueta del motivo, por ejemplo «Motivo del rechazo». */
  reasonLabel: string;
  /** El motivo registrado, o `null` si no hay (solo ocurre en una oferta cerrada por su propio autor). */
  reason: string | null;
  /** Texto que ocupa el lugar del motivo cuando no existe. */
  withoutReason: string | null;
}

/**
 * La decisión que explica el estado de una oferta, o `null` si no hay nada que explicar. Una oferta cerrada sin motivo
 * la cerró su autor: la moderación siempre exige un motivo y aprobar o restaurar lo limpian. La fecha de la decisión
 * es la última actualización de la oferta, porque un autor no puede editar una oferta rechazada, oculta ni cerrada.
 */
export function decisionNoteFor(offer: { status: OfferStatus; reviewReason: string | null }): OfferDecisionNote | null {
  const reason = offer.reviewReason?.trim() || null;
  switch (offer.status) {
    case 'REJECTED':
      return reason ? { tone: 'rejected', heading: 'Rechazada el', reasonLabel: 'Motivo del rechazo', reason, withoutReason: null } : null;
    case 'HIDDEN':
      return reason ? { tone: 'hidden', heading: 'Ocultada el', reasonLabel: 'Motivo de la ocultación', reason, withoutReason: null } : null;
    case 'CLOSED':
      return { tone: 'closed', heading: 'Cerrada el', reasonLabel: 'Motivo del cierre', reason, withoutReason: reason ? null : 'Cerrada por su autor' };
    default:
      return reason ? { tone: 'neutral', heading: 'Última decisión el', reasonLabel: 'Última decisión', reason, withoutReason: null } : null;
  }
}

const SALARY_FORMAT = new Intl.NumberFormat('es-CO', {
  style: 'currency',
  currency: 'COP',
  maximumFractionDigits: 0,
});

/**
 * El rango salarial de una oferta en pesos colombianos: «$ 1.800.000 – $ 2.200.000», «Desde …» o «Hasta …» si solo
 * hay un extremo, y `null` si no hay ninguno (la tarjeta entonces no muestra la fila).
 */
export function salaryRangeLabel(min: number | null, max: number | null): string | null {
  if (min !== null && max !== null) {
    return `${SALARY_FORMAT.format(min)} – ${SALARY_FORMAT.format(max)}`;
  }
  if (min !== null) {
    return `Desde ${SALARY_FORMAT.format(min)}`;
  }
  if (max !== null) {
    return `Hasta ${SALARY_FORMAT.format(max)}`;
  }
  return null;
}

export function isModerationFilterStatus(value: unknown): value is OfferStatus {
  return MODERATION_STATUS_FILTERS.some((filter) => filter.status === value);
}

const APPROVE: OfferModerationOption = { action: 'APPROVE', label: 'Aprobar', variant: 'primary' };
const REJECT: OfferModerationOption = { action: 'REJECT', label: 'Rechazar', variant: 'danger' };
const HIDE: OfferModerationOption = { action: 'HIDE', label: 'Ocultar', variant: 'secondary' };
const RESTORE: OfferModerationOption = { action: 'RESTORE', label: 'Restaurar', variant: 'primary' };
const CLOSE: OfferModerationOption = { action: 'CLOSE', label: 'Cerrar', variant: 'danger' };

/**
 * Las acciones que el panel ofrece según el estado de la oferta. Coinciden con las que admite
 * `JobOffer.moderate` en el backend, pero son más estrictas a propósito: sobre una oferta pendiente o rechazada la
 * decisión natural es aprobar, rechazar o restaurar, no ocultar ni cerrar.
 */
export function moderationActionsFor(status: OfferStatus): readonly OfferModerationOption[] {
  switch (status) {
    case 'PENDING_REVIEW':
      return [APPROVE, REJECT];
    case 'ACTIVE':
    case 'INACTIVE':
      return [HIDE, CLOSE];
    case 'HIDDEN':
      return [RESTORE, CLOSE];
    case 'REJECTED':
      return [RESTORE];
    case 'CLOSED':
    case 'WITHDRAWN':
      return [];
  }
}
