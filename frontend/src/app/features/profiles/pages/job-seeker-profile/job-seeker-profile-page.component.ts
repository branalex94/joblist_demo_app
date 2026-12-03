import { Component, OnInit, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { finalize } from 'rxjs';
import { ApiHttpService } from '../../../../core/http/api-http.service';
import { ToastService } from '../../../../core/feedback/toast.service';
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

/** Mensajes de la validación propia de los campos de texto. El tipo de habilidad ya explica su error en su ayuda. */
const FIELD_MESSAGES: Partial<Record<string, string>> = {
  skills: 'Escribe tus habilidades, hasta 2000 caracteres.',
  experience: 'Cuenta tu experiencia, hasta 4000 caracteres.',
  bio: 'Escribe una breve presentación, hasta 1200 caracteres.',
};

@Component({
  selector: 'app-job-seeker-profile-page', standalone: true,
  imports: [ReactiveFormsModule, ButtonComponent, CardComponent, ErrorStateComponent, LoadingStateComponent,
    MultiSelectComponent,
  ],
  templateUrl: './job-seeker-profile-page.component.html',
  styleUrl: './job-seeker-profile-page.component.css',
})
export class JobSeekerProfilePageComponent implements OnInit {
  private readonly api = inject(ApiHttpService);
  private readonly toasts = inject(ToastService);
  private readonly fb = inject(FormBuilder).nonNullable;
  readonly rangeOptions = EXPERIENCE_RANGE_OPTIONS;
  readonly skillOptions = SKILL_TYPE_OPTIONS;
  readonly maxSkillTypes = MAX_SKILL_TYPES;
  readonly noSkills = NO_SKILLS;
  readonly loading = signal(true); readonly saving = signal(false);
  /** Error al cargar el perfil propio: se muestra arriba. */
  readonly loadError = signal<string | null>(null);
  /** Error general del guardado y mensaje de éxito: se muestran junto al botón de guardado. */
  readonly formError = signal<string | null>(null); 
  /** Errores del servidor por campo (`details` de un 400): se muestran bajo el campo. */
  readonly fieldErrors = signal<Record<string, string>>({});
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

  constructor() {
    // El error del servidor de un campo deja de valer en cuanto la persona cambia ese campo.
    for (const name of Object.keys(this.form.controls)) {
      this.form.get(name)!.valueChanges.pipe(takeUntilDestroyed()).subscribe(() => this.clearFieldError(name));
    }
  }

  /** Mensaje bajo un campo: el de su validación propia si fue tocado y es inválido, o el que devolvió el servidor. */
  fieldError(name: string): string | null {
    const control = this.form.get(name);
    if (control?.invalid && control.touched) return FIELD_MESSAGES[name] ?? null;
    return this.fieldErrors()[name] ?? null;
  }

  ngOnInit(): void {
    this.api.get<JobProfile | null>('/profiles/me').pipe(finalize(() => this.loading.set(false))).subscribe({
      next: (profile) => {
        if (!profile) return;
        this.form.patchValue({ ...profile, experienceRange: profile.experienceRange ?? '', skillTypes: profile.skillTypes ?? [] });
        this.legacyProfile.set((profile.skillTypes ?? []).length === 0);
      },
      error: (failure: unknown) => { if (!(failure instanceof ApiFailure && failure.status === 404)) this.loadError.set(failure instanceof ApiFailure ? failure.message : 'No fue posible cargar el perfil.'); },
    });
  }

  setSkillTypes(values: string[]): void {
    this.form.controls.skillTypes.setValue(values as SkillType[]);
    this.form.controls.skillTypes.markAsDirty();
  }

  save(): void {
    this.formError.set(null); this.fieldErrors.set({});
    if (this.form.invalid) { this.form.markAllAsTouched(); return; }
    this.saving.set(true);
    const { experienceRange, ...rest } = this.form.getRawValue();
    const body: SaveProfileBody = { ...rest, experienceRange: experienceRange || null };
    this.api.put<JobProfile, SaveProfileBody>('/profiles/me', body).pipe(finalize(() => this.saving.set(false))).subscribe({
      next: () => { this.legacyProfile.set(false); this.toasts.success('Tu perfil laboral se guardó correctamente.'); },
      error: (failure: unknown) => this.showSaveError(failure),
    });
  }

  /** Reparte el error del guardado: los `details` de campos del formulario van bajo su campo y el resto junto al botón. */
  private showSaveError(failure: unknown): void {
    if (!(failure instanceof ApiFailure)) { this.formError.set('No fue posible guardar el perfil.'); return; }
    const byField: Record<string, string> = {};
    let unassigned = failure.details.length === 0;
    for (const detail of failure.details) {
      if (detail.field in this.form.controls) byField[detail.field] ??= detail.message; else unassigned = true;
    }
    this.fieldErrors.set(byField);
    if (unassigned) this.formError.set(failure.message);
  }

  private clearFieldError(name: string): void {
    if (!(name in this.fieldErrors())) return;
    this.fieldErrors.update(({ [name]: _removed, ...rest }) => rest);
  }
}
