import { Component, OnInit, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { ApiFailure } from '../../../../core/http/api-failure';
import { OfferCategory, OffersApiService, PublicOffer } from '../../../../core/offers/offers-api.service';
import { ButtonComponent } from '../../../../shared/ui/button/button.component';
import { CardComponent } from '../../../../shared/ui/card/card.component';
import { ErrorStateComponent } from '../../../../shared/ui/request-state/error-state.component';
import { LoadingStateComponent } from '../../../../shared/ui/request-state/loading-state.component';

/** Cuántas ofertas recientes muestra el dashboard público. */
const RECENT_OFFERS = 6;

/** Página de inicio de quien no tiene sesión: buscador, categorías, ofertas recientes y llamados a la acción. */
@Component({
  selector: 'app-public-dashboard',
  standalone: true,
  imports: [FormsModule, RouterLink, ButtonComponent, CardComponent, ErrorStateComponent, LoadingStateComponent],
  templateUrl: './public-dashboard.component.html',
  styleUrl: './public-dashboard.component.css',
})
export class PublicDashboardComponent implements OnInit {
  private readonly offersApi = inject(OffersApiService);
  private readonly router = inject(Router);

  readonly categories = signal<OfferCategory[]>([]);
  readonly categoriesLoading = signal(true);
  readonly categoriesError = signal<string | null>(null);
  readonly offers = signal<PublicOffer[]>([]);
  readonly offersLoading = signal(true);
  readonly offersError = signal<string | null>(null);
  q = '';

  ngOnInit(): void {
    this.offersApi.categories().subscribe({
      next: (items) => this.categories.set(items),
      error: (failure: unknown) => {
        this.categoriesError.set(failure instanceof ApiFailure ? failure.message : 'No fue posible cargar las categorías.');
        this.categoriesLoading.set(false);
      },
      complete: () => this.categoriesLoading.set(false),
    });
    this.offersApi.search({ size: RECENT_OFFERS }).subscribe({
      next: (page) => this.offers.set(page.content),
      error: (failure: unknown) => {
        this.offersError.set(failure instanceof ApiFailure ? failure.message : 'No fue posible cargar las ofertas recientes.');
        this.offersLoading.set(false);
      },
      complete: () => this.offersLoading.set(false),
    });
  }

  search(): void {
    const q = this.q.trim();
    void this.router.navigate(['/offers'], { queryParams: q ? { q } : {} });
  }
}
