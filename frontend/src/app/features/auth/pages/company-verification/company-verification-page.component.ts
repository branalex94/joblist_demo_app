import { LogoutButtonComponent } from '../../../../shared/ui/logout-button/logout-button.component';
import { Component, OnInit, inject, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { AccountApiService } from '../../../../core/auth/account-api.service';
import { AccountStatusResponse, CompanyVerificationResponse } from '../../../../core/auth/auth-api.service';
import { CompanyVerificationApiService } from '../../../../core/auth/company-verification-api.service';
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
  imports: [LogoutButtonComponent, ReactiveFormsModule, RouterLink, BadgeComponent, ButtonComponent, CardComponent, ErrorStateComponent, LoadingStateComponent],
  templateUrl: './company-verification-page.component.html',
  styleUrl: './company-verification-page.component.css',
})
export class CompanyVerificationPageComponent implements OnInit {
  private readonly accountApi = inject(AccountApiService);
  private readonly verificationApi = inject(CompanyVerificationApiService);
  private readonly fb = inject(FormBuilder).nonNullable;
  readonly account = signal<AccountStatusResponse | null>(null);
  readonly verification = signal<CompanyVerificationResponse | null>(null);
  readonly loading = signal(true);
  readonly submitting = signal(false);
  readonly errorMessage = signal<string | null>(null);
  readonly successMessage = signal<string | null>(null);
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
            if (verification.status === 'REJECTED') {
              this.form.setValue({ companyName: verification.companyName, taxId: verification.taxId, checkDigit: verification.checkDigit });
            }
          },
          error: (error: unknown) => {
            if (error instanceof ApiFailure && error.code === 'VERIFICATION_REQUEST_NOT_FOUND') { this.loading.set(false); return; }
            this.showError(error, 'No fue posible cargar la verificación.');
          },
          complete: () => this.loading.set(false),
        });
      },
      error: (error: unknown) => this.showError(error, 'No fue posible cargar tu cuenta.'),
    });
  }

  submit(): void {
    this.errorMessage.set(null);
    this.successMessage.set(null);
    if (this.form.invalid) { this.form.markAllAsTouched(); return; }
    this.submitting.set(true);
    this.verificationApi.requestVerification(this.form.getRawValue()).subscribe({
      next: (verification) => {
        this.verification.set(verification);
        this.successMessage.set('La solicitud quedó pendiente de revisión.');
      },
      error: (error: unknown) => this.showError(error, 'No fue posible enviar la solicitud.'),
      complete: () => this.submitting.set(false),
    });
  }

  labelFor(status: CompanyVerificationResponse['status']): string {
    return { PENDING: 'En revisión', VERIFIED: 'Verificada', REJECTED: 'Requiere ajustes' }[status];
  }

  variantFor(status: CompanyVerificationResponse['status']): BadgeVariant {
    const variants: Record<CompanyVerificationResponse['status'], BadgeVariant> = {
      PENDING: 'warning', VERIFIED: 'success', REJECTED: 'danger',
    };
    return variants[status];
  }

  private showError(error: unknown, fallback: string): void {
    this.errorMessage.set(error instanceof ApiFailure ? error.message : fallback);
    this.loading.set(false);
    this.submitting.set(false);
  }
}
