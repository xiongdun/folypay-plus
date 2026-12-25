import type { InstallmentJourney, InstallmentPayment, InstallmentPlan, InstallmentRepayPlan, InstallmentVerification, RepaymentScheduleItem, VerificationStatus } from './types';

export function isVerificationSuccess(item?: InstallmentVerification): boolean {
  return item?.status === 'PASS' && item.validFlag !== 'N' && item.validFlag !== 'false';
}

export function canStartVerification(status?: VerificationStatus): boolean {
  return !status || ['REJECT', 'TECHNICAL_FAILURE', 'EXPIRED'].includes(status);
}

export function verificationMessageKey(status?: VerificationStatus): string {
  const keys: Record<VerificationStatus, string> = {
    PROCESSING: 'processing',
    PENDING_REVIEW: 'pendingReview',
    PASS: 'pass',
    REJECT: 'reject',
    TECHNICAL_FAILURE: 'technicalFailure',
    EXPIRED: 'expired'
  };
  return status ? keys[status] : 'notStarted';
}

export function formatAnnualInterestRate(rate: number): number {
  return Number((rate * 100).toFixed(2));
}

export function planInterestAmount(plan: InstallmentPlan): number {
  return plan.repaymentPreview.reduce((sum, item) => sum + item.interest, 0);
}

export function planInstallmentAmount(plan: InstallmentPlan): number {
  return plan.repaymentPreview[0]?.remainAmount ?? 0;
}

export function isPlanAmountConsistent(plan: InstallmentPlan): boolean {
  const expected = plan.amount + planInterestAmount(plan) + plan.feeAmount + plan.taxAmount;
  return plan.repaymentPreview.length > 0 && [expected, plan.totalAmount, plan.amount, plan.feeAmount, plan.taxAmount].every(Number.isFinite)
    && Math.abs(expected - plan.totalAmount) < 0.02;
}

export function canShowRepayment(journey?: InstallmentJourney, plan?: InstallmentRepayPlan): boolean {
  return !!journey && ['REPAYMENT', 'COMPLETED'].includes(journey.currentStep) && journey.orderStatus !== 'DISBURSING'
    && !['NOT_DISBURSED', 'DISBURSING'].includes(plan?.loanStatus || '');
}

export function isPaymentConfirmed(journey?: InstallmentJourney): boolean {
  if (!journey || journey.currentStep === 'DISBURSEMENT' || journey.orderStatus === 'DISBURSING') return false;
  return ['REPAYING', 'COMPLETED'].includes(journey.orderStatus) || journey.currentStep === 'COMPLETED';
}

export type PaymentViewState = 'none' | 'pending' | 'unconfirmed' | 'stale' | 'success' | 'failed' | 'expired';

/** 只有服务端渠道最终成功（SUCCESS 且 finalFlag=Y）才能展示最终成功。 */
export function isPaymentFinalSuccess(payment?: Pick<InstallmentPayment, 'status' | 'finalFlag'>): boolean {
  return payment?.status === 'SUCCESS' && payment?.finalFlag === 'Y';
}

/** 渠道最终成功但本地入账尚未完成，需要按原支付单重试本地联动。 */
export function needsPaymentPostingRetry(payment?: Pick<InstallmentPayment, 'status' | 'finalFlag' | 'localPostingStatus'>): boolean {
  return isPaymentFinalSuccess(payment) && !!payment?.localPostingStatus
    && !['POSTED', 'SUCCESS'].includes(payment.localPostingStatus);
}

/** 还款支付是否阻塞提前还款；人工核对仅解除渠道最终成功且已入账未完成支付的阻塞。 */
export function isRepaymentPaymentBlocking(
  payment?: Pick<InstallmentPayment, 'status' | 'finalFlag' | 'localPostingStatus' | 'validUntil' | 'manualReviewStatus'>,
  now = Date.now()
): boolean {
  if (!payment || payment.status === 'FAILED' || isPaymentExpired(payment, now)) return false;
  if (isPaymentFinalSuccess(payment)) {
    if (payment.manualReviewStatus === 'RESOLVED') return false;
    return needsPaymentPostingRetry(payment);
  }
  return true;
}

/** 只对真实中间态轮询；CREATED、终态与未确认成功都不自动轮询。 */
export function isPaymentPolling(status?: string): boolean {
  return ['WAIT_PAY', 'PROCESSING', 'UNKNOWN', 'RECOVERING'].includes(status || '');
}

export function isPaymentExpired(payment?: Pick<InstallmentPayment, 'status' | 'finalFlag' | 'validUntil'>, now = Date.now()): boolean {
  if (!payment) return false;
  if (payment.status === 'EXPIRED') return true;
  if (isPaymentFinalSuccess(payment) || payment.status === 'FAILED') return false;
  if (!payment.validUntil) return false;
  const time = new Date(payment.validUntil).getTime();
  return Number.isFinite(time) && time <= now;
}

export function paymentViewState(
  payment?: Pick<InstallmentPayment, 'status' | 'finalFlag' | 'validUntil'>,
  options: { stale?: boolean; now?: number } = {}
): PaymentViewState {
  if (!payment) return 'none';
  if (options.stale) {
    const state = paymentViewState(payment, { now: options.now });
    return state === 'success' || state === 'unconfirmed' ? 'stale' : state;
  }
  if (isPaymentFinalSuccess(payment)) return 'success';
  if (payment.status === 'FAILED') return 'failed';
  if (payment.status === 'EXPIRED' || isPaymentExpired(payment, options.now)) return 'expired';
  if (payment.status === 'SUCCESS') return 'unconfirmed';
  return 'pending';
}

/** 可按原交易查单恢复的状态；已过期或最终成功/失败不再触发恢复。 */
export function isPaymentRecoverable(payment?: InstallmentPayment, now = Date.now()): boolean {
  if (!payment || isPaymentExpired(payment, now)) return false;
  return ['CREATED', 'WAIT_PAY', 'PROCESSING', 'UNKNOWN', 'RECOVERING'].includes(payment.status)
    || (payment.status === 'SUCCESS' && payment.finalFlag !== 'Y');
}

export function isPaymentPostingComplete(payment?: InstallmentPayment): boolean {
  return isPaymentFinalSuccess(payment) && ['POSTED', 'SUCCESS'].includes(payment?.localPostingStatus || '');
}

/** 期次是否仍可还款只读取服务端还款计划，不用渠道支付结果推断。 */
export function isPeriodPayable(item?: Pick<RepaymentScheduleItem, 'remainAmount' | 'bizStatus'>): boolean {
  if (!item || !Number.isFinite(Number(item.remainAmount)) || Number(item.remainAmount) <= 0) return false;
  return !['SETTLED', 'PAID', 'CLEARED', 'CANCELLED'].includes((item.bizStatus || '').toUpperCase());
}

/** 提前结清展示金额只汇总服务端计划中仍可还的期次。 */
export function payableOutstanding(schedules?: Pick<RepaymentScheduleItem, 'remainAmount' | 'bizStatus'>[]): number {
  if (!schedules?.length) return 0;
  const total = schedules
    .filter(item => isPeriodPayable(item))
    .reduce((sum, item) => sum + Number(item.remainAmount), 0);
  return Math.round(total * 100) / 100;
}

/** 合同与借据只打开 HTTPS 或当前站点相对地址，拒绝脚本和凭据 URL。 */
export function safeControlledUrl(value?: string): string {
  if (!value || /[\r\n]/.test(value)) return '';
  try {
    const base = typeof window === 'undefined' ? 'https://localhost' : window.location.origin;
    const url = new URL(value, base);
    if (url.username || url.password) return '';
    if (url.protocol === 'https:') return url.href;
    if (url.protocol === 'http:' && url.origin === base) return url.href;
    return '';
  } catch {
    return '';
  }
}

/** 托管身份供应商地址只允许HTTPS、无内嵌凭据且主机精确命中环境白名单。 */
export function safeIdentityActionUrl(value?: string, allowedHosts?: string[]): string {
  if (!value || /[\r\n]/.test(value)) return '';
  const configured = allowedHosts ?? (import.meta.env.VITE_APP_SHOP_IDENTITY_PROVIDER_HOSTS as string | undefined || '')
    .split(',').map(host => host.trim().toLowerCase()).filter(Boolean);
  if (!configured.length) return '';
  try {
    const url = new URL(value);
    if (url.protocol !== 'https:' || url.username || url.password) return '';
    if (!configured.includes(url.hostname.toLowerCase())) return '';
    return url.href;
  } catch {
    return '';
  }
}
