import { ApplicantApplication } from '../../../../core/applications/applications-api.service';
import { ReporterState } from '../../../../core/moderation/reporter-account.service';

/** Lo que muestra la zona de acción del detalle de una oferta. */
export type ApplyActionState =
  | 'service'
  | 'guest'
  | 'loading'
  | 'owner'
  | 'employer'
  | 'applied'
  | 'unavailable'
  | 'can-apply';

/**
 * `pending` mientras no se ha consultado o se está consultando la postulación propia, `failed` si la consulta falló
 * y `done` cuando ya se sabe (con o sin postulación).
 */
export type ApplicationLookup = 'pending' | 'failed' | 'done';

export interface ApplyActionInput {
  offerType: 'JOB' | 'SERVICE';
  authorId: number;
  authenticated: boolean;
  accountState: ReporterState;
  accountId: number | null;
  isEmployer: boolean;
  lookup: ApplicationLookup;
  application: ApplicantApplication | null;
}

/**
 * Decide la zona de acción del detalle de una oferta con un único estado, en este orden: un servicio y un visitante
 * no necesitan la cuenta; mientras la cuenta carga no se sabe nada; la autora va antes que la empresa porque es el
 * mensaje más útil para quien publica; la postulación solo importa si la persona podría postularse; y mientras algo
 * no se sabe el resultado nunca es `can-apply`. Si `GET /me` falla se ofrece el botón: el servidor sigue siendo la defensa.
 */
export function applyActionState(input: ApplyActionInput): ApplyActionState {
  if (input.offerType === 'SERVICE') return 'service';
  if (!input.authenticated) return 'guest';
  if (input.accountState === 'loading' || input.accountState === 'guest') return 'loading';
  if (input.accountState === 'unavailable') return 'can-apply';
  if (input.accountId !== null && input.accountId === input.authorId) return 'owner';
  if (input.isEmployer) return 'employer';
  if (input.lookup === 'failed') return 'unavailable';
  if (input.lookup === 'pending') return 'loading';
  return input.application ? 'applied' : 'can-apply';
}
