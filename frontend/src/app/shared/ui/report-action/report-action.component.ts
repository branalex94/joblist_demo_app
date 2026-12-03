import { Component, ElementRef, Input, TemplateRef, ViewChild, computed, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { Observable, catchError, map, of, throwError } from 'rxjs';
import { ActionDialogBodyContext } from '../../../core/feedback/action-dialog.model';
import { ActionDialogService } from '../../../core/feedback/action-dialog.service';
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

/** Lo que entrega el envío: `existing` si ya había un reporte vigente de esta persona sobre el mismo objetivo. */
interface ReportResult {
  existing: boolean;
}

/** Los errores del servidor que conservan un texto propio en el diálogo. */
const FIXED_MESSAGES: Readonly<Record<string, string>> = {
  VERIFIED_ACCOUNT_REQUIRED: 'Verifica tu cuenta para reportar.',
  CANNOT_REPORT_OWN_ACCOUNT: 'No puedes reportar tu propia cuenta.',
};

const FALLBACK_MESSAGE = 'No fue posible enviar el reporte.';

/**
 * Acción «Reportar»: abre el diálogo de acción con la categoría como campo propio y la explicación como motivo. La
 * ven las cuentas con sesión, activas y verificadas que no son la titular del objetivo; una cuenta sin verificar ve un
 * aviso y un visitante, el acceso al inicio de sesión. Es solo comodidad: el servidor decide qué reportes acepta.
 * Tras enviar, un marcador sustituye al botón para no reportar dos veces lo mismo en esa pantalla.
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
  private readonly dialogs = inject(ActionDialogService);
  private readonly host = inject<ElementRef<HTMLElement>>(ElementRef);

  /** El campo propio del diálogo, declarado en la plantilla para enlazarlo a la categoría de este componente. */
  @ViewChild('categoryFields', { static: true }) private categoryFields!: TemplateRef<ActionDialogBodyContext>;

  /** El tipo de objetivo: define las categorías que se ofrecen. */
  @Input({ required: true }) targetType!: ReportTargetType;
  /** El id de la oferta (`OFFER`) o de la cuenta (`USER`) que se reporta. */
  @Input({ required: true }) targetId!: number;
  /**
   * La cuenta titular del objetivo: el autor de la oferta, o la propia cuenta reportada. No ve la acción. Es `null`
   * cuando la pantalla no la conoce (Mis postulaciones): el servidor sigue siendo la autoridad.
   */
  @Input() ownerAccountId: number | null = null;
  /** El texto del botón, por ejemplo «Reportar oferta»; también es el título del diálogo. */
  @Input() label = 'Reportar';
  /** Con otra acción de reportar en la misma pantalla, esta no repite el aviso de verificación ni el acceso al inicio de sesión. */
  @Input() quiet = false;

  readonly category = signal<ReportCategory | ''>('');
  /** El marcador que sustituye al botón: el reporte se envió o ya existía uno vigente. */
  readonly reported = signal<'sent' | 'existing' | null>(null);
  /** El botón de confirmar no se habilita hasta elegir una categoría. */
  readonly canReport = computed(() => this.category() !== '');
  /** La explicación es obligatoria solo con «Otro (indicar)». */
  readonly explanationRequired = computed(() => this.category() === 'OTHER');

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

  selectCategory(value: string): void {
    this.category.set(this.categories.find((candidate) => candidate === value) ?? '');
  }

  /** Abre el diálogo; cada apertura empieza sin categoría ni explicación. */
  report(): void {
    this.category.set('');
    this.dialogs
      .open<ReportResult>({
        title: this.label,
        description: 'El equipo de moderación lo revisará y recibirás un aviso cuando se resuelva.',
        confirmLabel: 'Reportar',
        body: this.categoryFields,
        canConfirm: this.canReport,
        reason: {
          label: 'Explicación',
          required: this.explanationRequired,
          maxLength: MAX_EXPLANATION,
          missingMessage: 'Indica de qué se trata',
        },
        run: ({ reason }) => this.send(reason),
        successMessage: (result) =>
          result.existing
            ? 'Ya reportaste esto y sigue en revisión.'
            : 'Reporte enviado. Lo revisaremos y te avisaremos cuando se resuelva.',
        // El botón se sustituye por el marcador: el foco va a él.
        returnFocus: () => this.host.nativeElement.querySelector<HTMLElement>('.marker'),
      })
      .subscribe((result) => this.reported.set(result.existing ? 'existing' : 'sent'));
  }

  /**
   * Envía el reporte. Un reporte ya vigente no es un error que se reintente: se entrega como resultado. Dos errores
   * conservan su texto propio y el que llega sin mensaje usa el general.
   */
  private send(explanation: string): Observable<ReportResult> {
    return this.reports
      .create({ targetType: this.targetType, targetId: this.targetId, category: this.category() as ReportCategory, explanation })
      .pipe(
        map(() => ({ existing: false })),
        catchError((failure: unknown) => {
          if (!(failure instanceof ApiFailure)) {
            return throwError(() => failure);
          }
          if (failure.code === 'REPORT_ALREADY_OPEN') {
            return of({ existing: true });
          }
          const message = FIXED_MESSAGES[failure.code ?? ''] ?? (failure.message || FALLBACK_MESSAGE);
          return throwError(() => new ApiFailure(message, failure.status, failure.path, failure.code, failure.details));
        }),
      );
  }
}
