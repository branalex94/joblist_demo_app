import { COMMON_MEMBER_LINKS, NAV_PROFILES, NavProfile, resolveNavProfile } from './nav-profiles';

const labels = (profile: NavProfile) => NAV_PROFILES[profile].map((link) => link.label);
const paths = (profile: NavProfile) => NAV_PROFILES[profile].map((link) => link.path);

describe('navigation profiles', () => {
  describe('the links of each profile', () => {
    it('offers a visitor the public list and the sign-in links, and nothing that needs a session', () => {
      expect(labels('guest')).toEqual(['Oportunidades', 'Iniciar sesión', 'Crear cuenta']);
      expect(paths('guest')).toEqual(['/offers', '/login', '/register']);
    });

    it('offers a common person the complete navigation', () => {
      expect(labels('member')).toEqual([
        'Oportunidades', 'Publicar oferta', 'Mis ofertas', 'Mis postulaciones', 'Mi perfil laboral', 'Buscar trabajadores', 'Avisos', 'Mi cuenta',
      ]);
      expect(paths('member')).toEqual([
        '/offers', '/publish-offer', '/my-offers', '/my-applications', '/job-profile', '/workers', '/notices', '/account',
      ]);
    });

    it('offers a company account its own navigation, without «Mis postulaciones» nor «Mi perfil laboral»', () => {
      expect(labels('employer')).toEqual([
        'Oportunidades', 'Publicar oferta', 'Mis ofertas', 'Buscar trabajadores', 'Avisos', 'Mi cuenta',
      ]);
      expect(paths('employer')).toEqual(['/offers', '/publish-offer', '/my-offers', '/workers', '/notices', '/account']);
    });

    it('offers the moderation staff only moderation, notices and their account', () => {
      expect(labels('staff')).toEqual(['Oportunidades', 'Moderación', 'Avisos', 'Mi cuenta']);
      expect(paths('staff')).toEqual(['/offers', '/admin/offers', '/notices', '/account']);
    });

    it('marks «Avisos» for its unread indicator in every profile that has it, and nothing else', () => {
      for (const profile of ['member', 'employer', 'staff'] as const) {
        expect(NAV_PROFILES[profile].filter((link) => link.unread).map((link) => link.label)).toEqual(['Avisos']);
      }
      expect(NAV_PROFILES.guest.some((link) => link.unread)).toBeFalse();
    });

    it('never repeats a route inside a profile', () => {
      for (const profile of Object.keys(NAV_PROFILES) as NavProfile[]) {
        expect(new Set(paths(profile)).size).withContext(profile).toBe(paths(profile).length);
      }
    });

    it('defines every link once: the same label always has the same route in every profile', () => {
      const routeOf = new Map<string, string>();
      for (const profile of Object.keys(NAV_PROFILES) as NavProfile[]) {
        for (const link of NAV_PROFILES[profile]) {
          expect(routeOf.get(link.label) ?? link.path).withContext(link.label).toBe(link.path);
          routeOf.set(link.label, link.path);
        }
      }
    });

    it('keeps the common links, shown while the roles load, inside every profile with a session', () => {
      expect(COMMON_MEMBER_LINKS.map((link) => link.label)).toEqual(['Oportunidades', 'Avisos', 'Mi cuenta']);
      for (const profile of ['member', 'employer', 'staff'] as const) {
        for (const link of COMMON_MEMBER_LINKS) {
          expect(NAV_PROFILES[profile]).withContext(`${profile}: ${link.label}`).toContain(link);
        }
      }
    });
  });

  describe('resolving the profile', () => {
    it('is guest without a session, even when roles arrive', () => {
      expect(resolveNavProfile(false, [])).toBe('guest');
      expect(resolveNavProfile(false, ['ADMIN', 'EMPLOYER'])).toBe('guest');
    });

    it('is member for a person with only the user role', () => {
      expect(resolveNavProfile(true, ['USER'])).toBe('member');
    });

    it('is member for empty or unknown roles', () => {
      expect(resolveNavProfile(true, [])).toBe('member');
      expect(resolveNavProfile(true, ['SOMETHING_NEW'])).toBe('member');
    });

    it('is employer for the employer role, also together with the user role', () => {
      expect(resolveNavProfile(true, ['EMPLOYER'])).toBe('employer');
      expect(resolveNavProfile(true, ['USER', 'EMPLOYER'])).toBe('employer');
    });

    it('is staff for the administrator and for the moderator on their own', () => {
      expect(resolveNavProfile(true, ['ADMIN'])).toBe('staff');
      expect(resolveNavProfile(true, ['MODERATOR'])).toBe('staff');
      expect(resolveNavProfile(true, ['USER', 'MODERATOR'])).toBe('staff');
    });

    it('gives staff precedence over employer, and employer over a common person', () => {
      expect(resolveNavProfile(true, ['EMPLOYER', 'MODERATOR'])).toBe('staff');
      expect(resolveNavProfile(true, ['EMPLOYER', 'ADMIN'])).toBe('staff');
      expect(resolveNavProfile(true, ['USER', 'EMPLOYER'])).toBe('employer');
    });

    it('does not depend on the order of the roles', () => {
      expect(resolveNavProfile(true, ['MODERATOR', 'EMPLOYER', 'USER'])).toBe('staff');
      expect(resolveNavProfile(true, ['EMPLOYER', 'USER'])).toBe('employer');
    });
  });
});
