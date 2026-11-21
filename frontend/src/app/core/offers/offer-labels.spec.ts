import { OfferStatus, OfferType } from './offers-api.service';
import { offerStatusLabel, offerTypeLabel } from './offer-labels';

describe('offer labels', () => {
  it('labels a closed offer as "Vacante cerrada"', () => {
    expect(offerStatusLabel('CLOSED')).toBe('Vacante cerrada');
  });

  it('shows the other statuses as they come until they are localized', () => {
    for (const status of ['PENDING_REVIEW', 'ACTIVE', 'INACTIVE', 'REJECTED', 'WITHDRAWN', 'HIDDEN'] as OfferStatus[]) {
      expect(offerStatusLabel(status)).toBe(status);
    }
  });

  it('labels the offer types as the publication form does', () => {
    expect(offerTypeLabel('JOB')).toBe('Empleo');
    expect(offerTypeLabel('SERVICE')).toBe('Servicio');
  });

  it('shows an unknown type as it comes', () => {
    expect(offerTypeLabel('OTHER' as OfferType)).toBe('OTHER');
  });
});
