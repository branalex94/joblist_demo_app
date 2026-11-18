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

  function failureOf(url: string, respond: (request: ReturnType<HttpTestingController['expectOne']>) => void): ApiFailure {
    let failure: unknown;
    http.get(url).subscribe({ error: (error: unknown) => failure = error });
    respond(controller.expectOne(url));
    expect(failure).toEqual(jasmine.any(ApiFailure));
    return failure as ApiFailure;
  }

  it('normalizes the error envelope with its code, msg, status and path', () => {
    const failure = failureOf('/api/offers', (request) => request.flush({
      data: null, code: 'ALREADY_APPLIED', msg: 'Ya te postulaste a esta oferta.', details: [],
      timestamp: '2026-11-14T10:00:00.000Z', path: '/api/applications',
    }, { status: 409, statusText: 'Conflict' }));

    expect(failure).toEqual(jasmine.objectContaining({
      message: 'Ya te postulaste a esta oferta.', status: 409, path: '/api/applications', code: 'ALREADY_APPLIED',
    }));
    expect(failure.details).toEqual([]);
  });

  it('exposes the per-field validation details from details[].msg', () => {
    const failure = failureOf('/api/auth/register', (request) => request.flush({
      data: null, code: 'VALIDATION_FAILED', msg: 'Hay datos inválidos en la solicitud.',
      path: '/api/auth/register', timestamp: '2026-11-14T10:00:00.000Z',
      details: [
        { field: 'phone', code: 'NOT_BLANK', msg: 'no debe estar vacío' },
        { field: 'password', code: 'SIZE', msg: 'tamaño inválido' },
        { nonsense: true },
      ],
    }, { status: 400, statusText: 'Bad Request' }));

    expect(failure.code).toBe('VALIDATION_FAILED');
    expect(failure.details).toEqual([
      { field: 'phone', code: 'NOT_BLANK', message: 'no debe estar vacío' },
      { field: 'password', code: 'SIZE', message: 'tamaño inválido' },
    ]);
    expect(failure.fieldMessage('password')).toBe('tamaño inválido');
    expect(failure.fieldMessage('other')).toBeUndefined();
  });

  it('ignores the old flat shape: a body with message but no msg falls back to the generic message', () => {
    const failure = failureOf('/api/offers', (request) => request.flush(
      { status: 409, code: 'ALREADY_APPLIED', message: 'texto antiguo' }, { status: 409, statusText: 'Conflict' },
    ));

    expect(failure.message).toBe('Ocurrió un error al procesar la solicitud.');
    expect(failure.code).toBe('ALREADY_APPLIED');
  });

  it('keeps a generic message and no code when the body has no recognizable shape', () => {
    const failure = failureOf('/api/offers', (request) => request.flush(
      { status: 502 }, { status: 502, statusText: 'Bad Gateway' },
    ));

    expect(failure.message).toBe('Ocurrió un error al procesar la solicitud.');
    expect(failure.code).toBeUndefined();
    expect(failure.status).toBe(502);
    expect(failure.path).toBe('/api/offers');
    expect(failure.details).toEqual([]);
  });

  it('falls back to the generic message when the body is an HTML page', () => {
    const failure = failureOf('/api/offers', (request) => request.flush(
      '<html><body>502 Bad Gateway</body></html>', { status: 502, statusText: 'Bad Gateway' },
    ));

    expect(failure.message).toBe('Ocurrió un error al procesar la solicitud.');
    expect(failure.code).toBeUndefined();
  });

  it('keeps the network message for status 0', () => {
    const failure = failureOf('/api/offers', (request) => request.error(new ProgressEvent('error')));

    expect(failure.status).toBe(0);
    expect(failure.message).toBe('No fue posible conectar con el servidor.');
    expect(failure.code).toBeUndefined();
  });
});
