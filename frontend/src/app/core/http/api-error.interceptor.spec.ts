import { TestBed } from '@angular/core/testing';
import { HttpClient, provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { apiErrorInterceptor } from './api-error.interceptor';
import { ApiFailure } from './api-failure';

describe('apiErrorInterceptor', () => {
  let http: HttpClient;
  let controller: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(withInterceptors([apiErrorInterceptor])),
        provideHttpClientTesting(),
      ],
    });
    http = TestBed.inject(HttpClient);
    controller = TestBed.inject(HttpTestingController);
  });

  afterEach(() => controller.verify());

  it('normalizes API errors without losing their message, status, or path', () => {
    let failure: unknown;
    http.get('/api/offers').subscribe({ error: (error: unknown) => failure = error });

    controller.expectOne('/api/offers').flush(
      { message: 'No tienes permiso', path: '/api/offers' },
      { status: 403, statusText: 'Forbidden' },
    );

    expect(failure).toEqual(jasmine.any(ApiFailure));
    expect(failure).toEqual(jasmine.objectContaining({
      message: 'No tienes permiso', status: 403, path: '/api/offers',
    }));
  });
});
