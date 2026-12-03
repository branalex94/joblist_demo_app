import { NgTemplateOutlet } from '@angular/common';
import { ChangeDetectionStrategy, Component, ElementRef, EventEmitter, Output, ViewChild, computed, signal } from '@angular/core';
import { finalize, take } from 'rxjs';
import { ActionDialogBodyContext, ActionDialogConfig, GENERIC_ACTION_ERROR } from '../../../core/feedback/action-dialog.model';
import { ApiFailure } from '../../../core/http/api-failure';
import { ButtonComponent } from '../button/button.component';

let nextId = 0;

/**
 * El diálogo de una acción sobre un registro: un `<dialog>` nativo que el navegador mantiene modal (foco atrapado,
 * fondo inerte, Escape). No se usa en una plantilla: lo crea `ActionDialogService`, que le entrega la configuración.
 *
 * Este componente es dueño de la parte visible y del envío: el motivo, el error del campo bajo el campo, el error de la
 * operación junto a los botones, «Enviando…» (apagado con `finalize()`), y el cierre bloqueado mientras se envía. El
 * servicio se ocupa de abrirlo, entregar el resultado, el toast y el foco.
 */
@Component({
  selector: 'app-action-dialog',
  standalone: true,
  imports: [NgTemplateOutlet, ButtonComponent],
  templateUrl: './action-dialog.component.html',
  styleUrl: './action-dialog.component.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class ActionDialogComponent {
  /** La configuración de la acción; el servicio la asigna antes de abrir el diálogo. */
  config!: ActionDialogConfig<unknown>;

  /** La operación terminó con éxito y entrega su resultado. */
  @Output() readonly succeeded = new EventEmitter<unknown>();
  /** La persona canceló (o el navegador cerró el diálogo) sin que hubiera un envío en curso. */
  @Output() readonly cancelled = new EventEmitter<void>();

  @ViewChild('dialog', { static: true }) private dialog!: ElementRef<HTMLDialogElement>;
  @ViewChild('reasonField') private reasonField?: ElementRef<HTMLTextAreaElement>;
  @ViewChild('cancelButton', { read: ElementRef }) private cancelButton?: ElementRef<HTMLElement>;

  private readonly id = nextId++;
  protected readonly titleId = `action-dialog-title-${this.id}`;
  protected readonly descriptionId = `action-dialog-description-${this.id}`;
  protected readonly reasonErrorId = `action-dialog-reason-error-${this.id}`;

  protected readonly reasonText = signal('');
  protected readonly reasonError = signal<string | null>(null);
  protected readonly operationError = signal<string | null>(null);
  readonly busy = signal(false);
  protected readonly remaining = computed(() => (this.config?.reason?.maxLength ?? 0) - this.reasonText().length);
  protected readonly bodyContext: ActionDialogBodyContext = { busy: this.busy };

  /** Se pone al cerrar el diálogo desde el código, para no tratar ese cierre como una cancelación. */
  private closingFromCode = false;

  /** Abre el diálogo como modal y da el foco inicial: el campo del motivo o, sin campo, «Cancelar». */
  open(): void {
    const dialog = this.dialog.nativeElement;
    if (!dialog.open) dialog.showModal();
    (this.reasonField?.nativeElement ?? this.cancelButton?.nativeElement.querySelector('button'))?.focus();
  }

  /** Cierra el diálogo desde el código (éxito o cancelación ya resueltos). */
  close(): void {
    this.closingFromCode = true;
    const dialog = this.dialog.nativeElement;
    if (dialog.open) dialog.close();
  }

  /** El botón «Cancelar». Mientras se envía no hace nada, para que no se pierda el resultado. */
  protected cancel(): void {
    if (this.busy()) return;
    this.cancelled.emit();
  }

  /** Escape: el navegador dispara `cancel`; se maneja a mano para poder bloquearlo mientras se envía. */
  protected onCancelEvent(event: Event): void {
    event.preventDefault();
    this.cancel();
  }

  /**
   * El navegador cerró el diálogo por su cuenta. En Chrome, una segunda pulsación de Escape sin interacción
   * intermedia cierra el diálogo aunque `cancel` se haya cancelado: si hay un envío en curso se vuelve a abrir.
   */
  protected onClosed(): void {
    if (this.closingFromCode) return;
    if (this.busy()) {
      this.dialog.nativeElement.showModal();
      return;
    }
    this.cancelled.emit();
  }

  protected onReasonInput(value: string): void {
    this.reasonText.set(value);
    if (value.trim()) this.reasonError.set(null);
  }

  /** El motivo es obligatorio ahora mismo: un valor fijo o el de la señal que declaró la pantalla. */
  protected isReasonRequired(): boolean {
    const required = this.config.reason?.required;
    return typeof required === 'function' ? required() : (required ?? false);
  }

  protected canConfirm(): boolean {
    return this.config.canConfirm ? this.config.canConfirm() : true;
  }

  protected submit(event: Event): void {
    event.preventDefault();
    if (this.busy() || !this.canConfirm()) return;

    const reason = this.reasonText().trim();
    if (this.isReasonRequired() && !reason) {
      this.reasonError.set(this.config.reason?.missingMessage ?? null);
      this.reasonField?.nativeElement.focus();
      return;
    }

    this.operationError.set(null);
    this.busy.set(true);
    this.config
      .run({ reason })
      .pipe(take(1), finalize(() => this.busy.set(false)))
      .subscribe({
        next: (result) => this.succeeded.emit(result),
        error: (failure: unknown) =>
          this.operationError.set(failure instanceof ApiFailure ? failure.message : GENERIC_ACTION_ERROR),
      });
  }
}
