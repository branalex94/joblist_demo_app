/** Roles que dan acceso a la sección administrativa (`/api/admin/**`). */
export const ADMINISTRATIVE_ROLES: readonly string[] = ['ADMIN', 'MODERATOR'];

export function hasAdministrativeRole(roles: readonly string[]): boolean {
  return roles.some((role) => ADMINISTRATIVE_ROLES.includes(role));
}
