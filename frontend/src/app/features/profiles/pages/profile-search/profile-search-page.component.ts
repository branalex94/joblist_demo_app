import { Component, OnInit, inject, signal } from '@angular/core';
import { DatePipe } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { ApiFailure } from '../../../../core/http/api-failure';
import { Page } from '../../../../core/models/page.model';
import { ProfileSort, ProfilesApiService, PublicProfile } from '../../../../core/profiles/profiles-api.service';
import { ButtonComponent } from '../../../../shared/ui/button/button.component';
import { CardComponent } from '../../../../shared/ui/card/card.component';
import { ErrorStateComponent } from '../../../../shared/ui/request-state/error-state.component';
import { LoadingStateComponent } from '../../../../shared/ui/request-state/loading-state.component';

@Component({
  selector: 'app-profile-search-page', standalone: true,
  imports: [DatePipe, FormsModule, RouterLink, CardComponent, ButtonComponent, ErrorStateComponent, LoadingStateComponent],
  templateUrl: './profile-search-page.component.html',
  styleUrl: './profile-search-page.component.css',
})
export class ProfileSearchPageComponent implements OnInit {
  private readonly api = inject(ProfilesApiService);
  readonly results = signal<Page<PublicProfile> | null>(null);
  readonly loading = signal(false);
  readonly error = signal<string | null>(null);
  q = '';
  sort: ProfileSort = 'updatedAt,desc';

  ngOnInit(): void { this.search(0); }

  /** Pide una página con el texto y el orden actuales; conserva los resultados anteriores hasta que llegue la respuesta. */
  search(page: number): void {
    this.error.set(null); this.loading.set(true);
    this.api.search({ q: this.q, page, sort: this.sort }).subscribe({
      next: (result) => this.results.set(result),
      error: (failure: unknown) => {
        this.error.set(failure instanceof ApiFailure ? failure.message : 'No fue posible cargar los trabajadores.');
        this.loading.set(false);
      },
      complete: () => this.loading.set(false),
    });
  }
}
