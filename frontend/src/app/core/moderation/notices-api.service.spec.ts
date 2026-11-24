import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { apiOk } from '../http/api-envelope.testing';
import { Page } from '../models/page.model';
import { ModerationNotice, NoticesApiService } from './notices-api.service';

const BASE = 'http://localhost:8080/api/notifications';
const NOTICE: ModerationNotice = {
  id: 1, targetType: 'OFFER', targetId: 7, action: 'HIDE', reason: 'Spam', createdAt: '2026-11-20T10:00:00Z', readAt: null,
};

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

    const request = controller.expectOne((r) => r.url === `${BASE}/mine`);
    expect(request.request.params.get('page')).toBe('0');
    expect(request.request.params.get('size')).toBe('5');
    request.flush(apiOk({
      content: [NOTICE],
      page: { size: 5, number: 0, totalElements: 1, totalPages: 1 },
    }));

    expect(result?.content[0].reason).toBe('Spam');
    expect(result?.page.totalElements).toBe(1);
  });

  it('asks for the requested page', () => {
    service.mine(10, 2).subscribe();

    const request = controller.expectOne((r) => r.url === `${BASE}/mine`);
    expect(request.request.params.get('page')).toBe('2');
    expect(request.request.params.get('size')).toBe('10');
    request.flush(apiOk({ content: [], page: { size: 10, number: 2, totalElements: 20, totalPages: 2 } }));
  });

  it('reads the unread count from its own endpoint', () => {
    let result: { count: number } | undefined;
    service.unreadCount().subscribe((value) => result = value);

    const request = controller.expectOne(`${BASE}/mine/unread-count`);
    expect(request.request.method).toBe('GET');
    request.flush(apiOk({ count: 3 }));

    expect(result?.count).toBe(3);
  });

  it('marks one notice as read with a PATCH and returns the notice', () => {
    let result: ModerationNotice | undefined;
    service.markRead(1).subscribe((value) => result = value);

    const request = controller.expectOne(`${BASE}/1/read`);
    expect(request.request.method).toBe('PATCH');
    request.flush(apiOk({ ...NOTICE, readAt: '2026-11-21T12:00:00Z' }));

    expect(result?.readAt).toBe('2026-11-21T12:00:00Z');
  });

  it('marks all notices as read and receives null data', () => {
    let result: null | undefined;
    let completed = false;
    service.markAllRead().subscribe({ next: (value) => result = value, complete: () => completed = true });

    const request = controller.expectOne(`${BASE}/mine/read`);
    expect(request.request.method).toBe('PATCH');
    request.flush(apiOk(null));

    expect(result).toBeNull();
    expect(completed).toBeTrue();
  });
});
