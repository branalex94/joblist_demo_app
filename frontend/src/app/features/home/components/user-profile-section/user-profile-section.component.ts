import { Component, OnInit, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { ApiFailure } from '../../../../core/http/api-failure';
import { OwnProfile, ProfilesApiService } from '../../../../core/profiles/profiles-api.service';
import { CardComponent } from '../../../../shared/ui/card/card.component';
import { ErrorStateComponent } from '../../../../shared/ui/request-state/error-state.component';
import { LoadingStateComponent } from '../../../../shared/ui/request-state/loading-state.component';

/** Sección «Mi perfil laboral» del dashboard de usuario: si existe, si está disponible y si lo ven las empresas. */
@Component({
  selector: 'app-user-profile-section',
  standalone: true,
  imports: [RouterLink, CardComponent, ErrorStateComponent, LoadingStateComponent],
  templateUrl: './user-profile-section.component.html',
  styleUrl: './user-profile-section.component.css',
})
export class UserProfileSectionComponent implements OnInit {
  private readonly api = inject(ProfilesApiService);
  readonly profile = signal<OwnProfile | null>(null);
  readonly loading = signal(true);
  readonly error = signal<string | null>(null);

  ngOnInit(): void {
    this.api.own().subscribe({
      next: (profile) => this.profile.set(profile),
      error: (failure: unknown) => {
        this.error.set(failure instanceof ApiFailure ? failure.message : 'No fue posible cargar tu perfil laboral.');
        this.loading.set(false);
      },
      complete: () => this.loading.set(false),
    });
  }
}
