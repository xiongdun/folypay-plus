export type CreditId = string | number;

/** 专用管理命令最小请求：每次动作都需要 requestId、读取版本、原因。 */
export interface CreditCommand {
  requestId: string;
  expectedVersion: string;
  reason?: string;
}

export interface CreditCommandReceiptVO {
  requestId: string;
  commandType?: string;
  businessId?: CreditId;
  status?: string;
  actorId?: string;
  idempotentReplay?: boolean;
  message?: string;
  result?: Record<string, any>;
}

export interface CreditAdminReviewVO {
  reviewId: CreditId;
  requestId: string;
  commandType?: string;
  businessId?: CreditId;
  payload?: Record<string, any>;
  expectedVersion?: string;
  reason?: string;
  requestedBy?: string;
  requestedTime?: string;
  status?: string;
  reviewedBy?: string;
  reviewedTime?: string;
  reviewNote?: string;
  resultMessage?: string;
  result?: Record<string, any>;
}

export interface CreditReviewDecision {
  requestId: string;
  approved: boolean;
  note?: string;
}

export interface CreditRemoteSummaryVO<T = any> {
  source?: string;
  status?: 'AVAILABLE' | 'NOT_FOUND' | 'NOT_APPLICABLE' | 'UNAVAILABLE' | string;
  message?: string;
  queryTime?: string;
  data?: T | null;
}

export interface CreditApplyVO extends BaseEntity {
  applyId: CreditId;
  applyNo?: string;
  customerId?: CreditId;
  customerName?: string;
  productId?: CreditId;
  applyAmount?: number;
  currency?: string;
  applyTerm?: number;
  purpose?: string;
  mallOrderNo?: string;
  applyChannel?: string;
  riskDecisionId?: CreditId;
  riskScore?: number;
  riskResult?: string;
  riskProcessStatus?: string;
  riskFinalFlag?: string;
  riskReasonSummary?: string;
  riskSuggestAmount?: number;
  riskSuggestTerm?: number;
  riskSuggestRate?: number;
  approveAmount?: number;
  approveTerm?: number;
  approveRate?: number;
  approver?: string;
  approveOpinion?: string;
  approveTime?: string;
  processStatus?: string;
  bizStatus?: string;
  partnerReqNo?: string;
  createTime?: string;
  updateTime?: string;
}

export interface CreditContractVO extends BaseEntity {
  contractId: CreditId;
  contractNo?: string;
  applyId?: CreditId;
  customerId?: CreditId;
  productId?: CreditId;
  contractAmount?: number;
  currency?: string;
  interestRate?: number;
  catRate?: number;
  signDate?: string;
  effectiveDate?: string;
  expireDate?: string;
  bizStatus?: string;
  processStatus?: string;
  [key: string]: any;
}

export interface CreditLineVO extends BaseEntity {
  lineId: CreditId;
  creditContractId?: CreditId;
  customerId?: CreditId;
  productId?: CreditId;
  totalAmount?: number;
  usedAmount?: number;
  availableAmount?: number;
  frozenAmount?: number;
  currency?: string;
  effectiveDate?: string;
  expireDate?: string;
  version?: number;
  bizStatus?: string;
  [key: string]: any;
}

export interface CreditLineLogVO extends BaseEntity {
  logId: CreditId;
  lineId?: CreditId;
  changeType?: string;
  changeAmount?: number;
  beforeTotal?: number;
  afterTotal?: number;
  beforeUsed?: number;
  afterUsed?: number;
  beforeAvailable?: number;
  afterAvailable?: number;
  beforeFrozen?: number;
  afterFrozen?: number;
  changeReason?: string;
  refType?: string;
  refNo?: string;
  operator?: string;
  createTime?: string;
}

export interface FlowNodeLogVO extends BaseEntity {
  logId: CreditId;
  chainCode?: string;
  bizType?: string;
  bizId?: CreditId;
  bizNo?: string;
  nodeId?: string;
  nodeName?: string;
  nodeSeq?: number;
  nodeStatus?: string;
  errorMsg?: string;
  costTime?: number;
  startTime?: string;
  endTime?: string;
  [key: string]: any;
}

export interface ApproveLogVO extends BaseEntity {
  logId: CreditId;
  bizType?: string;
  bizId?: CreditId;
  bizNo?: string;
  node?: string;
  approver?: string;
  action?: string;
  opinion?: string;
  riskDecisionId?: CreditId;
  createTime?: string;
}

export interface LoanApplyVO extends BaseEntity {
  loanApplyId: CreditId;
  applyNo?: string;
  creditContractId?: CreditId;
  lineId?: CreditId;
  customerId?: CreditId;
  productId?: CreditId;
  loanAmount?: number;
  currency?: string;
  loanTerm?: number;
  repayMethod?: string;
  interestRate?: number;
  purpose?: string;
  applyChannel?: string;
  riskDecisionId?: CreditId;
  riskResult?: string;
  riskProcessStatus?: string;
  riskFinalFlag?: string;
  riskReasonSummary?: string;
  approver?: string;
  approveOpinion?: string;
  partnerReqNo?: string;
  loanRequestId?: string;
  processStatus?: string;
  bizStatus?: string;
  createTime?: string;
  updateTime?: string;
}

export interface LoanContractVO extends BaseEntity {
  loanContractId: CreditId;
  billNo?: string;
  contractNo?: string;
  creditContractId?: CreditId;
  loanApplyId?: CreditId;
  lineId?: CreditId;
  customerId?: CreditId;
  productId?: CreditId;
  principal?: number;
  currency?: string;
  interestRate?: number;
  catRate?: number;
  repayMethod?: string;
  loanTerm?: number;
  totalInterest?: number;
  totalTax?: number;
  totalAmount?: number;
  disburseTime?: string;
  disburseChannel?: string;
  disburseTransNo?: string;
  settleTime?: string;
  partnerReqNo?: string;
  processStatus?: string;
  bizStatus?: string;
  createTime?: string;
  updateTime?: string;
  [key: string]: any;
}

export interface RepayScheduleVO extends BaseEntity {
  scheduleId: CreditId;
  loanContractId?: CreditId;
  creditContractId?: CreditId;
  period?: number;
  dueDate?: string;
  principal?: number;
  interest?: number;
  fee?: number;
  tax?: number;
  overdueFee?: number;
  paidPrincipal?: number;
  paidInterest?: number;
  paidFee?: number;
  paidTax?: number;
  remainAmount?: number;
  oxxoReference?: string;
  settleDate?: string;
  bizStatus?: string;
  overdueDays?: number;
  [key: string]: any;
}

export interface RepayApplyVO extends BaseEntity {
  repayApplyId: CreditId;
  applyNo?: string;
  loanContractId?: CreditId;
  creditContractId?: CreditId;
  customerId?: CreditId;
  repayType?: string;
  repayAmount?: number;
  currency?: string;
  payChannel?: string;
  oxxoReference?: string;
  paymentTransNo?: string;
  periodNo?: number;
  repayTime?: string;
  verifyTime?: string;
  partnerReqNo?: string;
  processStatus?: string;
  bizStatus?: string;
  createTime?: string;
  updateTime?: string;
}

export interface RepayRecordVO extends BaseEntity {
  recordId: CreditId;
  repayApplyId?: CreditId;
  loanContractId?: CreditId;
  creditContractId?: CreditId;
  scheduleId?: CreditId;
  customerId?: CreditId;
  amount?: number;
  currency?: string;
  principalAmount?: number;
  interestAmount?: number;
  feeAmount?: number;
  taxAmount?: number;
  overdueAmount?: number;
  payChannel?: string;
  transNo?: string;
  repayTime?: string;
  partnerReqNo?: string;
  bizStatus?: string;
  createTime?: string;
}

export interface CollectionRecordVO extends BaseEntity {
  recordId?: CreditId;
  loanContractId?: CreditId;
  customerId?: CreditId;
  scheduleId?: CreditId;
  overdueDays?: number;
  collectionType?: string;
  collector?: string;
  collectionResult?: string;
  promiseDate?: string;
  content?: string;
  attachmentUrl?: string;
  nextFollowTime?: string;
  riskAlertId?: CreditId;
  riskActionRequestId?: string;
  recordSource?: string;
  deliveryStatus?: string;
  createTime?: string;
  [key: string]: any;
}
