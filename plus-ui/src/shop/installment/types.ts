import type { AxiosPromise } from '@/utils/api-types';

/** 与 mall InstallmentJourneyStepEnum 完全一致。 */
export type InstallmentStep =
  | 'DRAFT'
  | 'SUBMITTING'
  | 'IDENTITY'
  | 'RISK'
  | 'SUPPLEMENT'
  | 'PLAN'
  | 'CONTRACT'
  | 'DOWN_PAYMENT'
  | 'DELIVERY'
  | 'DISBURSEMENT'
  | 'REPAYMENT'
  | 'COMPLETED'
  | 'REJECTED'
  | 'CANCELLED'
  | 'UNKNOWN';
/** 分期申请八阶段展示位置；不参与办理动作或路由。 */
export type InstallmentProgressStage = 'DRAFT' | 'IDENTITY' | 'RISK' | 'PLAN' | 'CONTRACT' | 'DOWN_PAYMENT' | 'DELIVERY' | 'RESULT';
export type InstallmentDraftSection = 'PERSONAL' | 'ADDRESS' | 'EMPLOYMENT' | 'CONTACTS' | 'BANK' | 'DOCUMENTS' | 'CONSENTS';
export type RiskDecision = 'PASS' | 'REJECT' | 'MANUAL' | 'SUPPLEMENT' | 'PROCESSING' | 'TECHNICAL_FAILURE';
export type VerificationStatus = 'PROCESSING' | 'PENDING_REVIEW' | 'PASS' | 'REJECT' | 'TECHNICAL_FAILURE' | 'EXPIRED';
export type VerificationType = 'OCR' | 'LIVENESS' | 'FACE_MATCH';
export type InstallmentAction =
  | 'SAVE_DRAFT'
  | 'SUBMIT_PROFILE'
  | 'START_IDENTITY'
  | 'QUERY_IDENTITY'
  | 'RECOVER_IDENTITY'
  | 'QUERY_RISK'
  | 'SUBMIT_SUPPLEMENT'
  | 'CONFIRM_PLAN'
  | 'SIGN_CONTRACT'
  | 'REVISE_CONTRACT'
  | 'REVOKE_CONSENT'
  | 'VIEW_CONTRACT'
  | 'VIEW_ORDER'
  | 'PAY_DOWN_PAYMENT'
  | 'QUERY_PAYMENT'
  | 'RECOVER_PAYMENT'
  | 'START_REPAYMENT'
  | 'QUERY_LOAN'
  | 'VIEW_REPAYMENT'
  | 'RETRY_QUERY';

export interface CustomerBasicInfo {
  documentType: string;
  documentNumber: string;
  customerName: string;
  curp: string;
  rfc: string;
  ine: string;
  gender: string;
  birthday: string;
  nationality: string;
  birthState: string;
  maritalStatus: string;
  dependents?: number;
  educationLevel: string;
  mobile: string;
  email: string;
  lang: string;
}

export interface AddressInfo {
  addressType: string;
  state: string;
  municipality: string;
  colonia: string;
  street: string;
  numExterior: string;
  numInterior: string;
  postalCode: string;
  reference: string;
  yearsAtAddress?: number;
  residenceType: string;
}

export interface EmploymentInfo {
  employmentType: string;
  employerName: string;
  employerRfc: string;
  occupation: string;
  industry: string;
  monthlyIncome?: number;
  incomeProofType: string;
  seniorityMonths?: number;
  payFrequency: string;
  companyAddress: string;
  companyPhone: string;
}

export interface BankInfo {
  clabe: string;
  bankCode: string;
  bankName: string;
  accountType: string;
  debitCardNo: string;
}

export interface ContactInfo {
  contactRole: string;
  firstName: string;
  paternalSurname: string;
  maternalSurname: string;
  relationship: string;
  mobile: string;
  alternatePhone: string;
  yearsKnown?: number;
  informed: boolean;
}

export interface FinanceInfo {
  financeType: string;
  category: string;
  amount?: number;
  frequency: string;
  institution: string;
  balance?: number;
  remainingTerm?: number;
  proofType: string;
}

/** 与 credit DocumentInfo 对齐，只接受资源服务控制的 oss:// 引用。 */
export interface InstallmentDocument {
  docType: 'INE_FRONT' | 'INE_BACK' | 'CURP' | 'ADDRESS_PROOF' | 'INCOME_PROOF' | 'SELFIE' | 'BANK_CARD';
  fileUrl: string;
  qualityScore?: number;
  /** 受控上传回执；只随草稿恢复，正式 DocumentInfo 提交前会剔除这两个扩展字段。 */
  evidenceSha256?: string;
  documentHash?: string;
}

export interface InstallmentFileReceipt {
  evidenceResourceRef: string;
  evidenceSha256: string;
  documentHash: string;
  evidenceType: 'DOCUMENT_FRONT' | 'DOCUMENT_BACK' | 'LIVENESS' | 'FACE' | 'SIGNATURE'
    | 'INCOME_DOCUMENT' | 'IDENTITY_DOCUMENT' | 'ADDRESS_DOCUMENT' | 'EMPLOYMENT_DOCUMENT' | 'OTHER_SUPPLEMENT'
    | 'STAMP' | 'FRONT' | 'REAR' | 'LEFT' | 'RIGHT';
  size: number;
}

export interface ConsentInfo {
  consentType: string;
  noticeVersion: string;
  consentMethod: 'TACIT' | 'EXPRESS' | 'EXPRESS_WRITTEN';
  evidence?: string;
  consentTime: string;
}

export interface InstallmentDeviceInfo {
  deviceId?: string;
  brand?: string;
  model?: string;
  os?: string;
  osVersion?: string;
  imei?: string;
  idfa?: string;
  gaid?: string;
  ip?: string;
  longitude?: number;
  latitude?: number;
  simOperator?: string;
  appVersion?: string;
  rooted?: boolean;
  emulator?: boolean;
  networkType?: string;
  proxy?: boolean;
  tampered?: boolean;
  hook?: boolean;
  sensorConsistent?: boolean;
  captureVersion?: string;
  captureSource?: string;
  installTime?: string;
  lastActiveTime?: string;
}

export interface InstallmentBehaviorEvent {
  eventNo: string;
  eventType: 'PAGE_ENTER' | 'FIELD_CHANGE' | 'COPY_PASTE';
  pageCode: string;
  fieldCode?: string;
  eventTime: string;
  clientTime: string;
  attributes: Record<string, unknown>;
}

export interface InstallmentBehaviorReport {
  batchNo: string;
  sessionId: string;
  sourcePlatform: 'H5';
  sdkVersion: string;
  deviceId?: string;
  ip?: string;
  events: InstallmentBehaviorEvent[];
}

export interface InstallmentApplicationData {
  customerInfo: CustomerBasicInfo;
  addresses: AddressInfo[];
  employments: EmploymentInfo[];
  banks: BankInfo[];
  contacts: ContactInfo[];
  finances: FinanceInfo[];
  documents: InstallmentDocument[];
  consents: ConsentInfo[];
  device?: InstallmentDeviceInfo;
}

export interface InstallmentDraft {
  orderId: number;
  section: InstallmentDraftSection;
  content: string;
  version: number;
  readOnly: boolean;
  updateTime?: string;
}

export interface InstallmentOcrField {
  fieldName: string;
  fieldValue: string;
  confidence?: number;
}

export interface InstallmentVerification {
  verificationRequestId: string;
  mallOrderNo: string;
  creditApplyNo: string;
  verificationType: VerificationType;
  status: VerificationStatus;
  provider?: string;
  score?: number;
  threshold?: number;
  thresholdVersion?: string;
  providerVersion?: string;
  manualReviewStatus?: string;
  validFlag?: string;
  duplicated?: boolean;
  kycStatus?: string;
  failureCode?: string;
  /** 仅首次发起托管活体返回的一次性跳转地址，不进入持久化状态。 */
  actionUrl?: string;
  /** 服务端保存的活体最佳帧受控引用与哈希，仅供后续FACE_MATCH使用。 */
  captureResourceRef?: string;
  captureSha256?: string;
  ocrFields: InstallmentOcrField[];
  expireTime?: string;
  completedTime?: string;
  version?: number;
}

export interface InstallmentSupplement {
  itemCode: string;
  dueTime?: string;
  status: string;
  expired: boolean;
}

export interface RepaymentScheduleItem {
  period: number;
  dueDate: string;
  principal: number;
  interest: number;
  fee: number;
  tax: number;
  overdueFee?: number;
  paidPrincipal?: number;
  paidInterest?: number;
  paidFee?: number;
  paidTax?: number;
  remainAmount: number;
  bizStatus: string;
  settleDate?: string;
}

/** 与 AppInstallmentPlanVo 对齐。 */
export interface InstallmentPlan {
  planId: string;
  planVersion: number;
  status: string;
  amount: number;
  term: number;
  interestRate: number;
  feeAmount: number;
  taxAmount: number;
  totalAmount: number;
  currency: string;
  expireTime: string;
  repaymentPreview: RepaymentScheduleItem[];
}

export interface InstallmentRepayPlan {
  mallOrderNo: string;
  billNo?: string;
  loanStatus: string;
  currency?: string;
  principal?: number | string;
  loanTerm?: number | string;
  interestRate?: number | string;
  catRate?: number | string;
  repayMethod?: string;
  disburseTime?: string;
  totalInterest?: number | string;
  totalTax?: number | string;
  totalAmount?: number | string;
  schedules: RepaymentScheduleItem[];
  queriedAt: string;
}

export type InstallmentPaymentType = 'DOWN_PAYMENT' | 'REPAYMENT';
export type InstallmentPaymentStatus = 'CREATED' | 'WAIT_PAY' | 'PROCESSING' | 'UNKNOWN' | 'RECOVERING' | 'SUCCESS' | 'FAILED' | 'EXPIRED';

/** 与 AppInstallmentPaymentVo 对齐；处理中/未知状态不是成功，只有 SUCCESS + finalFlag=Y 才是最终成功。 */
export interface InstallmentPayment {
  paymentNo: string;
  paymentType: InstallmentPaymentType | string;
  businessRequestNo?: string;
  businessNo?: string;
  mallOrderNo?: string;
  repayApplyId?: number;
  periodNo?: number;
  amount?: number;
  currency?: string;
  receivedAmount?: number;
  feeAmount?: number;
  taxAmount?: number;
  channel?: string;
  payUrl?: string;
  paymentInstruction?: string;
  referenceNo?: string;
  validUntil?: string;
  status: InstallmentPaymentStatus | string;
  channelResult?: string;
  finalFlag?: string;
  channelTradeNo?: string;
  failureCode?: string;
  failureMessage?: string;
  localPostingStatus?: string;
  postingError?: string;
  manualReviewStatus?: string;
  manualReviewReason?: string;
  acceptedTime?: string;
  finalTime?: string;
  postedTime?: string;
  queriedAt?: string;
}

export interface StartDownPaymentCommand {
  requestId: string;
  channel: string;
}

export interface StartRepaymentCommand {
  requestId: string;
  channel: string;
  amount: number;
  billNo?: string;
  periodNo?: number;
  repayApplyId?: number;
  earlySettlement?: boolean;
}

export interface InstallmentListItem {
  mallOrderNo: string;
  /** 关联销售流程编号;非空表示版本化授信流程订单 */
  processNo?: string | null;
  /** 订单来源;STORE_ASSISTED 表示门店代客订单 */
  source?: string | null;
  creditApplyNo?: string;
  loanRequestId?: string;
  billNo?: string;
  orderStatus: string;
  downPaymentStatus?: string | null;
  totalAmount: number;
  downPayment?: number;
  installmentAmount?: number;
  installmentTerm?: number;
  currency: string;
  createTime: string;
}

export interface InstallmentContractContent {
  contractId: number;
  contractVersion: number;
  contentResourceRef?: string;
  downloadUrl?: string;
  expireTime?: string;
  htmlContent?: string;
  contentSha256?: string;
}

export interface InstallmentSubmissionReceipt {
  mallOrderNo: string;
  creditApplyNo: string;
  requestId: string;
  status: 'PENDING' | 'ACCEPTED' | 'PROCESSING' | 'REJECTED' | 'UNKNOWN';
  duplicated: boolean;
  acceptedTime?: string;
  message?: string;
}

/** 与 AppInstallmentJourneyVo 一一对应，不包含影像正文、供应商原始报文或客户身份字段。 */
export interface InstallmentJourney {
  mallOrderNo: string;
  source?: string | null;
  /** 关联销售流程编号;非空时旧旅程应跳转到版本化授信或流程详情入口 */
  processNo?: string | null;
  creditApplyNo?: string;
  loanRequestId?: string;
  billNo?: string;
  orderStatus: string;
  processStatus: string;
  bizStatus: string;
  riskStatus: string;
  kycStatus: string;
  creditAvailability: 'AVAILABLE' | 'DEGRADED' | 'PURCHASE_FLOW';
  currentStep: InstallmentStep;
  progressStage?: InstallmentProgressStage | null;
  allowedActions: InstallmentAction[];
  requiredVerificationTypes: VerificationType[];
  requiredSupplements: InstallmentSupplement[];
  verifications: InstallmentVerification[];
  planId?: string;
  planVersion?: number;
  planStatus?: string;
  availablePlans: InstallmentPlan[];
  contractId?: number;
  contractVersion?: number;
  contractStatus?: string;
  contentResourceRef?: string;
  evidenceResourceRef?: string;
  evidenceSha256?: string;
  signedTime?: string;
  submissionRequestId?: string;
  submissionStatus?: 'PENDING' | 'ACCEPTED' | 'PROCESSING' | 'REJECTED' | 'UNKNOWN';
  downPaymentStatus?: string;
  downPaymentAmount?: number;
  downPaymentPaymentNo?: string;
  downPaymentChannel?: string;
  downPaymentPaidTime?: string;
  downPaymentReceiptAmount?: number;
  version: number;
  queriedAt: string;
}

export interface InstallmentActionReceipt {
  actionRequestId: string;
  receiptNo?: string;
  status: 'SUCCESS' | 'REJECTED' | 'PROCESSING' | 'FAILED' | 'REVISION_PENDING' | 'UNKNOWN';
  actionType: string;
  reason?: string;
  requestHash?: string;
  finishedTime?: string;
  contractId?: number;
  previousContractVersion?: number;
  contractVersion?: number;
  contentResourceRef?: string;
  riskDecisionId?: number;
  reassessmentDecisionId?: number;
  reassessmentRequestId?: string;
  itemCode?: string;
  riskResult?: string;
  reviewStatus?: string;
}

export interface SaveDraftCommand {
  content: string;
  version: number;
}

export interface InstallmentSubmitPayload extends InstallmentApplicationData {
  header: {
    seqNo: string;
    partnerReqNo?: string;
    channel: 'MALL_H5';
    timestamp?: string;
  };
  applyInfo: {
    productId?: number;
    applyAmount?: number;
    currency?: string;
    applyTerm?: number;
    purpose?: string;
    downPayment?: number;
    goodsPrice?: number;
    goodsId?: number;
    goodsName?: string;
    mallOrderNo?: string;
  };
}

export interface SubmitApplicationCommand {
  requestId: string;
  application: InstallmentSubmitPayload;
}

export interface VerificationCommand {
  verificationType: VerificationType;
  verificationRequestId: string;
  evidenceResourceRef?: string;
  evidenceSha256?: string;
  documentHash?: string;
}

export interface ConfirmPlanCommand {
  confirmationRequestId: string;
  planId: string;
  planVersion: number;
}

export interface SignContractCommand {
  signRequestId: string;
  contractId: number;
  contractVersion: number;
  evidenceResourceRef: string;
  evidenceSha256: string;
}

export interface SubmitSupplementCommand {
  requestId: string;
  itemCode: string;
  content: Record<string, unknown>;
  evidenceRefs: Array<{ evidenceResourceRef: string; evidenceSha256: string }>;
}

export interface ReviseContractCommand {
  revisionRequestId: string;
  contractId: number;
  contractVersion: number;
  reason: string;
  evidenceResourceRef?: string;
  evidenceSha256?: string;
}

export interface RevokeConsentCommand {
  requestId: string;
  consentType: string;
}

export type InstallmentRequest<T> = AxiosPromise<T>;
