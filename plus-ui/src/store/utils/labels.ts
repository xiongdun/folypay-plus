export type StoreLabelGroup = 'status' | 'step' | 'payType' | 'missing' | 'blocker' | 'deliveryStatus' | 'collectionStatus' | 'channel';

export const STORE_STATUS_CODES = [
  'PENDING_CREDIT',
  'CREDIT_APPROVED',
  'DISBURSING',
  'REPAYING',
  'LOAN_REJECTED',
  'CREDIT_REJECTED',
  'CANCELLED',
  'UNPAID',
  'COMPLETED',
  'UNKNOWN'
] as const;

export const STORE_STEP_CODES = [
  'CREATED',
  'PENDING_PAYMENT',
  'READY',
  'COLLECTION_PENDING',
  'PAID',
  'DELIVERY',
  'DELIVERY_PENDING',
  'DELIVERY_CONFIRMED',
  'DISBURSEMENT',
  'REPAYMENT',
  'COMPLETED',
  'EXCEPTION',
  'REJECTED',
  'CANCELLED',
  'UNKNOWN'
] as const;

export const STORE_PAY_TYPE_CODES = ['FULL', 'INSTALLMENT', 'CASH_ON_PICKUP'] as const;

export const STORE_MISSING_CODES = [
  'VIN',
  'STAMP',
  'FRONT',
  'REAR',
  'LEFT',
  'RIGHT',
  'EMERGENCY_NAME',
  'EMERGENCY_PHONE',
  'EMERGENCY_AUTHORIZATION',
  'EMERGENCY_CONTACT',
  'CUSTOMER_AUTHORIZATION',
  'EVIDENCE_DRAFT',
  'VIN_MISMATCH',
  'VIN_INVALID'
] as const;

export const STORE_BLOCKER_CODES = ['ORDER_NOT_CREDIT_APPROVED', 'CREDIT_CONTRACT_NOT_SIGNED', 'DOWN_PAYMENT_NOT_CONFIRMED', 'FULL_PAYMENT_NOT_CONFIRMED'] as const;

export const STORE_DELIVERY_STATUS_CODES = ['PENDING', 'ACCEPTED', 'CONFIRMED', 'PROCESSING', 'SUCCESS', 'FAILED', 'UNKNOWN'] as const;

export const STORE_COLLECTION_STATUS_CODES = ['WAIT_CONFIRM', 'CREATED', 'WAIT_PAY', 'PROCESSING', 'UNKNOWN', 'RECOVERING', 'SUCCESS', 'FAILED', 'EXPIRED', 'VOID'] as const;

export const STORE_CHANNEL_CODES = ['CASH', 'EXTERNAL_POS', 'CARD', 'SPEI', 'OXXO', 'PAY_PAGE'] as const;

export function storeLabelKey(group: StoreLabelGroup, code: string): string {
  return `storeWorkbench.${group}.${code}`;
}
