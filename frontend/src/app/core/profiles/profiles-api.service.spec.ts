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

  it('returns the own profile, or null when the person has none yet', () => {
    const results: unknown[] = [];
    service.own().subscribe((value) => results.push(value));
    controller.expectOne('http://localhost:8080/api/profiles/me').flush(apiOk(null));
    service.own().subscribe((value) => results.push(value));
    controller.expectOne('http://localhost:8080/api/profiles/me').flush(apiOk({ fullName: 'Ana', available: true, publiclyVisible: false }));

    expect(results[0]).toBeNull();
    expect((results[1] as { publiclyVisible: boolean }).publiclyVisible).toBe(false);
  });

  it('does not send the label filters when they are missing or empty', () => {
    service.search({ experienceRanges: [], skillTypes: [] }).subscribe();

    const request = controller.expectOne(url);
    expect(request.request.params.has('experienceRanges')).toBe(false);
    expect(request.request.params.has('skillTypes')).toBe(false);
    request.flush(apiOk({ content: [], page: { size: 12, number: 0, totalElements: 0, totalPages: 0 } }));
  });

  it('sends one value as is', () => {
    service.search({ experienceRanges: ['OVER_FIVE'], skillTypes: ['BEAUTY'] }).subscribe();

    const request = controller.expectOne(url);
    expect(request.request.params.get('experienceRanges')).toBe('OVER_FIVE');
    expect(request.request.params.get('skillTypes')).toBe('BEAUTY');
    request.flush(apiOk({ content: [], page: { size: 12, number: 0, totalElements: 0, totalPages: 0 } }));
  });

  it('sends several values in a single comma separated parameter', () => {
    service.search({ experienceRanges: ['THREE_TO_FIVE', 'OVER_FIVE'], skillTypes: ['FOOD_KITCHEN', 'BEAUTY'] }).subscribe();

    const request = controller.expectOne(url);
    expect(request.request.params.getAll('experienceRanges')).toEqual(['THREE_TO_FIVE,OVER_FIVE']);
    expect(request.request.params.getAll('skillTypes')).toEqual(['FOOD_KITCHEN,BEAUTY']);
    request.flush(apiOk({ content: [], page: { size: 12, number: 0, totalElements: 0, totalPages: 0 } }));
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
