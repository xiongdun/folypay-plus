import { readFileSync } from 'node:fs';
import { fileURLToPath } from 'node:url';
import { compileScript, compileTemplate, parse } from '@vue/compiler-sfc';
import { describe, expect, it } from 'vitest';
import {
  canManualReviewPayment,
  canRequestPaymentRecovery,
  canResolvePaymentDiff,
  canReviewPaymentRecovery,
  formatDuration,
  IdempotentRequestIds,
  isCreditPaymentChannelSuccess,
  isPaymentDiffMismatchBlocked,
  manualReviewStatusLabel,
  matchesPaymentOrderView,
  paymentOrderViewState,
  postingStatusLabel,
  reconDiffStatusLabel,
  reconDiffTypeLabel
} from '../paymentBusiness';
import type { CreditPaymentOrderVO, CreditPaymentReconDiffVO } from '@/api/credit/payment/types';

const routeFile = fileURLToPath(new URL('../../../../router/index.ts', import.meta.url));
const pageSource = readFileSync(new URL('../index.vue', import.meta.url), 'utf8');

function makeOrder(overrides: Partial<CreditPaymentOrderVO> = {}): CreditPaymentOrderVO {
  return { paymentOrderId: 1, paymentNo: 'PAY-1', paymentType: 'DISBURSEMENT', status: 'PROCESSING', finalFlag: 'N', localPostingStatus: 'PENDING', ...overrides };
}

function makeDiff(overrides: Partial<CreditPaymentReconDiffVO> = {}): CreditPaymentReconDiffVO {
  return {
    diffId: 55,
    batchId: 7,
    paymentOrderId: 9,
    diffType: 'STATUS_MISMATCH',
    channelStatus: 'SUCCESS',
    localStatus: 'PROCESSING',
    localAmount: 1000,
    channelAmount: 1000,
    localCurrency: 'MXN',
    channelCurrency: 'MXN',
    localMerchantId: 'M-1',
    channelMerchantId: 'M-1',
    ownership: 'NEW',
    status: 'MANUAL_REQUIRED',
    ...overrides
  };
}

describe('支付运营只读状态映射：未确认不成功', () => {
  it.each(['CREATED', 'WAIT_PAY', 'PROCESSING', 'UNKNOWN', 'RECOVERING'])('status=%s 不是最终成功', status => {
    const order = makeOrder({ status });
    expect(isCreditPaymentChannelSuccess(order)).toBe(false);
    expect(paymentOrderViewState(order)).not.toBe('success');
    expect(paymentOrderViewState(order)).not.toBe('success-unposted');
  });

  it('SUCCESS 未带 finalFlag=Y 不是成功，渠道成功但未入账单独展示', () => {
    expect(isCreditPaymentChannelSuccess(makeOrder({ status: 'SUCCESS', finalFlag: 'N' }))).toBe(false);
    expect(paymentOrderViewState(makeOrder({ status: 'SUCCESS', finalFlag: 'N', localPostingStatus: 'SUCCESS' }))).not.toBe('success');
    expect(paymentOrderViewState(makeOrder({ status: 'SUCCESS', finalFlag: 'Y', localPostingStatus: 'PENDING' }))).toBe('success-unposted');
    expect(paymentOrderViewState(makeOrder({ status: 'SUCCESS', finalFlag: 'Y', localPostingStatus: 'FAILED' }))).toBe('success-unposted');
    expect(paymentOrderViewState(makeOrder({ status: 'SUCCESS', finalFlag: 'Y', localPostingStatus: 'SUCCESS' }))).toBe('success');
    expect(paymentOrderViewState(makeOrder({ status: 'SUCCESS', finalFlag: 'Y', localPostingStatus: 'POSTED' }))).toBe('success');
    expect(paymentOrderViewState(makeOrder({ status: 'FAILED' }))).toBe('failed');
    expect(paymentOrderViewState(makeOrder({ status: 'EXPIRED' }))).toBe('expired');
  });

  it('仅还款渠道最终成功且本地入账未完成的支付可人工核对解除阻塞', () => {
    const eligible = makeOrder({
      paymentType: 'REPAYMENT',
      status: 'SUCCESS',
      finalFlag: 'Y',
      localPostingStatus: 'FAILED',
      manualReviewStatus: 'NONE'
    });
    expect(canManualReviewPayment(eligible)).toBe(true);
    expect(canManualReviewPayment({ ...eligible, localPostingStatus: 'PENDING' })).toBe(true);
    expect(canManualReviewPayment({ ...eligible, localPostingStatus: 'PROCESSING' })).toBe(true);
    expect(canManualReviewPayment({ ...eligible, localPostingStatus: 'POSTED' })).toBe(false);
    expect(canManualReviewPayment({ ...eligible, localPostingStatus: 'SUCCESS' })).toBe(false);
    expect(canManualReviewPayment({ ...eligible, paymentType: 'DOWN_PAYMENT' })).toBe(false);
    expect(canManualReviewPayment({ ...eligible, status: 'PROCESSING', finalFlag: 'N' })).toBe(false);
    expect(canManualReviewPayment({ ...eligible, finalFlag: 'N' })).toBe(false);
    expect(canManualReviewPayment({ ...eligible, manualReviewStatus: 'RESOLVED' })).toBe(false);
    expect(manualReviewStatusLabel('RESOLVED')).toContain('人工核对');
    expect(manualReviewStatusLabel('RESOLVED')).not.toMatch(/已入账|已核销/);
    expect(manualReviewStatusLabel(undefined)).toBe('未人工核对');
    expect(postingStatusLabel('POSTED')).toBe('已入账/已核销');
    expect(paymentOrderViewState({ ...eligible, manualReviewStatus: 'RESOLVED' })).toBe('success-unposted');
  });

  it('放款处理中、待核销、结果未知视图只按服务端字段匹配', () => {
    expect(matchesPaymentOrderView(makeOrder({ status: 'PROCESSING' }), 'PROCESSING')).toBe(true);
    expect(matchesPaymentOrderView(makeOrder({ status: 'UNKNOWN' }), 'UNKNOWN')).toBe(true);
    expect(matchesPaymentOrderView(makeOrder({ status: 'RECOVERING' }), 'UNKNOWN')).toBe(true);
    expect(matchesPaymentOrderView(makeOrder({ status: 'SUCCESS', finalFlag: 'Y', localPostingStatus: 'FAILED' }), 'UNPOSTED')).toBe(true);
    expect(matchesPaymentOrderView(makeOrder({ status: 'SUCCESS', finalFlag: 'Y', localPostingStatus: 'SUCCESS' }), 'UNPOSTED')).toBe(false);
    expect(matchesPaymentOrderView(makeOrder({ status: 'PROCESSING' }), 'UNKNOWN')).toBe(false);
    expect(matchesPaymentOrderView(makeOrder({ status: 'PROCESSING' }), 'ALL')).toBe(true);
  });

  it('差异类型与状态有中文可读标签', () => {
    expect(reconDiffTypeLabel('AMOUNT_MISMATCH')).toBe('金额不一致');
    expect(reconDiffTypeLabel('CURRENCY_MISMATCH')).toBe('币种不一致');
    expect(reconDiffStatusLabel('MANUAL_REQUIRED')).toBe('待人工核对');
    expect(formatDuration(3660)).toContain('1 小时');
  });
});

describe('对账差异恢复：金额/币种不一致禁止自动放行，双人复核', () => {
  it('金额或币种不一致显示禁止自动放行，不允许申请或批准恢复', () => {
    const amountDiff = makeDiff({ diffType: 'AMOUNT_MISMATCH', channelAmount: 999 });
    const currencyDiff = makeDiff({ diffType: 'CURRENCY_MISMATCH', channelCurrency: 'USD' });
    expect(isPaymentDiffMismatchBlocked(amountDiff)).toBe(true);
    expect(isPaymentDiffMismatchBlocked(currencyDiff)).toBe(true);
    expect(isPaymentDiffMismatchBlocked(makeDiff({ channelAmount: 1000.01 }))).toBe(true);
    expect(isPaymentDiffMismatchBlocked(makeDiff())).toBe(false);
    for (const diff of [amountDiff, currencyDiff]) {
      expect(canRequestPaymentRecovery(diff)).toBe(false);
      expect(canReviewPaymentRecovery({ ...diff, requestedBy: 'alice', recoveryRequestId: 'R1' }, 'bob')).toBe(false);
    }
  });

  it('仅证据完整且未申请的差异可申请恢复', () => {
    expect(canRequestPaymentRecovery(makeDiff())).toBe(true);
    expect(canRequestPaymentRecovery(makeDiff({ requestedBy: 'alice', recoveryRequestId: 'R1' }))).toBe(false);
    expect(canRequestPaymentRecovery(makeDiff({ ownership: 'UNKNOWN' }))).toBe(false);
    expect(canRequestPaymentRecovery(makeDiff({ channelStatus: 'FAILED' }))).toBe(false);
    expect(canRequestPaymentRecovery(makeDiff({ localStatus: 'FAILED' }))).toBe(false);
    expect(canRequestPaymentRecovery(makeDiff({ localMerchantId: 'OTHER' }))).toBe(false);
    expect(canRequestPaymentRecovery(makeDiff({ status: 'RESOLVED' }))).toBe(false);
  });

  it('恢复批准/拒绝必须由申请人与复核人不同的人员执行', () => {
    const requested = makeDiff({ requestedBy: 'alice', recoveryRequestId: 'R1', status: 'MANUAL_REQUIRED' });
    expect(canReviewPaymentRecovery(requested, 'alice')).toBe(false);
    expect(canReviewPaymentRecovery(requested, '')).toBe(false);
    expect(canReviewPaymentRecovery(requested, 'bob')).toBe(true);
    expect(canReviewPaymentRecovery({ ...requested, status: 'APPROVED' }, 'bob')).toBe(false);
    expect(canReviewPaymentRecovery({ ...requested, requestedBy: undefined }, 'bob')).toBe(false);
    expect(canResolvePaymentDiff(makeDiff({ status: 'MANUAL_REQUIRED' }))).toBe(true);
    expect(canResolvePaymentDiff(makeDiff({ status: 'REJECTED' }))).toBe(true);
    expect(canResolvePaymentDiff(makeDiff({ status: 'RESOLVED' }))).toBe(false);
  });

  it('同一动作重试复用 requestId，成功后清理再生成', () => {
    const ids = new IdempotentRequestIds();
    const first = ids.get('review:55:approve', 'pay-review');
    expect(first).toMatch(/^pay-review-/);
    expect(ids.get('review:55:approve', 'pay-review')).toBe(first);
    expect(ids.get('review:56:approve', 'pay-review')).not.toBe(first);
    expect(ids.get('review:55:reject', 'pay-review')).not.toBe(first);
    ids.clear('review:55:approve');
    expect(ids.get('review:55:approve', 'pay-review')).not.toBe(first);
    const second = ids.get('resolve:55', 'pay-resolve');
    ids.clear();
    expect(ids.get('resolve:55', 'pay-resolve')).not.toBe(second);
  });
});

describe('支付运营页面静态契约', () => {
  it('页面 SFC 可编译且包含所需权限指令', () => {
    const { descriptor, errors } = parse(pageSource, { filename: 'credit-payment-index.vue' });
    expect(errors).toEqual([]);
    expect(descriptor.scriptSetup?.lang).toBe('ts');
    expect(() => compileScript(descriptor, { id: 'credit-payment-index' })).not.toThrow();
    if (descriptor.template) {
      const result = compileTemplate({ source: descriptor.template.content, filename: 'credit-payment-index.vue', id: 'credit-payment-index' });
      expect(result.errors).toEqual([]);
    }
    for (const permission of [
      'credit:payment:order:list', 'credit:payment:order:query', 'credit:payment:order:recover',
      'credit:payment:order:instruction', 'credit:payment:order:retry-posting', 'credit:payment:recon:run',
      'credit:payment:recon:list', 'credit:payment:recon:recovery:request', 'credit:payment:recon:recovery:approve',
      'credit:payment:recon:review'
    ]) {
      expect(pageSource).toContain(permission);
    }
    expect(pageSource).toContain('v-hasPermi');
  });

  it('普通用户页面没有任何强制成功/强制放行按钮或处理函数', () => {
    const buttonTexts = [...pageSource.matchAll(/<el-button\b[^>]*>([\s\S]*?)<\/el-button>/g)].map(match => match[1].replace(/<[^>]+>/g, '').trim());
    expect(buttonTexts.length).toBeGreaterThan(10);
    for (const text of buttonTexts) {
      expect(text).not.toMatch(/强制|force|成功|success/i);
    }
    const handlers = [...pageSource.matchAll(/@click="([^"]+)"/g)].map(match => match[1]).join('\n');
    expect(handlers).not.toMatch(/force|forceSuccess|markSuccess|setSuccess/i);
    expect(pageSource).not.toMatch(/forceSuccess|force-success|强制成功/);
    expect(pageSource).toContain('金额或币种不一致：禁止自动放行');
    expect(pageSource).not.toMatch(/updatePaymentStatus|setPaymentStatus/);
  });

  it('支付运营支持按路由业务单号筛选并在本地联动失败时展示真实错误', () => {
    expect(pageSource).toContain('route.query.businessNo');
    expect(pageSource).toContain('本地联动仍未完成');
    expect(pageSource).toContain('updated?.postingError');
    expect(pageSource).toContain('查单确认渠道已成功，但本地入账仍未完成');
  });

  it('页面覆盖差异查看、幂等申请、双人复核、人工核对与审计动作', () => {
    for (const token of [
      'listPaymentOrder', 'listPaymentManualQueue', 'getPaymentOrderMonitoring', 'recoverPaymentOrder',
      'refreshPaymentOrderInstruction', 'retryPaymentOrderPosting', 'manualReviewPaymentOrder',
      'canManualReviewPayment', 'handleManualReview', 'manualReviewStatusLabel', '人工核对解除阻塞',
      'manualReviewedBy', 'manualReviewedTime', 'manualReviewReason', 'ElMessageBox.prompt',
      'reloadOrderDetailIfOpen', 'runPaymentRecon', 'listPaymentReconBatches',
      'listPaymentReconBatchDiffs', 'listPaymentReconDiffs', 'listPaymentReconActions', 'requestPaymentDiffRecovery',
      'reviewPaymentDiffRecovery', 'resolvePaymentDiff', 'IdempotentRequestIds', 'requestIds.get', 'requestIds.clear',
      'diffMismatchBlocked', 'isSelfReview', '审计动作', '人工核对结论', '金额或币种不一致'
    ]) {
      expect(pageSource).toContain(token);
    }
    const template = pageSource.split('<script setup')[0];
    expect(template).toContain('submitRecoveryRequest');
    expect(template).toContain('submitRecoveryReview');
    expect(template).toContain('submitResolve');
    expect(template).toContain('canManualReviewPayment');
    expect(template).toContain('handleManualReview');
    expect(template).toContain('manualReviewedBy');
    expect(template).toContain('manualReviewReason');
    expect(template).not.toContain('v-html');
  });

  it('动态路由基于支付查询权限注册', () => {
    const routerSource = readFileSync(routeFile, 'utf8');
    expect(routerSource).toContain("path: '/credit/payment'");
    expect(routerSource).toContain("import('@/views/credit/payment/index.vue')");
    expect(routerSource).toContain("permissions: ['credit:payment:order:list', 'credit:payment:recon:list']");
  });
});
