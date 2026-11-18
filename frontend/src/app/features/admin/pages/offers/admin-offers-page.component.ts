import { LogoutButtonComponent } from '../../../../shared/ui/logout-button/logout-button.component';
import { Component, OnInit, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { AdminApiService, AdminOffer } from '../../../../core/admin/admin-api.service';
import { LoadingStateComponent } from '../../../../shared/ui/request-state/loading-state.component';

@Component({
  selector: 'app-admin-offers-page',
  standalone: true,
  imports: [LogoutButtonComponent, RouterLink, LoadingStateComponent],
  templateUrl: './admin-offers-page.component.html',
  styleUrl: './admin-offers-page.component.css',
})
export class AdminOffersPageComponent implements OnInit {
  private readonly api = inject(AdminApiService);
  readonly offers = signal<AdminOffer[]>([]);
  readonly message = signal('');
  readonly reason = signal('');
  readonly loading = signal(true);
  readonly reviewingOfferId = signal<number | null>(null);

  ngOnInit(): void {
    this.load();
  }

  load(): void {
    this.loading.set(true);
    this.api.pendingOffers().subscribe({
      next: (items) => this.offers.set(items),
      error: () => {
        this.message.set('No fue posible cargar las ofertas pendientes.');
        this.loading.set(false);
      },
      complete: () => this.loading.set(false),
    });
  }

  review(offer: AdminOffer, approved: boolean): void {
    const reason = this.reason().trim();
    if (!reason) {
      this.message.set('Escribe el motivo de la decisión.');
      return;
    }

    this.reviewingOfferId.set(offer.id);
    this.message.set('');
    this.api.reviewOffer(offer.id, approved, reason).subscribe({
      next: (reviewed) => {
        this.message.set('Decisión registrada.');
        this.reason.set('');
        this.offers.update((items) => items.filter((item) => item.id !== reviewed.id));
      },
      error: () => {
        this.message.set('No fue posible guardar la decisión.');
        this.reviewingOfferId.set(null);
      },
      complete: () => this.reviewingOfferId.set(null),
    });
  }
}
