import { signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { provideRouter } from '@angular/router';
import { apiOk } from '../../../core/http/api-envelope.testing';
import { SessionService } from '../../../core/auth/session.service';
import { AdminLinkComponent } from './admin-link.component';

const ME = 'http://localhost:8080/api/me';
const account = (roles: string[]) => apiOk({
  id: 1, fullName: 'Ana Torres', phone: '+573001234567', phoneVerified: true, status: 'ACTIVE', roles,
});

describe('AdminLinkComponent', () => {
  let controller: HttpTestingController;

  function setup(token: string | null) {
    TestBed.configureTestingModule({
      imports: [AdminLinkComponent],
      providers: [
        provideRouter([]), provideHttpClient(), provideHttpClientTesting(),
        { provide: SessionService, useValue: { isAuthenticated: signal(token) } },
      ],
    });
    controller = TestBed.inject(HttpTestingController);
    const fixture = TestBed.createComponent(AdminLinkComponent);
    fixture.detectChanges();
    return fixture;
  }

  const link = (fixture: { nativeElement: unknown }) =>
    (fixture.nativeElement as HTMLElement).querySelector<HTMLAnchorElement>('a');

  afterEach(() => controller.verify());

  for (const role of ['ADMIN', 'MODERATOR']) {
    it(`shows the link to /admin/offers for ${role}`, () => {
      const fixture = setup('token');
      controller.expectOne(ME).flush(account(['USER', role]));
      fixture.detectChanges();

      expect(link(fixture)?.textContent?.trim()).toBe('Moderación');
      expect(link(fixture)?.getAttribute('href')).toBe('/admin/offers');
    });
  }

  for (const roles of [['USER'], ['USER', 'EMPLOYER']]) {
    it(`hides the link for ${roles.join(' + ')}`, () => {
      const fixture = setup('token');
      controller.expectOne(ME).flush(account(roles));
      fixture.detectChanges();

      expect(link(fixture)).toBeNull();
    });
  }

  it('hides the link and does not query the profile without a session', () => {
    const fixture = setup(null);
    fixture.detectChanges();

    controller.expectNone(ME);
    expect(link(fixture)).toBeNull();
  });

  it('hides the link when the profile cannot be loaded', () => {
    const fixture = setup('token');
    controller.expectOne(ME).flush(null, { status: 500, statusText: 'Error' });
    fixture.detectChanges();

    expect(link(fixture)).toBeNull();
  });
});
