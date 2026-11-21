import { ApplicationStatus } from '../../core/applications/applications-api.service';
import { OfferStatus } from '../../core/offers/offers-api.service';

const APPLICATION_STATUS: Record<ApplicationStatus, string> = {
  SUBMITTED: 'Enviada', IN_REVIEW: 'En revisión', ACCEPTED: 'Aceptada', REJECTED: 'No seleccionada',
  WITHDRAWN: 'Retirada', CLOSED: 'Oferta cerrada',
};

/** Rótulo de una postulación, el mismo de «Mis postulaciones». */
export function applicationStatusLabel(status: ApplicationStatus): string {
  return APPLICATION_STATUS[status] ?? status;
}

/** Rótulo de una oferta propia: como «Tus ofertas», solo `CLOSED` está traducido (el resto lo traducirá #30). */
export function offerStatusLabel(status: OfferStatus): string {
  return status === 'CLOSED' ? 'Vacante cerrada' : status;
}
