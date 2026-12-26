import type { CreditCommand, CreditCommandReceiptVO } from '../common/types';

export type CreditPaymentId = string | number;

/** 与后端 PaymentOrderController / PaymentReconciliationController 的只读投影对齐。 */
export interface CreditPaymentOrderQuery extends PageQuery {
  paymentType?: string;
  status?: string;
  businessNo?: string;
}

export interface CreditPaymentOrderVO extends BaseEntity {
  paymentOrderId: CreditPaymentId;
  paymentNo?: string;
  paymentType?: string;
  businessRequestNo?: string;
  businessNo?: string;
  businessId?: CreditPaymentId;
  customerId?: CreditPaymentId;
  loanContractId?: CreditPaymentId;
  repayApplyId?: CreditPaymentId;
  periodNo?: number;
  mallOrderNo?: string;
  amount?: number;
  currency?: string;
  receivedAmount?: number;
  feeAmount?: number;
  taxAmount?: number;
  channel?: string;
  provider?: string;
  merchantId?: string;
  payUrl?: string;
  paymentInstruction?: string;
  referenceNo?: string;
  validUntil?: string;
  status?: string;
  channelResult?: string;
  finalFlag?: string;
  channelTradeNo?: string;
  failureCode?: string;
  failureMessage?: string;
  localPostingStatus?: string;
  postingError?: string;
  manualReviewStatus?: string;
  manualReviewedBy?: string;
  manualReviewedTime?: string;
  manualReviewReason?: string;
  recoveryCount?: number;
  nextRecoveryTime?: string;
  acceptedTime?: string;
  finalTime?: string;
  postedTime?: string;
  retryOfOrderId?: CreditPaymentId;
  version?: number;
}

export interface CreditPaymentAttemptVO extends BaseEntity {
  attemptId?: CreditPaymentId;
  paymentOrderId?: CreditPaymentId;
  attemptNo?: number;
  operation?: string;
  requestNo?: string;
  requestDigest?: string;
  resultStatus?: string;
  channelStatus?: string;
  channelTradeNo?: string;
  errorCode?: string;
  errorMessage?: string;
  httpStatus?: number;
  durationMs?: number;
  occurredTime?: string;
}

export interface CreditPaymentEventVO extends BaseEntity {
  eventPk?: CreditPaymentId;
  eventId?: string;
  channel?: string;
  provider?: string;
  merchantId?: string;
  eventType?: string;
  channelTradeNo?: string;
  businessRequestNo?: string;
  payloadHash?: string;
  verifiedFlag?: string;
  eventStatus?: string;
  eventTime?: string;
  receivedTime?: string;
  processedTime?: string;
  status?: string;
  ownership?: string;
  paymentOrderId?: CreditPaymentId;
  errorCode?: string;
  errorMessage?: string;
}

export interface CreditPaymentMonitoring {
  backlog?: number;
  unknown?: number;
  queryFailures?: number;
  reconDifferences?: number;
  slaBreached?: number;
  oldestRecoverySeconds?: number;
  [key: string]: unknown;
}

export interface PaymentReconRunCommand {
  channel: string;
  merchantId: string;
  businessDate: string;
  timezone: string;
  paymentType?: string;
}

export interface CreditPaymentReconBatchQuery extends PageQuery {
  status?: string;
}

export interface CreditPaymentReconBatchVO extends BaseEntity {
  batchId: CreditPaymentId;
  batchNo?: string;
  channel?: string;
  provider?: string;
  merchantId?: string;
  businessDate?: string;
  timezone?: string;
  paymentType?: string;
  status?: string;
  channelVersion?: string;
  localSnapshotHash?: string;
  channelSnapshotHash?: string;
  localCount?: number;
  channelCount?: number;
  matchedCount?: number;
  diffCount?: number;
  unresolvedCount?: number;
  startedTime?: string;
  completedTime?: string;
  errorMessage?: string;
}

export interface CreditPaymentReconDiffVO extends BaseEntity {
  diffId: CreditPaymentId;
  batchId?: CreditPaymentId;
  paymentOrderId?: CreditPaymentId;
  channelTradeNo?: string;
  channelBusinessRequestNo?: string;
  diffType?: string;
  channelStatus?: string;
  localStatus?: string;
  localAmount?: number;
  channelAmount?: number;
  localCurrency?: string;
  channelCurrency?: string;
  localMerchantId?: string;
  channelMerchantId?: string;
  ownership?: string;
  evidenceJson?: string;
  status?: string;
  resolution?: string;
  requestedBy?: string;
  approvedBy?: string;
  recoveryRequestId?: string;
  requestedTime?: string;
  approvedTime?: string;
  resolvedTime?: string;
  version?: number;
}

export interface CreditPaymentReconActionVO extends BaseEntity {
  actionId?: CreditPaymentId;
  diffId?: CreditPaymentId;
  actionType?: string;
  operatorId?: string;
  operatorRole?: string;
  requestId?: string;
  detail?: string;
  result?: string;
  actionTime?: string;
}

export interface PaymentReconRecoveryRequestCommand {
  requestId: string;
}

export interface PaymentReconRecoveryReviewCommand {
  requestId: string;
  approved: boolean;
  note?: string;
}

export interface PaymentReconResolveCommand {
  requestId: string;
  note: string;
}

export interface PaymentManualReviewCommand extends CreditCommand {
  reason: string;
}

export type PaymentManualReviewReceipt = CreditCommandReceiptVO;
