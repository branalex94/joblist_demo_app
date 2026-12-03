import { Component, Signal, TemplateRef, ViewChild, computed, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { Observable, delay, of, switchMap, throwError, timer } from 'rxjs';
import { ActionDialogBodyContext, ActionDialogConfig } from '../core/feedback/action-dialog.model';
import { ActionDialogService } from '../core/feedback/action-dialog.service';
import { ToastService } from '../core/feedback/toast.service';
import { ApiFailure } from '../core/http/api-failure';
import { BadgeComponent, BadgeVariant } from '../shared/ui/badge/badge.component';
import { ButtonComponent, ButtonVariant } from '../shared/ui/button/button.component';
import { CardComponent } from '../shared/ui/card/card.component';

/** Las variantes del diálogo de acción que la guía sabe abrir. */
export type DialogDemo = 'required' | 'optional' | 'confirmation' | 'danger' | 'own-fields' | 'conditional' | 'failure';

@Component({
  selector: 'app-design-guide',
  standalone: true,
  imports: [RouterLink, BadgeComponent, ButtonComponent, CardComponent],
  templateUrl: './design-guide.component.html',
  styleUrl: './design-guide.component.css',
})
export class DesignGuideComponent {
  private readonly dialogs = inject(ActionDialogService);
  private readonly toasts = inject(ToastService);

  /** Los campos propios de la demostración, declarados aquí para enlazarlos a las señales de esta pantalla. */
  @ViewChild('ownFields', { static: true }) private ownFields!: TemplateRef<ActionDialogBodyContext>;
  readonly demoAction = signal('');
  readonly demoFieldsValid = computed(() => this.demoAction() !== '');
  /** El motivo de la variante condicional solo es obligatorio con una de las acciones. */
  readonly demoReasonRequired = computed(() => this.demoAction() === 'CLOSE');

  readonly dialogDemos: { id: DialogDemo; label: string; note: string }[] = [
    { id: 'required', label: 'Motivo obligatorio', note: 'Advertir a una cuenta' },
    { id: 'optional', label: 'Motivo opcional', note: 'Aprobar una verificación' },
    { id: 'confirmation', label: 'Sin motivo', note: 'Confirmar el cierre de una oferta' },
    { id: 'danger', label: 'Destructivo', note: 'Suspender una cuenta' },
    { id: 'own-fields', label: 'Con campos propios', note: 'Resolver un reporte' },
    { id: 'conditional', label: 'Motivo condicional', note: 'Reportar: la explicación es obligatoria solo con «Otro»' },
    { id: 'failure', label: 'Que falla', note: 'El error queda dentro del diálogo' },
  ];

  /** Abre una variante del diálogo; la operación tarda un instante para que se vea «Enviando…». */
  openDialog(demo: DialogDemo): void {
    this.dialogs.open(this.configFor(demo)).subscribe();
  }

  showSuccessToast(): void {
    this.toasts.success('Se advirtió a Ana Torres.');
  }

  showErrorToast(): void {
    this.toasts.error('No fue posible actualizar la oferta. Intenta de nuevo.');
  }

  private configFor(demo: DialogDemo): ActionDialogConfig<string> {
    const succeeds = (): Observable<string> => of('ok').pipe(delay(900));
    const fails = (): Observable<string> =>
      timer(900).pipe(
        switchMap(() => throwError(() => new ApiFailure('Así se ve el error de una operación rechazada.', 409, '/demo', 'DEMO'))),
      );
    const reason = (label: string, required: boolean | Signal<boolean>) => ({
      label, required, maxLength: 1000, missingMessage: 'Escribe el motivo para continuar.',
    });
    const base: ActionDialogConfig<string> = {
      title: 'Advertir a Ana Torres',
      description: 'La persona recibirá un aviso con este motivo.',
      confirmLabel: 'Advertir',
      reason: reason('Motivo de la advertencia', true),
      run: succeeds,
      successMessage: () => 'Se advirtió a Ana Torres.',
    };
    switch (demo) {
      case 'optional':
        return { ...base, title: 'Aprobar la verificación de Comercial del Valle', description: 'La cuenta podrá publicar empleos.', confirmLabel: 'Aprobar', reason: reason('Motivo (opcional)', false), successMessage: () => 'Se aprobó la verificación.' };
      case 'confirmation':
        return { ...base, title: 'Cerrar «Auxiliar de bodega»', description: 'La oferta dejará de recibir postulaciones.', confirmLabel: 'Cerrar oferta', tone: 'danger', reason: undefined, successMessage: () => 'Se cerró la oferta.' };
      case 'danger':
        return { ...base, title: 'Suspender a Ana Torres', description: 'La cuenta perderá el acceso y se cerrarán sus sesiones.', confirmLabel: 'Suspender', tone: 'danger', reason: reason('Motivo de la suspensión', true), successMessage: () => 'Se suspendió a Ana Torres.' };
      case 'own-fields':
        this.demoAction.set('');
        return { ...base, title: 'Resolver el reporte', description: 'Elige qué hacer con el objetivo del reporte.', confirmLabel: 'Resolver', reason: reason('Motivo de la resolución', true), body: this.ownFields, canConfirm: this.demoFieldsValid, successMessage: () => 'Se resolvió el reporte.' };
      case 'conditional':
        this.demoAction.set('');
        return { ...base, title: 'Resolver el reporte', description: 'Cerrar la oferta exige explicar el motivo; ocultarla, no.', confirmLabel: 'Resolver', reason: reason('Explicación', this.demoReasonRequired), body: this.ownFields, canConfirm: this.demoFieldsValid, successMessage: () => 'Se resolvió el reporte.' };
      case 'failure':
        return { ...base, run: fails };
      default:
        return base;
    }
  }

  readonly colors = [
    { name: 'Bosque', value: '#2f6b52' },
    { name: 'Bosque oscuro', value: '#24543f' },
    { name: 'Luz de mañana', value: '#e4f0e8' },
    { name: 'Maíz', value: '#d39a37' },
    { name: 'Fondo', value: '#f5f7f4' },
  ];
  readonly buttonVariants: ButtonVariant[] = ['primary', 'secondary', 'ghost', 'danger'];
  readonly buttonLabels: Record<ButtonVariant, string> = {
    primary: 'Acción principal', secondary: 'Secundario', ghost: 'Discreto', danger: 'Eliminar',
  };
  readonly badges: { label: string; variant: BadgeVariant }[] = [
    { label: 'Activa', variant: 'success' },
    { label: 'En revisión', variant: 'warning' },
    { label: 'Destacada', variant: 'primary' },
    { label: 'Informativa', variant: 'info' },
    { label: 'Cerrada', variant: 'neutral' },
  ];
}
