import { Component } from '@angular/core';
import { RouterOutlet } from '@angular/router';
import { ToastHostComponent } from './shared/ui/toast-host/toast-host.component';

/**
 * La raíz monta el contenedor de los toasts **fuera del layout** y junto al `router-outlet`: así lo usan también las
 * pantallas administrativas y de autenticación, que no pintan la cabecera global, y un aviso sobrevive a una navegación.
 */
@Component({
  selector: 'app-root',
  standalone: true,
  imports: [RouterOutlet, ToastHostComponent],
  template: '<router-outlet /><app-toast-host />',
})
export class AppComponent {}
