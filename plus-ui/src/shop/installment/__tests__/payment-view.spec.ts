import { readFileSync } from 'node:fs';
import { fileURLToPath } from 'node:url';
import { compileScript, compileTemplate, parse } from '@vue/compiler-sfc';
import { describe, expect, it } from 'vitest';
import { INSTALLMENT_STEPS } from '../model';
import { canonicalInstallmentPath, routeStepOf } from '../routing';
import {
  isPaymentExpired,
  isPaymentFinalSuccess,
  isPaymentPolling,
  isPaymentPostingComplete,
  isPaymentRecoverable,
  isPeriodPayable,
  isRepaymentPaymentBlocking,
  needsPaymentPostingRetry,
  payableOutstanding,
  paymentViewState,
  safeControlledUrl
} from '../presentation';
import { installmentEn, installmentEs, installmentZh } from '../i18n';
import type { InstallmentPaymentStatus } from '../types';
import { makePayment } from './fixtures';

const installmentRoot = fileURLToPath(new URL('..', import.meta.url));
const read = (relative: string) => readFileSync(`${installmentRoot}/${relative}`, 'utf8');
const paymentPanel = read('components/PaymentPanel.vue');
const journeyView = read('views/journey.vue');

const UNCONFIRMED: InstallmentPaymentStatus[] = ['CREATED', 'WAIT_PAY', 'PROCESSING', 'UNKNOWN', 'RECOVERING'];
const POLLING: InstallmentPaymentStatus[] = ['WAIT_PAY', 'PROCESSING', 'UNKNOWN', 'RECOVERING'];

describe('客户支付状态以服务端最终确认为准', () => {
  it.each([...UNCONFIRMED, 'FAILED', 'EXPIRED'] as InstallmentPaymentStatus[])('status=%s 且 finalFlag=Y 也不是最终成功', status => {
    const payment = makePayment({ status, finalFlag: 'Y' });
    expect(isPaymentFinalSuccess(payment)).toBe(false);
    expect(paymentViewState(payment)).not.toBe('success');
  });

  it('只有 SUCCESS 且 finalFlag=Y 才展示最终成功，SUCCESS 未最终确认仍是待确认', () => {
    expect(isPaymentFinalSuccess(makePayment({ status: 'SUCCESS', finalFlag: 'Y' }))).toBe(true);
    for (const finalFlag of ['N', 'false', '', undefined]) {
      const payment = makePayment({ status: 'SUCCESS', finalFlag });
      expect(isPaymentFinalSuccess(payment)).toBe(false);
      expect(paymentViewState(payment)).toBe('unconfirmed');
    }
    expect(paymentViewState(makePayment({ status: 'PROCESSING' }))).toBe('pending');
    expect(paymentViewState(makePayment({ status: 'UNKNOWN' }))).toBe('pending');
    expect(paymentViewState(makePayment({ status: 'FAILED' }))).toBe('failed');
    expect(paymentViewState(makePayment({ status: 'EXPIRED' }))).toBe('expired');
  });

  it('刷新失败降级不得展示成功', () => {
    const confirmed = makePayment({ status: 'SUCCESS', finalFlag: 'Y' });
    expect(paymentViewState(confirmed, { stale: true })).toBe('stale');
    expect(paymentViewState(makePayment({ status: 'SUCCESS', finalFlag: 'N' }), { stale: true })).toBe('stale');
    expect(paymentViewState(makePayment({ status: 'PROCESSING' }), { stale: true })).not.toBe('success');
    expect(paymentViewState(makePayment({ status: 'FAILED' }), { stale: true })).toBe('failed');
  });

  it('参考号/支付指令过期显示过期且不可再打开支付页或触发恢复', () => {
    const now = Date.parse('2026-12-20T10:00:00');
    const expired = makePayment({ status: 'WAIT_PAY', validUntil: '2026-12-19T10:00:00' });
    expect(isPaymentExpired(expired, now)).toBe(true);
    expect(paymentViewState(expired, { now })).toBe('expired');
    expect(isPaymentRecoverable(expired, now)).toBe(false);
    expect(isPaymentRecoverable(makePayment({ status: 'UNKNOWN', validUntil: '2026-12-21T10:00:00' }), now)).toBe(true);
    const posted = makePayment({ status: 'SUCCESS', finalFlag: 'Y', validUntil: '2026-12-19T10:00:00' });
    expect(isPaymentExpired(posted, now)).toBe(false);
    expect(paymentViewState(posted, { now })).toBe('success');
    expect(paymentViewState(makePayment({ status: 'EXPIRED' }), { now })).toBe('expired');
    expect(paymentViewState(makePayment({ status: 'WAIT_PAY', validUntil: '2026-12-21T10:00:00' }), { now })).toBe('pending');
  });

  it('只对 WAIT_PAY/PROCESSING/UNKNOWN/RECOVERING 轮询，终态与 CREATED 不轮询', () => {
    for (const status of ['WAIT_PAY', 'PROCESSING', 'UNKNOWN', 'RECOVERING']) expect(isPaymentPolling(status)).toBe(true);
    for (const status of ['CREATED', 'SUCCESS', 'FAILED', 'EXPIRED', '', undefined]) expect(isPaymentPolling(status)).toBe(false);
  });

  it('渠道最终成功不等于本地已入账，期次状态只读服务端计划', () => {
    const channelSuccess = makePayment({ status: 'SUCCESS', finalFlag: 'Y', localPostingStatus: 'PENDING' });
    expect(isPaymentFinalSuccess(channelSuccess)).toBe(true);
    expect(isPaymentPostingComplete(channelSuccess)).toBe(false);
    expect(isPaymentPostingComplete({ ...channelSuccess, localPostingStatus: 'SUCCESS' })).toBe(true);
    expect(isPaymentPostingComplete({ ...channelSuccess, localPostingStatus: 'FAILED' })).toBe(false);
    expect(isPeriodPayable({ remainAmount: 500, bizStatus: 'DUE' })).toBe(true);
    expect(isPeriodPayable({ remainAmount: 0, bizStatus: 'DUE' })).toBe(false);
    expect(isPeriodPayable({ remainAmount: 500, bizStatus: 'SETTLED' })).toBe(false);
  });

  it('渠道最终成功但本地入账未完成的支付可触发重试入账', () => {
    const pendingPosting = makePayment({ status: 'SUCCESS', finalFlag: 'Y', localPostingStatus: 'FAILED' });
    expect(needsPaymentPostingRetry(pendingPosting)).toBe(true);
    expect(needsPaymentPostingRetry({ ...pendingPosting, localPostingStatus: 'PENDING' })).toBe(true);
    expect(needsPaymentPostingRetry({ ...pendingPosting, localPostingStatus: 'POSTED' })).toBe(false);
    expect(needsPaymentPostingRetry({ ...pendingPosting, localPostingStatus: 'SUCCESS' })).toBe(false);
    expect(needsPaymentPostingRetry({ ...pendingPosting, finalFlag: 'N' })).toBe(false);
    expect(needsPaymentPostingRetry({ ...pendingPosting, localPostingStatus: undefined })).toBe(false);
  });

  it('人工核对仅解除渠道最终成功且入账失败支付的提前还款阻塞', () => {
    const failedPosting = makePayment({
      paymentType: 'REPAYMENT',
      status: 'SUCCESS',
      finalFlag: 'Y',
      localPostingStatus: 'FAILED',
      postingError: 'POSTING_FAILED: 待核销还款计划不足',
      manualReviewStatus: 'NONE'
    });
    expect(needsPaymentPostingRetry(failedPosting)).toBe(true);
    expect(isRepaymentPaymentBlocking(failedPosting)).toBe(true);
    expect(isRepaymentPaymentBlocking({ ...failedPosting, manualReviewStatus: 'RESOLVED' })).toBe(false);
    expect(needsPaymentPostingRetry({ ...failedPosting, manualReviewStatus: 'RESOLVED' })).toBe(true);
    expect(isRepaymentPaymentBlocking({ ...failedPosting, manualReviewStatus: 'RESOLVED', finalFlag: 'N' })).toBe(true);
    expect(isRepaymentPaymentBlocking({ ...failedPosting, manualReviewStatus: 'RESOLVED', status: 'PROCESSING' })).toBe(true);
    expect(isRepaymentPaymentBlocking({ ...failedPosting, localPostingStatus: 'POSTED' })).toBe(false);
    expect(isRepaymentPaymentBlocking({ ...failedPosting, localPostingStatus: 'PENDING' })).toBe(true);
    expect(isRepaymentPaymentBlocking(makePayment({ paymentType: 'REPAYMENT', status: 'PROCESSING', finalFlag: 'N' }))).toBe(true);
    expect(isRepaymentPaymentBlocking({ ...failedPosting, status: 'FAILED' })).toBe(false);
  });

  it('本地入账失败的还款支付在人工核对后恢复提前还款门禁且保留原失败状态', () => {
    const failedPosting = makePayment({
      paymentNo: 'P2136359950581542914',
      paymentType: 'REPAYMENT',
      status: 'SUCCESS',
      finalFlag: 'Y',
      localPostingStatus: 'FAILED',
      postingError: 'POSTING_FAILED: 待核销还款计划不足',
      manualReviewStatus: 'NONE'
    });
    expect([failedPosting].some(item => isRepaymentPaymentBlocking(item))).toBe(true);

    const reviewed = {
      ...failedPosting,
      manualReviewStatus: 'RESOLVED',
      manualReviewReason: '已核对原期次由另一笔还款结清，重复支付待退款处置'
    };
    expect([reviewed].some(item => isRepaymentPaymentBlocking(item))).toBe(false);
    expect(reviewed.localPostingStatus).toBe('FAILED');
    expect(reviewed.postingError).toBe('POSTING_FAILED: 待核销还款计划不足');
    expect(reviewed.manualReviewStatus).toBe('RESOLVED');
    expect(reviewed.manualReviewReason).toBe('已核对原期次由另一笔还款结清，重复支付待退款处置');
    expect(needsPaymentPostingRetry(reviewed)).toBe(true);
  });

  it('提前还款展示金额只汇总服务端仍可还期次并按分取整', () => {
    expect(payableOutstanding()).toBe(0);
    expect(payableOutstanding([])).toBe(0);
    expect(payableOutstanding([
      { remainAmount: 500, bizStatus: 'DUE' },
      { remainAmount: 0, bizStatus: 'DUE' },
      { remainAmount: 200, bizStatus: 'SETTLED' },
      { remainAmount: 100.1, bizStatus: 'NOT_DUE' },
      { remainAmount: 0.2, bizStatus: 'OVERDUE' }
    ])).toBe(600.3);
  });

  it('PaymentPanel 提供提前还款按钮、确认框与状态门禁', () => {
    for (const token of [
      'payment.earlyRepayment', 'payment.earlyRepaymentTitle', 'payment.earlyRepaymentConfirm',
      'payment.earlyRepaymentConfirmAction', 'ElMessageBox.confirm', 'canEarlyRepayment',
      'payableOutstanding', 'hasUnsettledRepaymentPayment', 'shop-confirm-box', 'earlySettlement: true',
      'needsPaymentPostingRetry', 'payment.retryPosting', 'earlyRepaymentDisabledHint',
      'isRepaymentPaymentBlocking', 'manualReviewNotice', 'manualReviewText', 'manualReviewReason',
      'manualReviewStatuses', 'payment.manualReviewStatus', 'postingNotice(payment)',
      'earlyRepaymentSettled', 'earlyRepaymentPendingPayment', 'earlyRepaymentNoOutstanding'
    ]) {
      expect(paymentPanel).toContain(token);
    }
    expect(paymentPanel).toContain('store.journey?.orderStatus === \'REPAYING\'');
    expect(paymentPanel).toContain('repaymentLoanSettled');
  });

  it('外部支付页地址复用 safeControlledUrl，拒绝脚本和凭据 URL', () => {
    expect(safeControlledUrl('javascript:alert(1)')).toBe('');
    expect(safeControlledUrl('https://pay.example/checkout?x=1')).toMatch(/^https:\/\/pay\.example\/checkout/);
    expect(safeControlledUrl('https://user:pass@pay.example/pay')).toBe('');
    expect(safeControlledUrl('data:text/html,<script>alert(1)</script>')).toBe('');
  });
});

describe('PaymentPanel 与旅程接入静态契约', () => {
  it('PaymentPanel 可编译且展示手续费、税费、实收、参考号、指令与过期提示', () => {
    const { descriptor, errors } = parse(paymentPanel, { filename: 'PaymentPanel.vue' });
    expect(errors).toEqual([]);
    expect(() => compileScript(descriptor, { id: 'payment-panel' })).not.toThrow();
    if (descriptor.template) expect(compileTemplate({ source: descriptor.template.content, filename: 'PaymentPanel.vue', id: 'payment-panel' }).errors).toEqual([]);
    for (const token of [
      'feeAmount', 'taxAmount', 'receivedAmount', 'payment.amount', 'paymentInstruction', 'referenceNo', 'validUntil',
      'expiredHint', 'safeControlledUrl', 'payment.payUrl', 'copyReference', 'store.startDownPayment', 'store.startRepayment',
      'store.recoverPayment', 'store.refreshPayment', 'no v-html', 'payment.channels', 'payment.statuses'
    ]) {
      if (token === 'no v-html') expect(paymentPanel).not.toContain('v-html');
      else expect(paymentPanel).toContain(token);
    }
    expect(paymentPanel).not.toContain('innerHTML');
    expect(paymentPanel).not.toMatch(/强制成功|forceSuccess|force-success/);
    expect(paymentPanel).toContain('el-input-number');
    expect(paymentPanel).toContain('isPeriodPayable');
  });

  it('journey 在 DOWN_PAYMENT 及 DELIVERY/REPAYMENT 等后续阶段持续渲染 PaymentPanel', () => {
    expect(journeyView).toContain("store.journey.currentStep === 'DOWN_PAYMENT'");
    expect(journeyView).toContain('<PaymentPanel />');
    expect(journeyView).toContain('<ProgressPanel />');
    expect(journeyView).toContain('recoverExternalReturn');
    expect(journeyView).toContain('hasPaymentReturnQuery');
    expect(journeyView).toContain('paymentReturnNo');
    expect(journeyView).toContain('PAYMENT_STEPS');
    expect(journeyView).toContain("'DELIVERY'");
    expect(journeyView).toContain("'REPAYMENT'");
    expect(INSTALLMENT_STEPS).toContain('DOWN_PAYMENT');
    expect(INSTALLMENT_STEPS).toEqual([
      'DRAFT', 'IDENTITY', 'RISK', 'PLAN', 'CONTRACT', 'DOWN_PAYMENT', 'DELIVERY', 'RESULT'
    ]);
    expect(routeStepOf('DOWN_PAYMENT')).toBe('progress');
    expect(canonicalInstallmentPath('O1', 'DOWN_PAYMENT')).toBe('/shop/installment/O1/progress');
    expect(canonicalInstallmentPath('O1', 'COMPLETED')).toBe('/shop/installment/O1/progress');
    const styles = read('components/InstallmentProgress.vue');
    expect(styles).toContain('repeat(8, minmax(0, 1fr))');
    expect(styles).toContain("shop.installment.step.${item.toLowerCase()}");
  });

  it('es/en/zh 三语包含支付状态、渠道、费用税费文案', () => {
    for (const locale of [installmentEs, installmentEn, installmentZh]) {
      expect(locale.step.down_payment).toBeTruthy();
      expect(locale.payment.title).toBeTruthy();
      for (const status of ['CREATED', 'WAIT_PAY', 'PROCESSING', 'UNKNOWN', 'RECOVERING', 'SUCCESS', 'FAILED', 'EXPIRED']) {
        expect(locale.payment.statuses[status]).toBeTruthy();
      }
      for (const channel of ['SPEI', 'OXXO', 'CARD', 'PAY_PAGE']) expect(locale.payment.channels[channel]).toBeTruthy();
      for (const posting of ['PENDING', 'PROCESSING', 'SUCCESS', 'FAILED']) expect(locale.payment.postingStatuses[posting]).toBeTruthy();
      for (const key of ['manualReview', 'manualReviewResolved', 'manualReviewReason']) {
        expect(locale.payment[key]).toBeTruthy();
      }
      for (const manualReview of ['NONE', 'RESOLVED']) {
        expect(locale.payment.manualReviewStatuses[manualReview]).toBeTruthy();
      }
      for (const key of ['PAYMENT_AMOUNT_INVALID', 'PAYMENT_CHANNEL_INVALID', 'PAYMENT_NOT_ALLOWED', 'REPAYMENT_BILL_UNAVAILABLE']) {
        expect(locale.errors[key]).toBeTruthy();
      }
    }
  });
});
