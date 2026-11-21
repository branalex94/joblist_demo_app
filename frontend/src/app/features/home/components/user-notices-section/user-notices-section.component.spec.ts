import { TestBed } from '@angular/core/testing';
import { provideHttpClient, withInterceptors } from '@angular/common/http';
import { apiErrorInterceptor } from '../../../../core/http/api-error.interceptor';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { apiError, apiOk } from '../../../../core/http/api-envelope.testing';
import { UserNoticesSectionComponent } from './user-notices-section.component';

const URL = 'http://localhost:8080/api/notifications/mine';
const notice = (id: number, reason: string | null, readAt: string | null = null) =>
  ({ id, targetType: 'OFFER', targetId: 7, action: 'HIDE', reason, createdAt: '2026-11-20T10:00:00Z', readAt });
const page = (content: object[]) => apiOk({ content, page: { size: 5, number: 0, totalElements: content.length, totalPages: 1 } });

describe('UserNoticesSectionComponent', () => {
  let controller: HttpTestingController;

  function setup() {
    TestBed.configureTestingModule({
      imports: [UserNoticesSectionComponent],
      providers: [provideHttpClient(withInterceptors([apiErrorInterceptor])), provideHttpClientTesting()],
    });
    controller = TestBed.inject(HttpTestingController);
    const fixture = TestBed.createComponent(UserNoticesSectionComponent);
    fixture.detectChanges();
    return fixture;
  }
  const element = (fixture: { nativeElement: unknown }) => fixture.nativeElement as HTMLElement;

  afterEach(() => controller.verify());

  it('shows a contextual loading state with aria-busy while it loads, asking for five notices', () => {
    const fixture = setup();
    const request = controller.expectOne((r) => r.url === URL);

    expect(request.request.params.get('size')).toBe('5');
    expect(element(fixture).textContent).toContain('Cargando tus avisos…');
    expect(element(fixture).querySelector('section')?.getAttribute('aria-busy')).toBe('true');
    request.flush(page([]));
  });

  it('lists the notices with their reason and date, without telling new from read ones', () => {
    const fixture = setup();
    controller.expectOne((r) => r.url === URL).flush(page([notice(1, 'Contenido engañoso'), notice(2, 'Otro motivo', '2026-11-21T10:00:00Z')]));
    fixture.detectChanges();

    const items = Array.from(element(fixture).querySelectorAll('li'));
    expect(items.length).toBe(2);
    expect(items[0].textContent).toContain('Contenido engañoso');
    expect(items[0].textContent).toContain('2026');
    expect(items[0].className).toBe(items[1].className);
    expect(element(fixture).textContent).not.toContain('Nuevo');
  });

  it('shows the reason as text, never as markup', () => {
    const fixture = setup();
    controller.expectOne((r) => r.url === URL).flush(page([notice(1, '<b>negrita</b>')]));
    fixture.detectChanges();

    expect(element(fixture).querySelector('li b')).toBeNull();
    expect(element(fixture).querySelector('li')?.textContent).toContain('<b>negrita</b>');
  });

  it('falls back to the action when the reason is empty', () => {
    const fixture = setup();
    controller.expectOne((r) => r.url === URL).flush(page([notice(1, null)]));
    fixture.detectChanges();

    expect(element(fixture).querySelector('li')?.textContent).toContain('HIDE');
  });

  it('shows an empty state without notices', () => {
    const fixture = setup();
    controller.expectOne((r) => r.url === URL).flush(page([]));
    fixture.detectChanges();

    expect(element(fixture).textContent).toContain('No tienes avisos de moderación.');
  });

  it('shows its own error', () => {
    const fixture = setup();
    controller.expectOne((r) => r.url === URL).flush(apiError('INTERNAL_ERROR', 'Falla de avisos'), { status: 500, statusText: 'Error' });
    fixture.detectChanges();

    expect(element(fixture).querySelector('[role="alert"]')?.textContent).toContain('Falla de avisos');
  });
});
