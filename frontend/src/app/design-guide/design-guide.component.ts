import { Component } from '@angular/core';
import { RouterLink } from '@angular/router';
import { BadgeComponent, BadgeVariant } from '../shared/ui/badge/badge.component';
import { ButtonComponent, ButtonVariant } from '../shared/ui/button/button.component';
import { CardComponent } from '../shared/ui/card/card.component';

@Component({
  selector: 'app-design-guide',
  standalone: true,
  imports: [RouterLink, BadgeComponent, ButtonComponent, CardComponent],
  templateUrl: './design-guide.component.html',
  styleUrl: './design-guide.component.css',
})
export class DesignGuideComponent {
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
