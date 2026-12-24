import type { RouteLocationRaw } from 'vue-router';
import type { InstallmentJourney, InstallmentStep, RiskDecision, VerificationStatus } from './types';

const RISK_TERMINAL = new Set<RiskDecision>(['PASS', 'REJECT', 'MANUAL', 'SUPPLEMENT', 'TECHNICAL_FAILURE']);
const VERIFICATION_FINAL = new Set<VerificationStatus>(['PASS', 'REJECT', 'TECHNICAL_FAILURE', 'EXPIRED']);

export function shouldApplyProjection(current: InstallmentJourney | undefined, incoming: InstallmentJourney): boolean {
  if (!incoming.mallOrderNo) return false;
  if (!current) return true;
  if (current.mallOrderNo !== incoming.mallOrderNo) return false;
  return incoming.version >= current.version;
}

export function riskDecisionOf(journey?: InstallmentJourney): RiskDecision {
  if (!journey) return 'PROCESSING';
  if (journey.currentStep === 'SUPPLEMENT') return 'SUPPLEMENT';
  if (journey.currentStep === 'REJECTED') return 'REJECT';
  const status = journey.riskStatus.toUpperCase();
  if (status.includes('SUPPLEMENT') || status.includes('ADDITIONAL')) return 'SUPPLEMENT';
  if (status.includes('TECHNICAL') || status === 'FAILED' || status === 'ERROR') return 'TECHNICAL_FAILURE';
  if (status.includes('MANUAL') || status.includes('REVIEW')) return 'MANUAL';
  if (status.includes('REJECT') || status === 'DENIED') return 'REJECT';
  if (status === 'PASS' || status === 'APPROVED' || status === 'PASSED') return 'PASS';
  return 'PROCESSING';
}

export function isJourneyPolling(journey: InstallmentJourney): boolean {
  if (journey.currentStep === 'SUBMITTING' || journey.currentStep === 'DISBURSEMENT') return true;
  if (journey.currentStep === 'RISK') return riskDecisionOf(journey) === 'PROCESSING';
  if (journey.currentStep === 'IDENTITY') return journey.verifications.some(item => item.status === 'PROCESSING');
  if (journey.currentStep === 'CONTRACT') return ['SIGNING', 'PROCESSING'].includes(journey.contractStatus || '');
  return false;
}

export function hasFinalVerificationResult(status: VerificationStatus): boolean {
  return VERIFICATION_FINAL.has(status);
}

export function hasFinalRiskResult(decision?: RiskDecision): boolean {
  return !!decision && RISK_TERMINAL.has(decision);
}

export function routeStepOf(step: InstallmentStep): string {
  if (step === 'DRAFT' || step === 'SUBMITTING') return 'draft';
  if (step === 'IDENTITY') return 'identity';
  if (step === 'RISK' || step === 'SUPPLEMENT' || step === 'REJECTED') return 'risk';
  if (step === 'PLAN') return 'plan';
  if (step === 'CONTRACT') return 'contract';
  if (step === 'DOWN_PAYMENT') return 'progress';
  if (step === 'UNKNOWN') return 'unknown';
  return 'progress';
}

export function canonicalInstallmentPath(orderNo: string, step: InstallmentStep): string {
  return `/shop/installment/${encodeURIComponent(orderNo)}/${routeStepOf(step)}`;
}

export interface InstallmentEntryContext {
  mallOrderNo: string;
  processNo?: string | null;
  orderStatus?: string | null;
  downPaymentStatus?: string | null;
}

/** 流程订单首付完成或进入交付及终态后，在流程详情页继续查看和操作 */
const PURCHASE_POST_CREDIT_STATUSES = new Set(['COMPLETED', 'DISBURSING', 'REPAYING', 'LOAN_REJECTED', 'CANCELLED', 'CREDIT_REJECTED']);

/**
 * H5 分期入口分流:普通商城订单进入旧旅程;
 * 流程订单授信或首付未完成时进入版本化授信页,首付完成或后续状态进入销售流程详情页。
 */
export function installmentEntryTarget(item: InstallmentEntryContext): RouteLocationRaw {
  if (!item.processNo) {
    return { name: 'ShopInstallmentEntry', params: { orderNo: item.mallOrderNo } };
  }
  if (item.downPaymentStatus === 'SUCCESS' || PURCHASE_POST_CREDIT_STATUSES.has(item.orderStatus || '')) {
    return { name: 'ShopPurchaseProcess', params: { processNo: item.processNo } };
  }
  return { name: 'ShopPurchaseCredit', params: { processNo: item.processNo, orderNo: item.mallOrderNo } };
}

export function safeShopRedirect(candidate: unknown, fallback = '/shop'): string {
  if (typeof candidate !== 'string' || !candidate) return fallback;
  let decoded = candidate;
  try {
    decoded = decodeURIComponent(candidate);
  } catch {
    return fallback;
  }
  if (!decoded.startsWith('/shop/') && decoded !== '/shop') return fallback;
  if (decoded.startsWith('//') || decoded.includes('\\') || /[\r\n]/.test(decoded)) return fallback;
  const path = decoded.split(/[?#]/, 1)[0];
  if (!path.startsWith('/shop/') && path !== '/shop') return fallback;
  // 一次性 code、支付/签约回跳参数和令牌不得随登录 redirect 继续传播。
  return path;
}

export function canEditApplication(journey?: InstallmentJourney): boolean {
  return !!journey && journey.currentStep === 'DRAFT' && journey.allowedActions.includes('SUBMIT_PROFILE') && !['SIGNED', 'COMPLETED', 'RESCINDED'].includes(journey.contractStatus || '');
}
