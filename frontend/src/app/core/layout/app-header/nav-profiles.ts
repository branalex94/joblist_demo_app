import { hasAdministrativeRole } from '../../auth/roles';

/** Un enlace de la cabecera. */
export interface NavLink {
  label: string;
  path: string;
  /** Muestra el indicador de avisos sin leer. */
  unread?: boolean;
}

/**
 * Qué conjunto de enlaces ofrece la cabecera: `guest` sin sesión, `member` a una persona común, `employer` a una
 * cuenta de empresa y `staff` al personal de moderación.
 */
export type NavProfile = 'guest' | 'member' | 'employer' | 'staff';

// Cada enlace se define una sola vez y los perfiles reutilizan las mismas entradas.
const OFFERS: NavLink = { label: 'Oportunidades', path: '/offers' };
const LOGIN: NavLink = { label: 'Iniciar sesión', path: '/login' };
const REGISTER: NavLink = { label: 'Crear cuenta', path: '/register' };
const PUBLISH: NavLink = { label: 'Publicar oferta', path: '/publish-offer' };
const MY_OFFERS: NavLink = { label: 'Mis ofertas', path: '/my-offers' };
const MY_APPLICATIONS: NavLink = { label: 'Mis postulaciones', path: '/my-applications' };
const JOB_PROFILE: NavLink = { label: 'Mi perfil laboral', path: '/job-profile' };
const WORKERS: NavLink = { label: 'Buscar trabajadores', path: '/workers' };
const MODERATION: NavLink = { label: 'Moderación', path: '/admin/offers' };
const NOTICES: NavLink = { label: 'Avisos', path: '/notices', unread: true };
const ACCOUNT: NavLink = { label: 'Mi cuenta', path: '/account' };

/**
 * Los enlaces comunes a todo perfil con sesión: lo que la cabecera ofrece mientras llegan los roles de la cuenta,
 * para que no quede vacía ni muestre enlaces que luego tendría que quitar.
 */
export const COMMON_MEMBER_LINKS: readonly NavLink[] = [OFFERS, NOTICES, ACCOUNT];

/**
 * La «estrategia» de la cabecera: qué ofrece cada perfil, en el orden en que se muestra. «Cerrar sesión» no está
 * aquí: es su propio componente y la cabecera lo añade al final de todo perfil con sesión. Es solo navegación: no
 * bloquea direcciones, de lo cual se encargan los guards y el servidor.
 */
export const NAV_PROFILES: Readonly<Record<NavProfile, readonly NavLink[]>> = {
  guest: [OFFERS, LOGIN, REGISTER],
  member: [OFFERS, PUBLISH, MY_OFFERS, MY_APPLICATIONS, JOB_PROFILE, WORKERS, NOTICES, ACCOUNT],
  employer: [OFFERS, PUBLISH, MY_OFFERS, WORKERS, NOTICES, ACCOUNT],
  staff: [OFFERS, MODERATION, NOTICES, ACCOUNT],
};

/**
 * El perfil de navegación de una persona. Sin sesión es `guest` aunque lleguen roles; con sesión gana un único
 * perfil, no la unión: personal de moderación (`ADMIN` o `MODERATOR`), luego empresa (`EMPLOYER`) y si no, persona común.
 */
export function resolveNavProfile(hasSession: boolean, roles: readonly string[]): NavProfile {
  if (!hasSession) return 'guest';
  if (hasAdministrativeRole(roles)) return 'staff';
  if (roles.includes('EMPLOYER')) return 'employer';
  return 'member';
}
