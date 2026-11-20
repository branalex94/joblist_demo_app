import { LogoutButtonComponent } from '../../../../shared/ui/logout-button/logout-button.component';
import { Component, OnInit, inject, signal } from '@angular/core';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { OfferContact, OffersApiService, PublicOffer } from '../../../../core/offers/offers-api.service';
import { ApiFailure } from '../../../../core/http/api-failure';
import { CardComponent } from '../../../../shared/ui/card/card.component';
import { ErrorStateComponent } from '../../../../shared/ui/request-state/error-state.component';
import { LoadingStateComponent } from '../../../../shared/ui/request-state/loading-state.component';
import { ButtonComponent } from '../../../../shared/ui/button/button.component';
import { ModerateOfferLinkComponent } from '../../../../shared/ui/moderate-offer-link/moderate-offer-link.component';
import { SessionService } from '../../../../core/auth/session.service';
import { ApplicationsApiService } from '../../../../core/applications/applications-api.service';

@Component({
  selector: 'app-offer-detail-page', standalone: true, imports: [LogoutButtonComponent, RouterLink, CardComponent, ButtonComponent, ErrorStateComponent, LoadingStateComponent, ModerateOfferLinkComponent],
  templateUrl: './offer-detail-page.component.html',
  styleUrl: './offer-detail-page.component.css',
})
export class OfferDetailPageComponent implements OnInit {
  private readonly api = inject(OffersApiService);
  private readonly route = inject(ActivatedRoute);
  private readonly applications = inject(ApplicationsApiService);
  private readonly session = inject(SessionService);
  readonly isAuthenticated = this.session.isAuthenticated;
  readonly offer = signal<PublicOffer | null>(null);
  readonly loading = signal(true);
  readonly error = signal<string | null>(null);
  readonly applying = signal(false);
  readonly applicationError = signal<string | null>(null);
  readonly applicationSuccess = signal<string | null>(null);
  readonly contact = signal<OfferContact | null>(null);
  readonly contactLoading = signal(false);
  readonly contactError = signal<string | null>(null);
  ngOnInit(): void {
    const id = Number(this.route.snapshot.paramMap.get('id'));
    if (!Number.isInteger(id) || id < 1) { this.error.set('La oferta solicitada no existe.'); this.loading.set(false); return; }
    this.api.get(id).subscribe({
      next: (offer) => this.offer.set(offer),
      error: (failure: unknown) => { this.error.set(failure instanceof ApiFailure ? failure.message : 'No fue posible cargar la oferta.'); this.loading.set(false); },
      complete: () => this.loading.set(false),
    });
  }

  /** Consulta el contacto solo al pedirlo, para que el registro y el límite cuenten consultas intencionales. */
  revealContact(offerId: number): void {
    if (this.contactLoading()) return;
    this.contactError.set(null);
    this.contactLoading.set(true);
    this.api.contact(offerId).subscribe({
      next: (contact) => this.contact.set(contact),
      error: (failure: unknown) => { this.contactError.set(failure instanceof ApiFailure ? failure.message : 'No fue posible obtener el contacto.'); this.contactLoading.set(false); },
      complete: () => this.contactLoading.set(false),
    });
  }

  apply(offerId: number): void {
    this.applicationError.set(null);
    this.applicationSuccess.set(null);
    this.applying.set(true);
    this.applications.apply(offerId).subscribe({
      next: () => this.applicationSuccess.set('Tu postulación se registró correctamente. Puedes consultar su estado en Mis postulaciones.'),
      error: (failure: unknown) => { this.applicationError.set(failure instanceof ApiFailure ? failure.message : 'No fue posible enviar tu postulación.'); this.applying.set(false); },
      complete: () => this.applying.set(false),
    });
  }
}
