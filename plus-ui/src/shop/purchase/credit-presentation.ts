import type { InstallmentPlan, RepaymentScheduleItem } from '@/shop/installment/types';
import { isPlanAmountConsistent } from '@/shop/installment/presentation';
import type { CreditGrantState, CreditPlan, CreditRepaymentItem } from './types';

export type CreditResultKind =
  | 'PROCESSING'
  | 'MANUAL'
  | 'SUPPLEMENT'
  | 'REJECTED'
  | 'TECHNICAL_FAILURE'
  | 'BLOCKED'
  | 'OFFER_UNAVAILABLE'
  | 'UNKNOWN';

export type CreditOfferUnavailableReason = 'EXPIRED' | 'REPLACED' | 'CANCELLED' | 'UNAVAILABLE';

function numeric(value: unknown): number {
  const parsed = Number(value);
  return Number.isFinite(parsed) ? parsed : 0;
}

function optionalNumeric(value: unknown): number | undefined {
  if (value === undefined || value === null || value === '') return undefined;
  const parsed = Number(value);
  return Number.isFinite(parsed) ? parsed : undefined;
}

/** 兼容后端空格分隔的 LocalDateTime，避免移动端 Safari 解析失败。 */
export function normalizeCreditDateTime(value?: string | null): string {
  if (!value) return '';
  return /^\d{4}-\d{2}-\d{2} \d{2}:\d{2}/.test(value) ? value.replace(' ', 'T') : value;
}

function mapScheduleItem(item: CreditRepaymentItem): RepaymentScheduleItem {
  return {
    period: numeric(item.period),
    dueDate: normalizeCreditDateTime(item.dueDate),
    principal: numeric(item.principal),
    interest: numeric(item.interest),
    fee: numeric(item.fee),
    tax: numeric(item.tax),
    overdueFee: optionalNumeric(item.overdueFee),
    paidPrincipal: optionalNumeric(item.paidPrincipal),
    paidInterest: optionalNumeric(item.paidInterest),
    paidFee: optionalNumeric(item.paidFee),
    paidTax: optionalNumeric(item.paidTax),
    remainAmount: numeric(item.remainAmount),
    bizStatus: item.bizStatus || '',
    settleDate: normalizeCreditDateTime(item.settleDate)
  };
}

/** 将后端方案报文转换为现有 PlanDetails 可直接渲染的数字结构。 */
export function normalizeCreditPlan(raw?: CreditPlan | null): InstallmentPlan | null {
  if (!raw || raw.amount === undefined || raw.amount === null || raw.term === undefined || raw.term === null) {
    return null;
  }
  return {
    planId: raw.planId || '',
    planVersion: numeric(raw.planVersion),
    status: raw.status || 'AVAILABLE',
    amount: numeric(raw.amount),
    term: numeric(raw.term),
    interestRate: numeric(raw.interestRate),
    feeAmount: numeric(raw.feeAmount),
    taxAmount: numeric(raw.taxAmount),
    totalAmount: numeric(raw.totalAmount),
    currency: raw.currency || 'MXN',
    expireTime: normalizeCreditDateTime(raw.expireTime),
    repaymentPreview: Array.isArray(raw.repaymentPreview) ? raw.repaymentPreview.map(mapScheduleItem) : []
  };
}

export function isCreditOfferExpired(plan?: InstallmentPlan | null, now = Date.now()): boolean {
  if (!plan) return true;
  if (plan.status.toUpperCase() === 'EXPIRED') return true;
  if (!plan.expireTime) return true;
  const expireTime = new Date(plan.expireTime).getTime();
  return !Number.isFinite(expireTime) || expireTime <= now;
}

export function canConfirmCreditOffer(
  state?: CreditGrantState | null,
  plan?: InstallmentPlan | null,
  now = Date.now()
): boolean {
  return !!state?.offerId && !!plan && plan.status === 'AVAILABLE'
    && !isCreditOfferExpired(plan, now) && isPlanAmountConsistent(plan);
}

export function creditResultKind(state?: CreditGrantState | null): CreditResultKind {
  if (!state) return 'PROCESSING';
  const risk = (state.riskResult || state.riskStatus || '').toUpperCase();
  const process = (state.riskProcessStatus || '').toUpperCase();
  const version = (state.latestVersionStatus || '').toUpperCase();
  const review = (state.reviewStatus || '').toUpperCase();
  const offer = (state.offerStatus || state.plan?.status || '').toUpperCase();
  if (state.nextStep === 'REJECTED' || version === 'REJECTED' || (risk === 'REJECT' && state.riskFinal)) {
    return 'REJECTED';
  }
  if (version === 'BLOCKED') return 'BLOCKED';
  if (state.nextStep === 'OFFER_UNAVAILABLE' || ['EXPIRED', 'REPLACED', 'CANCELLED'].includes(offer)) {
    return 'OFFER_UNAVAILABLE';
  }
  if (risk === 'SUPPLEMENT' || review === 'WAITING_SUPPLEMENT') return 'SUPPLEMENT';
  if (risk === 'MANUAL' || ['PENDING', 'CLAIMED', 'IN_REVIEW', 'PENDING_SECOND_REVIEW'].includes(review)) {
    return 'MANUAL';
  }
  if (risk === 'FAIL' || process === 'FAIL') return 'TECHNICAL_FAILURE';
  return 'PROCESSING';
}

export function creditOfferUnavailableReason(
  state?: CreditGrantState | null,
  plan?: InstallmentPlan | null,
  now = Date.now()
): CreditOfferUnavailableReason {
  const status = (state?.offerStatus || state?.plan?.status || '').toUpperCase();
  if (status === 'EXPIRED') return 'EXPIRED';
  if (status === 'REPLACED') return 'REPLACED';
  if (status === 'CANCELLED') return 'CANCELLED';
  if (isCreditOfferExpired(plan, now)) return 'EXPIRED';
  return 'UNAVAILABLE';
}

export function creditSupplementItemKey(itemCode: string): string {
  const normalized = itemCode.trim().toUpperCase().replace(/_(DOCUMENT|SUPPLEMENT)$/, '');
  const key = ['INCOME', 'IDENTITY', 'ADDRESS', 'EMPLOYMENT', 'OTHER'].includes(normalized)
    ? normalized.toLowerCase() : 'other';
  return `shop.purchase.credit.result.supplement.supplementItems.${key}`;
}
