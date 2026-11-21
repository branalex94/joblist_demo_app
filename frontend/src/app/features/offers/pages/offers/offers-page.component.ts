import { Component, OnInit, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { finalize } from 'rxjs';
import { Page } from '../../../../core/models/page.model';
import { OffersApiService, OfferCategory, OfferType, PublicOffer } from '../../../../core/offers/offers-api.service';
import { ApiFailure } from '../../../../core/http/api-failure';
import { CardComponent } from '../../../../shared/ui/card/card.component';
import { ButtonComponent } from '../../../../shared/ui/button/button.component';
import { ErrorStateComponent } from '../../../../shared/ui/request-state/error-state.component';
import { LoadingStateComponent } from '../../../../shared/ui/request-state/loading-state.component';

@Component({
  selector: 'app-offers-page', standalone: true,
  imports: [FormsModule, RouterLink, CardComponent, ButtonComponent, ErrorStateComponent, LoadingStateComponent],
  templateUrl: './offers-page.component.html',
  styleUrl: './offers-page.component.css',
})
export class OffersPageComponent implements OnInit {
  private readonly api = inject(OffersApiService);
  private readonly route = inject(ActivatedRoute);
  readonly categories = signal<OfferCategory[]>([]);
  readonly results = signal<Page<PublicOffer> | null>(null);
  readonly loading = signal(false);
  readonly error = signal<string | null>(null);
  q = ''; municipality = ''; categoryId: number | null = null; type: OfferType | null = null;

  /**
   * Los filtros `q` y `categoryId` de la dirección se aplican antes de la primera búsqueda; esta espera a las
   * categorías para descartar un `categoryId` inválido o inexistente sin consultar con un filtro que no existe.
   */
  ngOnInit(): void {
    const params = this.route.snapshot.queryParamMap;
    this.q = params.get('q') ?? '';
    const requested = Number(params.get('categoryId'));
    const requestedCategory = Number.isInteger(requested) && requested > 0 ? requested : null;
    this.api.categories().pipe(finalize(() => this.search(0))).subscribe({
      next: (items) => {
        this.categories.set(items);
        if (requestedCategory !== null && items.some((item) => item.id === requestedCategory)) this.categoryId = requestedCategory;
      },
      error: () => this.categories.set([]),
    });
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
