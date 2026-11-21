import { OfferStatus, OfferType } from './offers-api.service';

/**
 * Rótulo del estado de una oferta propia. Solo `CLOSED` está traducido («Vacante cerrada»); el resto se muestra
 * tal cual hasta `localize-domain-labels` (#30), que traducirá todos los estados desde un único módulo.
 */
export function offerStatusLabel(status: OfferStatus): string {
  return status === 'CLOSED' ? 'Vacante cerrada' : status;
}

const OFFER_TYPE: Record<OfferType, string> = { JOB: 'Empleo', SERVICE: 'Servicio' };

/** Rótulo del tipo de oferta, el mismo del formulario de publicación. */
export function offerTypeLabel(type: OfferType): string {
  return OFFER_TYPE[type] ?? type;
}
