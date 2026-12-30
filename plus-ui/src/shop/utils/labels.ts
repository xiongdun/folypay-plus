/**
 * 商城页面展示用业务码与文案 key 的映射。
 * 后端返回业务码，前端统一在这里维护码表，避免页面直接显示原始 code 或漏翻译。
 */
export const ORDER_STATUS_CODES = [
  'UNPAID',
  'PAID_WAIT_DELIVERY',
  'COMPLETED',
  'CANCELLED',
  'PENDING_CREDIT',
  'CREDIT_APPROVED',
  'DISBURSING',
  'LOAN_REJECTED',
  'REPAYING',
  'CREDIT_REJECTED'
] as const;

export const SHOP_LABEL_GROUPS = {
  purchaseNextAction: {
    prefix: 'shop.purchase.labels.nextAction',
    codes: [
      'COMPLETED',
      'CLOSED',
      'GENERATE_VISIT_PASS',
      'WAIT_STAFF_ORDER',
      'CONFIRM_DELIVERY',
      'WAIT_LOAN_RESULT',
      'EXCEPTION_REVIEW',
      'WAIT_STAFF_DELIVERY',
      'CONFIRM_COLLECTION',
      'QUERY_PAYMENT',
      'WAIT_STAFF_OR_PAY_ONLINE',
      'COMPLETE_IDENTITY',
      'SUBMIT_APPLICATION',
      'CONFIRM_OFFER',
      'SIGN_CONTRACT',
      'PAY_DOWN_PAYMENT',
      'CANCEL_AND_CHOOSE_OTHER',
      'WAIT_CREDIT_RESULT',
      'WAIT_CREDIT_DRAFT'
    ]
  },
  purchaseCollectionStatus: {
    prefix: 'shop.purchase.labels.collectionStatus',
    codes: ['WAIT_CONFIRM', 'CREATED', 'WAIT_PAY', 'PROCESSING', 'UNKNOWN', 'RECOVERING', 'SUCCESS', 'FAILED', 'EXPIRED', 'VOID']
  },
  purchaseDeliveryStatus: {
    prefix: 'shop.purchase.labels.deliveryStatus',
    codes: ['WAIT_CUSTOMER_CONFIRM', 'CONFIRMED', 'REJECTED', 'CANCELLED', 'UNKNOWN']
  },
  purchaseRefundStatus: {
    prefix: 'shop.purchase.labels.refundStatus',
    codes: ['REGISTERED', 'PROCESSING', 'SUCCESS', 'FAILED', 'CANCELLED', 'UNKNOWN']
  },
  purchaseChannel: {
    prefix: 'shop.purchase.labels.channel',
    codes: ['CASH', 'EXTERNAL_POS', 'CARD', 'SPEI', 'OXXO', 'PAY_PAGE']
  },
  purchaseCreditNextStep: {
    prefix: 'shop.purchase.labels.creditNextStep',
    codes: ['IDENTITY', 'FILL_DRAFT', 'SUBMIT', 'RISK', 'CONFIRM', 'SIGN', 'DOWNLOAD_CONTRACT', 'DOWN_PAYMENT', 'DELIVERY', 'OFFER_UNAVAILABLE', 'REJECTED', 'UNKNOWN']
  },
  purchaseLoanStatus: {
    prefix: 'shop.purchase.labels.loanStatus',
    codes: ['DISBURSING', 'REPAYING', 'COMPLETED', 'LOAN_REJECTED']
  },
  purchaseException: {
    prefix: 'shop.purchase.labels.exception',
    codes: ['DELIVERED_LOAN_REJECTED', 'DUPLICATE_COLLECTION_SUCCESS']
  },
  purchaseRiskResult: {
    prefix: 'shop.purchase.labels.riskResult',
    codes: ['PASS', 'REJECT', 'MANUAL', 'SUPPLEMENT', 'PROCESSING', 'TECHNICAL_FAILURE']
  },
  purchaseVersionStatus: {
    prefix: 'shop.purchase.labels.versionStatus',
    codes: ['DRAFT', 'FROZEN', 'OFFERED', 'CONFIRMED', 'SIGNED', 'REJECTED', 'BLOCKED', 'SUPERSEDED']
  },
  installmentStatus: {
    prefix: 'shop.installment.status',
    codes: ['PROCESSING', 'PENDING_REVIEW', 'PASS', 'REJECT', 'MANUAL', 'SUPPLEMENT', 'TECHNICAL_FAILURE', 'EXPIRED', 'SIGNED']
  },
  installmentScheduleStatus: {
    prefix: 'shop.installment.labels.scheduleStatus',
    codes: ['NOT_DUE', 'DUE', 'PARTIAL', 'PAID', 'OVERDUE', 'SETTLED', 'UNPAID', 'CANCELLED']
  },
  installmentLoanStatus: {
    prefix: 'shop.installment.labels.loanStatus',
    codes: ['EFFECTIVE', 'REPAYING', 'SETTLED', 'EARLY_SETTLED', 'OVERDUE', 'TERMINATED', 'NOT_DISBURSED', 'DISBURSING']
  },
  installmentRepayMethod: {
    prefix: 'shop.installment.labels.repayMethod',
    codes: ['EQUAL_INSTALLMENT', 'EQUAL_PRINCIPAL', 'INTEREST_FIRST', 'DAILY']
  },
  installmentSubmissionStatus: {
    prefix: 'shop.installment.labels.submissionStatus',
    codes: ['PENDING', 'ACCEPTED', 'PROCESSING', 'REJECTED', 'UNKNOWN']
  },
  installmentContractStatus: {
    prefix: 'shop.installment.labels.contractStatus',
    codes: ['SIGNING', 'SIGNED', 'DISBURSED', 'REVISION_PENDING', 'FAILED', 'TECHNICAL_FAILURE', 'PROCESSING', 'PENDING']
  },
  installmentSupplementStatus: {
    prefix: 'shop.installment.labels.supplementStatus',
    codes: ['PENDING', 'CLAIMED', 'IN_REVIEW', 'WAITING_SUPPLEMENT', 'PENDING_SECOND_REVIEW', 'APPROVED', 'REJECTED', 'CLOSED', 'TIMEOUT']
  },
  installmentActionStatus: {
    prefix: 'shop.installment.labels.actionStatus',
    codes: ['SUCCESS', 'REJECTED', 'PROCESSING', 'FAILED', 'REVISION_PENDING', 'UNKNOWN']
  },
  installmentPaymentStatus: {
    prefix: 'shop.installment.payment.statuses',
    codes: ['CREATED', 'WAIT_PAY', 'PROCESSING', 'UNKNOWN', 'RECOVERING', 'SUCCESS', 'FAILED', 'EXPIRED']
  }
} as const;

export type ShopLabelGroup = keyof typeof SHOP_LABEL_GROUPS;

export function shopLabelKey(group: ShopLabelGroup, code: string): string {
  return `${SHOP_LABEL_GROUPS[group].prefix}.${code.toUpperCase()}`;
}

export function orderStatusLabelKey(code: string): string {
  return `shop.order.${code.toLowerCase()}`;
}
