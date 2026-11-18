import { TestBed } from '@angular/core/testing';
import { HttpParams, provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ApiHttpService } from './api-http.service';
import { ApiResponse } from './api-response.model';
import { Page } from '../models/page.model';

function envelope<T>(data: T, path = '/x'): ApiResponse<T> {
  return { data, code: 'OK', msg: 'Operación exitosa.', details: [], timestamp: '2026-11-18T15:00:00.000Z', path };
}

function page<T>(content: T[], number: number, totalPages: number, totalElements: number): ApiResponse<Page<T>> {
  return envelope({ content, page: { size: 100, number, totalElements, totalPages } });
}

describe('ApiHttpService', () => {
  let service: ApiHttpService;
  let controller: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({ providers: [provideHttpClient(), provideHttpClientTesting()] });
    service = TestBed.inject(ApiHttpService);
    controller = TestBed.inject(HttpTestingController);
  });

  afterEach(() => controller.verify());

  it('delivers only data for get', () => {
    let result: unknown;
    service.get<{ id: number }>('/offers/7').subscribe((value) => result = value);

    controller.expectOne((request) => request.url.endsWith('/offers/7')).flush(envelope({ id: 7 }));

    expect(result).toEqual({ id: 7 });
  });

  it('delivers data for post, put and patch', () => {
    const results: unknown[] = [];
    service.post<{ id: number }, object>('/offers', {}).subscribe((value) => results.push(value));
    service.put<{ id: number }, object>('/profiles/me', {}).subscribe((value) => results.push(value));
    service.patch<{ id: number }, object>('/offers/1', {}).subscribe((value) => results.push(value));

    controller.expectOne((request) => request.method === 'POST').flush(envelope({ id: 1 }), { status: 201, statusText: 'Created' });
    controller.expectOne((request) => request.method === 'PUT').flush(envelope({ id: 2 }));
    controller.expectOne((request) => request.method === 'PATCH').flush(envelope({ id: 3 }));

    expect(results).toEqual([{ id: 1 }, { id: 2 }, { id: 3 }]);
  });

  it('delivers null for an action without a result', () => {
    let result: unknown = 'sin respuesta';
    service.post<null, object>('/auth/logout', {}).subscribe((value) => result = value);

    controller.expectOne((request) => request.url.endsWith('/auth/logout')).flush(envelope(null));

    expect(result).toBeNull();
  });

  it('delivers the page as it comes in data', () => {
    let result: Page<string> | undefined;
    service.get<Page<string>>('/offers').subscribe((value) => result = value);

    controller.expectOne((request) => request.url.endsWith('/offers')).flush(page(['a', 'b'], 0, 1, 2));

    expect(result?.content).toEqual(['a', 'b']);
    expect(result?.page.totalElements).toBe(2);
  });

  describe('getAllPages', () => {
    function pageRequest(number: number) {
      return controller.expectOne((request) => request.url.endsWith('/applications/mine')
        && request.params.get('page') === String(number) && request.params.get('size') === '100');
    }

    it('gathers every page, 100 at a time, until the last one', () => {
      let result: string[] | undefined;
      service.getAllPages<string>('/applications/mine').subscribe((value) => result = value);

      pageRequest(0).flush(page(['a', 'b'], 0, 3, 5));
      pageRequest(1).flush(page(['c', 'd'], 1, 3, 5));
      pageRequest(2).flush(page(['e'], 2, 3, 5));

      expect(result).toEqual(['a', 'b', 'c', 'd', 'e']);
    });

    it('stops after a single request when everything fits in the first page', () => {
      let result: string[] | undefined;
      service.getAllPages<string>('/applications/mine').subscribe((value) => result = value);

      pageRequest(0).flush(page(['a'], 0, 1, 1));

      expect(result).toEqual(['a']);
    });

    it('returns an empty list for an empty collection', () => {
      let result: string[] | undefined;
      service.getAllPages<string>('/applications/mine').subscribe((value) => result = value);

      pageRequest(0).flush(page([], 0, 0, 0));

      expect(result).toEqual([]);
    });

    it('respects the page limit', () => {
      let result: string[] | undefined;
      service.getAllPages<string>('/applications/mine', new HttpParams(), 2).subscribe((value) => result = value);

      pageRequest(0).flush(page(['a'], 0, 9, 9));
      pageRequest(1).flush(page(['b'], 1, 9, 9));

      expect(result).toEqual(['a', 'b']);
    });

    it('keeps the caller filters on every page', () => {
      let result: string[] | undefined;
      service.getAllPages<string>('/applications/mine', new HttpParams().set('status', 'OPEN')).subscribe((value) => result = value);

      controller.expectOne((request) => request.params.get('status') === 'OPEN' && request.params.get('page') === '0')
        .flush(page(['a'], 0, 2, 2));
      controller.expectOne((request) => request.params.get('status') === 'OPEN' && request.params.get('page') === '1')
        .flush(page(['b'], 1, 2, 2));

      expect(result).toEqual(['a', 'b']);
    });
  });
});
