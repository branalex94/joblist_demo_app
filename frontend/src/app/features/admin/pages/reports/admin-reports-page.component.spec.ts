import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { provideRouter } from '@angular/router';
import { apiOk, apiPage } from '../../../../core/http/api-envelope.testing';
import { AdminReport } from '../../../../core/admin/admin-api.service';
import { AdminReportsPageComponent } from './admin-reports-page.component';

const report = (id: number): AdminReport => ({
  id, targetType: 'OFFER', targetId: 9, category: 'SPAM', explanation: null, status: 'OPEN', createdAt: '2026-11-18T10:00:00Z',
});

describe('AdminReportsPageComponent', () => {
  let controller: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      imports: [AdminReportsPageComponent],
      providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()],
    });
    controller = TestBed.inject(HttpTestingController);
  });

  afterEach(() => controller.verify());

  it('removes a resolved report from the open list using the returned report', () => {
    const fixture = TestBed.createComponent(AdminReportsPageComponent);
    const page = fixture.componentInstance;
    fixture.detectChanges();
    controller.expectOne((r) => r.url === 'http://localhost:8080/api/admin/reports').flush(apiPage([report(1), report(2)]));

    page.reason.set('Confirmado');
    page.resolve(report(1), 'RESOLVE');
    const resolution = controller.expectOne('http://localhost:8080/api/admin/reports/1/resolution');
    expect(resolution.request.body).toEqual({ decision: 'RESOLVE', reason: 'Confirmado' });
    resolution.flush(apiOk({ ...report(1), status: 'RESOLVED' }));

    expect(page.reports().map((item) => item.id)).toEqual([2]);
    expect(page.message()).toBe('Reporte actualizado.');
  });
});
