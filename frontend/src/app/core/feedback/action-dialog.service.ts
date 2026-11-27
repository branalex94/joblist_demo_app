import { ApplicationRef, EnvironmentInjector, Injectable, Injector, afterNextRender, createComponent, inject } from '@angular/core';
import { Observable, Subscription } from 'rxjs';
import { ActionDialogComponent } from '../../shared/ui/action-dialog/action-dialog.component';
import { ActionDialogConfig } from './action-dialog.model';
import { ToastService } from './toast.service';

/**
 * Abre el diálogo de una acción sobre un registro (`add-action-dialogs`). La pantalla describe la acción con una
 * {@link ActionDialogConfig} y se suscribe al resultado; el diálogo y este servicio se ocupan del resto: el envío, el
 * error dentro del diálogo, el cierre bloqueado, el toast de éxito y el foco.
 *
 * El `Observable` es frío: el diálogo se abre al suscribirse. **Emite el resultado una vez, si la acción tiene éxito, y
 * completa; si la persona cancela, completa sin emitir.** Cancelar la suscripción antes de tiempo cierra el diálogo.
 */
@Injectable({ providedIn: 'root' })
export class ActionDialogService {
  private readonly environmentInjector = inject(EnvironmentInjector);
  private readonly injector = inject(Injector);
  private readonly appRef = inject(ApplicationRef);
  private readonly toasts = inject(ToastService);

  open<T>(config: ActionDialogConfig<T>): Observable<T> {
    return new Observable<T>((subscriber) => {
      const opener = this.focusedControl();
      const ref = createComponent(ActionDialogComponent, { environmentInjector: this.environmentInjector });
      ref.instance.config = config as ActionDialogConfig<unknown>;
      this.appRef.attachView(ref.hostView);
      document.body.appendChild(ref.location.nativeElement);
      ref.changeDetectorRef.detectChanges();

      let disposed = false;
      /** Cierra el diálogo y lo destruye; se puede llamar más de una vez. */
      const dispose = () => {
        if (disposed) return;
        disposed = true;
        ref.instance.close();
        this.appRef.detachView(ref.hostView);
        ref.destroy();
        (ref.location.nativeElement as HTMLElement).remove();
      };

      const events = new Subscription();
      events.add(
        ref.instance.succeeded.subscribe((result) => {
          // Cierra primero y avisa después: un toast no puede aparecer sobre un diálogo modal abierto.
          dispose();
          this.toasts.success(config.successMessage(result as T));
          subscriber.next(result as T);
          subscriber.complete();
          this.restoreFocus(opener, config.returnFocus);
        }),
      );
      events.add(
        ref.instance.cancelled.subscribe(() => {
          dispose();
          subscriber.complete();
          this.restoreFocus(opener, config.returnFocus);
        }),
      );

      ref.instance.open();

      return () => {
        events.unsubscribe();
        dispose();
      };
    });
  }

  /** El control que tiene el foco al abrir el diálogo: a él se vuelve al cerrarlo. */
  private focusedControl(): HTMLElement | null {
    const active = document.activeElement;
    return active instanceof HTMLElement && active !== document.body ? active : null;
  }

  /**
   * Devuelve el foco tras el siguiente render, cuando la pantalla ya aplicó el resultado: al control que abrió el
   * diálogo si sigue en la página; si no (la acción cambió los botones de la fila o la quitó del listado), al destino
   * que indicó la pantalla y, a falta de él, al encabezado de la página.
   */
  private restoreFocus(opener: HTMLElement | null, returnFocus?: () => HTMLElement | null): void {
    afterNextRender(
      () => {
        const target = opener?.isConnected ? opener : (returnFocus?.() ?? this.pageHeading());
        target?.focus();
      },
      { injector: this.injector },
    );
  }

  /** El encabezado de la pantalla, enfocable por código aunque no sea interactivo. */
  private pageHeading(): HTMLElement | null {
    const heading = document.querySelector<HTMLElement>('main h1, h1');
    if (heading && !heading.hasAttribute('tabindex')) heading.setAttribute('tabindex', '-1');
    return heading;
  }
}
