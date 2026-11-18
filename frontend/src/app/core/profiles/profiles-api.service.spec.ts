import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { apiOk } from '../http/api-envelope.testing';
import { Page } from '../models/page.model';
import { ProfilesApiService, PublicProfile } from './profiles-api.service';

describe('ProfilesApiService', () => {
  let service: ProfilesApiService;
  let controller: HttpTestingController;
  const url = (r: { url: string }) => r.url === 'http://localhost:8080/api/profiles';

  beforeEach(() => {
    TestBed.configureTestingModule({ providers: [provideHttpClient(), provideHttpClientTesting()] });
    service = TestBed.inject(ProfilesApiService);
    controller = TestBed.inject(HttpTestingController);
  });

  afterEach(() => controller.verify());

  it('does not send q when it is empty or blank and unwraps the page', () => {
    let result: Page<PublicProfile> | undefined;
    service.search({ q: '   ' }).subscribe((value) => result = value);

    const request = controller.expectOne(url);
    expect(request.request.params.has('q')).toBe(false);
    expect(request.request.params.get('page')).toBe('0');
    expect(request.request.params.get('size')).toBe('12');
    expect(request.request.params.has('sort')).toBe(false);
    request.flush(apiOk({
      content: [{ fullName: 'Carlos M.' } as PublicProfile],
      page: { size: 12, number: 0, totalElements: 1, totalPages: 1 },
    }));

    expect(result?.content[0].fullName).toBe('Carlos M.');
    expect(result?.page.totalPages).toBe(1);
  });

  it('sends the trimmed text, the page and the requested order', () => {
    service.search({ q: ' soldador ', page: 2, sort: 'updatedAt,asc' }).subscribe();

    const request = controller.expectOne(url);
    expect(request.request.params.get('q')).toBe('soldador');
    expect(request.request.params.get('page')).toBe('2');
    expect(request.request.params.get('sort')).toBe('updatedAt,asc');
    request.flush(apiOk({ content: [], page: { size: 12, number: 2, totalElements: 0, totalPages: 0 } }));
  });
});
