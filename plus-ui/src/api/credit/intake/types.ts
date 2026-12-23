import type { CreditApplyVO, CreditCommand, CreditCommandReceiptVO, FlowNodeLogVO } from '../common/types';

export interface CreditIntakeQuery extends PageQuery {
  applyNo?: string;
  partnerReqNo?: string;
  mallOrderNo?: string;
  customerId?: string | number;
  productId?: string | number;
  processStatus?: string;
  bizStatus?: string;
  riskResult?: string;
  riskFinalFlag?: string;
  applyChannel?: string;
  params?: Record<string, any>;
}

export interface CreditPayloadSection {
  name: string;
  kind: string;
  fieldCount: number;
  itemCount: number;
  fieldNames: string[];
}

export interface CreditPayloadSummaryVO {
  sha256?: string;
  sizeBytes?: number;
  parsed?: boolean;
  message?: string;
  sections: CreditPayloadSection[];
}

export interface CreditIntakeRecoveryVO {
  recoveryStatus?: string;
  outboxId?: string | number;
  requestId?: string;
  publishStatus?: string;
  retryCount?: number;
  maxRetryCount?: number;
  nextRetryTime?: string;
  lastRetryTime?: string;
  lastError?: string;
  decisionId?: string | number;
}

export interface CreditIntakeDetailVO {
  apply: CreditApplyVO;
  applyVersion?: string;
  payloadSummary: CreditPayloadSummaryVO;
  consents: Record<string, any>[];
  flowNodes: FlowNodeLogVO[];
  recovery: CreditIntakeRecoveryVO;
  rawPayloadAvailable?: boolean;
}

export interface CreditIntakeRawPayloadVO {
  id?: string | number;
  applyId?: string | number;
  seqNo?: string;
  partnerReqNo?: string;
  payload?: string;
  receiveTime?: string;
}

export type CreditIntakeRecoverCommand = CreditCommand;
export type CreditIntakeRecoverReceipt = CreditCommandReceiptVO;
