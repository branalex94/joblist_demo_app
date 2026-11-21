import { Component, OnInit, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { ApiFailure } from '../../../../core/http/api-failure';
import { OffersApiService, OwnOffer } from '../../../../core/offers/offers-api.service';
import { CardComponent } from '../../../../shared/ui/card/card.component';
import { ErrorStateComponent } from '../../../../shared/ui/request-state/error-state.component';
import { LoadingStateComponent } from '../../../../shared/ui/request-state/loading-state.component';
import { offerStatusLabel } from '../../home-labels';

/** Sección «Mis ofertas» del dashboard de usuario: las cinco más recientes, con su estado, y el total. */
@Component({
  selector: 'app-user-offers-section',
  standalone: true,
  imports: [RouterLink, CardComponent, ErrorStateComponent, LoadingStateComponent],
  templateUrl: './user-offers-section.component.html',
  styleUrl: './user-offers-section.component.css',
})
export class UserOffersSectionComponent implements OnInit {
  private readonly api = inject(OffersApiService);
  readonly offers = signal<OwnOffer[]>([]);
  readonly total = signal(0);
  readonly loading = signal(true);
  readonly error = signal<string | null>(null);
  protected readonly statusLabel = offerStatusLabel;

  ngOnInit(): void {
    this.api.mineRecent(5).subscribe({
      next: (page) => { this.offers.set(page.content); this.total.set(page.page.totalElements); },
      error: (failure: unknown) => {
        this.error.set(failure instanceof ApiFailure ? failure.message : 'No fue posible cargar tus ofertas.');
        this.loading.set(false);
      },
      complete: () => this.loading.set(false),
    });
  }
}
