import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { apiOk } from '../http/api-envelope.testing';
import { Page } from '../models/page.model';
import { ModerationNotice, NoticesApiService } from './notices-api.service';

describe('NoticesApiService', () => {
  let service: NoticesApiService;
  let controller: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({ providers: [provideHttpClient(), provideHttpClientTesting()] });
    service = TestBed.inject(NoticesApiService);
    controller = TestBed.inject(HttpTestingController);
  });

  afterEach(() => controller.verify());

  it('asks for the most recent notices with the page size and returns the page', () => {
    let result: Page<ModerationNotice> | undefined;
    service.mine(5).subscribe((value) => result = value);

    const request = controller.expectOne((r) => r.url === 'http://localhost:8080/api/notifications/mine');
    expect(request.request.params.get('page')).toBe('0');
    expect(request.request.params.get('size')).toBe('5');
    request.flush(apiOk({
      content: [{ id: 1, targetType: 'OFFER', targetId: 7, action: 'HIDE', reason: 'Spam', createdAt: '2026-11-20T10:00:00Z', readAt: null }],
      page: { size: 5, number: 0, totalElements: 1, totalPages: 1 },
    }));

    expect(result?.content[0].reason).toBe('Spam');
    expect(result?.page.totalElements).toBe(1);
  });
});
