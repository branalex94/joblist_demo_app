import { ChangeDetectionStrategy, Component, computed, inject } from '@angular/core';
import { ToastService } from '../../../core/feedback/toast.service';

/**
 * El contenedor de los toasts, montado una sola vez en la raíz de la aplicación (fuera del layout, para que lo usen
 * también las pantallas administrativas y de autenticación y para que un aviso sobreviva a una navegación).
 *
 * Tiene **dos regiones siempre presentes**, vacías mientras no hay nada que anunciar: una `role="status"` para los
 * éxitos y otra `role="alert"` para los fallos. Los lectores de pantalla solo anuncian un mensaje cuando su región ya
 * existía antes de que llegara. Nunca toma el foco.
 */
@Component({
  selector: 'app-toast-host',
  standalone: true,
  templateUrl: './toast-host.component.html',
  styleUrl: './toast-host.component.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class ToastHostComponent {
  private readonly toastService = inject(ToastService);
  /** Cuántas razones tiene cada toast para no cerrarse solo (cursor y foco): se pausa con la primera y se retoma con la última. */
  private readonly holds = new Map<number, number>();

  protected readonly successes = computed(() => this.toastService.toasts().filter((toast) => toast.kind === 'success'));
  protected readonly errors = computed(() => this.toastService.toasts().filter((toast) => toast.kind === 'error'));

  protected hold(id: number): void {
    const holders = (this.holds.get(id) ?? 0) + 1;
    this.holds.set(id, holders);
    if (holders === 1) this.toastService.pause(id);
  }

  protected release(id: number): void {
    const holders = (this.holds.get(id) ?? 0) - 1;
    if (holders > 0) {
      this.holds.set(id, holders);
      return;
    }
    this.holds.delete(id);
    this.toastService.resume(id);
  }

  protected dismiss(id: number): void {
    this.holds.delete(id);
    this.toastService.dismiss(id);
  }
}
