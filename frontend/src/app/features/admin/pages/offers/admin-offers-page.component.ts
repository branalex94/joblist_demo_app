import { LogoutButtonComponent } from '../../../../shared/ui/logout-button/logout-button.component';
import { DatePipe } from '@angular/common';
import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { AdminApiService, AdminOffer } from '../../../../core/admin/admin-api.service';
import {
  MODERATION_STATUS_FILTERS,
  OFFER_STATUS_LABELS,
  OfferDecisionNote,
  OfferModerationAction,
  OfferModerationOption,
  decisionNoteFor,
  isModerationFilterStatus,
  moderationActionsFor,
  salaryRangeLabel,
} from '../../../../core/admin/offer-moderation';
import { ApiFailure } from '../../../../core/http/api-failure';
import { OfferStatus } from '../../../../core/offers/offers-api.service';
import { ErrorStateComponent } from '../../../../shared/ui/request-state/error-state.component';
import { LoadingStateComponent } from '../../../../shared/ui/request-state/loading-state.component';

/** La acción de moderación que el moderador está confirmando en una tarjeta. */
interface PendingAction {
  offerId: number;
  action: OfferModerationAction;
  label: string;
}

@Component({
  selector: 'app-admin-offers-page',
  standalone: true,
  imports: [LogoutButtonComponent, DatePipe, RouterLink, ErrorStateComponent, LoadingStateComponent],
  templateUrl: './admin-offers-page.component.html',
  styleUrl: './admin-offers-page.component.css',
})
export class AdminOffersPageComponent implements OnInit {
  private readonly api = inject(AdminApiService);
  private readonly route = inject(ActivatedRoute);
  private readonly router = inject(Router);
  private requestSequence = 0;

  readonly filters = MODERATION_STATUS_FILTERS;
  readonly status = signal<OfferStatus>('PENDING_REVIEW');
  readonly offers = signal<AdminOffer[]>([]);
  readonly loading = signal(true);
  readonly loadError = signal<string | null>(null);
  /** Oferta enfocada desde el enlace «Moderar» del detalle; mientras exista, la lista muestra solo esa. */
  readonly focusedOfferId = signal<number | null>(null);
  readonly pendingAction = signal<PendingAction | null>(null);
  readonly reason = signal('');
  readonly formMessage = signal('');
  readonly message = signal('');
  readonly submittingOfferId = signal<number | null>(null);
  readonly actionError = signal<{ offerId: number; message: string } | null>(null);

  readonly busy = computed(() => this.loading() || this.submittingOfferId() !== null);
  readonly visibleOffers = computed(() => {
    const focused = this.focusedOfferId();
    return focused === null ? this.offers() : this.offers().filter((offer) => offer.id === focused);
  });

  ngOnInit(): void {
    const params = this.route.snapshot.queryParamMap;
    const requestedStatus = params.get('status');
    if (isModerationFilterStatus(requestedStatus)) {
      this.status.set(requestedStatus);
    }
    const offerId = Number(params.get('offerId'));
    if (params.get('offerId') !== null && Number.isInteger(offerId) && offerId > 0) {
      this.focusedOfferId.set(offerId);
    }
    this.load();
  }

  changeStatus(value: string): void {
    if (!isModerationFilterStatus(value) || value === this.status()) {
      return;
    }
    this.status.set(value);
    this.focusedOfferId.set(null);
    this.cancelAction();
    this.message.set('');
    this.load();
  }

  /** Carga las ofertas del estado elegido conservando la lista anterior mientras llega la nueva. */
  load(): void {
    const sequence = ++this.requestSequence;
    this.loading.set(true);
    this.loadError.set(null);
    this.api.offers(this.status()).subscribe({
      next: (items) => {
        if (sequence === this.requestSequence) {
          this.offers.set(items);
        }
      },
      error: (failure: unknown) => {
        if (sequence === this.requestSequence) {
          this.loadError.set(failure instanceof ApiFailure ? failure.message : 'No fue posible cargar las ofertas.');
          this.loading.set(false);
        }
      },
      complete: () => {
        if (sequence === this.requestSequence) {
          this.loading.set(false);
        }
      },
    });
  }

  clearFocus(): void {
    this.focusedOfferId.set(null);
    void this.router.navigate([], {
      relativeTo: this.route,
      queryParams: { offerId: null },
      queryParamsHandling: 'merge',
      replaceUrl: true,
    });
  }

  actionsFor(offer: AdminOffer): readonly OfferModerationOption[] {
    return moderationActionsFor(offer.status);
  }

  decisionNote(offer: AdminOffer): OfferDecisionNote | null {
    return decisionNoteFor(offer);
  }

  readonly salaryRange = salaryRangeLabel;

  statusLabel(status: OfferStatus): string {
    return OFFER_STATUS_LABELS[status];
  }

  emptyMessage(): string {
    return this.status() === 'PENDING_REVIEW' ? 'No hay ofertas pendientes de revisión.' : 'No hay ofertas en este estado.';
  }

  startAction(offer: AdminOffer, option: OfferModerationOption): void {
    this.pendingAction.set({ offerId: offer.id, action: option.action, label: option.label });
    this.reason.set('');
    this.formMessage.set('');
    this.message.set('');
    this.actionError.set(null);
  }

  cancelAction(): void {
    if (this.submittingOfferId() !== null) {
      return;
    }
    this.pendingAction.set(null);
    this.reason.set('');
    this.formMessage.set('');
    this.actionError.set(null);
  }

  confirmAction(offer: AdminOffer): void {
    const pending = this.pendingAction();
    if (!pending || pending.offerId !== offer.id || this.busy()) {
      return;
    }
    const reason = this.reason().trim();
    if (!reason) {
      this.formMessage.set('Escribe el motivo de la decisión.');
      return;
    }

    this.formMessage.set('');
    this.actionError.set(null);
    this.submittingOfferId.set(offer.id);
    this.api.moderateOffer(offer.id, pending.action, reason).subscribe({
      next: (updated) => {
        this.offers.update((items) =>
          updated.status === this.status()
            ? items.map((item) => (item.id === updated.id ? updated : item))
            : items.filter((item) => item.id !== updated.id),
        );
        this.pendingAction.set(null);
        this.reason.set('');
        this.message.set('Decisión registrada.');
        this.submittingOfferId.set(null);
      },
      error: (failure: unknown) => {
        this.actionError.set({
          offerId: offer.id,
          message: failure instanceof ApiFailure ? failure.message : 'No fue posible guardar la decisión.',
        });
        this.submittingOfferId.set(null);
      },
    });
  }
}
