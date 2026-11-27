import { GENERIC_NOTICE_LABEL, isOfferNotice, noticeLabel } from './notice-labels';

/** Todo lo que el backend emite hoy como aviso (`ModerationService`, `ReportService` y `OfferReportsCascade`). */
const EMITTED: ReadonlyArray<readonly [string, string]> = [
  ['OFFER', 'APPROVE'], ['OFFER', 'REJECT'], ['OFFER', 'HIDE'], ['OFFER', 'RESTORE'], ['OFFER', 'CLOSE'],
  ['OFFER', 'SENT_TO_REVIEW'],
  ['USER', 'SUSPENDED'], ['USER', 'SUSPENDED_PERMANENT'], ['USER', 'RESTORED'], ['USER', 'COMPANY_VERIFICATION_REVOKED'], ['USER', 'WARN'],
  ['REPORT', 'RESOLVE'], ['REPORT', 'DISMISS'],
];

describe('notice labels', () => {
  it('has its own label for every combination the backend emits today', () => {
    for (const [targetType, action] of EMITTED) {
      expect(noticeLabel(targetType, action))
        .withContext(`${targetType}/${action}`)
        .not.toBe(GENERIC_NOTICE_LABEL);
    }
  });

  it('says what happened to the offer, the account and the report', () => {
    expect(noticeLabel('OFFER', 'HIDE')).toBe('Tu oferta fue ocultada');
    expect(noticeLabel('OFFER', 'SENT_TO_REVIEW')).toBe('Tu oferta pasó a revisión');
    expect(noticeLabel('USER', 'SUSPENDED')).toBe('Tu cuenta fue suspendida');
    expect(noticeLabel('USER', 'COMPANY_VERIFICATION_REVOKED')).toBe('Se revocó la verificación de tu empresa');
    expect(noticeLabel('USER', 'WARN')).toBe('Recibiste una advertencia de moderación');
    expect(noticeLabel('REPORT', 'RESOLVE')).toBe('Tu reporte fue atendido');
    expect(noticeLabel('REPORT', 'DISMISS')).toBe('Tu reporte fue descartado');
  });

  it('uses the generic label for appeal actions and for anything unknown, without failing', () => {
    expect(noticeLabel('APPEAL', 'APPEAL_ACCEPTED')).toBe(GENERIC_NOTICE_LABEL);
    expect(noticeLabel('OFFER', 'SOMETHING_NEW')).toBe(GENERIC_NOTICE_LABEL);
    expect(noticeLabel('SOMETHING', 'HIDE')).toBe(GENERIC_NOTICE_LABEL);
    expect(noticeLabel('', '')).toBe(GENERIC_NOTICE_LABEL);
  });

  it('does not read inherited object keys as labels', () => {
    expect(noticeLabel('constructor', 'name')).toBe(GENERIC_NOTICE_LABEL);
    expect(noticeLabel('OFFER', 'toString')).toBe(GENERIC_NOTICE_LABEL);
  });

  it('recognises the notices about an offer', () => {
    expect(isOfferNotice('OFFER')).toBeTrue();
    expect(isOfferNotice('USER')).toBeFalse();
    expect(isOfferNotice('REPORT')).toBeFalse();
  });
});
