import { Component, inject, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { ButtonComponent } from '../../../../shared/ui/button/button.component';
import { ErrorStateComponent } from '../../../../shared/ui/request-state/error-state.component';
import { LoadingStateComponent } from '../../../../shared/ui/request-state/loading-state.component';
import { SessionService } from '../../../../core/auth/session.service';
import { ApiFailure } from '../../../../core/http/api-failure';
import { DEFAULT_DESTINATION } from '../../../../core/navigation/default-destination';
import { LoginNavigationState } from '../../recovery.constants';

@Component({
  selector: 'app-login-page',
  standalone: true,
  imports: [ReactiveFormsModule, RouterLink, ButtonComponent, ErrorStateComponent, LoadingStateComponent],
  templateUrl: './login-page.component.html',
  styleUrl: './login-page.component.css',
})
export class LoginPageComponent {
  private readonly fb = inject(FormBuilder).nonNullable;
  private readonly session = inject(SessionService);
  private readonly router = inject(Router);
  private readonly route = inject(ActivatedRoute);
  readonly submitting = signal(false);
  readonly errorMessage = signal<string | null>(null);
  /** Solo se muestra cuando se llega desde una recuperación exitosa; el estado de navegación no va en la URL. */
  readonly passwordRecovered = signal(
    ((this.router.getCurrentNavigation()?.extras.state ?? history.state ?? {}) as LoginNavigationState).passwordRecovered === true);
  /** Se muestra una sola vez, cuando el servidor rechazó la renovación de una sesión que existía. */
  readonly sessionExpired = signal(this.session.consumeSessionExpired());
  readonly form = this.fb.group({
    phone: ['', [Validators.required, Validators.pattern(/^\+?[1-9]\d{7,14}$/)]],
    password: ['', [Validators.required, Validators.maxLength(72)]],
  });

  submit(): void {
    this.errorMessage.set(null);
    if (this.form.invalid) { this.form.markAllAsTouched(); return; }
    this.submitting.set(true);
    this.session.login(this.form.getRawValue()).subscribe({
      next: () => {
        const destination = this.route.snapshot.queryParamMap.get('returnUrl') || DEFAULT_DESTINATION;
        void this.router.navigateByUrl(destination);
      },
      error: (error: unknown) => {
        this.errorMessage.set(error instanceof ApiFailure ? error.message : 'No fue posible iniciar sesión. Intenta nuevamente.');
        this.submitting.set(false);
      },
      complete: () => this.submitting.set(false),
    });
  }
}
