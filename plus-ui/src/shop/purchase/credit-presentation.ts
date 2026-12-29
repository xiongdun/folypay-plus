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

export type CreditPageStage = 'WAIT' | 'FORM' | 'IDENTITY' | 'CONFIRM' | 'SIGN' | 'PAY' | 'DELIVERY' | 'RESULT';

type CreditPageState = Pick<CreditGrantState, 'nextStep' | 'latestVersionStatus' | 'latestVersion' | 'profileSaved'>;

/** 核身通过但版本仍为草稿时，服务端以 SUBMIT 表示等待客户确认正式提交。 */
export function isCreditIdentityConfirmation(state?: CreditPageState | null): boolean {
  return !!state?.latestVersion
    && (state.latestVersionStatus || '').toUpperCase() === 'DRAFT'
    && (state.nextStep || '').toUpperCase() === 'SUBMIT';
}

/** 页面主阶段只由服务端申请状态推导，避免刷新时把待确认草稿带回资料表单。 */
export function creditPageStage(state?: CreditPageState | null): CreditPageStage {
  if (!state) return 'WAIT';
  const nextStep = (state.nextStep || '').toUpperCase();
  if (nextStep === 'FILL_DRAFT' || state.profileSaved === false) return 'FORM';
  if (!state.latestVersion) return 'WAIT';
  const versionStatus = (state.latestVersionStatus || '').toUpperCase();
  if (versionStatus === 'DRAFT') {
    if (nextStep === 'IDENTITY' || nextStep === 'SUBMIT') return 'IDENTITY';
    return 'FORM';
  }
  if (nextStep === 'CONFIRM') return 'CONFIRM';
  if (nextStep === 'SIGN') return 'SIGN';
  if (nextStep === 'DOWN_PAYMENT') return 'PAY';
  if (nextStep === 'DELIVERY') return 'DELIVERY';
  if (nextStep === 'IDENTITY') return 'IDENTITY';
  return 'RESULT';
}

function numeric(value: unknown): number {
  const parsed = Number(value);
  return Number.isFinite(parsed) ? parsed : 0;
}

function optionalNumeric(value: unknown): number | undefined {
  if (value === undefined || value === null || value === '') return undefined;
  const parsed = Number(value);
  return Number.isFinite(parsed) ? parsed : undefined;
}

export const CREDIT_TERM_TIERS = [3, 6, 9, 12, 24, 36] as const;

/** 客户只能选择固定期数档位；服务端核准范围之外或非档位期数不展示。 */
export function creditTermOptions(minTerm: number, maxTerm: number): number[] {
  const start = Math.max(1, Math.ceil(minTerm));
  const end = Math.floor(maxTerm);
  if (!Number.isFinite(start) || !Number.isFinite(end) || end < start) return [];
  return CREDIT_TERM_TIERS.filter(term => term >= start && term <= end);
}

/** 优先沿用当前方案期数，其次选择最接近的合法档位。 */
export function preferredCreditTerm(term: number, options: readonly number[], fallback = 12): number {
  const target = Number.isFinite(term) ? term : fallback;
  if (options.includes(target)) return target;
  if (!options.length) return target;
  return options.reduce((best, candidate) =>
    Math.abs(candidate - target) < Math.abs(best - target) ? candidate : best);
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
    expireTime: normalizeCreditDateTime(raw.expireAt || raw.expireTime),
    repaymentPreview: Array.isArray(raw.repaymentPreview) ? raw.repaymentPreview.map(mapScheduleItem) : []
  };
}

export function isCreditOfferExpired(plan?: InstallmentPlan | null): boolean {
  if (!plan) return true;
  return plan.status.toUpperCase() === 'EXPIRED';
}

export function canConfirmCreditOffer(
  state?: CreditGrantState | null,
  plan?: InstallmentPlan | null
): boolean {
  const serverAllowed = state?.canConfirm
    ?? (state?.nextStep === 'CONFIRM' && state?.offerStatus === 'ACTIVE');
  if (state?.planSelectionRequired === true) return false;
  return !!state?.offerId && !!plan && plan.status === 'AVAILABLE'
    && serverAllowed && isPlanAmountConsistent(plan);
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
  plan?: InstallmentPlan | null
): CreditOfferUnavailableReason {
  const status = (state?.offerStatus || state?.plan?.status || '').toUpperCase();
  if (status === 'EXPIRED') return 'EXPIRED';
  if (status === 'REPLACED') return 'REPLACED';
  if (status === 'CANCELLED') return 'CANCELLED';
  if (isCreditOfferExpired(plan)) return 'EXPIRED';
  return 'UNAVAILABLE';
}

export function creditSupplementItemKey(itemCode: string): string {
  const normalized = itemCode.trim().toUpperCase().replace(/_(DOCUMENT|SUPPLEMENT)$/, '');
  const key = ['INCOME', 'IDENTITY', 'ADDRESS', 'EMPLOYMENT', 'OTHER'].includes(normalized)
    ? normalized.toLowerCase() : 'other';
  return `shop.purchase.credit.result.supplement.supplementItems.${key}`;
}
