import { Component, inject, signal } from '@angular/core';
import { finalize } from 'rxjs';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { AuthApiService } from '../../../../core/auth/auth-api.service';
import { ToastService } from '../../../../core/feedback/toast.service';
import { ApiFailure } from '../../../../core/http/api-failure';
import { ButtonComponent } from '../../../../shared/ui/button/button.component';
import { ErrorStateComponent } from '../../../../shared/ui/request-state/error-state.component';
import { LoadingStateComponent } from '../../../../shared/ui/request-state/loading-state.component';

@Component({
  selector: 'app-register-page',
  standalone: true,
  imports: [ReactiveFormsModule, RouterLink, ButtonComponent, ErrorStateComponent, LoadingStateComponent],
  templateUrl: './register-page.component.html',
  styleUrl: './register-page.component.css',
})
export class RegisterPageComponent {
  private readonly fb = inject(FormBuilder).nonNullable;
  private readonly api = inject(AuthApiService);
  private readonly router = inject(Router);
  private readonly toasts = inject(ToastService);
  readonly submitting = signal(false);
  readonly awaitingCode = signal(false);
  readonly pendingPhone = signal('');
  readonly errorMessage = signal<string | null>(null);
  /** El aviso de reenvío es una instrucción que se puede releer (no revela si el número existe): se queda en la pantalla. */
  readonly resendNotice = signal<string | null>(null);
  readonly form = this.fb.group({
    fullName: ['', [Validators.required, Validators.minLength(2), Validators.maxLength(120)]],
    phone: ['', [Validators.required, Validators.pattern(/^\+?[1-9]\d{7,14}$/)]],
    password: ['', [Validators.required, Validators.minLength(12), Validators.maxLength(72)]],
    termsAccepted: [false, Validators.requiredTrue],
  });
  readonly codeForm = this.fb.group({ code: ['', [Validators.required, Validators.pattern(/^\d{6}$/)]] });

  register(): void {
    this.clearMessages();
    if (this.form.invalid) { this.form.markAllAsTouched(); return; }
    this.submitting.set(true);
    const request = this.form.getRawValue();
    this.api.register(request).pipe(finalize(() => this.submitting.set(false))).subscribe({
      next: () => { this.pendingPhone.set(request.phone); this.awaitingCode.set(true); },
      error: (error: unknown) => this.showError(error, 'No fue posible crear la cuenta.'),
    });
  }

  /** El éxito se informa con un toast del servicio raíz, que sigue visible tras navegar a `/login`. */
  verify(): void {
    this.clearMessages();
    if (this.codeForm.invalid) { this.codeForm.markAllAsTouched(); return; }
    this.submitting.set(true);
    this.api.verifyPhone({ phone: this.pendingPhone(), ...this.codeForm.getRawValue() }).pipe(finalize(() => this.submitting.set(false))).subscribe({
      next: () => {
        this.toasts.success('Teléfono verificado. Ya puedes iniciar sesión.');
        void this.router.navigate(['/login']);
      },
      error: (error: unknown) => this.showError(error, 'No fue posible verificar el teléfono.'),
    });
  }

  resend(): void {
    this.clearMessages();
    this.submitting.set(true);
    this.api.resendVerification(this.pendingPhone()).pipe(finalize(() => this.submitting.set(false))).subscribe({
      next: () => this.resendNotice.set('Si puedes recibir otro código, te lo enviaremos en breve.'),
      error: (error: unknown) => this.showError(error, 'No fue posible reenviar el código.'),
    });
  }

  private showError(error: unknown, fallback: string): void {
    this.errorMessage.set(error instanceof ApiFailure ? error.message : fallback);
  }

  private clearMessages(): void {
    this.errorMessage.set(null);
    this.resendNotice.set(null);
  }
}
