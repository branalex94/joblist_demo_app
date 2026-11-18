import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { provideRouter } from '@angular/router';
import { apiOk } from '../../../../core/http/api-envelope.testing';
import { ApiFailure } from '../../../../core/http/api-failure';
import { PublicProfile } from '../../../../core/profiles/profiles-api.service';
import { ProfileSearchPageComponent } from './profile-search-page.component';

const profile = (name: string): PublicProfile => ({
  fullName: name, skills: 'Soldadura', experience: 'Cinco años', bio: 'Responsable', updatedAt: '2026-11-01T10:00:00Z',
});
const page = (content: PublicProfile[], number = 0, totalPages = 1) =>
  apiOk({ content, page: { size: 12, number, totalElements: content.length, totalPages } });

describe('ProfileSearchPageComponent', () => {
  let controller: HttpTestingController;
  const url = (r: { url: string }) => r.url === 'http://localhost:8080/api/profiles';

  beforeEach(() => {
    TestBed.configureTestingModule({
      imports: [ProfileSearchPageComponent],
      providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()],
    });
    controller = TestBed.inject(HttpTestingController);
  });

  afterEach(() => controller.verify());

  function open() {
    const fixture = TestBed.createComponent(ProfileSearchPageComponent);
    fixture.detectChanges();
    return fixture;
  }

  it('shows a loading state, then the cards with the shortened name, the notice and no contact', () => {
    const fixture = open();
    const first = controller.expectOne(url);
    expect(first.request.params.get('page')).toBe('0');
    expect(first.request.params.get('sort')).toBe('updatedAt,desc');
    expect(first.request.params.has('q')).toBe(false);
    fixture.detectChanges();
    const loading = (fixture.nativeElement as HTMLElement).querySelector('[role="status"]');
    expect(loading?.textContent).toContain('Buscando trabajadores');
    expect((fixture.nativeElement as HTMLElement).querySelector('form')?.getAttribute('aria-busy')).toBe('true');

    first.flush(page([profile('Carlos M.'), profile('Ana T.')]));
    fixture.detectChanges();

    const text = (fixture.nativeElement as HTMLElement).textContent ?? '';
    expect(text).toContain('Carlos M.');
    expect(text).toContain('Soldadura');
    expect(text).toContain('Cinco años');
    expect(text).toContain('Responsable');
    expect(text).toContain('únicamente cuando ella se postula');
    expect(text.toLowerCase()).not.toContain('whatsapp');
    expect(text.toLowerCase()).not.toContain('contactar');
    expect((fixture.nativeElement as HTMLElement).querySelectorAll('a[href^="tel:"], a[href*="wa.me"]').length).toBe(0);
    expect((fixture.nativeElement as HTMLElement).querySelector('[role="status"]')).toBeNull();
  });

  it('searches with the trimmed text from page 0 and treats a blank text as no text', () => {
    const fixture = open();
    controller.expectOne(url).flush(page([profile('Carlos M.')]));
    const component = fixture.componentInstance;

    component.q = '  cocina ';
    component.search(0);
    const withText = controller.expectOne(url);
    expect(withText.request.params.get('q')).toBe('cocina');
    withText.flush(page([]));

    component.q = '   ';
    component.search(0);
    const blank = controller.expectOne(url);
    expect(blank.request.params.has('q')).toBe(false);
    blank.flush(page([profile('Ana T.')]));
  });

  it('keeps the previous results while reloading', () => {
    const fixture = open();
    controller.expectOne(url).flush(page([profile('Carlos M.')]));
    fixture.componentInstance.search(0);
    fixture.detectChanges();

    expect((fixture.nativeElement as HTMLElement).textContent).toContain('Carlos M.');
    expect(fixture.componentInstance.loading()).toBe(true);
    controller.expectOne(url).flush(page([profile('Ana T.')]));
    fixture.detectChanges();
    expect((fixture.nativeElement as HTMLElement).textContent).toContain('Ana T.');
  });

  it('requests another page keeping the text and the order', () => {
    const fixture = open();
    controller.expectOne(url).flush(page([profile('Carlos M.')], 0, 3));
    const component = fixture.componentInstance;
    component.q = 'ventas';
    component.sort = 'updatedAt,asc';

    component.search(1);

    const next = controller.expectOne(url);
    expect(next.request.params.get('page')).toBe('1');
    expect(next.request.params.get('q')).toBe('ventas');
    expect(next.request.params.get('sort')).toBe('updatedAt,asc');
    next.flush(page([profile('Ana T.')], 1, 3));
  });

  it('shows a friendly message and no error when there are no matches', () => {
    const fixture = open();
    controller.expectOne(url).flush(page([]));
    fixture.detectChanges();

    expect((fixture.nativeElement as HTMLElement).textContent).toContain('No hay trabajadores que coincidan');
    expect(fixture.componentInstance.error()).toBeNull();
  });

  it('shows the error message, keeps the previous results and does not stay blocked', () => {
    const fixture = open();
    controller.expectOne(url).flush(page([profile('Carlos M.')]));
    fixture.componentInstance.search(0);

    controller.expectOne(url).error(new ProgressEvent('error'));
    fixture.detectChanges();

    expect(fixture.componentInstance.loading()).toBe(false);
    expect(fixture.componentInstance.error()).toBeTruthy();
    expect((fixture.nativeElement as HTMLElement).textContent).toContain('Carlos M.');
    expect(((fixture.nativeElement as HTMLElement).querySelector('input[name="q"]') as HTMLInputElement).disabled).toBe(false);
    expect(ApiFailure).toBeDefined();
  });
});
