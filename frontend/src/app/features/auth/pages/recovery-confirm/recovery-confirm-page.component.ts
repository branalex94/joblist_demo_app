import { Component, OnDestroy, inject, signal } from '@angular/core';
import { AbstractControl, FormBuilder, ReactiveFormsModule, ValidationErrors, Validators } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { AuthApiService } from '../../../../core/auth/auth-api.service';
import { ApiFailure } from '../../../../core/http/api-failure';
import { ButtonComponent } from '../../../../shared/ui/button/button.component';
import { ErrorStateComponent } from '../../../../shared/ui/request-state/error-state.component';
import { LoadingStateComponent } from '../../../../shared/ui/request-state/loading-state.component';
import {
  CODE_PATTERN,
  LoginNavigationState,
  PHONE_PATTERN,
  RECOVERY_GENERIC_MESSAGE,
  RECOVERY_RESEND_SECONDS,
  RecoveryNavigationState,
} from '../../recovery.constants';

const INVALID_CODE = 'VERIFICATION_CODE_INVALID';

function passwordsMatch(group: AbstractControl): ValidationErrors | null {
  const password = group.get('newPassword')?.value;
  const confirmation = group.get('confirmPassword')?.value;
  return password === confirmation ? null : { passwordMismatch: true };
}

@Component({
  selector: 'app-recovery-confirm-page',
  standalone: true,
  imports: [ReactiveFormsModule, RouterLink, ButtonComponent, ErrorStateComponent, LoadingStateComponent],
  templateUrl: './recovery-confirm-page.component.html',
  styleUrl: './recovery-confirm-page.component.css',
})
export class RecoveryConfirmPageComponent implements OnDestroy {
  private readonly fb = inject(FormBuilder).nonNullable;
  private readonly api = inject(AuthApiService);
  private readonly router = inject(Router);
  private timer: ReturnType<typeof setInterval> | null = null;
  readonly submitting = signal(false);
  readonly busyMessage = signal('Cambiando tu contraseña…');
  readonly errorMessage = signal<string | null>(null);
  readonly infoMessage = signal<string | null>(null);
  readonly secondsToResend = signal(0);
  readonly form = this.fb.group({
    phone: ['', [Validators.required, Validators.pattern(PHONE_PATTERN)]],
    code: ['', [Validators.required, Validators.pattern(CODE_PATTERN)]],
    newPassword: ['', [Validators.required, Validators.minLength(12), Validators.maxLength(72)]],
    confirmPassword: ['', [Validators.required]],
  }, { validators: passwordsMatch });

  constructor() {
    // El teléfono llega solo por estado de navegación (nunca por la URL) y sigue siendo editable. El estado queda
    // en `history.state`, así que sobrevive a una recarga; una entrada directa lo deja vacío.
    const state = (this.router.getCurrentNavigation()?.extras.state ?? history.state ?? {}) as RecoveryNavigationState;
    if (typeof state.phone === 'string') { this.form.controls.phone.setValue(state.phone); }
    // El cliente no sabe cuándo salió el último código: la espera solo corre si se acaba de pedir uno.
    if (state.fromRequest === true) { this.startCountdown(); }
  }

  ngOnDestroy(): void {
    this.stopCountdown();
  }

  submit(): void {
    this.clearMessages();
    if (this.form.invalid) { this.form.markAllAsTouched(); return; }
    const { phone, code, newPassword } = this.form.getRawValue();
    this.setBusy(true, 'Cambiando tu contraseña…');
    this.api.confirmRecovery({ phone, code, newPassword }).subscribe({
      next: () => {
        const state: LoginNavigationState = { passwordRecovered: true };
        void this.router.navigate(['/login'], { state });
      },
      error: (error: unknown) => {
        this.setBusy(false);
        if (error instanceof ApiFailure && error.code === INVALID_CODE) {
          // Conserva teléfono y contraseña; solo el código debe escribirse de nuevo.
          this.form.controls.code.reset('');
          this.errorMessage.set(`${error.message} Pide otro código para continuar.`);
          return;
        }
        this.errorMessage.set(error instanceof ApiFailure ? error.message : 'No fue posible cambiar la contraseña. Intenta nuevamente.');
      },
      complete: () => this.setBusy(false),
    });
  }

  resend(): void {
    this.clearMessages();
    const phone = this.form.controls.phone;
    if (phone.invalid) { phone.markAsTouched(); return; }
    if (this.secondsToResend() > 0) { return; }
    this.setBusy(true, 'Enviando tu solicitud…');
    this.api.startRecovery(phone.value).subscribe({
      next: () => {
        this.infoMessage.set(RECOVERY_GENERIC_MESSAGE);
        this.startCountdown();
      },
      error: (error: unknown) => {
        this.setBusy(false);
        this.errorMessage.set(error instanceof ApiFailure ? error.message : 'No fue posible procesar la solicitud. Intenta nuevamente.');
      },
      complete: () => this.setBusy(false),
    });
  }

  /** Deshabilita los controles (no solo el atributo) mientras una operación está en curso. */
  private setBusy(busy: boolean, message?: string): void {
    this.submitting.set(busy);
    if (message) { this.busyMessage.set(message); }
    if (busy) { this.form.disable(); } else { this.form.enable(); }
  }

  private startCountdown(): void {
    this.stopCountdown();
    this.secondsToResend.set(RECOVERY_RESEND_SECONDS);
    this.timer = setInterval(() => {
      const remaining = this.secondsToResend() - 1;
      this.secondsToResend.set(Math.max(remaining, 0));
      if (remaining <= 0) { this.stopCountdown(); }
    }, 1000);
  }

  private stopCountdown(): void {
    if (this.timer !== null) {
      clearInterval(this.timer);
      this.timer = null;
    }
  }

  private clearMessages(): void {
    this.errorMessage.set(null);
    this.infoMessage.set(null);
  }
}
