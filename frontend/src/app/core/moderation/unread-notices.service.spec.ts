import { signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { NavigationEnd, Router } from '@angular/router';
import { Subject } from 'rxjs';
import { SessionService } from '../auth/session.service';
import { apiError, apiOk } from '../http/api-envelope.testing';
import { UnreadNoticesService } from './unread-notices.service';

const COUNT = 'http://localhost:8080/api/notifications/mine/unread-count';

describe('UnreadNoticesService', () => {
  let token: ReturnType<typeof signal<string | null>>;
  let controller: HttpTestingController;
  let events: Subject<NavigationEnd>;

  function setup(initialToken: string | null) {
    token = signal<string | null>(initialToken);
    events = new Subject<NavigationEnd>();
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(), provideHttpClientTesting(),
        { provide: SessionService, useValue: { isAuthenticated: token } },
        { provide: Router, useValue: { events } },
      ],
    });
    controller = TestBed.inject(HttpTestingController);
    const service = TestBed.inject(UnreadNoticesService);
    TestBed.flushEffects();
    return service;
  }

  const navigate = (url: string) => events.next(new NavigationEnd(1, url, url));

  afterEach(() => controller.verify());

  it('is zero and asks for nothing without a session', () => {
    const service = setup(null);

    expect(service.count()).toBe(0);
    controller.expectNone(COUNT);
  });

  it('loads the unread count when there is a session', () => {
    const service = setup('token-a');

    controller.expectOne(COUNT).flush(apiOk({ count: 3 }));

    expect(service.count()).toBe(3);
  });

  it('goes back to zero when the session closes', () => {
    const service = setup('token-a');
    controller.expectOne(COUNT).flush(apiOk({ count: 3 }));

    token.set(null);
    TestBed.flushEffects();

    expect(service.count()).toBe(0);
    controller.expectNone(COUNT);
  });

  it('asks again when a different session starts', () => {
    const service = setup(null);

    token.set('token-b');
    TestBed.flushEffects();
    controller.expectOne(COUNT).flush(apiOk({ count: 1 }));

    expect(service.count()).toBe(1);
  });

  it('does not ask again when the token is renewed during the same session', () => {
    setup('token-a');
    controller.expectOne(COUNT).flush(apiOk({ count: 2 }));

    token.set('token-renewed');
    TestBed.flushEffects();

    controller.expectNone(COUNT);
  });

  it('refreshes when entering the home and the notices page, ignoring the query and fragment', () => {
    const service = setup('token-a');
    controller.expectOne(COUNT).flush(apiOk({ count: 1 }));

    navigate('/');
    controller.expectOne(COUNT).flush(apiOk({ count: 2 }));
    navigate('/notices?page=1');
    controller.expectOne(COUNT).flush(apiOk({ count: 4 }));

    expect(service.count()).toBe(4);
  });

  it('does not refresh when entering other pages or without a session', () => {
    setup('token-a');
    controller.expectOne(COUNT).flush(apiOk({ count: 1 }));

    navigate('/my-offers');
    navigate('/offers/12');
    token.set(null);
    TestBed.flushEffects();
    navigate('/');

    controller.expectNone(COUNT);
  });

  it('drops the answer of an older request when a newer one is made', () => {
    const service = setup('token-a');
    const first = controller.expectOne(COUNT);

    navigate('/');
    const second = controller.expectOne(COUNT);
    second.flush(apiOk({ count: 5 }));

    expect(first.cancelled).toBeTrue();
    expect(service.count()).toBe(5);
  });

  it('goes down by one when a notice is marked and never below zero', () => {
    const service = setup('token-a');
    controller.expectOne(COUNT).flush(apiOk({ count: 1 }));

    service.markedOne();
    expect(service.count()).toBe(0);
    service.markedOne();
    expect(service.count()).toBe(0);
  });

  it('goes to zero when all the notices are marked, without asking the server again', () => {
    const service = setup('token-a');
    controller.expectOne(COUNT).flush(apiOk({ count: 7 }));

    service.markedAll();

    expect(service.count()).toBe(0);
    controller.expectNone(COUNT);
  });

  it('stays at zero without raising an error when the count fails', () => {
    const service = setup('token-a');

    controller.expectOne(COUNT).flush(apiError('INTERNAL_ERROR', 'Error'), { status: 500, statusText: 'Server Error' });

    expect(service.count()).toBe(0);
  });
});
