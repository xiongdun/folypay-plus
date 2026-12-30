export interface PurchaseProcess {
  processNo: string;
  customerUserId: string | number;
  entryType: string;
  targetStoreId: string | number;
  targetGoodsId: string | number;
  lifecycleStatus: string;
  currentStage: string;
  arrivedStoreId?: string | number;
  arrivalMethod?: string;
  exceptionCode?: string;
  closedReason?: string;
  version: number;
}

export interface VisitPass {
  processNo: string;
  passCode: string;
  expiresAt: string;
  generation: number;
}

export interface PurchaseOrder {
  orderId: string | number;
  orderNo: string;
  processNo: string;
  payType: 'FULL' | 'INSTALLMENT';
  status: string;
  totalAmount: number | string;
  downPayment?: number | string;
  installmentAmount?: number | string;
  installmentTerm?: number;
  creditApplyNo?: string;
  loanResultMessage?: string;
  pickupCode?: string;
}

export interface Collection {
  collectionId: string | number;
  orderNo: string;
  sourceType: 'OFFLINE' | 'ONLINE';
  channel: string;
  provider?: string;
  amount: number | string;
  currency: string;
  status: string;
  evidenceRef?: string;
  paidAt?: string;
  failureMessage?: string;
}

export interface Refund {
  refundId: string | number;
  collectionId: string | number;
  amount: number | string;
  currency: string;
  status: string;
  sourceType?: string;
  channel?: string;
}

export interface Delivery {
  deliveryId: string | number;
  orderNo: string;
  profileType: string;
  status: string;
  recipientName: string;
  registeredAt?: string;
}

export type CreditNumeric = number | string;

export interface CreditRepaymentItem {
  period?: CreditNumeric;
  dueDate?: string;
  principal?: CreditNumeric;
  interest?: CreditNumeric;
  fee?: CreditNumeric;
  tax?: CreditNumeric;
  overdueFee?: CreditNumeric | null;
  paidPrincipal?: CreditNumeric | null;
  paidInterest?: CreditNumeric | null;
  paidFee?: CreditNumeric | null;
  paidTax?: CreditNumeric | null;
  remainAmount?: CreditNumeric;
  bizStatus?: string;
  settleDate?: string | null;
}

/** 后端 BigDecimal 统一序列化为字符串，展示前先按数字归一化。 */
export interface CreditPlan {
  planId?: string;
  planVersion?: CreditNumeric;
  status?: string;
  amount?: CreditNumeric;
  term?: CreditNumeric;
  interestRate?: CreditNumeric;
  feeAmount?: CreditNumeric;
  taxAmount?: CreditNumeric;
  totalAmount?: CreditNumeric;
  currency?: string;
  expireTime?: string;
  expireAt?: string;
  confirmBefore?: string;
  signBefore?: string;
  repaymentPreview?: CreditRepaymentItem[];
}

export interface CreditGrantState {
  applyNo?: string;
  latestVersion?: number;
  latestVersionStatus?: string;
  riskStatus?: string;
  riskResult?: string;
  riskFinal?: boolean;
  riskProcessStatus?: string;
  reviewStatus?: string;
  supplementItems?: string[];
  supplementDeadline?: string;
  dueTime?: string;
  offerId?: number;
  offerVersion?: number;
  offerStatus?: string;
  plan?: CreditPlan;
  serverTime?: string;
  canConfirm?: boolean;
  canRenew?: boolean;
  accepted?: boolean;
  signed?: boolean;
  contractId?: number;
  contractVersion?: number;
  contractEffective?: boolean;
  nextStep?: string;
  requiredConsentType?: string;
  /** 客户资料是否已保存；代客订单尚无草稿时返回 false 并进入 FILL_DRAFT。 */
  profileSaved?: boolean;
  submittedTime?: string;
  offerTime?: string;
  riskPassedTime?: string;
  curpLast4?: string;
  goodsPrice?: CreditNumeric;
  minApplyAmount?: CreditNumeric;
  maxApplyAmount?: CreditNumeric;
  minTerm?: number;
  maxTerm?: number;
  canSelectPlan?: boolean;
  planSelectionRequired?: boolean;
  minDownPayment?: CreditNumeric;
  /** 商城订单当前状态，仅用于放款与还款展示导航。 */
  orderStatus?: string;
}

export interface CreditDraft {
  applyNo?: string;
  mallOrderNo?: string;
  version?: number;
  status?: string;
  application?: Record<string, unknown>;
}

export interface PurchaseProgress {
  processNo: string;
  lifecycleStatus: string;
  stage: string;
  nextAction: string;
  allowedActions: string[];
  pendingCollectionId?: string | number;
  pendingDeliveryId?: string | number;
  creditNextStep?: string;
}

export interface PendingAssistedOrder {
  orderNo: string;
  storeName?: string;
  goodsNameZh?: string;
  goodsNameEs?: string;
  goodsNameEn?: string;
  totalAmount?: number | string;
  currency?: string;
  payType?: string;
  createTime?: string;
}

export interface AssistedClaimResult {
  orderNo: string;
  payType: string;
  status: string;
  nextPath: string;
  idempotent: boolean;
}

export interface CreditOfferSelectCommand {
  requestId: string;
  downPayment: number;
  term: number;
}

export interface VehicleEvidence {
  orderNo?: string;
  version: number;
  images: Record<string, string>;
  missingItems: string[];
}
