import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { provideRouter } from '@angular/router';
import { apiOk } from '../../../../core/http/api-envelope.testing';
import { ApiFailure } from '../../../../core/http/api-failure';
import { PublicProfile } from '../../../../core/profiles/profiles-api.service';
import { ProfileSearchPageComponent } from './profile-search-page.component';

const profile = (name: string): PublicProfile => ({
  fullName: name, skills: 'Soldadura', experience: 'Cinco años', bio: 'Responsable',
  experienceRange: null, skillTypes: [], updatedAt: '2026-11-01T10:00:00Z',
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

  describe('label filters', () => {
    const root = (fixture: { nativeElement: unknown }) => fixture.nativeElement as HTMLElement;
    const selects = (fixture: { nativeElement: unknown }) => Array.from(root(fixture).querySelectorAll('app-multi-select'));
    const triggerOf = (select: Element) => select.querySelector('button.trigger') as HTMLButtonElement;
    const clearButtons = (fixture: { nativeElement: unknown }) =>
      Array.from(root(fixture).querySelectorAll('app-button button')).filter((b) => b.textContent?.includes('Limpiar filtros'));

    it('offers two separate selectors with the Spanish options and nothing checked', () => {
      const fixture = open();
      controller.expectOne(url).flush(page([profile('Carlos M.')]));
      fixture.detectChanges();

      const [ranges, skills] = selects(fixture);
      expect(selects(fixture).length).toBe(2);
      expect(ranges.textContent).toContain('Años de experiencia');
      expect(skills.textContent).toContain('Tipo de habilidad');
      triggerOf(ranges).click(); fixture.detectChanges();
      expect(Array.from(ranges.querySelectorAll('.option')).map((o) => o.textContent?.trim()))
        .toEqual(['Menos de 1 año', '1 a 3 años', '3 a 5 años', 'Más de 5 años']);
      triggerOf(skills).click(); fixture.detectChanges();
      expect(skills.querySelectorAll('.option').length).toBe(12);
      expect(skills.textContent).toContain('Sin habilidades destacadas');
      expect(root(fixture).querySelectorAll('input[type="checkbox"]:checked').length).toBe(0);
      expect(clearButtons(fixture).length).toBe(0);
    });

    it('asks for page 0 with the selected values when a selection changes, sending them together', () => {
      const fixture = open();
      controller.expectOne(url).flush(page([profile('Carlos M.')], 1, 3));
      fixture.detectChanges();
      const [ranges, skills] = selects(fixture);
      triggerOf(ranges).click(); fixture.detectChanges();

      (ranges.querySelectorAll('input[type="checkbox"]')[2] as HTMLInputElement).click();
      fixture.detectChanges();
      const first = controller.expectOne(url);
      expect(first.request.params.get('page')).toBe('0');
      expect(first.request.params.get('experienceRanges')).toBe('THREE_TO_FIVE');
      expect(first.request.params.has('skillTypes')).toBe(false);
      first.flush(page([profile('Ana T.')]));
      fixture.detectChanges();

      triggerOf(skills).click(); fixture.detectChanges();
      (skills.querySelectorAll('input[type="checkbox"]')[1] as HTMLInputElement).click();
      fixture.detectChanges();
      controller.expectOne(url).flush(page([]));
      fixture.detectChanges();
      (skills.querySelectorAll('input[type="checkbox"]')[7] as HTMLInputElement).click();
      fixture.detectChanges();
      const requests = controller.match(url);
      expect(requests.length).toBe(1);
      expect(requests[0].request.params.get('skillTypes')).toBe('CONSTRUCTION,BEAUTY');
      expect(requests[0].request.params.get('experienceRanges')).toBe('THREE_TO_FIVE');
      requests[0].flush(page([]));
    });

    it('disables the selectors while the request is in progress', () => {
      const fixture = open();
      fixture.detectChanges();

      expect(selects(fixture).every((select) => triggerOf(select).disabled)).toBe(true);
      controller.expectOne(url).flush(page([]));
      fixture.detectChanges();
      expect(selects(fixture).every((select) => !triggerOf(select).disabled)).toBe(true);
    });

    it('keeps the filters when changing page, order or text', () => {
      const fixture = open();
      controller.expectOne(url).flush(page([profile('Carlos M.')], 0, 3));
      const component = fixture.componentInstance;
      component.ranges = ['OVER_FIVE']; component.skills = ['SECURITY', 'EDUCATION'];

      component.search(1);
      const byPage = controller.expectOne(url);
      expect(byPage.request.params.get('page')).toBe('1');
      expect(byPage.request.params.get('experienceRanges')).toBe('OVER_FIVE');
      expect(byPage.request.params.get('skillTypes')).toBe('SECURITY,EDUCATION');
      byPage.flush(page([profile('Ana T.')], 1, 3));

      component.q = 'guardia'; component.sort = 'updatedAt,asc';
      component.search(0);
      const byText = controller.expectOne(url);
      expect(byText.request.params.get('q')).toBe('guardia');
      expect(byText.request.params.get('sort')).toBe('updatedAt,asc');
      expect(byText.request.params.get('skillTypes')).toBe('SECURITY,EDUCATION');
      byText.flush(page([]));
    });

    it('clears the filters, going to page 0 without label parameters and keeping the text and the order', () => {
      const fixture = open();
      controller.expectOne(url).flush(page([profile('Carlos M.')], 0, 3));
      const component = fixture.componentInstance;
      component.q = 'obra'; component.sort = 'updatedAt,asc';
      component.ranges = ['OVER_FIVE']; component.skills = ['CONSTRUCTION'];
      fixture.detectChanges();

      (clearButtons(fixture)[0] as HTMLButtonElement).click();

      const request = controller.expectOne(url);
      expect(request.request.params.get('page')).toBe('0');
      expect(request.request.params.has('experienceRanges')).toBe(false);
      expect(request.request.params.has('skillTypes')).toBe(false);
      expect(request.request.params.get('q')).toBe('obra');
      expect(request.request.params.get('sort')).toBe('updatedAt,asc');
      expect(component.hasFilters).toBe(false);
      request.flush(page([]));
    });

    it('shows the labels in Spanish on the card and nothing for the missing ones', () => {
      const fixture = open();
      controller.expectOne(url).flush(page([
        { ...profile('Carlos M.'), experienceRange: 'OVER_FIVE', skillTypes: ['CONSTRUCTION', 'NONE'] },
        profile('Ana T.'),
      ]));
      fixture.detectChanges();

      const cards = Array.from(root(fixture).querySelectorAll('app-card.profile'));
      expect(cards[0].querySelector('ul.labels')?.textContent).toContain('Más de 5 años');
      expect(cards[0].querySelector('ul.labels')?.textContent).toContain('Construcción y obras');
      expect(cards[0].querySelector('ul.labels')?.textContent).toContain('Sin habilidades destacadas');
      expect(cards[1].querySelector('ul.labels')).toBeNull();
    });

    it('says there are no workers with those filters and offers to clear them, without an error', () => {
      const fixture = open();
      controller.expectOne(url).flush(page([profile('Carlos M.')]));
      fixture.componentInstance.skills = ['EDUCATION'];
      fixture.componentInstance.search(0);
      controller.expectOne(url).flush(page([]));
      fixture.detectChanges();

      expect(root(fixture).textContent).toContain('No hay trabajadores con esos filtros');
      expect(clearButtons(fixture).length).toBeGreaterThan(0);
      expect(fixture.componentInstance.error()).toBeNull();
    });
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
