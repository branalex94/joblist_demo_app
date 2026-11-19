import { signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { provideRouter } from '@angular/router';
import { apiOk } from '../../../../core/http/api-envelope.testing';
import { SessionService } from '../../../../core/auth/session.service';
import { OffersPageComponent } from './offers-page.component';

function open(token: string | null, roles: string[]) {
  TestBed.configureTestingModule({
    imports: [OffersPageComponent],
    providers: [
      provideRouter([]), provideHttpClient(), provideHttpClientTesting(),
      { provide: SessionService, useValue: { isAuthenticated: signal(token) } },
    ],
  });
  const controller = TestBed.inject(HttpTestingController);
  const fixture = TestBed.createComponent(OffersPageComponent);
  fixture.detectChanges();
  for (const call of controller.match(() => true)) {
    if (call.request.url.endsWith('/api/me')) {
      call.flush(apiOk({ id: 1, fullName: 'Ana', phone: '+573001234567', phoneVerified: true, status: 'ACTIVE', roles }));
    } else {
      call.flush(null, { status: 500, statusText: 'ignored' });
    }
  }
  fixture.detectChanges();
  return fixture.nativeElement as HTMLElement;
}

describe('OffersPageComponent header', () => {
  it('shows the Moderación link to an administrator', () => {
    const header = open('token', ['USER', 'ADMIN']).querySelector('header');

    expect(header?.querySelector('a[href="/admin/offers"]')?.textContent?.trim()).toBe('Moderación');
  });

  it('does not show the Moderación link to a regular user or without a session', () => {
    expect(open('token', ['USER']).querySelector('a[href="/admin/offers"]')).toBeNull();
    TestBed.resetTestingModule();
    expect(open(null, []).querySelector('a[href="/admin/offers"]')).toBeNull();
  });
});
