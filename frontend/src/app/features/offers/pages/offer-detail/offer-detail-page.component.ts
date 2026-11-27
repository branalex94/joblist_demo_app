import { Component, OnInit, computed, effect, inject, signal, untracked } from '@angular/core';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { finalize } from 'rxjs';
import { OfferContact, OffersApiService, PublicOffer } from '../../../../core/offers/offers-api.service';
import { ApiFailure } from '../../../../core/http/api-failure';
import { CardComponent } from '../../../../shared/ui/card/card.component';
import { ErrorStateComponent } from '../../../../shared/ui/request-state/error-state.component';
import { LoadingStateComponent } from '../../../../shared/ui/request-state/loading-state.component';
import { ButtonComponent } from '../../../../shared/ui/button/button.component';
import { ModerateOfferLinkComponent } from '../../../../shared/ui/moderate-offer-link/moderate-offer-link.component';
import { ReportActionComponent } from '../../../../shared/ui/report-action/report-action.component';
import { SessionService } from '../../../../core/auth/session.service';
import { ApplicantApplication, ApplicationsApiService } from '../../../../core/applications/applications-api.service';
import { ReporterAccountService } from '../../../../core/moderation/reporter-account.service';
import { applicationStatusLabel } from '../../../home/home-labels';
import { ApplicationLookup, applyActionState } from './apply-action-state';

@Component({
  selector: 'app-offer-detail-page', standalone: true, imports: [RouterLink, CardComponent, ButtonComponent, ErrorStateComponent, LoadingStateComponent, ModerateOfferLinkComponent, ReportActionComponent],
  templateUrl: './offer-detail-page.component.html',
  styleUrl: './offer-detail-page.component.css',
})
export class OfferDetailPageComponent implements OnInit {
  private readonly api = inject(OffersApiService);
  private readonly route = inject(ActivatedRoute);
  private readonly applications = inject(ApplicationsApiService);
  private readonly session = inject(SessionService);
  private readonly account = inject(ReporterAccountService);
  readonly isAuthenticated = this.session.isAuthenticated;
  readonly offer = signal<PublicOffer | null>(null);
  readonly loading = signal(true);
  readonly error = signal<string | null>(null);
  readonly applying = signal(false);
  readonly applicationError = signal<string | null>(null);
  readonly contact = signal<OfferContact | null>(null);
  readonly contactLoading = signal(false);
  readonly contactError = signal<string | null>(null);

  /** La postulación propia a esta oferta; `lookup` dice si ya se sabe (con o sin postulación) o si falló. */
  readonly application = signal<ApplicantApplication | null>(null);
  readonly lookup = signal<ApplicationLookup>('pending');
  /** El servidor rechazó la postulación por ser cuenta de empresa, aunque la cuenta aún no lo supiera. */
  private readonly employerRejected = signal(false);
  private lookupRequested = false;

  /** Un único estado de la zona de acción de postular; ver `applyActionState`. */
  readonly actionState = computed(() => {
    const offer = this.offer();
    if (!offer) return 'loading' as const;
    return applyActionState({
      offerType: offer.type,
      authorId: offer.authorId,
      authenticated: this.isAuthenticated() !== null,
      accountState: this.account.state(),
      accountId: this.account.accountId(),
      isEmployer: this.account.isEmployer() || this.employerRejected(),
      lookup: this.lookup(),
      application: this.application(),
    });
  });
  protected readonly statusLabel = applicationStatusLabel;

  constructor() {
    // Consulta la postulación propia solo si la persona podría postularse: con sesión, en una oferta de empleo que no
    // es suya y sin ser una cuenta de empresa (a esas no se les ofrece, así que no se pide).
    effect(() => {
      const offer = this.offer();
      const state = this.account.state();
      const accountId = this.account.accountId();
      const employer = this.account.isEmployer() || this.employerRejected();
      const authenticated = this.isAuthenticated() !== null;
      if (!offer || offer.type !== 'JOB' || !authenticated || employer) return;
      if (state !== 'verified' && state !== 'unverified') return;
      if (accountId === offer.authorId) return;
      untracked(() => this.loadApplication(offer.id));
    });
  }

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

  /** Pide la postulación propia a la oferta; solo una vez salvo que se reintente. */
  private loadApplication(offerId: number, force = false): void {
    if (this.lookupRequested && !force) return;
    this.lookupRequested = true;
    this.lookup.set('pending');
    this.applications.mineForOffer(offerId).subscribe({
      next: (application) => { this.application.set(application); this.lookup.set('done'); },
      error: () => this.lookup.set('failed'),
    });
  }

  retryLookup(offerId: number): void {
    this.loadApplication(offerId, true);
  }

  apply(offerId: number): void {
    if (this.applying()) return;
    this.applicationError.set(null);
    this.applying.set(true);
    this.applications.apply(offerId).pipe(finalize(() => this.applying.set(false))).subscribe({
      next: (application) => { this.application.set(application); this.lookup.set('done'); },
      error: (failure: unknown) => this.onApplyFailure(failure, offerId),
    });
  }

  private onApplyFailure(failure: unknown, offerId: number): void {
    const code = failure instanceof ApiFailure ? failure.code : undefined;
    if (code === 'ALREADY_APPLIED') {
      // Ya se había postulado (por ejemplo, desde otra pestaña): se muestra su estado real en lugar del botón.
      this.loadApplication(offerId, true);
    } else if (code === 'EMPLOYER_CANNOT_APPLY') {
      this.employerRejected.set(true);
    } else {
      this.applicationError.set(failure instanceof ApiFailure ? failure.message : 'No fue posible enviar tu postulación.');
    }
  }
}
