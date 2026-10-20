import { Component, Input } from '@angular/core';

export type ButtonVariant = 'primary' | 'secondary' | 'ghost' | 'danger';
export type ButtonSize = 'sm' | 'md' | 'lg';

@Component({
  selector: 'app-button',
  standalone: true,
  template: '<button [attr.type]="type" [attr.data-variant]="variant" [attr.data-size]="size" [disabled]="disabled"><ng-content /></button>',
  styles: [`
    button { min-height: 42px; padding: 0 16px; border: 1px solid transparent; border-radius: var(--radius-md); background: var(--color-primary); color: white; cursor: pointer; font-size: .9rem; font-weight: 650; transition: background-color 150ms ease, transform 150ms ease; }
    button:hover:not(:disabled) { background: var(--color-primary-dark); transform: translateY(-1px); }
    button:disabled { opacity: .55; cursor: not-allowed; }
    button[data-variant="secondary"] { border-color: var(--color-border); background: var(--color-surface); color: var(--color-text); }
    button[data-variant="secondary"]:hover:not(:disabled) { background: var(--color-background); }
    button[data-variant="ghost"] { background: transparent; color: var(--color-primary-dark); }
    button[data-variant="ghost"]:hover:not(:disabled) { background: var(--color-primary-light); }
    button[data-variant="danger"] { background: var(--color-danger); }
    button[data-size="sm"] { min-height: 34px; padding: 0 12px; font-size: .82rem; }
    button[data-size="lg"] { min-height: 50px; padding: 0 22px; }
  `],
})
export class ButtonComponent {
  @Input() variant: ButtonVariant = 'primary';
  @Input() size: ButtonSize = 'md';
  @Input() type: 'button' | 'submit' = 'button';
  @Input() disabled = false;
}
