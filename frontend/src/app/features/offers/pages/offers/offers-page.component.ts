import { AdminLinkComponent } from '../../../../shared/ui/admin-link/admin-link.component';
import { LogoutButtonComponent } from '../../../../shared/ui/logout-button/logout-button.component';
import { Component, OnInit, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { Page } from '../../../../core/models/page.model';
import { OffersApiService, OfferCategory, OfferType, PublicOffer } from '../../../../core/offers/offers-api.service';
import { ApiFailure } from '../../../../core/http/api-failure';
import { CardComponent } from '../../../../shared/ui/card/card.component';
import { ButtonComponent } from '../../../../shared/ui/button/button.component';
import { ErrorStateComponent } from '../../../../shared/ui/request-state/error-state.component';
import { LoadingStateComponent } from '../../../../shared/ui/request-state/loading-state.component';

@Component({
  selector: 'app-offers-page', standalone: true,
  imports: [LogoutButtonComponent, AdminLinkComponent, FormsModule, RouterLink, CardComponent, ButtonComponent, ErrorStateComponent, LoadingStateComponent],
  templateUrl: './offers-page.component.html',
  styleUrl: './offers-page.component.css',
})
export class OffersPageComponent implements OnInit {
  private readonly api = inject(OffersApiService);
  readonly categories = signal<OfferCategory[]>([]);
  readonly results = signal<Page<PublicOffer> | null>(null);
  readonly loading = signal(false);
  readonly error = signal<string | null>(null);
  q = ''; municipality = ''; categoryId: number | null = null; type: OfferType | null = null;

  ngOnInit(): void {
    this.api.categories().subscribe({ next: (items) => this.categories.set(items), error: () => this.categories.set([]) });
    this.search(0);
  }
  search(page: number): void {
    this.error.set(null); this.loading.set(true);
    this.api.search({ q: this.q, municipality: this.municipality, categoryId: this.categoryId ?? undefined, type: this.type ?? undefined, page }).subscribe({
      next: (result) => this.results.set(result),
      error: (failure: unknown) => { this.error.set(failure instanceof ApiFailure ? failure.message : 'No fue posible cargar las ofertas.'); this.loading.set(false); },
      complete: () => this.loading.set(false),
    });
  }
}
