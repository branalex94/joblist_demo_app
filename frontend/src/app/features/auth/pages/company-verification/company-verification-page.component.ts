import { finalize } from 'rxjs';
import { Component, OnInit, inject, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { AccountApiService } from '../../../../core/auth/account-api.service';
import { AccountStatusResponse, CompanyVerificationResponse } from '../../../../core/auth/auth-api.service';
import { CompanyVerificationApiService } from '../../../../core/auth/company-verification-api.service';
import { ToastService } from '../../../../core/feedback/toast.service';
import { ApiFailure } from '../../../../core/http/api-failure';
import { formatTaxId, splitTaxId } from '../../../../core/auth/tax-id';
import { BadgeComponent, BadgeVariant } from '../../../../shared/ui/badge/badge.component';
import { ButtonComponent } from '../../../../shared/ui/button/button.component';
import { CardComponent } from '../../../../shared/ui/card/card.component';
import { ErrorStateComponent } from '../../../../shared/ui/request-state/error-state.component';
import { LoadingStateComponent } from '../../../../shared/ui/request-state/loading-state.component';

@Component({
  selector: 'app-company-verification-page',
  standalone: true,
  imports: [ReactiveFormsModule, BadgeComponent, ButtonComponent, CardComponent, ErrorStateComponent, LoadingStateComponent],
  templateUrl: './company-verification-page.component.html',
  styleUrl: './company-verification-page.component.css',
})
export class CompanyVerificationPageComponent implements OnInit {
  private readonly accountApi = inject(AccountApiService);
  private readonly verificationApi = inject(CompanyVerificationApiService);
  private readonly fb = inject(FormBuilder).nonNullable;
  private readonly toasts = inject(ToastService);
  readonly account = signal<AccountStatusResponse | null>(null);
  readonly verification = signal<CompanyVerificationResponse | null>(null);
  readonly loading = signal(true);
  readonly submitting = signal(false);
  /** El error de carga se queda arriba; el del envío va junto al botón (punto 13) y el éxito lo informa un toast. */
  readonly loadError = signal<string | null>(null);
  readonly submitError = signal<string | null>(null);
  readonly form = this.fb.group({
    companyName: ['', [Validators.required, Validators.minLength(2), Validators.maxLength(160)]],
    taxId: ['', [Validators.required, Validators.pattern(/^[0-9]{5,15}$/)]],
    checkDigit: ['', [Validators.required, Validators.pattern(/^[0-9]$/)]],
  });

  readonly formatTaxId = formatTaxId;

  /** Si la persona escribe o pega «900.123.456-7», el dígito pasa solo a su campo. */
  onTaxIdInput(value: string): void {
    const split = splitTaxId(value);
    this.form.controls.taxId.setValue(split.taxId);
    if (split.checkDigit !== null) { this.form.controls.checkDigit.setValue(split.checkDigit); }
  }

  ngOnInit(): void {
    this.accountApi.getProfile().subscribe({
      next: (account) => {
        this.account.set(account);
        this.verificationApi.getOwn().subscribe({
          next: (verification) => {
            this.verification.set(verification);
            if (verification.status === 'REJECTED' || verification.status === 'REVOKED') {
              this.form.setValue({ companyName: verification.companyName, taxId: verification.taxId, checkDigit: verification.checkDigit });
            }
          },
          error: (error: unknown) => {
            if (error instanceof ApiFailure && error.code === 'VERIFICATION_REQUEST_NOT_FOUND') { this.loading.set(false); return; }
            this.showLoadError(error, 'No fue posible cargar la verificación.');
          },
          complete: () => this.loading.set(false),
        });
      },
      error: (error: unknown) => this.showLoadError(error, 'No fue posible cargar tu cuenta.'),
    });
  }

  submit(): void {
    this.submitError.set(null);
    if (this.form.invalid) { this.form.markAllAsTouched(); return; }
    this.submitting.set(true);
    this.verificationApi.requestVerification(this.form.getRawValue()).pipe(finalize(() => this.submitting.set(false))).subscribe({
      next: (verification) => {
        this.verification.set(verification);
        this.toasts.success('La solicitud quedó pendiente de revisión.');
      },
      error: (error: unknown) =>
        this.submitError.set(error instanceof ApiFailure ? error.message : 'No fue posible enviar la solicitud.'),
    });
  }

  labelFor(status: CompanyVerificationResponse['status']): string {
    return { PENDING: 'En revisión', VERIFIED: 'Verificada', REJECTED: 'Requiere ajustes', REVOKED: 'Verificación revocada' }[status];
  }

  variantFor(status: CompanyVerificationResponse['status']): BadgeVariant {
    const variants: Record<CompanyVerificationResponse['status'], BadgeVariant> = {
      PENDING: 'warning', VERIFIED: 'success', REJECTED: 'danger', REVOKED: 'danger',
    };
    return variants[status];
  }

  private showLoadError(error: unknown, fallback: string): void {
    this.loadError.set(error instanceof ApiFailure ? error.message : fallback);
    this.loading.set(false);
  }
}
