import { Component, inject, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { AuthApiService } from '../../../../core/auth/auth-api.service';
import { ApiFailure } from '../../../../core/http/api-failure';
import { ButtonComponent } from '../../../../shared/ui/button/button.component';
import { ErrorStateComponent } from '../../../../shared/ui/request-state/error-state.component';
import { LoadingStateComponent } from '../../../../shared/ui/request-state/loading-state.component';
import { PHONE_PATTERN, RECOVERY_GENERIC_MESSAGE, RecoveryNavigationState } from '../../recovery.constants';

@Component({
  selector: 'app-recovery-request-page',
  standalone: true,
  imports: [ReactiveFormsModule, RouterLink, ButtonComponent, ErrorStateComponent, LoadingStateComponent],
  templateUrl: './recovery-request-page.component.html',
  styleUrl: './recovery-request-page.component.css',
})
export class RecoveryRequestPageComponent {
  private readonly fb = inject(FormBuilder).nonNullable;
  private readonly api = inject(AuthApiService);
  private readonly router = inject(Router);
  readonly genericMessage = RECOVERY_GENERIC_MESSAGE;
  readonly submitting = signal(false);
  readonly requested = signal(false);
  readonly errorMessage = signal<string | null>(null);
  readonly form = this.fb.group({
    phone: ['', [Validators.required, Validators.pattern(PHONE_PATTERN)]],
  });

  submit(): void {
    this.errorMessage.set(null);
    if (this.form.invalid) { this.form.markAllAsTouched(); return; }
    const phone = this.form.controls.phone.value;
    this.setBusy(true);
    this.api.startRecovery(phone).subscribe({
      next: () => this.requested.set(true),
      error: (error: unknown) => {
        this.errorMessage.set(error instanceof ApiFailure ? error.message : 'No fue posible procesar la solicitud. Intenta nuevamente.');
        this.setBusy(false);
      },
      complete: () => this.setBusy(false),
    });
  }

  /** Deshabilita el control (no solo el atributo) mientras la solicitud está en curso. */
  private setBusy(busy: boolean): void {
    this.submitting.set(busy);
    if (busy) { this.form.disable(); } else { this.form.enable(); }
  }

  /** Lleva a la confirmación con el teléfono ya cargado; solo viaja por el estado de navegación, nunca por la URL. */
  continueToConfirmation(): void {
    const state: RecoveryNavigationState = { phone: this.form.controls.phone.value, fromRequest: true };
    void this.router.navigate(['/recovery/confirm'], { state });
  }

  /** Para quien ya tiene un código: no envía ninguna solicitud. */
  alreadyHaveCode(): void {
    const phone = this.form.controls.phone.value;
    const state: RecoveryNavigationState = this.form.controls.phone.valid ? { phone } : {};
    void this.router.navigate(['/recovery/confirm'], { state });
  }
}
