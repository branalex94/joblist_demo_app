import { ApplicationStatus } from '../../core/applications/applications-api.service';

const APPLICATION_STATUS: Record<ApplicationStatus, string> = {
  SUBMITTED: 'Enviada', IN_REVIEW: 'En revisión', ACCEPTED: 'Aceptada', REJECTED: 'No seleccionada',
  WITHDRAWN: 'Retirada', CLOSED: 'Oferta cerrada',
};

/** Rótulo de una postulación, el mismo de «Mis postulaciones». */
export function applicationStatusLabel(status: ApplicationStatus): string {
  return APPLICATION_STATUS[status] ?? status;
}

/** Rótulo de una oferta propia: el compartido de `core/offers/offer-labels`. */
export { offerStatusLabel } from '../../core/offers/offer-labels';
