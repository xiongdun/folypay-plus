import type { InstallmentJourney, InstallmentPlan, InstallmentRepayPlan, InstallmentVerification, VerificationStatus } from './types';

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
