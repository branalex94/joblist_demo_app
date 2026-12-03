import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { finalize } from 'rxjs';
import { ActionDialogService } from '../../../../core/feedback/action-dialog.service';
import { ApiFailure } from '../../../../core/http/api-failure';
import { offerStatusLabel, offerTypeLabel } from '../../../../core/offers/offer-labels';
import { OffersApiService, OfferStatus, OwnOffer } from '../../../../core/offers/offers-api.service';
import { BadgeComponent } from '../../../../shared/ui/badge/badge.component';
import { ButtonComponent } from '../../../../shared/ui/button/button.component';
import { CardComponent } from '../../../../shared/ui/card/card.component';
import { ErrorStateComponent } from '../../../../shared/ui/request-state/error-state.component';
import { LoadingStateComponent } from '../../../../shared/ui/request-state/loading-state.component';

/** Valor del filtro que muestra todas las ofertas. */
export const ALL_STATUSES = 'ALL';

/** «Mis ofertas»: lista y gestión de las ofertas propias (editar, ver postulaciones y cerrar). */
@Component({
  selector: 'app-my-offers-page',
  standalone: true,
  imports: [RouterLink, BadgeComponent, ButtonComponent, CardComponent, ErrorStateComponent, LoadingStateComponent],
  templateUrl: './my-offers-page.component.html',
  styleUrl: './my-offers-page.component.css',
})
export class MyOffersPageComponent implements OnInit {
  private readonly api = inject(OffersApiService);
  private readonly dialogs = inject(ActionDialogService);
  protected readonly statusLabel = offerStatusLabel;
  protected readonly typeLabel = offerTypeLabel;
  protected readonly allStatuses = ALL_STATUSES;

  readonly offers = signal<OwnOffer[]>([]);
  readonly loading = signal(true);
  readonly error = signal<string | null>(null);

  /** Filtro por estado, aplicado sobre la lista ya cargada. */
  readonly statusFilter = signal<OfferStatus | typeof ALL_STATUSES>(ALL_STATUSES);
  /** Estados presentes en las ofertas, en el orden en que aparecen por primera vez. */
  readonly statuses = computed(() => [...new Set(this.offers().map((offer) => offer.status))]);
  readonly visibleOffers = computed(() => {
    const filter = this.statusFilter();
    return filter === ALL_STATUSES ? this.offers() : this.offers().filter((offer) => offer.status === filter);
  });

  ngOnInit(): void {
    this.api.mine().pipe(finalize(() => this.loading.set(false))).subscribe({
      next: (offers) => this.offers.set(offers),
      error: (failure: unknown) => this.error.set(failure instanceof ApiFailure ? failure.message : 'No fue posible cargar tus ofertas.'),
    });
  }

  setFilter(value: string): void {
    this.statusFilter.set(value as OfferStatus | typeof ALL_STATUSES);
  }

  /** Cerrar es una confirmación sin motivo: las postulaciones abiertas se cierran y no se puede deshacer. */
  close(offer: OwnOffer): void {
    this.dialogs
      .open({
        title: `Cerrar la oferta «${offer.title}»`,
        description: 'Las postulaciones abiertas pasarán a «Oferta cerrada». Esta acción no se puede deshacer.',
        confirmLabel: 'Cerrar oferta',
        tone: 'danger',
        run: () => this.api.close(offer.id),
        successMessage: () => `Se cerró la oferta «${offer.title}».`,
        returnFocus: () => this.firstControlOf(offer.id),
      })
      .subscribe((closed) => this.offers.update((items) => items.map((item) => (item.id === closed.id ? closed : item))));
  }

  /** Cerrar quita el botón que abrió el diálogo: el foco va al primer control de la tarjeta de esa oferta. */
  private firstControlOf(offerId: number): HTMLElement | null {
    return document.querySelector<HTMLElement>(`.item[data-offer-id="${offerId}"] a, .item[data-offer-id="${offerId}"] button`);
  }
}
