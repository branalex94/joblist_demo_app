import { finalize } from 'rxjs';
import { Component, OnInit, inject, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { AccountApiService } from '../../../../core/auth/account-api.service';
import { AccountStatusResponse } from '../../../../core/auth/auth-api.service';
import { ToastService } from '../../../../core/feedback/toast.service';
import { ApiFailure } from '../../../../core/http/api-failure';
import { BadgeComponent } from '../../../../shared/ui/badge/badge.component';
import { ButtonComponent } from '../../../../shared/ui/button/button.component';
import { CardComponent } from '../../../../shared/ui/card/card.component';
import { ErrorStateComponent } from '../../../../shared/ui/request-state/error-state.component';
import { LoadingStateComponent } from '../../../../shared/ui/request-state/loading-state.component';

@Component({
  selector: 'app-account-page',
  standalone: true,
  imports: [ReactiveFormsModule, RouterLink, BadgeComponent, ButtonComponent, CardComponent, ErrorStateComponent, LoadingStateComponent],
  templateUrl: './account-page.component.html',
  styleUrl: './account-page.component.css',
})
export class AccountPageComponent implements OnInit {
  private readonly api = inject(AccountApiService);
  private readonly fb = inject(FormBuilder).nonNullable;
  private readonly toasts = inject(ToastService);
  readonly account = signal<AccountStatusResponse | null>(null);
  readonly loading = signal(true);
  readonly saving = signal(false);
  /** El error de carga se queda arriba; el del guardado va junto al botón (punto 13) y el éxito lo informa un toast. */
  readonly loadError = signal<string | null>(null);
  readonly saveError = signal<string | null>(null);
  readonly form = this.fb.group({ fullName: ['', [Validators.required, Validators.minLength(2), Validators.maxLength(120)]] });

  ngOnInit(): void {
    this.api.getProfile().pipe(finalize(() => this.loading.set(false))).subscribe({
      next: (account) => { this.account.set(account); this.form.setValue({ fullName: account.fullName }); },
      error: (error: unknown) => this.loadError.set(error instanceof ApiFailure ? error.message : 'No fue posible cargar tu perfil.'),
    });
  }

  save(): void {
    this.saveError.set(null);
    if (this.form.invalid) { this.form.markAllAsTouched(); return; }
    this.saving.set(true);
    this.api.updateProfile(this.form.getRawValue().fullName).pipe(finalize(() => this.saving.set(false))).subscribe({
      next: (account) => { this.account.set(account); this.toasts.success('Tus cambios se guardaron.'); },
      error: (error: unknown) => this.saveError.set(error instanceof ApiFailure ? error.message : 'No fue posible guardar los cambios.'),
    });
  }
}
