import { readFileSync } from 'node:fs';
import { fileURLToPath } from 'node:url';
import { describe, expect, it } from 'vitest';
import { canonicalInstallmentPath, hasFinalRiskResult, installmentEntryDestination, installmentEntryHintKey, installmentEntryTarget, isJourneyPolling, purchaseFlowTargetOf, riskDecisionOf, safeShopRedirect, shouldApplyProjection } from '../routing';
import { canShowRepayment, formatAnnualInterestRate, isPaymentConfirmed, isPlanAmountConsistent, isVerificationSuccess, verificationMessageKey } from '../presentation';
import { installmentEn, installmentEs, installmentZh } from '../i18n';
import type { InstallmentPlan, InstallmentStep, RiskDecision } from '../types';
import { makeJourney, makeVerification } from './fixtures';

const read = (relativePath: string) => readFileSync(fileURLToPath(new URL(relativePath, import.meta.url)), 'utf8');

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

describe('流程订单在 H5 分期入口的分流', () => {
  it('普通商城分期订单继续进入旧旅程', () => {
    expect(installmentEntryTarget({ mallOrderNo: 'MO1', processNo: null, orderStatus: 'PENDING_CREDIT' }))
      .toEqual({ name: 'ShopInstallmentEntry', params: { orderNo: 'MO1' } });
  });

  it.each([
    ['PENDING_CREDIT', 'NOT_STARTED'],
    ['PENDING_CREDIT', 'WAIT_PAY'],
    ['CREDIT_APPROVED', 'FAILED']
  ])('流程订单订单状态为 %s 且首付状态为 %s 时进入版本化授信页', (orderStatus, downPaymentStatus) => {
    expect(installmentEntryTarget({ mallOrderNo: 'MP1', processNo: 'P1', orderStatus, downPaymentStatus }))
      .toEqual({ name: 'ShopPurchaseCredit', params: { processNo: 'P1', orderNo: 'MP1' } });
  });

  it.each(['REPAYING', 'COMPLETED'])('流程订单状态为 %s 时进入借据与还款页而不是流程页', orderStatus => {
    expect(installmentEntryTarget({ mallOrderNo: 'MP1', processNo: 'P1', orderStatus, downPaymentStatus: 'SUCCESS' }))
      .toEqual({ name: 'ShopInstallmentEntry', params: { orderNo: 'MP1' } });
    expect(installmentEntryTarget({ mallOrderNo: 'MP1', processNo: 'P1', orderStatus, downPaymentStatus: 'NOT_STARTED' }))
      .toEqual({ name: 'ShopInstallmentEntry', params: { orderNo: 'MP1' } });
  });

  it.each(['DISBURSING', 'LOAN_REJECTED', 'CANCELLED', 'CREDIT_REJECTED'])('流程订单状态为 %s 时仍进入流程详情页', orderStatus => {
    expect(installmentEntryTarget({ mallOrderNo: 'MP1', processNo: 'P1', orderStatus, downPaymentStatus: 'NOT_STARTED' }))
      .toEqual({ name: 'ShopPurchaseProcess', params: { processNo: 'P1' } });
  });

  it('流程订单首付完成后仍在放款前阶段时进入流程详情页', () => {
    expect(installmentEntryTarget({ mallOrderNo: 'MP1', processNo: 'P1', orderStatus: 'PENDING_CREDIT', downPaymentStatus: 'SUCCESS' }))
      .toEqual({ name: 'ShopPurchaseProcess', params: { processNo: 'P1' } });
  });

  it('列表提示与实际目标共用同一分流结果', () => {
    expect(installmentEntryDestination({ mallOrderNo: 'MO1', processNo: null, orderStatus: 'PENDING_CREDIT' })).toBe('journey');
    expect(installmentEntryDestination({ mallOrderNo: 'MP1', processNo: 'P1', orderStatus: 'PENDING_CREDIT' })).toBe('credit');
    expect(installmentEntryDestination({ mallOrderNo: 'MP1', processNo: 'P1', orderStatus: 'DISBURSING' })).toBe('process');
    expect(installmentEntryDestination({ mallOrderNo: 'MP1', processNo: 'P1', orderStatus: 'REPAYING' })).toBe('repayment');
    expect(installmentEntryHintKey({ mallOrderNo: 'MP1', processNo: 'P1', orderStatus: 'COMPLETED' })).toBe('shop.installment.listHint.repayment');
  });

  it('流程订单旅程在还款与结清步骤不自动回跳流程页，放款前仍自动跳转', () => {
    expect(purchaseFlowTargetOf(makeJourney({ processNo: 'P1', orderStatus: 'REPAYING', currentStep: 'REPAYMENT' }))).toBeNull();
    expect(purchaseFlowTargetOf(makeJourney({ processNo: 'P1', orderStatus: 'COMPLETED', currentStep: 'COMPLETED' }))).toBeNull();
    expect(purchaseFlowTargetOf(makeJourney({ processNo: 'P1', orderStatus: 'DISBURSING', currentStep: 'DISBURSEMENT' })))
      .toEqual({ name: 'ShopPurchaseProcess', params: { processNo: 'P1' } });
    expect(purchaseFlowTargetOf(makeJourney({ processNo: 'P1', orderStatus: 'PENDING_CREDIT', currentStep: 'DRAFT' })))
      .toEqual({ name: 'ShopPurchaseCredit', params: { processNo: 'P1', orderNo: 'ORDER-1' } });
    // 还款中但投影仍是放款前步骤时回流程页，流程页不自动回跳，由客户主动进入借据与还款页。
    expect(purchaseFlowTargetOf(makeJourney({ processNo: 'P1', orderStatus: 'REPAYING', currentStep: 'DISBURSEMENT' })))
      .toEqual({ name: 'ShopPurchaseProcess', params: { processNo: 'P1' } });
    expect(purchaseFlowTargetOf(makeJourney({ processNo: null, currentStep: 'REPAYMENT' }))).toBeNull();
  });

  it('代客订单进入还款或结清后进入借据与还款页，放款前旧旅程回到代客授信页', () => {
    for (const orderStatus of ['REPAYING', 'COMPLETED']) {
      expect(installmentEntryDestination({
        mallOrderNo: 'MS1', source: 'STORE_ASSISTED', processNo: null, orderStatus
      })).toBe('repayment');
      expect(installmentEntryTarget({
        mallOrderNo: 'MS1', source: 'STORE_ASSISTED', processNo: null, orderStatus
      })).toEqual({ name: 'ShopInstallmentEntry', params: { orderNo: 'MS1' } });
      expect(purchaseFlowTargetOf(makeJourney({
        source: 'STORE_ASSISTED', processNo: null, orderStatus,
        currentStep: orderStatus === 'COMPLETED' ? 'COMPLETED' : 'REPAYMENT'
      }))).toBeNull();
    }
    expect(installmentEntryDestination({
      mallOrderNo: 'MS1', source: 'STORE_ASSISTED', processNo: null, orderStatus: 'DISBURSING'
    })).toBe('credit');
    expect(purchaseFlowTargetOf(makeJourney({
      source: 'STORE_ASSISTED', processNo: null, orderStatus: 'DISBURSING', currentStep: 'UNKNOWN'
    }))).toEqual({ name: 'ShopPurchaseCreditAssisted', params: { orderNo: 'ORDER-1' } });
  });

  it('列表与旧旅程页面共用分流函数,还款页不自动跳回流程页', () => {
    const list = read('../views/list.vue');
    expect(list).toContain('router.push(installmentEntryTarget(item))');
    expect(list).toContain('installmentEntryHintKey(item)');
    expect(list).toContain('@click="open(item)"');
    const journey = read('../views/journey.vue');
    expect(journey).toContain('purchaseFlowTargetOf(store.journey)');
    expect(journey).toContain('if (purchaseFlowTarget())');
    expect(journey).not.toContain('installmentEntryTarget(journey)');
  });

  it('不可恢复提示使用通用重试文案而非资源缺失错误', () => {
    const panel = read('../components/JourneyStatePanel.vue');
    expect(panel).toContain("t('shop.installment.errors.JOURNEY_RETRY_REQUIRED')");
    expect(panel).not.toContain('CONTRACT_UNAVAILABLE');
    for (const messages of [installmentZh, installmentEn, installmentEs]) {
      expect(messages.errors.JOURNEY_RETRY_REQUIRED.length).toBeGreaterThan(0);
      expect(messages.errors.JOURNEY_RETRY_REQUIRED).not.toBe(messages.errors.CONTRACT_UNAVAILABLE);
    }
  });
});
