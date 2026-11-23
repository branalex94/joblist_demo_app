import { TestBed } from '@angular/core/testing';
import { provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ApiFailure } from '../http/api-failure';
import { apiError, apiOk } from '../http/api-envelope.testing';
import { apiErrorInterceptor } from '../http/api-error.interceptor';
import { ReportResponse, ReportsApiService } from './reports-api.service';

const URL = 'http://localhost:8080/api/reports';
const CREATED: ReportResponse = {
  id: 5, targetType: 'OFFER', targetId: 7, category: 'SCAM', status: 'OPEN', createdAt: '2026-11-23T10:00:00Z',
};

describe('ReportsApiService', () => {
  let service: ReportsApiService;
  let controller: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(withInterceptors([apiErrorInterceptor])), provideHttpClientTesting()],
    });
    service = TestBed.inject(ReportsApiService);
    controller = TestBed.inject(HttpTestingController);
  });

  afterEach(() => controller.verify());

  it('posts the report and returns the created one unwrapped from the envelope', () => {
    let result: ReportResponse | undefined;
    service.create({ targetType: 'OFFER', targetId: 7, category: 'SCAM', explanation: 'Piden dinero' })
      .subscribe((value) => result = value);

    const request = controller.expectOne(URL);
    expect(request.request.method).toBe('POST');
    expect(request.request.body).toEqual({
      targetType: 'OFFER', targetId: 7, category: 'SCAM', explanation: 'Piden dinero',
    });
    request.flush(apiOk(CREATED), { status: 201, statusText: 'Created' });

    expect(result).toEqual(CREATED);
  });

  it('trims the explanation and omits it when it is empty or blank', () => {
    service.create({ targetType: 'USER', targetId: 9, category: 'HARASSMENT', explanation: '  Insiste  ' }).subscribe();
    const trimmed = controller.expectOne(URL);
    expect(trimmed.request.body.explanation).toBe('Insiste');
    trimmed.flush(apiOk(CREATED), { status: 201, statusText: 'Created' });

    service.create({ targetType: 'USER', targetId: 9, category: 'HARASSMENT', explanation: '   ' }).subscribe();
    const blank = controller.expectOne(URL);
    expect(blank.request.body).toEqual({ targetType: 'USER', targetId: 9, category: 'HARASSMENT' });
    blank.flush(apiOk(CREATED), { status: 201, statusText: 'Created' });
  });

  it('fails with the stable code and the field details of the server', () => {
    let failure: unknown;
    service.create({ targetType: 'OFFER', targetId: 7, category: 'OTHER' }).subscribe({ error: (value) => failure = value });

    controller.expectOne(URL).flush(
      apiError('REPORT_EXPLANATION_REQUIRED', 'Explica el motivo.', [
        { field: 'explanation', code: 'REPORT_EXPLANATION_REQUIRED', msg: 'Explica el motivo.' },
      ]),
      { status: 400, statusText: 'Bad Request' },
    );

    expect(failure).toBeInstanceOf(ApiFailure);
    expect((failure as ApiFailure).code).toBe('REPORT_EXPLANATION_REQUIRED');
    expect((failure as ApiFailure).fieldMessage('explanation')).toBe('Explica el motivo.');
  });
});
