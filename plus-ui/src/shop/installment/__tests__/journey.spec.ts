import { describe, expect, it } from 'vitest';
import { canonicalInstallmentPath, hasFinalRiskResult, isJourneyPolling, riskDecisionOf, safeShopRedirect, shouldApplyProjection } from '../routing';
import { canShowRepayment, formatAnnualInterestRate, isPaymentConfirmed, isPlanAmountConsistent, isVerificationSuccess, verificationMessageKey } from '../presentation';
import type { InstallmentPlan, InstallmentStep, RiskDecision } from '../types';
import { makeJourney, makeVerification } from './fixtures';

describe('服务端旅程状态与恢复语义', () => {
  it.each([
    ['PASS', 'RISK', 'PASS'], ['APPROVED', 'RISK', 'PASS'], ['REJECT', 'RISK', 'REJECT'], ['MANUAL_REVIEW', 'RISK', 'MANUAL'],
    ['NEED_SUPPLEMENT', 'RISK', 'SUPPLEMENT'], ['PROCESSING', 'RISK', 'PROCESSING'], ['TECHNICAL_FAILURE', 'RISK', 'TECHNICAL_FAILURE'],
    ['PROCESSING', 'SUPPLEMENT', 'SUPPLEMENT'], ['PROCESSING', 'REJECTED', 'REJECT']
  ] as const)('riskStatus=%s step=%s 映射为 %s', (riskStatus, currentStep, expected) => {
    expect(riskDecisionOf(makeJourney({ riskStatus, currentStep }))).toBe(expected);
    expect(hasFinalRiskResult(expected as RiskDecision)).toBe(!['PROCESSING'].includes(expected));
  });

  it('PROCESSING/PENDING_REVIEW/TECHNICAL_FAILURE 都不是认证成功', () => {
    for (const status of ['PROCESSING', 'PENDING_REVIEW', 'TECHNICAL_FAILURE'] as const) {
      expect(isVerificationSuccess(makeVerification('OCR', { status }))).toBe(false);
    }
    expect(isVerificationSuccess(makeVerification('OCR', { status: 'PASS', validFlag: 'Y' }))).toBe(true);
    expect(verificationMessageKey('PENDING_REVIEW')).toBe('pendingReview');
  });

  it('只轮询真实中间态，终态和降级状态停止', () => {
    expect(isJourneyPolling(makeJourney({ currentStep: 'SUBMITTING' }))).toBe(true);
    expect(isJourneyPolling(makeJourney({ currentStep: 'RISK', riskStatus: 'PROCESSING' }))).toBe(true);
    expect(isJourneyPolling(makeJourney({ currentStep: 'RISK', riskStatus: 'PASS' }))).toBe(false);
    expect(isJourneyPolling(makeJourney({ currentStep: 'IDENTITY', verifications: [makeVerification('OCR')] }))).toBe(true);
    expect(isJourneyPolling(makeJourney({ currentStep: 'CONTRACT', contractStatus: 'SIGNING' }))).toBe(true);
    expect(isJourneyPolling(makeJourney({ currentStep: 'DISBURSEMENT', orderStatus: 'DISBURSING' }))).toBe(true);
    expect(isJourneyPolling(makeJourney({ currentStep: 'UNKNOWN', creditAvailability: 'DEGRADED' }))).toBe(false);
  });

  it('旧版本不能覆盖新版本，其他订单投影被隔离', () => {
    const current = makeJourney({ currentStep: 'PLAN', version: 3 });
    expect(shouldApplyProjection(current, makeJourney({ currentStep: 'RISK', version: 2 }))).toBe(false);
    expect(shouldApplyProjection(current, makeJourney({ currentStep: 'CONTRACT', version: 4 }))).toBe(true);
    expect(shouldApplyProjection(current, makeJourney({ mallOrderNo: 'OTHER', version: 4 }))).toBe(false);
  });

  it('所有服务端步骤都有受控路由，本地步骤不能替代它', () => {
    const steps: InstallmentStep[] = ['DRAFT', 'SUBMITTING', 'IDENTITY', 'RISK', 'SUPPLEMENT', 'PLAN', 'CONTRACT', 'DELIVERY', 'DISBURSEMENT', 'REPAYMENT', 'COMPLETED', 'REJECTED', 'CANCELLED', 'UNKNOWN'];
    for (const step of steps) expect(canonicalInstallmentPath('ORDER 1', step)).toMatch(/^\/shop\/installment\/ORDER%201\//);
  });

  it('只保留商城内部安全 redirect', () => {
    expect(safeShopRedirect(encodeURIComponent('/shop/installment/O1/draft'))).toBe('/shop/installment/O1/draft');
    expect(safeShopRedirect('https://evil.example')).toBe('/shop');
    expect(safeShopRedirect('//evil.example')).toBe('/shop');
    expect(safeShopRedirect('/admin')).toBe('/shop');
    expect(safeShopRedirect('/shop/installment/O1/draft?code=secret#token')).toBe('/shop/installment/O1/draft');
  });

  it('DISBURSING 与外部返回均不构成还款或支付确认', () => {
    const disbursing = makeJourney({ currentStep: 'DISBURSEMENT', orderStatus: 'DISBURSING' });
    expect(canShowRepayment(disbursing)).toBe(false);
    expect(isPaymentConfirmed(disbursing)).toBe(false);
    expect(isPaymentConfirmed(makeJourney({ currentStep: 'COMPLETED', orderStatus: 'DISBURSING' }))).toBe(false);
    expect(canShowRepayment(makeJourney({ currentStep: 'REPAYMENT', orderStatus: 'REPAYING' }))).toBe(true);
  });

  it('方案金额必须与服务端拆分一致', () => {
    const plan: InstallmentPlan = {
      planId: 'P1', planVersion: 1, status: 'AVAILABLE', currency: 'MXN', amount: 1000, term: 1, interestRate: 20,
      feeAmount: 20, taxAmount: 16, totalAmount: 1136, expireTime: '2026-12-31',
      repaymentPreview: [{ period: 1, dueDate: '2027-01-31', principal: 1000, interest: 100, fee: 20, tax: 16, remainAmount: 1136, bizStatus: 'UNPAID' }]
    };
    expect(formatAnnualInterestRate(0.12)).toBe(12);
    expect(isPlanAmountConsistent(plan)).toBe(true);
    expect(isPlanAmountConsistent({ ...plan, totalAmount: 999 })).toBe(false);
    expect(isPlanAmountConsistent({ ...plan, repaymentPreview: [] })).toBe(false);
  });
});
