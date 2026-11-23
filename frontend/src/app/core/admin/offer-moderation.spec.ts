import { OfferStatus } from '../offers/offers-api.service';
import {
  MODERATION_STATUS_FILTERS,
  decisionNoteFor,
  isModerationFilterStatus,
  moderationActionsFor,
  salaryRangeLabel,
} from './offer-moderation';

describe('salaryRangeLabel', () => {
  // Intl separa el símbolo del número con un espacio no separable: se normaliza para comparar.
  const label = (min: number | null, max: number | null) => salaryRangeLabel(min, max)?.replace(/\s/g, ' ') ?? null;

  it('shows the full range in Colombian pesos', () => {
    expect(label(1800000, 2200000)).toBe('$ 1.800.000 – $ 2.200.000');
  });

  it('shows "Desde" or "Hasta" when only one end exists', () => {
    expect(label(1800000, null)).toBe('Desde $ 1.800.000');
    expect(label(null, 2200000)).toBe('Hasta $ 2.200.000');
  });

  it('returns null without any end, so the card shows no salary row', () => {
    expect(label(null, null)).toBeNull();
  });

  it('keeps a zero end, which is still a value', () => {
    expect(label(0, 500000)).toBe('$ 0 – $ 500.000');
  });
});

const STATUSES: readonly OfferStatus[] = [
  'PENDING_REVIEW', 'ACTIVE', 'INACTIVE', 'REJECTED', 'WITHDRAWN', 'HIDDEN', 'CLOSED',
];

describe('moderationActionsFor', () => {
  const actions = (status: OfferStatus) => moderationActionsFor(status).map((option) => option.action);

  it('offers approve and reject on a pending offer', () => {
    expect(actions('PENDING_REVIEW')).toEqual(['APPROVE', 'REJECT']);
  });

  it('offers hide and close on an active or inactive offer', () => {
    expect(actions('ACTIVE')).toEqual(['HIDE', 'CLOSE']);
    expect(actions('INACTIVE')).toEqual(['HIDE', 'CLOSE']);
  });

  it('offers restore and close on a hidden offer', () => {
    expect(actions('HIDDEN')).toEqual(['RESTORE', 'CLOSE']);
  });

  it('offers only restore on a rejected offer', () => {
    expect(actions('REJECTED')).toEqual(['RESTORE']);
  });

  it('offers nothing on a closed or withdrawn offer', () => {
    expect(actions('CLOSED')).toEqual([]);
    expect(actions('WITHDRAWN')).toEqual([]);
  });

  it('defines the actions of every status and gives each a label and a variant', () => {
    for (const status of STATUSES) {
      for (const option of moderationActionsFor(status)) {
        expect(option.label.length).toBeGreaterThan(0);
        expect(['primary', 'secondary', 'danger']).toContain(option.variant);
      }
    }
  });

  it('never offers an action the backend would reject for that status', () => {
    const allowedByTheBackend: Record<OfferStatus, string[]> = {
      PENDING_REVIEW: ['APPROVE', 'REJECT', 'HIDE', 'CLOSE'],
      ACTIVE: ['HIDE', 'CLOSE'],
      INACTIVE: ['HIDE', 'CLOSE'],
      HIDDEN: ['HIDE', 'RESTORE', 'CLOSE'],
      REJECTED: ['HIDE', 'RESTORE', 'CLOSE'],
      WITHDRAWN: [],
      CLOSED: [],
    };

    for (const status of STATUSES) {
      for (const action of actions(status)) {
        expect(allowedByTheBackend[status]).toContain(action);
      }
    }
  });
});

describe('decisionNoteFor', () => {
  const note = (status: OfferStatus, reviewReason: string | null) => decisionNoteFor({ status, reviewReason });

  it('explains a rejection with its own reason label and tone', () => {
    expect(note('REJECTED', 'Falta información')).toEqual({
      tone: 'rejected', heading: 'Rechazada el', reasonLabel: 'Motivo del rechazo', reason: 'Falta información', withoutReason: null,
    });
  });

  it('explains a hidden offer with its own reason label and tone', () => {
    expect(note('HIDDEN', 'Contenido dudoso')).toEqual({
      tone: 'hidden', heading: 'Ocultada el', reasonLabel: 'Motivo de la ocultación', reason: 'Contenido dudoso', withoutReason: null,
    });
  });

  it('explains a closure by moderation with its reason', () => {
    expect(note('CLOSED', 'Vacante cubierta')).toEqual({
      tone: 'closed', heading: 'Cerrada el', reasonLabel: 'Motivo del cierre', reason: 'Vacante cubierta', withoutReason: null,
    });
  });

  it('says a closed offer without a reason was closed by its author', () => {
    for (const empty of [null, '', '   ']) {
      const closed = note('CLOSED', empty);

      expect(closed?.reason).toBeNull();
      expect(closed?.withoutReason).toBe('Cerrada por su autor');
      expect(closed?.tone).toBe('closed');
    }
  });

  it('shows nothing for a rejected or hidden offer that somehow has no reason', () => {
    expect(note('REJECTED', null)).toBeNull();
    expect(note('HIDDEN', null)).toBeNull();
  });

  it('shows nothing for a pending or active offer without a reason', () => {
    expect(note('PENDING_REVIEW', null)).toBeNull();
    expect(note('ACTIVE', null)).toBeNull();
    expect(note('INACTIVE', '')).toBeNull();
  });

  it('keeps a reason found on another status, in a neutral tone', () => {
    expect(note('PENDING_REVIEW', 'Falta información')).toEqual({
      tone: 'neutral', heading: 'Última decisión el', reasonLabel: 'Última decisión', reason: 'Falta información', withoutReason: null,
    });
  });

  it('uses a different tone for each kind of decision', () => {
    const tones = [note('REJECTED', 'x'), note('HIDDEN', 'x'), note('CLOSED', 'x')].map((item) => item?.tone);

    expect(new Set(tones).size).toBe(3);
  });
});

describe('moderation status filters', () => {
  it('starts with the pending queue and lists the statuses that have offers to moderate', () => {
    expect(MODERATION_STATUS_FILTERS[0]).toEqual({ status: 'PENDING_REVIEW', label: 'Pendientes de revisión' });
    expect(MODERATION_STATUS_FILTERS.map((filter) => filter.status))
      .toEqual(['PENDING_REVIEW', 'ACTIVE', 'HIDDEN', 'REJECTED', 'INACTIVE', 'CLOSED']);
  });

  it('recognises only the statuses of the filter', () => {
    expect(isModerationFilterStatus('ACTIVE')).toBeTrue();
    expect(isModerationFilterStatus('WITHDRAWN')).toBeFalse();
    expect(isModerationFilterStatus('ZZZ')).toBeFalse();
    expect(isModerationFilterStatus(null)).toBeFalse();
  });
});
