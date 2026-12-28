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
  source?: string | null;
  orderStatus?: string | null;
  downPaymentStatus?: string | null;
}

/** 放款成功进入还款及结清后，客户直接进入借据与还款页 */
const PURCHASE_REPAYMENT_STATUSES = new Set(['REPAYING', 'COMPLETED']);
/** 首付完成但仍在放款或后续失败/取消阶段时，在流程详情页继续查看和操作 */
const PURCHASE_FLOW_STATUSES = new Set(['DISBURSING', 'LOAN_REJECTED', 'CANCELLED', 'CREDIT_REJECTED']);

export type InstallmentEntryDestination = 'credit' | 'process' | 'repayment' | 'journey';

/**
 * 根据订单真实阶段确定列表入口目标，列表提示与跳转共用同一分流结果，
 * 避免展示提示和实际去向不一致。
 */
export function installmentEntryDestination(item: InstallmentEntryContext): InstallmentEntryDestination {
  if (item.source === 'STORE_ASSISTED' && !item.processNo) {
    return PURCHASE_REPAYMENT_STATUSES.has(item.orderStatus || '') ? 'repayment' : 'credit';
  }
  if (!item.processNo) return 'journey';
  if (PURCHASE_REPAYMENT_STATUSES.has(item.orderStatus || '')) return 'repayment';
  if (item.downPaymentStatus === 'SUCCESS' || PURCHASE_FLOW_STATUSES.has(item.orderStatus || '')) return 'process';
  return 'credit';
}

export function installmentEntryHintKey(item: InstallmentEntryContext): string {
  return `shop.installment.listHint.${installmentEntryDestination(item)}`;
}

/**
 * H5 分期入口分流:普通商城订单进入旧旅程;
 * 流程订单授信或首付未完成时进入版本化授信页,放款阶段进入销售流程详情页,
 * 还款中或已完成进入借据与还款页。
 */
export function installmentEntryTarget(item: InstallmentEntryContext): RouteLocationRaw {
  const destination = installmentEntryDestination(item);
  if (destination === 'repayment' || destination === 'journey') {
    return { name: 'ShopInstallmentEntry', params: { orderNo: item.mallOrderNo } };
  }
  if (destination === 'process') {
    return { name: 'ShopPurchaseProcess', params: { processNo: item.processNo } };
  }
  if (item.source === 'STORE_ASSISTED' && !item.processNo) {
    return { name: 'ShopPurchaseCreditAssisted', params: { orderNo: item.mallOrderNo } };
  }
  return { name: 'ShopPurchaseCredit', params: { processNo: item.processNo, orderNo: item.mallOrderNo } };
}

const PURCHASE_REPAYMENT_STEPS = new Set<InstallmentStep>(['REPAYMENT', 'COMPLETED']);

/**
 * 旧旅程收到版本化流程订单时的重定向目标:
 * 放款前继续回到流程/授信页;已进入还款或结清时留在当前借据与还款页,防止自动回跳形成循环。
 */
export function purchaseFlowTargetOf(journey?: InstallmentJourney): RouteLocationRaw | null {
  if (!journey) return null;
  const assisted = journey.source === 'STORE_ASSISTED' && !journey.processNo;
  if (!journey.processNo && !assisted) return null;
  if (PURCHASE_REPAYMENT_STEPS.has(journey.currentStep)) return null;
  if (assisted) {
    if (PURCHASE_REPAYMENT_STATUSES.has(journey.orderStatus || '')) return null;
    return { name: 'ShopPurchaseCreditAssisted', params: { orderNo: journey.mallOrderNo } };
  }
  if (installmentEntryDestination(journey) === 'repayment') {
    return { name: 'ShopPurchaseProcess', params: { processNo: journey.processNo } };
  }
  return installmentEntryTarget(journey);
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
