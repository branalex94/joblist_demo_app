import { Component, signal } from '@angular/core';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { provideRouter } from '@angular/router';
import { apiError, apiOk } from '../../../core/http/api-envelope.testing';
import { apiErrorInterceptor } from '../../../core/http/api-error.interceptor';
import { ReporterAccountService, ReporterState } from '../../../core/moderation/reporter-account.service';
import { ReportTargetType } from '../../../core/moderation/report-labels';
import { ReportActionComponent } from './report-action.component';

const REPORTS = 'http://localhost:8080/api/reports';
const CREATED = { id: 5, targetType: 'OFFER', targetId: 7, category: 'SCAM', status: 'OPEN', createdAt: '2026-11-23T10:00:00Z' };

@Component({
  standalone: true,
  imports: [ReportActionComponent],
  template: `<app-report-action [targetType]="type" [targetId]="targetId" [ownerAccountId]="ownerId" [quiet]="quiet" label="Reportar oferta" />`,
})
class HostComponent {
  type: ReportTargetType = 'OFFER';
  targetId = 7;
  ownerId: number | null = 21;
  quiet = false;
}

describe('ReportActionComponent', () => {
  let controller: HttpTestingController;
  const state = signal<ReporterState>('verified');
  const accountId = signal<number | null>(99);

  function setup(options: { state?: ReporterState; accountId?: number | null; type?: ReportTargetType; ownerId?: number | null; quiet?: boolean } = {}) {
    state.set(options.state ?? 'verified');
    accountId.set(options.accountId === undefined ? 99 : options.accountId);
    TestBed.configureTestingModule({
      imports: [HostComponent],
      providers: [
        provideRouter([]), provideHttpClient(withInterceptors([apiErrorInterceptor])), provideHttpClientTesting(),
        { provide: ReporterAccountService, useValue: { state, accountId } },
      ],
    });
    controller = TestBed.inject(HttpTestingController);
    const fixture = TestBed.createComponent(HostComponent);
    if (options.type) {
      fixture.componentInstance.type = options.type;
    }
    if (options.ownerId !== undefined) {
      fixture.componentInstance.ownerId = options.ownerId;
    }
    fixture.componentInstance.quiet = options.quiet ?? false;
    fixture.detectChanges();
    return fixture;
  }

  const root = (fixture: ComponentFixture<HostComponent>): HTMLElement => fixture.nativeElement;
  const text = (fixture: ComponentFixture<HostComponent>) => (root(fixture).textContent ?? '').replace(/\s+/g, ' ').trim();
  const trigger = (fixture: ComponentFixture<HostComponent>) => root(fixture).querySelector('.trigger') as HTMLButtonElement;

  function openForm(fixture: ComponentFixture<HostComponent>) {
    trigger(fixture).click();
    fixture.detectChanges();
  }

  function choose(fixture: ComponentFixture<HostComponent>, category: string) {
    const select = root(fixture).querySelector('select') as HTMLSelectElement;
    select.value = category;
    select.dispatchEvent(new Event('change'));
    fixture.detectChanges();
  }

  function write(fixture: ComponentFixture<HostComponent>, value: string) {
    const area = root(fixture).querySelector('textarea') as HTMLTextAreaElement;
    area.value = value;
    area.dispatchEvent(new Event('input'));
    fixture.detectChanges();
  }

  function send(fixture: ComponentFixture<HostComponent>) {
    (root(fixture).querySelector('form') as HTMLFormElement).dispatchEvent(new Event('submit'));
    fixture.detectChanges();
  }

  afterEach(() => controller.verify());

  describe('who sees it', () => {
    it('offers the action to a verified account that does not own the target', () => {
      const fixture = setup();

      expect(trigger(fixture).textContent?.trim()).toBe('Reportar oferta');
    });

    it('offers nothing to the owner of the target, whatever the account state', () => {
      expect(text(setup({ accountId: 21 }))).toBe('');
      TestBed.resetTestingModule();
      expect(text(setup({ state: 'unverified', accountId: 21 }))).toBe('');
    });

    it('tells an unverified account to verify it, without a form', () => {
      const fixture = setup({ state: 'unverified' });

      expect(text(fixture)).toBe('Verifica tu cuenta para reportar');
      expect(root(fixture).querySelector('form')).toBeNull();
      expect(trigger(fixture)).toBeNull();
    });

    it('offers a visitor the way to log in', () => {
      const fixture = setup({ state: 'guest', accountId: null });

      const link = root(fixture).querySelector('a.login') as HTMLAnchorElement;
      expect(link.getAttribute('href')).toBe('/login');
      expect(link.textContent).toContain('Inicia sesión');
    });

    it('offers the action when the screen does not know the owner of the target', () => {
      const fixture = setup({ ownerId: null });

      expect(trigger(fixture).textContent?.trim()).toBe('Reportar oferta');
    });

    it('does not repeat the verification notice or the login link when it is quiet', () => {
      expect(text(setup({ state: 'unverified', quiet: true }))).toBe('');
      TestBed.resetTestingModule();
      expect(text(setup({ state: 'guest', accountId: null, quiet: true }))).toBe('');
      TestBed.resetTestingModule();
      expect(trigger(setup({ quiet: true })).textContent?.trim()).toBe('Reportar oferta');
    });

    it('shows nothing while the account loads or when it could not be read', () => {
      expect(text(setup({ state: 'loading', accountId: null }))).toBe('');
      TestBed.resetTestingModule();
      expect(text(setup({ state: 'unavailable', accountId: null }))).toBe('');
    });
  });

  describe('the form', () => {
    it('offers the categories of an offer, with their Spanish labels', () => {
      const fixture = setup();
      openForm(fixture);

      const options = Array.from(root(fixture).querySelectorAll('select option')).map((option) => option.textContent?.trim());
      expect(options).toEqual([
        'Elige una categoría', 'Oferta sospechosa', 'Información falsa', 'Contenido inapropiado', 'Posible estafa',
        'Spam', 'Contenido prohibido', 'Datos personales', 'Otro (indicar)',
      ]);
    });

    it('offers the categories of an account when the target is a user', () => {
      const fixture = setup({ type: 'USER' });
      fixture.detectChanges();
      openForm(fixture);

      const options = Array.from(root(fixture).querySelectorAll('select option')).map((option) => option.textContent?.trim());
      expect(options).toEqual([
        'Elige una categoría', 'Suplantación', 'Acoso', 'Comportamiento sospechoso', 'Intento de estafa',
        'Datos personales', 'Otro (indicar)',
      ]);
    });

    it('asks for a category and does not call the server without one', () => {
      const fixture = setup();
      openForm(fixture);

      send(fixture);

      expect(text(fixture)).toContain('Elige una categoría.');
      controller.expectNone(REPORTS);
    });

    it('asks to explain "Otro" under the explanation and does not call the server', () => {
      const fixture = setup();
      openForm(fixture);
      choose(fixture, 'OTHER');
      write(fixture, '   ');

      send(fixture);

      const error = root(fixture).querySelector('.field-error');
      expect(error?.textContent?.trim()).toBe('Indica de qué se trata');
      expect(root(fixture).querySelector('label .required')?.textContent).toContain('obligatoria');
      controller.expectNone(REPORTS);
    });

    it('counts the characters of the explanation and caps it at 1000', () => {
      const fixture = setup();
      openForm(fixture);

      write(fixture, 'Piden dinero');
      expect(root(fixture).querySelector('.counter')?.textContent?.trim()).toBe('12 / 1000');

      write(fixture, 'x'.repeat(1200));
      expect(root(fixture).querySelector('.counter')?.textContent?.trim()).toBe('1000 / 1000');
    });

    it('sends the target, the category and the trimmed explanation, then closes with a confirmation', () => {
      const fixture = setup();
      openForm(fixture);
      choose(fixture, 'SCAM');
      write(fixture, '  Piden dinero por adelantado  ');

      send(fixture);
      const request = controller.expectOne(REPORTS);
      expect(request.request.body).toEqual({
        targetType: 'OFFER', targetId: 7, category: 'SCAM', explanation: 'Piden dinero por adelantado',
      });
      request.flush(apiOk(CREATED), { status: 201, statusText: 'Created' });
      fixture.detectChanges();

      expect(text(fixture)).toBe('Reporte enviado. Lo revisaremos y te avisaremos cuando se resuelva.');
      expect(root(fixture).querySelector('form')).toBeNull();
      expect(trigger(fixture)).toBeNull();
    });

    it('disables the form and says it is sending while the request is in flight', () => {
      const fixture = setup();
      openForm(fixture);
      choose(fixture, 'SPAM');

      send(fixture);

      const submit = root(fixture).querySelector('.send') as HTMLButtonElement;
      expect(submit.textContent?.trim()).toBe('Enviando…');
      expect(submit.disabled).toBeTrue();
      expect((root(fixture).querySelector('select') as HTMLSelectElement).disabled).toBeTrue();
      expect((root(fixture).querySelector('textarea') as HTMLTextAreaElement).disabled).toBeTrue();
      controller.expectOne(REPORTS).flush(apiOk(CREATED), { status: 201, statusText: 'Created' });
    });
  });

  describe('the answer of the server', () => {
    function failWith(fixture: ComponentFixture<HostComponent>, status: number, code: string, msg: string, details = [] as { field: string; code: string; msg: string }[]) {
      send(fixture);
      controller.expectOne(REPORTS).flush(apiError(code, msg, details), { status, statusText: 'Error' });
      fixture.detectChanges();
    }

    function ready() {
      const fixture = setup();
      openForm(fixture);
      choose(fixture, 'SPAM');
      return fixture;
    }

    it('shows a duplicate as information, not as a failure, and stops offering to send it', () => {
      const fixture = ready();

      failWith(fixture, 409, 'REPORT_ALREADY_OPEN', 'Ya tienes un reporte activo sobre este objetivo.');

      expect(text(fixture)).toBe('Ya reportaste esto y sigue en revisión.');
      expect(root(fixture).querySelector('.outcome')?.getAttribute('data-kind')).toBe('info');
      expect(root(fixture).querySelector('.form-error')).toBeNull();
      expect(trigger(fixture)).toBeNull();
    });

    it('shows the field error under the field and keeps what was written', () => {
      const fixture = ready();
      write(fixture, 'Texto que no se pierde');

      failWith(fixture, 400, 'REPORT_EXPLANATION_REQUIRED', 'Explica el motivo.', [
        { field: 'explanation', code: 'REPORT_EXPLANATION_REQUIRED', msg: 'Explica el motivo del reporte.' },
      ]);

      expect(root(fixture).querySelector('.field-error')?.textContent?.trim()).toBe('Explica el motivo del reporte.');
      expect((root(fixture).querySelector('textarea') as HTMLTextAreaElement).value).toBe('Texto que no se pierde');
      expect((root(fixture).querySelector('select') as HTMLSelectElement).value).toBe('SPAM');
    });

    it('explains an account that is not enabled, next to the send button', () => {
      const fixture = ready();

      failWith(fixture, 403, 'VERIFIED_ACCOUNT_REQUIRED', 'Se requiere una cuenta activa y verificada.');

      expect(root(fixture).querySelector('.form-error')?.textContent?.trim()).toBe('Verifica tu cuenta para reportar.');
    });

    it('explains a report against the own account', () => {
      const fixture = ready();

      failWith(fixture, 400, 'CANNOT_REPORT_OWN_ACCOUNT', 'No puedes reportar tu propia cuenta.');

      expect(root(fixture).querySelector('.form-error')?.textContent?.trim()).toBe('No puedes reportar tu propia cuenta.');
    });

    it('shows the message of the server for a target that no longer exists and lets the person retry', () => {
      const fixture = ready();

      failWith(fixture, 404, 'REPORTED_OFFER_NOT_FOUND', 'La oferta reportada no existe.');

      expect(root(fixture).querySelector('.form-error')?.textContent?.trim()).toBe('La oferta reportada no existe.');
      const submit = root(fixture).querySelector('.send') as HTMLButtonElement;
      expect(submit.disabled).toBeFalse();
      expect(submit.textContent?.trim()).toBe('Enviar reporte');
    });

    it('turns the sending indicator off after any error, so the form is usable again', () => {
      const fixture = ready();

      failWith(fixture, 500, 'INTERNAL_ERROR', 'Ocurrió un error inesperado.');

      expect((root(fixture).querySelector('.send') as HTMLButtonElement).disabled).toBeFalse();
      expect((root(fixture).querySelector('select') as HTMLSelectElement).disabled).toBeFalse();
      expect(root(fixture).querySelector('.form-error')?.textContent).toContain('Ocurrió un error inesperado.');
    });
  });
});
