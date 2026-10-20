import { Component, Input } from '@angular/core';

@Component({
  selector: 'app-loading-state',
  standalone: true,
  template: '<div class="loading" role="status"><span class="spinner" aria-hidden="true"></span><span>{{ message }}</span></div>',
  styles: [`
    .loading { display:flex; align-items:center; gap:10px; color:var(--color-text-muted); font-size:.9rem; }
    .spinner { width:18px; height:18px; border:2px solid var(--color-primary-light); border-top-color:var(--color-primary); border-radius:50%; animation:spin .75s linear infinite; }
    @keyframes spin { to { transform:rotate(360deg); } }
    @media (prefers-reduced-motion: reduce) { .spinner { animation-duration:2s; } }
  `],
})
export class LoadingStateComponent {
  @Input() message = 'Cargando…';
}
