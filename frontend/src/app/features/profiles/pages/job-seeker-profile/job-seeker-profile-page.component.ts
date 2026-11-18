import { LogoutButtonComponent } from '../../../../shared/ui/logout-button/logout-button.component';
import { Component, OnInit, inject, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { ApiHttpService } from '../../../../core/http/api-http.service';
import { ApiFailure } from '../../../../core/http/api-failure';
import {
  EXPERIENCE_RANGE_OPTIONS, ExperienceRange, MAX_SKILL_TYPES, NO_SKILLS, SKILL_TYPE_OPTIONS, SkillType,
} from '../../../../core/profiles/profile-labels';
import { ButtonComponent } from '../../../../shared/ui/button/button.component';
import { CardComponent } from '../../../../shared/ui/card/card.component';
import { ErrorStateComponent } from '../../../../shared/ui/request-state/error-state.component';
import { LoadingStateComponent } from '../../../../shared/ui/request-state/loading-state.component';
import { MultiSelectComponent } from '../../../../shared/ui/multi-select/multi-select.component';

interface JobProfile {
  fullName: string; skills: string; experience: string; bio: string;
  available: boolean; publiclyVisible: boolean;
  experienceRange: ExperienceRange | null; skillTypes: SkillType[]; updatedAt: string;
}

/** Cuerpo del PUT: el rango es opcional (null) y el tipo de habilidad es obligatorio (de uno a tres). */
interface SaveProfileBody {
  skills: string; experience: string; bio: string; available: boolean; publiclyVisible: boolean;
  experienceRange: ExperienceRange | null; skillTypes: SkillType[];
}

@Component({
  selector: 'app-job-seeker-profile-page', standalone: true,
  imports: [LogoutButtonComponent, 
    ReactiveFormsModule, RouterLink, ButtonComponent, CardComponent, ErrorStateComponent, LoadingStateComponent,
    MultiSelectComponent,
  ],
  templateUrl: './job-seeker-profile-page.component.html',
  styleUrl: './job-seeker-profile-page.component.css',
})
export class JobSeekerProfilePageComponent implements OnInit {
  private readonly api = inject(ApiHttpService);
  private readonly fb = inject(FormBuilder).nonNullable;
  readonly rangeOptions = EXPERIENCE_RANGE_OPTIONS;
  readonly skillOptions = SKILL_TYPE_OPTIONS;
  readonly maxSkillTypes = MAX_SKILL_TYPES;
  readonly noSkills = NO_SKILLS;
  readonly loading = signal(true); readonly saving = signal(false);
  readonly error = signal<string | null>(null); readonly success = signal<string | null>(null);
  /** Perfil anterior a las etiquetas: existe pero no tiene ningún tipo de habilidad guardado. */
  readonly legacyProfile = signal(false);
  readonly form = this.fb.group({
    skills: ['', [Validators.required, Validators.maxLength(2000)]],
    experience: ['', [Validators.required, Validators.maxLength(4000)]],
    bio: ['', [Validators.required, Validators.maxLength(1200)]],
    available: [true], publiclyVisible: [false],
    experienceRange: ['' as ExperienceRange | ''],
    skillTypes: [[] as SkillType[], [Validators.required, Validators.maxLength(MAX_SKILL_TYPES)]],
  });

  ngOnInit(): void {
    this.api.get<JobProfile | null>('/profiles/me').subscribe({
      next: (profile) => {
        if (!profile) return;
        this.form.patchValue({ ...profile, experienceRange: profile.experienceRange ?? '', skillTypes: profile.skillTypes ?? [] });
        this.legacyProfile.set((profile.skillTypes ?? []).length === 0);
      },
      error: (failure: unknown) => { if (!(failure instanceof ApiFailure && failure.status === 404)) this.error.set(failure instanceof ApiFailure ? failure.message : 'No fue posible cargar el perfil.'); },
      complete: () => this.loading.set(false),
    });
  }

  setSkillTypes(values: string[]): void {
    this.form.controls.skillTypes.setValue(values as SkillType[]);
    this.form.controls.skillTypes.markAsDirty();
  }

  save(): void {
    this.error.set(null); this.success.set(null);
    if (this.form.invalid) { this.form.markAllAsTouched(); return; }
    this.saving.set(true);
    const { experienceRange, ...rest } = this.form.getRawValue();
    const body: SaveProfileBody = { ...rest, experienceRange: experienceRange || null };
    this.api.put<JobProfile, SaveProfileBody>('/profiles/me', body).subscribe({
      next: () => { this.legacyProfile.set(false); this.success.set('Tu perfil laboral se guardó correctamente.'); },
      error: (failure: unknown) => { this.error.set(failure instanceof ApiFailure ? failure.message : 'No fue posible guardar el perfil.'); this.saving.set(false); },
      complete: () => this.saving.set(false),
    });
  }
}
