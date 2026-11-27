import { signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { SessionService } from '../auth/session.service';
import { apiError, apiOk } from '../http/api-envelope.testing';
import { ReporterAccountService } from './reporter-account.service';

const ME = 'http://localhost:8080/api/me';
const profile = (overrides: object = {}) => apiOk({
  id: 42, fullName: 'Ana Torres', phone: '+573001234567', phoneVerified: true, status: 'ACTIVE', roles: ['USER'],
  ...overrides,
});

describe('ReporterAccountService', () => {
  let token: ReturnType<typeof signal<string | null>>;
  let controller: HttpTestingController;

  function setup(initialToken: string | null) {
    token = signal<string | null>(initialToken);
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(), provideHttpClientTesting(),
        { provide: SessionService, useValue: { isAuthenticated: token } },
      ],
    });
    controller = TestBed.inject(HttpTestingController);
    const service = TestBed.inject(ReporterAccountService);
    TestBed.flushEffects();
    return service;
  }

  afterEach(() => controller.verify());

  it('is a guest without a session and does not ask for the account', () => {
    const service = setup(null);

    expect(service.state()).toBe('guest');
    expect(service.accountId()).toBeNull();
  });

  it('is verified, with its account id, for an active account with a verified phone', () => {
    const service = setup('token-a');
    expect(service.state()).toBe('loading');

    controller.expectOne(ME).flush(profile());

    expect(service.state()).toBe('verified');
    expect(service.accountId()).toBe(42);
  });

  it('is unverified when the phone is not verified or the account is not active', () => {
    const service = setup('token-a');
    controller.expectOne(ME).flush(profile({ phoneVerified: false, status: 'PENDING_VERIFICATION' }));
    expect(service.state()).toBe('unverified');

    token.set(null);
    TestBed.flushEffects();
    token.set('token-b');
    TestBed.flushEffects();
    controller.expectOne(ME).flush(profile({ status: 'SUSPENDED' }));
    expect(service.state()).toBe('unverified');
  });

  it('asks for the account once however many consumers read it, and not again when the token is renewed', () => {
    const service = setup('token-a');
    controller.expectOne(ME).flush(profile());

    const readers = [service.state(), service.state(), service.state()];
    token.set('token-renewed');
    TestBed.flushEffects();

    expect(readers).toEqual(['verified', 'verified', 'verified']);
    controller.expectNone(ME);
    expect(service.state()).toBe('verified');
  });

  it('goes back to guest on logout and asks again for the next session', () => {
    const service = setup('token-a');
    controller.expectOne(ME).flush(profile());

    token.set(null);
    TestBed.flushEffects();
    expect(service.state()).toBe('guest');
    expect(service.accountId()).toBeNull();

    token.set('token-b');
    TestBed.flushEffects();
    expect(service.state()).toBe('loading');
    controller.expectOne(ME).flush(profile({ id: 77 }));
    expect(service.accountId()).toBe(77);
  });

  it('is unavailable when the account cannot be read, so the action is not offered', () => {
    const service = setup('token-a');

    controller.expectOne(ME).flush(apiError('INTERNAL_ERROR', 'Error'), { status: 500, statusText: 'Server Error' });

    expect(service.state()).toBe('unavailable');
    expect(service.accountId()).toBeNull();
    expect(service.isEmployer()).toBeFalse();
  });

  it('knows the account is an employer only when the roles of the account include EMPLOYER', () => {
    const service = setup('token-a');
    expect(service.isEmployer()).toBeFalse();

    controller.expectOne(ME).flush(profile({ roles: ['USER', 'EMPLOYER'] }));

    expect(service.isEmployer()).toBeTrue();
  });

  it('is not an employer with only the user role or with administrative roles without EMPLOYER', () => {
    const service = setup('token-a');
    controller.expectOne(ME).flush(profile({ roles: ['USER'] }));
    expect(service.isEmployer()).toBeFalse();

    token.set(null);
    TestBed.flushEffects();
    token.set('token-b');
    TestBed.flushEffects();
    controller.expectOne(ME).flush(profile({ roles: ['ADMIN', 'MODERATOR'] }));
    expect(service.isEmployer()).toBeFalse();
  });

  it('is not an employer without a session and forgets the role when the session ends', () => {
    const service = setup('token-a');
    controller.expectOne(ME).flush(profile({ roles: ['EMPLOYER'] }));
    expect(service.isEmployer()).toBeTrue();

    token.set(null);
    TestBed.flushEffects();

    expect(service.isEmployer()).toBeFalse();
  });
});
