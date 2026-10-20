import { Component, Input } from '@angular/core';

@Component({
  selector: 'app-error-state',
  standalone: true,
  template: '<div class="error-state" role="alert"><strong>No pudimos completar esta acción</strong><p>{{ message }}</p></div>',
  styles: [`
    .error-state { padding:16px; border:1px solid #efd1cf; border-radius:var(--radius-md); background:var(--color-error-light); color:#842f2f; }
    strong { font-size:.9rem; }
    p { margin:5px 0 0; font-size:.86rem; line-height:1.5; }
  `],
})
export class ErrorStateComponent {
  @Input() message = 'Intenta nuevamente en unos momentos.';
}
