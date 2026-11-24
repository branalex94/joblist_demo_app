import { signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { provideRouter } from '@angular/router';
import { SessionService } from '../../../../core/auth/session.service';
import { apiError, apiOk } from '../../../../core/http/api-envelope.testing';
import { apiErrorInterceptor } from '../../../../core/http/api-error.interceptor';
import { ModerationNotice } from '../../../../core/moderation/notices-api.service';
import { UnreadNoticesService } from '../../../../core/moderation/unread-notices.service';
import { NoticesPageComponent } from './notices-page.component';

const API = 'http://localhost:8080/api/notifications';

function notice(id: number, overrides: Partial<ModerationNotice> = {}): ModerationNotice {
  return {
    id, targetType: 'OFFER', targetId: 7, action: 'HIDE', reason: 'Contenido inapropiado',
    createdAt: '2026-11-20T10:00:00Z', readAt: null, ...overrides,
  };
}

function pageOf(content: ModerationNotice[], number = 0, totalPages = 1) {
  return { content, page: { size: 10, number, totalElements: content.length, totalPages } };
}

describe('NoticesPageComponent', () => {
  let controller: HttpTestingController;
  let unread: UnreadNoticesService;

  beforeEach(() => {
    TestBed.configureTestingModule({
      imports: [NoticesPageComponent],
      providers: [
        provideRouter([]), provideHttpClient(withInterceptors([apiErrorInterceptor])), provideHttpClientTesting(),
        { provide: SessionService, useValue: { isAuthenticated: signal(null) } },
      ],
    });
    controller = TestBed.inject(HttpTestingController);
    unread = TestBed.inject(UnreadNoticesService);
  });

  afterEach(() => controller.verify());

  function open(content: ModerationNotice[], totalPages = 1) {
    const fixture = TestBed.createComponent(NoticesPageComponent);
    fixture.detectChanges();
    const request = controller.expectOne((r) => r.url === `${API}/mine`);
    expect(request.request.params.get('size')).toBe('10');
    request.flush(apiOk(pageOf(content, 0, totalPages)));
    fixture.detectChanges();
    return fixture;
  }
  type Fixture = ReturnType<typeof open>;

  const root = (fixture: Fixture) => fixture.nativeElement as HTMLElement;
  const rows = (fixture: Fixture) => Array.from(root(fixture).querySelectorAll<HTMLButtonElement>('button.row'));
  const text = (fixture: Fixture) => root(fixture).textContent ?? '';
  function button(fixture: Fixture, label: string): HTMLButtonElement | undefined {
    return Array.from(root(fixture).querySelectorAll<HTMLElement>('app-button'))
      .find((item) => item.textContent?.includes(label))?.querySelector('button') ?? undefined;
  }

  it('shows a loading state with contextual text while the notices load', () => {
    const fixture = TestBed.createComponent(NoticesPageComponent);
    fixture.detectChanges();

    expect(text(fixture)).toContain('Cargando tus avisos');
    controller.expectOne((r) => r.url === `${API}/mine`).flush(apiOk(pageOf([])));
  });

  it('lists the notices with their label, date and a mark that tells new from read', () => {
    const fixture = open([
      notice(1),
      notice(2, { targetType: 'USER', action: 'SUSPENDED', readAt: '2026-11-21T09:00:00Z' }),
    ]);

    expect(rows(fixture).length).toBe(2);
    expect(rows(fixture)[0].textContent).toContain('Tu oferta fue ocultada');
    expect(rows(fixture)[0].textContent).toContain('Nuevo');
    expect(rows(fixture)[0].classList).toContain('unread');
    expect(rows(fixture)[1].textContent).toContain('Tu cuenta fue suspendida');
    expect(rows(fixture)[1].textContent).not.toContain('Nuevo');
    expect(rows(fixture)[1].classList).not.toContain('unread');
  });

  it('shows an empty state when there are no notices', () => {
    const fixture = open([]);

    expect(text(fixture)).toContain('No tienes avisos de moderación');
    expect(rows(fixture).length).toBe(0);
  });

  it('opens a new notice, shows its reason and marks it as read', () => {
    const fixture = open([notice(1)]);
    unread.refresh();
    controller.expectOne(`${API}/mine/unread-count`).flush(apiOk({ count: 1 }));

    rows(fixture)[0].click();
    fixture.detectChanges();
    controller.expectOne(`${API}/1/read`).flush(apiOk(notice(1, { readAt: '2026-11-21T12:00:00Z' })));
    fixture.detectChanges();

    expect(text(fixture)).toContain('Contenido inapropiado');
    expect(rows(fixture)[0].textContent).not.toContain('Nuevo');
    expect(unread.count()).toBe(0);
  });

  it('opens a read notice without calling the server', () => {
    const fixture = open([notice(1, { readAt: '2026-11-21T09:00:00Z' })]);

    rows(fixture)[0].click();
    fixture.detectChanges();

    expect(text(fixture)).toContain('Contenido inapropiado');
    controller.expectNone(`${API}/1/read`);
  });

  it('closes the detail when the same notice is opened again', () => {
    const fixture = open([notice(1, { readAt: '2026-11-21T09:00:00Z' })]);

    rows(fixture)[0].click();
    fixture.detectChanges();
    rows(fixture)[0].click();
    fixture.detectChanges();

    expect(text(fixture)).not.toContain('Contenido inapropiado');
  });

  it('keeps the notice as new, shows the error and allows trying again when marking fails', () => {
    const fixture = open([notice(1)]);

    rows(fixture)[0].click();
    fixture.detectChanges();
    controller.expectOne(`${API}/1/read`).flush(apiError('INTERNAL_ERROR', 'No se pudo marcar.'), {
      status: 500, statusText: 'Server Error',
    });
    fixture.detectChanges();

    expect(rows(fixture)[0].textContent).toContain('Nuevo');
    expect(rows(fixture)[0].disabled).toBeFalse();
    expect(root(fixture).querySelector('[role="alert"]')?.textContent).toContain('No se pudo marcar');
  });

  it('links offer notices to the offers page and no other kind', () => {
    const fixture = open([
      notice(1, { readAt: 'x' }),
      notice(2, { targetType: 'USER', action: 'SUSPENDED', readAt: 'x' }),
    ]);

    rows(fixture)[0].click();
    fixture.detectChanges();
    expect(root(fixture).querySelector('.detail a')?.getAttribute('href')).toBe('/my-offers');

    rows(fixture)[1].click();
    fixture.detectChanges();
    expect(root(fixture).querySelector('.detail a')).toBeNull();
  });

  it('uses the generic label for an action it does not know', () => {
    const fixture = open([notice(1, { targetType: 'APPEAL', action: 'APPEAL_ACCEPTED', readAt: 'x' })]);

    expect(rows(fixture)[0].textContent).toContain('Aviso de moderación');
  });

  it('shows a fallback when the notice has no reason', () => {
    const fixture = open([notice(1, { reason: null, readAt: 'x' })]);

    rows(fixture)[0].click();
    fixture.detectChanges();

    expect(text(fixture)).toContain('No se indicó un motivo');
  });

  it('marks all the notices as read and clears the header indicator', () => {
    const fixture = open([notice(1), notice(2)]);
    unread.refresh();
    controller.expectOne(`${API}/mine/unread-count`).flush(apiOk({ count: 5 }));
    fixture.detectChanges();

    button(fixture, 'Marcar todos como leídos')!.click();
    fixture.detectChanges();
    expect(button(fixture, 'Marcando')?.disabled).toBeTrue();
    controller.expectOne(`${API}/mine/read`).flush(apiOk(null));
    fixture.detectChanges();

    expect(rows(fixture).every((row) => !row.textContent?.includes('Nuevo'))).toBeTrue();
    expect(unread.count()).toBe(0);
    expect(button(fixture, 'Marcar todos como leídos')?.disabled).toBeTrue();
  });

  it('shows the error next to the button and enables the action again when marking all fails', () => {
    const fixture = open([notice(1)]);

    button(fixture, 'Marcar todos como leídos')!.click();
    fixture.detectChanges();
    controller.expectOne(`${API}/mine/read`).flush(apiError('INTERNAL_ERROR', 'Falló el marcado.'), {
      status: 500, statusText: 'Server Error',
    });
    fixture.detectChanges();

    expect(root(fixture).querySelector('.toolbar .field-error')?.textContent).toContain('Falló el marcado');
    expect(button(fixture, 'Marcar todos como leídos')?.disabled).toBeFalse();
    expect(rows(fixture)[0].textContent).toContain('Nuevo');
  });

  it('disables marking all when nothing is unread', () => {
    const fixture = open([notice(1, { readAt: '2026-11-21T09:00:00Z' })]);

    expect(button(fixture, 'Marcar todos como leídos')?.disabled).toBeTrue();
  });

  it('shows the error with a retry that loads again, and stops showing the loading state', () => {
    const fixture = TestBed.createComponent(NoticesPageComponent);
    fixture.detectChanges();
    controller.expectOne((r) => r.url === `${API}/mine`).flush(apiError('INTERNAL_ERROR', 'Sin conexión.'), {
      status: 500, statusText: 'Server Error',
    });
    fixture.detectChanges();

    expect(text(fixture)).toContain('Sin conexión.');
    expect(text(fixture)).not.toContain('Cargando tus avisos');

    button(fixture, 'Reintentar')!.click();
    fixture.detectChanges();
    controller.expectOne((r) => r.url === `${API}/mine`).flush(apiOk(pageOf([notice(1)])));
    fixture.detectChanges();

    expect(text(fixture)).not.toContain('Sin conexión.');
    expect(rows(fixture).length).toBe(1);
  });

  it('keeps the pagination hidden when there is a single page', () => {
    const fixture = open([notice(1)]);

    expect(root(fixture).querySelector('nav.pagination')).toBeNull();
  });

  it('asks for the next page from the pagination', () => {
    const fixture = open([notice(1)], 2);
    expect(text(fixture)).toContain('Página 1 de 2');
    expect(button(fixture, 'Anterior')?.disabled).toBeTrue();

    button(fixture, 'Siguiente')!.click();
    const request = controller.expectOne((r) => r.url === `${API}/mine`);
    expect(request.request.params.get('page')).toBe('1');
    request.flush(apiOk(pageOf([notice(11)], 1, 2)));
    fixture.detectChanges();

    expect(text(fixture)).toContain('Página 2 de 2');
    expect(button(fixture, 'Siguiente')?.disabled).toBeTrue();
  });
});
