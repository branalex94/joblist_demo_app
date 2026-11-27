import { signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { apiError, apiOk } from '../http/api-envelope.testing';
import { AccountRolesService } from './account-roles.service';
import { SessionService } from './session.service';

const ME = 'http://localhost:8080/api/me';
const profile = (roles: string[], id = 42) => apiOk({
  id, fullName: 'Ana Torres', phone: '+573001234567', phoneVerified: true, status: 'ACTIVE', roles,
});

describe('AccountRolesService', () => {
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
    const service = TestBed.inject(AccountRolesService);
    TestBed.flushEffects();
    return service;
  }

  afterEach(() => controller.verify());

  it('does not ask for the account without a session, and has no roles', () => {
    const service = setup(null);

    controller.expectNone(ME);
    expect(service.roles()).toEqual([]);
    expect(service.state()).toBe('ready');
  });

  it('goes from loading to ready with the roles of GET /me', () => {
    const service = setup('token-a');
    expect(service.state()).toBe('loading');
    expect(service.roles()).toEqual([]);

    controller.expectOne(ME).flush(profile(['USER', 'EMPLOYER']));

    expect(service.state()).toBe('ready');
    expect(service.roles()).toEqual(['USER', 'EMPLOYER']);
  });

  it('is unavailable, with no roles, when the account cannot be read', () => {
    const service = setup('token-a');

    controller.expectOne(ME).flush(apiError('INTERNAL_ERROR', 'Error'), { status: 500, statusText: 'Server Error' });

    expect(service.state()).toBe('unavailable');
    expect(service.roles()).toEqual([]);
  });

  it('asks once per session: renewing the token does not ask again', () => {
    const service = setup('token-a');
    controller.expectOne(ME).flush(profile(['USER']));

    token.set('token-renewed');
    TestBed.flushEffects();

    controller.expectNone(ME);
    expect(service.state()).toBe('ready');
    expect(service.roles()).toEqual(['USER']);
  });

  it('forgets the roles on logout and asks again for the next session without inheriting them', () => {
    const service = setup('token-a');
    controller.expectOne(ME).flush(profile(['USER', 'MODERATOR']));

    token.set(null);
    TestBed.flushEffects();
    expect(service.roles()).toEqual([]);
    expect(service.state()).toBe('ready');

    token.set('token-b');
    TestBed.flushEffects();
    expect(service.state()).toBe('loading');
    expect(service.roles()).toEqual([]);
    controller.expectOne(ME).flush(profile(['USER', 'EMPLOYER'], 77));
    expect(service.roles()).toEqual(['USER', 'EMPLOYER']);
  });

  it('discards a late answer of the previous session', () => {
    const service = setup('token-a');
    const late = controller.expectOne(ME);

    token.set(null);
    TestBed.flushEffects();
    token.set('token-b');
    TestBed.flushEffects();
    expect(late.cancelled).toBeTrue();
    controller.expectOne(ME).flush(profile(['USER'], 2));

    expect(service.roles()).toEqual(['USER']);
  });

  it('keeps the roles of the second session when the first answer would have arrived later', () => {
    const service = setup('token-a');
    const first = controller.expectOne(ME);

    token.set('token-b');
    TestBed.flushEffects();
    token.set(null);
    TestBed.flushEffects();
    token.set('token-c');
    TestBed.flushEffects();
    const last = controller.match(ME).filter((request) => !request.cancelled);
    expect(first.cancelled).toBeTrue();
    expect(last.length).toBe(1);
    last[0].flush(profile(['ADMIN']));

    expect(service.roles()).toEqual(['ADMIN']);
  });
});
