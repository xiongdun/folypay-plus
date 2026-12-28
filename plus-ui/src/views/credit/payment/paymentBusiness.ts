import type { CreditPaymentOrderVO, CreditPaymentReconDiffVO } from '@/api/credit/payment/types';
import { createRequestId } from '@/utils/crypto';

export const PAYMENT_TYPE_OPTIONS = [
  { value: 'DOWN_PAYMENT', label: '首付' },
  { value: 'DISBURSEMENT', label: '放款' },
  { value: 'REPAYMENT', label: '还款' }
];

export const PAYMENT_STATUS_OPTIONS = [
  { value: 'CREATED', label: '已创建' },
  { value: 'WAIT_PAY', label: '等待客户支付' },
  { value: 'PROCESSING', label: '渠道处理中' },
  { value: 'UNKNOWN', label: '结果未知' },
  { value: 'RECOVERING', label: '查单恢复中' },
  { value: 'SUCCESS', label: '渠道最终成功' },
  { value: 'FAILED', label: '渠道最终失败' },
  { value: 'EXPIRED', label: '支付指令过期' }
];

export const POSTING_STATUS_OPTIONS = [
  { value: 'PENDING', label: '待入账' },
  { value: 'PROCESSING', label: '入账处理中' },
  { value: 'FAILED', label: '入账失败' },
  { value: 'POSTED', label: '已入账/已核销' },
  { value: 'SUCCESS', label: '已入账/已核销' }
];

export const MANUAL_REVIEW_STATUS_OPTIONS = [
  { value: 'NONE', label: '未人工核对' },
  { value: 'RESOLVED', label: '已人工核对（未入账/未核销）' }
];

export const RECON_DIFF_STATUS_OPTIONS = [
  { value: 'OPEN', label: '待处理' },
  { value: 'MANUAL_REQUIRED', label: '待人工核对' },
  { value: 'APPROVED', label: '已批准待恢复' },
  { value: 'REJECTED', label: '已拒绝' },
  { value: 'RESOLVED', label: '人工已核对' },
  { value: 'AUTO_RECOVERED', label: '已自动恢复' },
  { value: 'AUTO_RECOVERING', label: '自动恢复中' }
];

function labelOf(options: Array<{ value: string; label: string }>, value?: string): string {
  if (!value) return '-';
  return options.find(item => item.value === value)?.label || value;
}

export const paymentTypeLabel = (value?: string) => labelOf(PAYMENT_TYPE_OPTIONS, value);
export const paymentStatusLabel = (value?: string) => labelOf(PAYMENT_STATUS_OPTIONS, value);
export const postingStatusLabel = (value?: string) => labelOf(POSTING_STATUS_OPTIONS, value);
export const manualReviewStatusLabel = (value?: string) => labelOf(MANUAL_REVIEW_STATUS_OPTIONS, value || 'NONE');
export const reconDiffStatusLabel = (value?: string) => labelOf(RECON_DIFF_STATUS_OPTIONS, value);

const DIFF_TYPE_LABELS: Record<string, string> = {
  STATUS_MISMATCH: '状态不一致',
  AMOUNT_MISMATCH: '金额不一致',
  CURRENCY_MISMATCH: '币种不一致',
  CHANNEL_MISSING: '渠道缺失',
  CHANNEL_ONLY: '仅渠道有记录',
  LOCAL_ONLY: '仅本地有记录',
  DUPLICATE_CHANNEL_TRADE: '渠道重复交易',
  OWNERSHIP_ANOMALY: '归属异常',
  UNCLASSIFIED: '未分类差异'
};

export const reconDiffTypeLabel = (value?: string) => (value ? DIFF_TYPE_LABELS[value] || value : '-');

export const ACTION_TYPE_LABELS: Record<string, string> = {
  REQUEST_RECOVERY: '申请恢复',
  APPROVE: '批准恢复',
  REJECT: '拒绝恢复',
  COMPARE: '记录人工核对结论'
};

export const actionTypeLabel = (value?: string) => (value ? ACTION_TYPE_LABELS[value] || value : '-');

export type PaymentOrderViewState = 'success' | 'success-unposted' | 'failed' | 'expired' | 'unknown' | 'processing' | 'waiting' | 'created';

/** 只读状态映射：只有渠道 SUCCESS + finalFlag=Y 才是最终成功，本地已入账单独展示。 */
export function isCreditPaymentChannelSuccess(order: Pick<CreditPaymentOrderVO, 'status' | 'finalFlag'>): boolean {
  return order.status === 'SUCCESS' && order.finalFlag === 'Y';
}

export function isCreditPaymentPosted(order: Pick<CreditPaymentOrderVO, 'status' | 'finalFlag' | 'localPostingStatus'>): boolean {
  return isCreditPaymentChannelSuccess(order) && ['POSTED', 'SUCCESS'].includes(order.localPostingStatus || '');
}

export function paymentOrderViewState(order: Pick<CreditPaymentOrderVO, 'status' | 'finalFlag' | 'localPostingStatus'>): PaymentOrderViewState {
  if (isCreditPaymentChannelSuccess(order)) return isCreditPaymentPosted(order) ? 'success' : 'success-unposted';
  if (order.status === 'FAILED') return 'failed';
  if (order.status === 'EXPIRED') return 'expired';
  if (order.status === 'UNKNOWN' || order.status === 'RECOVERING') return 'unknown';
  if (order.status === 'PROCESSING') return 'processing';
  if (order.status === 'WAIT_PAY') return 'waiting';
  return 'created';
}

export const PAYMENT_ORDER_VIEW_LABELS: Record<PaymentOrderViewState, string> = {
  success: '渠道成功且已入账',
  'success-unposted': '渠道成功待核销',
  failed: '渠道失败',
  expired: '已过期',
  unknown: '结果未知',
  processing: '放款/支付处理中',
  waiting: '等待客户支付',
  created: '已创建'
};

export const paymentOrderViewLabel = (state: PaymentOrderViewState) => PAYMENT_ORDER_VIEW_LABELS[state];

/** 与后端人工核对前置条件一致：仅还款、渠道最终成功、本地入账未完成且尚未人工核对。 */
export function canManualReviewPayment(
  order: Pick<CreditPaymentOrderVO, 'paymentType' | 'status' | 'finalFlag' | 'localPostingStatus' | 'manualReviewStatus'>
): boolean {
  if (order.paymentType !== 'REPAYMENT') return false;
  if (!isCreditPaymentChannelSuccess(order)) return false;
  if (!['PENDING', 'PROCESSING', 'FAILED'].includes(order.localPostingStatus || '')) return false;
  return order.manualReviewStatus !== 'RESOLVED';
}

export type PaymentOrderQuickView = 'ALL' | 'PROCESSING' | 'UNPOSTED' | 'UNKNOWN';

export function matchesPaymentOrderView(order: Pick<CreditPaymentOrderVO, 'status' | 'finalFlag' | 'localPostingStatus'>, view: PaymentOrderQuickView): boolean {
  if (view === 'ALL') return true;
  if (view === 'UNPOSTED') return ['PENDING', 'PROCESSING', 'FAILED'].includes(order.localPostingStatus || '');
  if (view === 'UNKNOWN') return ['UNKNOWN', 'RECOVERING'].includes(order.status || '');
  return ['CREATED', 'WAIT_PAY', 'PROCESSING'].includes(order.status || '') || paymentOrderViewState(order) === 'processing';
}

function amountChanged(local?: number, channel?: number): boolean {
  if (local === undefined || local === null || channel === undefined || channel === null) return false;
  return Number(local) !== Number(channel);
}

function currencyChanged(local?: string, channel?: string): boolean {
  return !!local && local !== channel;
}

/** 金额或币种不一致禁止自动放行，只能记录人工核对结论。 */
export function isPaymentDiffMismatchBlocked(diff: Pick<CreditPaymentReconDiffVO, 'diffType' | 'localAmount' | 'channelAmount' | 'localCurrency' | 'channelCurrency'>): boolean {
  if (diff.diffType === 'AMOUNT_MISMATCH' || diff.diffType === 'CURRENCY_MISMATCH') return true;
  return amountChanged(diff.localAmount, diff.channelAmount) || currencyChanged(diff.localCurrency, diff.channelCurrency);
}

function recoveryEvidenceEligible(diff: CreditPaymentReconDiffVO): boolean {
  if (diff.diffType !== 'STATUS_MISMATCH' || diff.ownership !== 'NEW') return false;
  if (isPaymentDiffMismatchBlocked(diff)) return false;
  if (String(diff.channelStatus || '').toUpperCase() !== 'SUCCESS') return false;
  if (diff.localAmount === undefined || diff.localAmount === null || diff.channelAmount === undefined || diff.channelAmount === null) return false;
  if (Number(diff.localAmount) !== Number(diff.channelAmount)) return false;
  if (diff.localCurrency && diff.localCurrency !== diff.channelCurrency) return false;
  if ((diff.localMerchantId || '') !== (diff.channelMerchantId || '')) return false;
  if (!['CREATED', 'WAIT_PAY', 'PROCESSING', 'UNKNOWN', 'RECOVERING', 'SUCCESS'].includes(diff.localStatus || '')) return false;
  return true;
}

/** 对应后端 manualRecoverable：仅渠道成功、本地未入账、归属金额币种商户一致的差异可申请恢复。 */
export function canRequestPaymentRecovery(diff: CreditPaymentReconDiffVO): boolean {
  if (diff.requestedBy) return false;
  return recoveryEvidenceEligible(diff) && ['MANUAL_REQUIRED', 'OPEN', 'REJECTED'].includes(diff.status || '');
}

/** 恢复申请人与复核人必须不同；前端提前禁用自审，后端仍会强制校验。 */
export function canReviewPaymentRecovery(diff: CreditPaymentReconDiffVO, currentOperator?: string): boolean {
  if (!diff.requestedBy || !diff.recoveryRequestId || diff.status !== 'MANUAL_REQUIRED') return false;
  if (!currentOperator) return false;
  if (diff.requestedBy === currentOperator) return false;
  return recoveryEvidenceEligible(diff);
}

export function canResolvePaymentDiff(diff: CreditPaymentReconDiffVO): boolean {
  return ['MANUAL_REQUIRED', 'OPEN', 'REJECTED'].includes(diff.status || '');
}

export function formatDuration(seconds?: number): string {
  if (seconds === undefined || seconds === null || !Number.isFinite(Number(seconds))) return '-';
  const total = Math.max(0, Math.floor(Number(seconds)));
  const hours = Math.floor(total / 3600);
  const minutes = Math.floor((total % 3600) / 60);
  const rest = total % 60;
  if (hours > 0) return `${hours} 小时 ${minutes} 分钟`;
  if (minutes > 0) return `${minutes} 分钟 ${rest} 秒`;
  return `${rest} 秒`;
}

/** 同一业务动作重试复用 requestId；成功后显式清理，下一次动作再生成新值。 */
export class IdempotentRequestIds {
  private readonly ids = new Map<string, string>();

  get(scope: string, prefix = 'payment'): string {
    const existing = this.ids.get(scope);
    if (existing) return existing;
    const value = createRequestId(prefix);
    this.ids.set(scope, value);
    return value;
  }

  clear(scope?: string): void {
    if (scope === undefined) this.ids.clear();
    else this.ids.delete(scope);
  }
}
