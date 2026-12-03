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
import { ActionDialogService } from '../../../../core/feedback/action-dialog.service';
import { ApiFailure } from '../../../../core/http/api-failure';
import { OfferStatus } from '../../../../core/offers/offers-api.service';
import { ErrorStateComponent } from '../../../../shared/ui/request-state/error-state.component';
import { LoadingStateComponent } from '../../../../shared/ui/request-state/loading-state.component';

/** El máximo del motivo que acepta el servidor en las decisiones sobre una oferta. */
const MAX_REASON_LENGTH = 1000;

/** Cómo se dice cada decisión en el diálogo: la consecuencia para quien decide y el toast del resultado. */
const DECISION_TEXTS: Readonly<Record<OfferModerationAction, { consequence: string; done: string }>> = {
  APPROVE: { consequence: 'La oferta se publicará y su autor recibirá un aviso con este motivo.', done: 'Se aprobó' },
  REJECT: { consequence: 'La oferta no se publicará y su autor recibirá un aviso con este motivo.', done: 'Se rechazó' },
  HIDE: { consequence: 'La oferta dejará de ser pública y su autor recibirá un aviso con este motivo.', done: 'Se ocultó' },
  RESTORE: { consequence: 'La oferta volverá a ser pública y su autor recibirá un aviso con este motivo.', done: 'Se restauró' },
  CLOSE: {
    consequence:
      'Las postulaciones abiertas pasarán a «Oferta cerrada». Esta acción no se puede deshacer.',
    done: 'Se cerró',
  },
};

@Component({
  selector: 'app-admin-offers-page',
  standalone: true,
  imports: [LogoutButtonComponent, DatePipe, RouterLink, ErrorStateComponent, LoadingStateComponent],
  templateUrl: './admin-offers-page.component.html',
  styleUrl: './admin-offers-page.component.css',
})
export class AdminOffersPageComponent implements OnInit {
  private readonly api = inject(AdminApiService);
  private readonly dialogs = inject(ActionDialogService);
  private readonly route = inject(ActivatedRoute);
  private readonly router = inject(Router);
  private requestSequence = 0;

  readonly filters = MODERATION_STATUS_FILTERS;
  readonly status = signal<OfferStatus>('PENDING_REVIEW');
  readonly offers = signal<AdminOffer[]>([]);
  readonly loading = signal(true);
  /** El error de carga se queda en la pantalla; el resultado de una decisión lo informa un toast. */
  readonly loadError = signal<string | null>(null);
  /** Oferta enfocada desde el enlace «Moderar» del detalle; mientras exista, la lista muestra solo esa. */
  readonly focusedOfferId = signal<number | null>(null);

  readonly busy = computed(() => this.loading());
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

  /** Abre el diálogo de la decisión; al tener éxito actualiza la tarjeta o la retira si ya no coincide con el filtro. */
  decide(offer: AdminOffer, option: OfferModerationOption): void {
    const texts = DECISION_TEXTS[option.action];
    this.dialogs
      .open({
        title: `${option.label} la oferta «${offer.title}»`,
        description: texts.consequence,
        confirmLabel: option.label,
        tone: option.variant === 'danger' ? 'danger' : 'default',
        reason: {
          label: 'Motivo de la decisión',
          required: true,
          maxLength: MAX_REASON_LENGTH,
          missingMessage: 'Escribe el motivo de la decisión.',
        },
        run: ({ reason }) => this.api.moderateOffer(offer.id, option.action, reason),
        successMessage: () => `${texts.done} la oferta «${offer.title}».`,
        returnFocus: () => this.firstButtonOfRow(offer.id),
      })
      .subscribe((updated) =>
        this.offers.update((items) =>
          updated.status === this.status()
            ? items.map((item) => (item.id === updated.id ? updated : item))
            : items.filter((item) => item.id !== updated.id),
        ),
      );
  }

  /** La acción cambia o quita la tarjeta: si el botón que abrió el diálogo ya no existe, el foco va a su fila. */
  private firstButtonOfRow(offerId: number): HTMLElement | null {
    return document.querySelector<HTMLElement>(`article[data-offer-id="${offerId}"] button`);
  }
}
