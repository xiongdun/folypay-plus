import { describe, expect, it } from 'vitest';
import { isPlanAmountConsistent } from '@/shop/installment/presentation';
import {
  canConfirmCreditOffer,
  creditOfferUnavailableReason,
  creditPageStage,
  creditResultKind,
  creditTermOptions,
  creditSupplementItemKey,
  isCreditOfferExpired,
  isCreditIdentityConfirmation,
  normalizeCreditDateTime,
  normalizeCreditPlan,
  preferredCreditTerm,
  type CreditPageStage
} from '../purchase/credit-presentation';
import { purchaseEn, purchaseEs, purchaseZh } from '../purchase/i18n';

const future = new Date(Date.now() + 30 * 60 * 1000).toISOString();

function rawPlan(overrides: Record<string, unknown> = {}) {
  return {
    planId: 'OF-1',
    planVersion: 3,
    status: 'AVAILABLE',
    amount: '10999.00',
    term: '12',
    interestRate: '0.120000',
    feeAmount: '0.00',
    taxAmount: '17.60',
    totalAmount: '11126.59',
    currency: 'MXN',
    expireTime: future,
    repaymentPreview: [{
      period: 1,
      dueDate: '2027-01-25 01:49:33',
      principal: '867.26',
      interest: '109.99',
      fee: '0.00',
      tax: '17.60',
      remainAmount: '994.85',
      bizStatus: 'NOT_DUE'
    }],
    ...overrides
  };
}

describe('purchase credit presentation', () => {
  it('keeps an identity-verified draft in the identity stage across refresh states', () => {
    type PageState = Parameters<typeof creditPageStage>[0];
    const cases: Array<[PageState, CreditPageStage]> = [
      [undefined, 'WAIT'],
      [{ nextStep: 'FILL_DRAFT', latestVersion: 2, latestVersionStatus: 'DRAFT' }, 'FORM'],
      [{ nextStep: 'IDENTITY', latestVersion: 2, latestVersionStatus: 'DRAFT', profileSaved: false }, 'FORM'],
      [{ nextStep: 'IDENTITY', latestVersion: 2, latestVersionStatus: 'DRAFT', profileSaved: true }, 'IDENTITY'],
      [{ nextStep: 'SUBMIT', latestVersion: 2, latestVersionStatus: 'DRAFT', profileSaved: true }, 'IDENTITY'],
      [{ nextStep: 'CONFIRM', latestVersion: 2, latestVersionStatus: 'FROZEN' }, 'CONFIRM'],
      [{ nextStep: 'SIGN', latestVersion: 2, latestVersionStatus: 'FROZEN' }, 'SIGN'],
      [{ nextStep: 'DOWN_PAYMENT', latestVersion: 2, latestVersionStatus: 'FROZEN' }, 'PAY'],
      [{ nextStep: 'DELIVERY', latestVersion: 2, latestVersionStatus: 'FROZEN' }, 'DELIVERY'],
      [{ nextStep: 'RISK', latestVersion: 2, latestVersionStatus: 'FROZEN' }, 'RESULT']
    ];

    for (const [state, expected] of cases) {
      expect(creditPageStage(state)).toBe(expected);
    }
    expect(creditPageStage({ nextStep: 'SUBMIT', latestVersionStatus: 'DRAFT' })).toBe('WAIT');
    expect(creditPageStage({ nextStep: 'UNKNOWN', latestVersion: 2, latestVersionStatus: 'DRAFT' })).toBe('FORM');
  });

  it('only allows formal confirmation for a server-approved submit draft', () => {
    expect(isCreditIdentityConfirmation({ nextStep: 'SUBMIT', latestVersion: 2, latestVersionStatus: 'DRAFT' })).toBe(true);
    expect(isCreditIdentityConfirmation({ nextStep: 'IDENTITY', latestVersion: 2, latestVersionStatus: 'DRAFT' })).toBe(false);
    expect(isCreditIdentityConfirmation({ nextStep: 'SUBMIT', latestVersion: 2, latestVersionStatus: 'FROZEN' })).toBe(false);
    expect(isCreditIdentityConfirmation({ nextStep: 'SUBMIT', latestVersionStatus: 'DRAFT' })).toBe(false);
    expect(isCreditIdentityConfirmation(null)).toBe(false);
  });

  it('walks from saved profile through identity confirmation to risk without returning to the form', () => {
    const draft = { latestVersion: 2, latestVersionStatus: 'DRAFT', profileSaved: true };
    expect(creditPageStage({ nextStep: 'FILL_DRAFT', profileSaved: false })).toBe('FORM');
    expect(creditPageStage({ ...draft, nextStep: 'IDENTITY' })).toBe('IDENTITY');
    const verified = { ...draft, nextStep: 'SUBMIT' };
    expect(creditPageStage(verified)).toBe('IDENTITY');
    expect(isCreditIdentityConfirmation(verified)).toBe(true);
    expect(creditPageStage({ ...verified })).toBe('IDENTITY');
    expect(isCreditIdentityConfirmation({ ...verified })).toBe(true);
    expect(creditPageStage({ latestVersion: 2, latestVersionStatus: 'FROZEN', nextStep: 'RISK', profileSaved: true })).toBe('RESULT');
  });

  it('normalizes backend decimal strings into renderable plan numbers', () => {
    const plan = normalizeCreditPlan(rawPlan());

    expect(plan).not.toBeNull();
    expect(plan!.amount).toBe(10999);
    expect(plan!.term).toBe(12);
    expect(plan!.interestRate).toBe(0.12);
    expect(plan!.repaymentPreview[0].interest).toBe(109.99);
    expect(plan!.repaymentPreview[0].remainAmount).toBe(994.85);
    expect(plan!.repaymentPreview[0].dueDate).toBe('2027-01-25T01:49:33');
    expect(isPlanAmountConsistent(plan!)).toBe(true);
  });

  it('rejects incomplete or expired offer plans from confirmation', () => {
    expect(normalizeCreditPlan({ amount: '100' })).toBeNull();
    const expired = normalizeCreditPlan(rawPlan({ status: 'EXPIRED', expireTime: '2020-01-01 00:00:00' }));
    expect(isCreditOfferExpired(expired)).toBe(true);
    expect(canConfirmCreditOffer({ offerId: 1 }, expired)).toBe(false);
    const active = normalizeCreditPlan(rawPlan());
    expect(canConfirmCreditOffer({ offerId: 1, canConfirm: true, offerStatus: 'ACTIVE' }, active)).toBe(true);
    expect(canConfirmCreditOffer({}, active)).toBe(false);
  });

  it('uses the server action instead of the browser clock for confirmation', () => {
    const serverAvailable = normalizeCreditPlan(rawPlan({
      status: 'AVAILABLE',
      expireTime: '2020-01-01T00:00:00-06:00'
    }));
    expect(canConfirmCreditOffer({ offerId: 1, canConfirm: true, offerStatus: 'ACTIVE' }, serverAvailable)).toBe(true);

    const browserFuture = normalizeCreditPlan(rawPlan({
      status: 'AVAILABLE',
      expireTime: '2099-01-01T00:00:00-06:00'
    }));
    expect(canConfirmCreditOffer({ offerId: 1, canConfirm: false, offerStatus: 'ACTIVE' }, browserFuture)).toBe(false);
  });

  it('classifies customer-visible risk result states', () => {
    expect(creditResultKind({
      nextStep: 'REJECTED', latestVersionStatus: 'REJECTED', riskResult: 'REJECT', riskFinal: true
    })).toBe('REJECTED');
    expect(creditResultKind({
      nextStep: 'RISK', riskResult: 'MANUAL', riskFinal: false, reviewStatus: 'IN_REVIEW'
    })).toBe('MANUAL');
    expect(creditResultKind({
      nextStep: 'RISK', riskResult: 'SUPPLEMENT', riskFinal: false, reviewStatus: 'WAITING_SUPPLEMENT',
      supplementItems: ['INCOME']
    })).toBe('SUPPLEMENT');
    expect(creditResultKind({
      nextStep: 'RISK', latestVersionStatus: 'FROZEN', riskResult: 'FAIL', riskProcessStatus: 'FAIL'
    })).toBe('TECHNICAL_FAILURE');
    expect(creditResultKind({
      nextStep: 'RISK', latestVersionStatus: 'BLOCKED', riskResult: 'PASS', riskFinal: true
    })).toBe('BLOCKED');
    expect(creditResultKind({ nextStep: 'OFFER_UNAVAILABLE', offerStatus: 'EXPIRED' }))
      .toBe('OFFER_UNAVAILABLE');
    expect(creditResultKind({ nextStep: 'RISK' })).toBe('PROCESSING');
  });

  it('maps unavailable offer reasons and supplement item labels to safe i18n keys', () => {
    expect(creditOfferUnavailableReason({ offerStatus: 'REPLACED' }, null)).toBe('REPLACED');
    expect(creditOfferUnavailableReason({ offerStatus: 'CANCELLED' }, null)).toBe('CANCELLED');
    expect(creditOfferUnavailableReason({}, normalizeCreditPlan(rawPlan({ status: 'EXPIRED', expireTime: '2020-01-01 00:00:00' }))))
      .toBe('EXPIRED');
    expect(creditSupplementItemKey('INCOME_DOCUMENT')).toBe('shop.purchase.credit.result.supplement.supplementItems.income');
    expect(creditSupplementItemKey('OTHER_SUPPLEMENT')).toBe('shop.purchase.credit.result.supplement.supplementItems.other');
    expect(creditSupplementItemKey('UNKNOWN_INTERNAL_CODE')).toBe('shop.purchase.credit.result.supplement.supplementItems.other');
    expect(normalizeCreditDateTime('2026-12-25 02:19:33')).toBe('2026-12-25T02:19:33');
    expect(normalizeCreditDateTime('2026-12-27T12:07:00-06:00')).toBe('2026-12-27T12:07:00-06:00');
    expect(normalizeCreditDateTime(undefined)).toBe('');
  });

  it('limits term dropdown options to fixed tiers inside the server approved range', () => {
    expect(creditTermOptions(1, 36)).toEqual([3, 6, 9, 12, 24, 36]);
    expect(creditTermOptions(1, 12)).toEqual([3, 6, 9, 12]);
    expect(creditTermOptions(6, 24)).toEqual([6, 9, 12, 24]);
    expect(creditTermOptions(12, 12)).toEqual([12]);
    expect(creditTermOptions(1, 2)).toEqual([]);
    expect(creditTermOptions(12, 6)).toEqual([]);
    expect(preferredCreditTerm(12, [3, 6, 9, 12, 24, 36])).toBe(12);
    expect(preferredCreditTerm(18, [3, 6, 9, 12, 24, 36])).toBe(12);
    expect(preferredCreditTerm(5, [6, 9, 12])).toBe(6);
  });

  it.each([purchaseEs, purchaseEn, purchaseZh])('provides offer and result copy in every locale', messages => {
    expect(messages.credit.back.length).toBeGreaterThan(0);
    expect(messages.credit.identityConfirm.title.length).toBeGreaterThan(0);
    expect(messages.credit.identityConfirm.hint.length).toBeGreaterThan(0);
    expect(messages.credit.identityConfirm.action.length).toBeGreaterThan(0);
    expect(messages.credit.vehicleEvidence.title.length).toBeGreaterThan(0);
    for (const code of ['STAMP', 'FRONT', 'REAR', 'LEFT', 'RIGHT'] as const) {
      expect(messages.credit.vehicleEvidence.types[code].length).toBeGreaterThan(0);
    }
    expect(messages.credit.offer.title.length).toBeGreaterThan(0);
    for (const key of ['processing', 'manual', 'supplement', 'rejected', 'technicalFailure', 'blocked', 'unknown'] as const) {
      expect(messages.credit.result[key].title.length).toBeGreaterThan(0);
      expect(messages.credit.result[key].description.length).toBeGreaterThan(0);
    }
    expect(messages.credit.result.offerUnavailable.title.length).toBeGreaterThan(0);
    expect(messages.credit.result.offerUnavailable.expired.length).toBeGreaterThan(0);
    expect(messages.credit.result.supplement.supplementItems.income.length).toBeGreaterThan(0);
  });
});
