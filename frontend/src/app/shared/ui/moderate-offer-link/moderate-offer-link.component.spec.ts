import { Component, signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { provideRouter } from '@angular/router';
import { apiError, apiOk } from '../../../core/http/api-envelope.testing';
import { SessionService } from '../../../core/auth/session.service';
import { ModerateOfferLinkComponent } from './moderate-offer-link.component';

const ME = 'http://localhost:8080/api/me';
const account = (roles: string[]) => apiOk({
  id: 1, fullName: 'Ana Torres', phone: '+573001234567', phoneVerified: true, status: 'ACTIVE', roles,
});

@Component({
  standalone: true,
  imports: [ModerateOfferLinkComponent],
  template: '<app-moderate-offer-link [offerId]="7" />',
})
class HostComponent {}

describe('ModerateOfferLinkComponent', () => {
  let controller: HttpTestingController;

  function setup(token: string | null) {
    TestBed.configureTestingModule({
      imports: [HostComponent],
      providers: [
        provideRouter([]), provideHttpClient(), provideHttpClientTesting(),
        { provide: SessionService, useValue: { isAuthenticated: signal(token) } },
      ],
    });
    controller = TestBed.inject(HttpTestingController);
    const fixture = TestBed.createComponent(HostComponent);
    fixture.detectChanges();
    return fixture;
  }

  const link = (fixture: ReturnType<typeof setup>) => fixture.nativeElement.querySelector('a');

  afterEach(() => controller.verify());

  it('shows the link to a moderator and opens that offer under the active filter', () => {
    const fixture = setup('token');
    controller.expectOne(ME).flush(account(['USER', 'MODERATOR']));
    fixture.detectChanges();

    expect(link(fixture).textContent.trim()).toBe('Moderar');
    expect(link(fixture).getAttribute('href')).toBe('/admin/offers?status=ACTIVE&offerId=7');
  });

  it('shows the link to an administrator', () => {
    const fixture = setup('token');
    controller.expectOne(ME).flush(account(['USER', 'ADMIN']));
    fixture.detectChanges();

    expect(link(fixture)).not.toBeNull();
  });

  it('never shows the link to an ordinary account, even a verified company', () => {
    const fixture = setup('token');
    controller.expectOne(ME).flush(account(['USER', 'EMPLOYER']));
    fixture.detectChanges();

    expect(link(fixture)).toBeNull();
  });

  it('does not ask for the profile nor show the link to a visitor', () => {
    const fixture = setup(null);

    controller.expectNone(ME);
    expect(link(fixture)).toBeNull();
  });

  it('hides the link when the profile cannot be read', () => {
    const fixture = setup('token');
    controller.expectOne(ME).flush(apiError('UNAUTHENTICATED', 'Sesión no válida.'), { status: 401, statusText: 'Unauthorized' });
    fixture.detectChanges();

    expect(link(fixture)).toBeNull();
  });
});
