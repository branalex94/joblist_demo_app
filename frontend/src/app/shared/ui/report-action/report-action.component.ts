import { Component, Input, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { finalize } from 'rxjs';
import { ApiFailure } from '../../../core/http/api-failure';
import { ReporterAccountService } from '../../../core/moderation/reporter-account.service';
import { ReportsApiService } from '../../../core/moderation/reports-api.service';
import {
  REPORT_CATEGORIES_BY_TARGET,
  ReportCategory,
  ReportTargetType,
  reportCategoryLabel,
} from '../../../core/moderation/report-labels';

/** Lo que la acción muestra según quién mira: el botón, el aviso de verificación, el acceso o nada. */
type ReportActionView = 'hidden' | 'action' | 'unverified' | 'guest';

const MAX_EXPLANATION = 1000;

/**
 * Acción «Reportar» con su formulario inline. La ven las cuentas con sesión, activas y verificadas que no son la
 * titular del objetivo; una cuenta sin verificar ve un aviso y un visitante, el acceso al inicio de sesión. Es solo
 * comodidad: el servidor decide qué reportes acepta.
 */
@Component({
  selector: 'app-report-action',
  standalone: true,
  imports: [RouterLink],
  templateUrl: './report-action.component.html',
  styleUrl: './report-action.component.css',
})
export class ReportActionComponent {
  private readonly reporter = inject(ReporterAccountService);
  private readonly reports = inject(ReportsApiService);

  /** El tipo de objetivo: define las categorías que se ofrecen. */
  @Input({ required: true }) targetType!: ReportTargetType;
  /** El id de la oferta (`OFFER`) o de la cuenta (`USER`) que se reporta. */
  @Input({ required: true }) targetId!: number;
  /**
   * La cuenta titular del objetivo: el autor de la oferta, o la propia cuenta reportada. No ve la acción. Es `null`
   * cuando la pantalla no la conoce (Mis postulaciones): el servidor sigue siendo la autoridad.
   */
  @Input() ownerAccountId: number | null = null;
  /** El texto del botón, por ejemplo «Reportar oferta». */
  @Input() label = 'Reportar';
  /** Con otra acción de reportar en la misma pantalla, esta no repite el aviso de verificación ni el acceso al inicio de sesión. */
  @Input() quiet = false;

  protected readonly maxExplanation = MAX_EXPLANATION;
  readonly open = signal(false);
  readonly category = signal<ReportCategory | ''>('');
  readonly explanation = signal('');
  readonly submitting = signal(false);
  readonly categoryError = signal('');
  readonly explanationError = signal('');
  readonly formError = signal('');
  /** El resultado que reemplaza al botón: el reporte se envió o ya existía uno vigente. */
  readonly outcome = signal<{ kind: 'success' | 'info'; text: string } | null>(null);

  /** Se calcula en cada revisión porque depende también de las entradas, que no son señales. */
  view(): ReportActionView {
    const state = this.reporter.state();
    const owner = this.ownerAccountId !== null && this.reporter.accountId() === this.ownerAccountId;
    if (state === 'loading' || state === 'unavailable' || owner) {
      return 'hidden';
    }
    if (state === 'verified') {
      return 'action';
    }
    return this.quiet ? 'hidden' : state;
  }

  get categories(): readonly ReportCategory[] {
    return REPORT_CATEGORIES_BY_TARGET[this.targetType];
  }

  categoryLabel(category: ReportCategory): string {
    return reportCategoryLabel(category);
  }

  toggle(): void {
    this.open.update((value) => !value);
  }

  cancel(): void {
    this.open.set(false);
  }

  selectCategory(value: string): void {
    const category = this.categories.find((candidate) => candidate === value) ?? '';
    this.category.set(category);
    this.categoryError.set('');
    if (category !== 'OTHER') {
      this.explanationError.set('');
    }
  }

  setExplanation(value: string): void {
    this.explanation.set(value.slice(0, MAX_EXPLANATION));
    this.explanationError.set('');
  }

  submit(event: Event): void {
    event.preventDefault();
    if (this.submitting()) {
      return;
    }
    this.categoryError.set('');
    this.explanationError.set('');
    this.formError.set('');

    const category = this.category();
    const explanation = this.explanation().trim();
    if (!category) {
      this.categoryError.set('Elige una categoría.');
      return;
    }
    if (category === 'OTHER' && !explanation) {
      this.explanationError.set('Indica de qué se trata');
      return;
    }

    this.submitting.set(true);
    this.reports
      .create({ targetType: this.targetType, targetId: this.targetId, category, explanation })
      .pipe(finalize(() => this.submitting.set(false)))
      .subscribe({
        next: () => {
          this.open.set(false);
          this.outcome.set({
            kind: 'success',
            text: 'Reporte enviado. Lo revisaremos y te avisaremos cuando se resuelva.',
          });
        },
        error: (failure: unknown) => this.showFailure(failure),
      });
  }

  private showFailure(failure: unknown): void {
    if (!(failure instanceof ApiFailure)) {
      this.formError.set('No fue posible enviar el reporte.');
      return;
    }
    if (failure.code === 'REPORT_ALREADY_OPEN') {
      this.open.set(false);
      this.outcome.set({ kind: 'info', text: 'Ya reportaste esto y sigue en revisión.' });
      return;
    }
    const categoryMessage = failure.fieldMessage('category');
    const explanationMessage = failure.fieldMessage('explanation');
    if (categoryMessage || explanationMessage) {
      this.categoryError.set(categoryMessage ?? '');
      this.explanationError.set(explanationMessage ?? '');
      return;
    }
    if (failure.code === 'VERIFIED_ACCOUNT_REQUIRED') {
      this.formError.set('Verifica tu cuenta para reportar.');
    } else if (failure.code === 'CANNOT_REPORT_OWN_ACCOUNT') {
      this.formError.set('No puedes reportar tu propia cuenta.');
    } else {
      this.formError.set(failure.message || 'No fue posible enviar el reporte.');
    }
  }
}
