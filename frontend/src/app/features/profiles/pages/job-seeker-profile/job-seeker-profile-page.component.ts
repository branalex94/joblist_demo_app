import { Component, OnInit, inject, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { ApiHttpService } from '../../../../core/http/api-http.service';
import { ApiFailure } from '../../../../core/http/api-failure';
import { ButtonComponent } from '../../../../shared/ui/button/button.component';
import { CardComponent } from '../../../../shared/ui/card/card.component';
import { ErrorStateComponent } from '../../../../shared/ui/request-state/error-state.component';
import { LoadingStateComponent } from '../../../../shared/ui/request-state/loading-state.component';

interface JobProfile {
  fullName: string; skills: string; experience: string; bio: string;
  available: boolean; publiclyVisible: boolean; updatedAt: string;
}

@Component({
  selector: 'app-job-seeker-profile-page', standalone: true,
  imports: [ReactiveFormsModule, RouterLink, ButtonComponent, CardComponent, ErrorStateComponent, LoadingStateComponent],
  templateUrl: './job-seeker-profile-page.component.html',
  styleUrl: './job-seeker-profile-page.component.css',
})
export class JobSeekerProfilePageComponent implements OnInit {
  private readonly api = inject(ApiHttpService);
  private readonly fb = inject(FormBuilder).nonNullable;
  readonly loading = signal(true); readonly saving = signal(false);
  readonly error = signal<string | null>(null); readonly success = signal<string | null>(null);
  readonly form = this.fb.group({ skills: ['', [Validators.required, Validators.maxLength(2000)]], experience: ['', [Validators.required, Validators.maxLength(4000)]], bio: ['', [Validators.required, Validators.maxLength(1200)]], available: [true], publiclyVisible: [false] });

  ngOnInit(): void {
    this.api.get<JobProfile | null>('/profiles/me').subscribe({
      next: (profile) => { if (profile) this.form.patchValue(profile); },
      error: (failure: unknown) => { if (!(failure instanceof ApiFailure && failure.status === 404)) this.error.set(failure instanceof ApiFailure ? failure.message : 'No fue posible cargar el perfil.'); },
      complete: () => this.loading.set(false),
    });
  }
  save(): void {
    this.error.set(null); this.success.set(null);
    if (this.form.invalid) { this.form.markAllAsTouched(); return; }
    this.saving.set(true);
    this.api.put<JobProfile, { skills: string; experience: string; bio: string; available: boolean; publiclyVisible: boolean }>('/profiles/me', this.form.getRawValue()).subscribe({
      next: () => this.success.set('Tu perfil laboral se guardó correctamente.'),
      error: (failure: unknown) => { this.error.set(failure instanceof ApiFailure ? failure.message : 'No fue posible guardar el perfil.'); this.saving.set(false); },
      complete: () => this.saving.set(false),
    });
  }
}
