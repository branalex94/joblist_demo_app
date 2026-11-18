import { LogoutButtonComponent } from '../../../../shared/ui/logout-button/logout-button.component';
import { Component, OnInit, inject, signal } from '@angular/core';
import { DatePipe } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { ApiFailure } from '../../../../core/http/api-failure';
import { Page } from '../../../../core/models/page.model';
import {
  EXPERIENCE_RANGE_OPTIONS, ExperienceRange, SKILL_TYPE_OPTIONS, SkillType, experienceRangeLabel, skillTypeLabel,
} from '../../../../core/profiles/profile-labels';
import { ProfileSort, ProfilesApiService, PublicProfile } from '../../../../core/profiles/profiles-api.service';
import { BadgeComponent } from '../../../../shared/ui/badge/badge.component';
import { ButtonComponent } from '../../../../shared/ui/button/button.component';
import { CardComponent } from '../../../../shared/ui/card/card.component';
import { ErrorStateComponent } from '../../../../shared/ui/request-state/error-state.component';
import { LoadingStateComponent } from '../../../../shared/ui/request-state/loading-state.component';
import { MultiSelectComponent } from '../../../../shared/ui/multi-select/multi-select.component';

@Component({
  selector: 'app-profile-search-page', standalone: true,
  imports: [LogoutButtonComponent, 
    DatePipe, FormsModule, RouterLink, BadgeComponent, CardComponent, ButtonComponent, ErrorStateComponent,
    LoadingStateComponent, MultiSelectComponent,
  ],
  templateUrl: './profile-search-page.component.html',
  styleUrl: './profile-search-page.component.css',
})
export class ProfileSearchPageComponent implements OnInit {
  private readonly api = inject(ProfilesApiService);
  readonly results = signal<Page<PublicProfile> | null>(null);
  readonly loading = signal(false);
  readonly error = signal<string | null>(null);
  readonly rangeOptions = EXPERIENCE_RANGE_OPTIONS;
  readonly skillOptions = SKILL_TYPE_OPTIONS;
  readonly experienceRangeLabel = experienceRangeLabel;
  readonly skillTypeLabel = skillTypeLabel;
  q = '';
  sort: ProfileSort = 'updatedAt,desc';
  ranges: ExperienceRange[] = [];
  skills: SkillType[] = [];

  get hasFilters(): boolean { return this.ranges.length > 0 || this.skills.length > 0; }

  onRangesChange(values: string[]): void { this.ranges = values as ExperienceRange[]; this.search(0); }
  onSkillsChange(values: string[]): void { this.skills = values as SkillType[]; this.search(0); }

  /** Desmarca todas las etiquetas y vuelve a la página 0; conserva el texto y el orden. */
  clearFilters(): void { this.ranges = []; this.skills = []; this.search(0); }

  ngOnInit(): void { this.search(0); }

  /** Pide una página con el texto, el orden y las etiquetas actuales; conserva los resultados anteriores hasta que llegue la respuesta. */
  search(page: number): void {
    this.error.set(null); this.loading.set(true);
    this.api.search({ q: this.q, page, sort: this.sort, experienceRanges: this.ranges, skillTypes: this.skills }).subscribe({
      next: (result) => this.results.set(result),
      error: (failure: unknown) => {
        this.error.set(failure instanceof ApiFailure ? failure.message : 'No fue posible cargar los trabajadores.');
        this.loading.set(false);
      },
      complete: () => this.loading.set(false),
    });
  }
}
