import { Component, OnInit, inject, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { AccountApiService } from '../../../../core/auth/account-api.service';
import { AccountStatusResponse } from '../../../../core/auth/auth-api.service';
import { ApiFailure } from '../../../../core/http/api-failure';
import { AdminLinkComponent } from '../../../../shared/ui/admin-link/admin-link.component';
import { BadgeComponent } from '../../../../shared/ui/badge/badge.component';
import { ButtonComponent } from '../../../../shared/ui/button/button.component';
import { CardComponent } from '../../../../shared/ui/card/card.component';
import { ErrorStateComponent } from '../../../../shared/ui/request-state/error-state.component';
import { LoadingStateComponent } from '../../../../shared/ui/request-state/loading-state.component';
import { LogoutButtonComponent } from '../../../../shared/ui/logout-button/logout-button.component';

@Component({
  selector: 'app-account-page',
  standalone: true,
  imports: [ReactiveFormsModule, RouterLink, AdminLinkComponent, BadgeComponent, ButtonComponent, CardComponent, ErrorStateComponent, LoadingStateComponent, LogoutButtonComponent],
  templateUrl: './account-page.component.html',
  styleUrl: './account-page.component.css',
})
export class AccountPageComponent implements OnInit {
  private readonly api = inject(AccountApiService);
  private readonly fb = inject(FormBuilder).nonNullable;
  readonly account = signal<AccountStatusResponse | null>(null);
  readonly loading = signal(true);
  readonly saving = signal(false);
  readonly errorMessage = signal<string | null>(null);
  readonly successMessage = signal<string | null>(null);
  readonly form = this.fb.group({ fullName: ['', [Validators.required, Validators.minLength(2), Validators.maxLength(120)]] });

  ngOnInit(): void {
    this.api.getProfile().subscribe({
      next: (account) => { this.account.set(account); this.form.setValue({ fullName: account.fullName }); },
      error: (error: unknown) => this.showError(error, 'No fue posible cargar tu perfil.'),
      complete: () => this.loading.set(false),
    });
  }

  save(): void {
    this.errorMessage.set(null);
    this.successMessage.set(null);
    if (this.form.invalid) { this.form.markAllAsTouched(); return; }
    this.saving.set(true);
    this.api.updateProfile(this.form.getRawValue().fullName).subscribe({
      next: (account) => { this.account.set(account); this.successMessage.set('Tus cambios se guardaron.'); },
      error: (error: unknown) => this.showError(error, 'No fue posible guardar los cambios.'),
      complete: () => this.saving.set(false),
    });
  }

  private showError(error: unknown, fallback: string): void {
    this.errorMessage.set(error instanceof ApiFailure ? error.message : fallback);
    this.loading.set(false);
    this.saving.set(false);
  }
}
