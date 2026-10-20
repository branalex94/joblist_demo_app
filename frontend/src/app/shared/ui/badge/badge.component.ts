import { ChangeDetectionStrategy, Component, Input } from '@angular/core';

export type BadgeVariant = 'neutral' | 'primary' | 'success' | 'warning' | 'danger' | 'info';

@Component({
  selector: 'app-badge',
  standalone: true,
  template: '<span [attr.data-variant]="variant"><ng-content /></span>',
  styles: [`
    span { display: inline-flex; align-items: center; min-height: 25px; padding: 3px 10px; border-radius: 999px; background: #edf0ed; color: var(--color-text-muted); font-size: .75rem; font-weight: 700; }
    span[data-variant="primary"] { background: var(--color-primary-light); color: var(--color-primary-dark); }
    span[data-variant="success"] { background: #e7f3ec; color: var(--color-success); }
    span[data-variant="warning"] { background: #fff2d9; color: var(--color-warning); }
    span[data-variant="danger"] { background: #f9e8e7; color: var(--color-danger); }
    span[data-variant="info"] { background: #e8f1f7; color: var(--color-info); }
  `],
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class BadgeComponent {
  @Input() variant: BadgeVariant = 'neutral';
}
