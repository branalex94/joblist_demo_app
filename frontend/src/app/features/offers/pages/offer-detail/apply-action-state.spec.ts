import { ApplicantApplication } from '../../../../core/applications/applications-api.service';
import { ApplyActionInput, applyActionState } from './apply-action-state';

const APPLICATION: ApplicantApplication = {
  id: 3, offerId: 9, offerTitle: 'Cocinero', status: 'SUBMITTED', appliedAt: '2026-11-18T10:00:00Z',
};

/** Una persona común, con la cuenta cargada, que aún no consulta su postulación, ante una oferta de empleo ajena. */
const base = (overrides: Partial<ApplyActionInput> = {}): ApplyActionInput => ({
  offerType: 'JOB', authorId: 7, authenticated: true, accountState: 'verified', accountId: 42, isEmployer: false,
  lookup: 'done', application: null, ...overrides,
});

describe('applyActionState', () => {
  it('offers the button to a verified person who has not applied', () => {
    expect(applyActionState(base())).toBe('can-apply');
  });

  it('is service for any session on a service offer, without needing the account', () => {
    expect(applyActionState(base({ offerType: 'SERVICE' }))).toBe('service');
    expect(applyActionState(base({ offerType: 'SERVICE', authenticated: false }))).toBe('service');
    expect(applyActionState(base({ offerType: 'SERVICE', accountState: 'loading', accountId: null }))).toBe('service');
    expect(applyActionState(base({ offerType: 'SERVICE', accountId: 7, isEmployer: true }))).toBe('service');
  });

  it('is guest without a session, even before the account is known', () => {
    expect(applyActionState(base({ authenticated: false, accountState: 'guest', accountId: null }))).toBe('guest');
  });

  it('is loading while the account is not known, and never can-apply', () => {
    expect(applyActionState(base({ accountState: 'loading', accountId: null }))).toBe('loading');
    expect(applyActionState(base({ accountState: 'guest', accountId: null }))).toBe('loading');
  });

  it('is can-apply when the account cannot be read, so the server decides', () => {
    expect(applyActionState(base({ accountState: 'unavailable', accountId: null }))).toBe('can-apply');
  });

  it('is owner for the author of the offer', () => {
    expect(applyActionState(base({ accountId: 7 }))).toBe('owner');
  });

  it('is owner and not employer for the author who also has the employer role', () => {
    expect(applyActionState(base({ accountId: 7, isEmployer: true }))).toBe('owner');
  });

  it('is employer for a company account that is not the author', () => {
    expect(applyActionState(base({ isEmployer: true }))).toBe('employer');
  });

  it('is employer for a company with an earlier application, without asking for it', () => {
    expect(applyActionState(base({ isEmployer: true, lookup: 'pending' }))).toBe('employer');
    expect(applyActionState(base({ isEmployer: true, application: APPLICATION }))).toBe('employer');
  });

  it('is loading while the own application is being checked, and never can-apply', () => {
    expect(applyActionState(base({ lookup: 'pending' }))).toBe('loading');
  });

  it('is applied when the person already has an application, in any state', () => {
    for (const status of ['SUBMITTED', 'IN_REVIEW', 'ACCEPTED', 'REJECTED', 'WITHDRAWN', 'CLOSED'] as const) {
      expect(applyActionState(base({ application: { ...APPLICATION, status } }))).toBe('applied');
    }
  });

  it('is unavailable when checking the application failed, and not can-apply', () => {
    expect(applyActionState(base({ lookup: 'failed' }))).toBe('unavailable');
  });

  it('keeps offering the button to an unverified account, as the server answers when pressed', () => {
    expect(applyActionState(base({ accountState: 'unverified' }))).toBe('can-apply');
  });

  it('does not take the author for the person when the account id is still unknown', () => {
    expect(applyActionState(base({ accountId: null }))).toBe('can-apply');
  });
});
