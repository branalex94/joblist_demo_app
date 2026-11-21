import { Component, inject } from '@angular/core';
import { SessionService } from '../../../../core/auth/session.service';
import { PublicDashboardComponent } from '../../components/public-dashboard/public-dashboard.component';
import { UserDashboardComponent } from '../../components/user-dashboard/user-dashboard.component';

/** Página de inicio (`/`): el dashboard de usuario con sesión y el público sin ella; sigue a la sesión en caliente. */
@Component({
  selector: 'app-home-page',
  standalone: true,
  imports: [PublicDashboardComponent, UserDashboardComponent],
  template: `@if (session.isAuthenticated()) { <app-user-dashboard /> } @else { <app-public-dashboard /> }`,
})
export class HomePageComponent {
  protected readonly session = inject(SessionService);
}
