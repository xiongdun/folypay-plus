export type StoreId = string | number;

export interface StoreEmployee {
  employeeId: StoreId;
  employeeName: string;
}

export interface StoreOption {
  storeId: StoreId;
  storeName: string;
  address?: string;
  status?: 'ENABLED' | 'DISABLED';
}

export interface StoreLoginResult {
  loginContext: string;
  expiresIn: number;
  employeeId: StoreId;
  employeeName: string;
  stores: StoreOption[];
  selectionRequired: boolean;
}

export interface StoreLoginContext {
  loginContext: string;
  expiresIn: number;
  employee: StoreEmployee;
  stores: StoreOption[];
  issuedAt: number;
}

export interface StoreSession {
  accessToken: string;
  expireIn: number;
  employeeId: StoreId;
  storeId: StoreId;
  clientType: 'STORE_PC';
}

export interface StoreLoginCommand {
  username: string;
  password: string;
}

export interface StoreSelectCommand {
  loginContext: string;
  storeId: StoreId;
  clientId: string;
}

/** 轻量代客下单命令；customerName/document/vin 等字段仅旧版表单兼容保留。 */
export interface StoreOrderCommand {
  requestId: string;
  goodsId: StoreId;
  quantity: number;
  customerPhone: string;
  customerPhoneConfirm?: string;
  payType?: 'FULL' | 'INSTALLMENT';
  customerName?: string;
  documentType?: string;
  documentNumber?: string;
  downPayment?: number;
  installmentTerm?: number;
  vin?: string;
}

/** 与 StoreWorkbenchModels.OrderSummary 一致；列表和建单均返回该摘要。 */
export interface StoreOrderSummary {
  orderId: StoreId;
  orderNo: string;
  status: string;
  customerName: string;
  customerPhone: string;
  storeId: StoreId;
  employeeId: StoreId;
  source: string;
  vin: string;
  purchaseProcessId?: StoreId | null;
  processNo?: string | null;
  payType?: string;
  goodsNameZh?: string;
  goodsNameEs?: string;
  goodsNameEn?: string;
  goodsQuantity?: number;
  loanRequestId?: string;
  billNo?: string;
  createTime: string;
  updatedAt?: string;
  claimStatus?: string;
  collectionSource?: string;
  totalAmount?: number | string;
  downPayment?: number | string;
  installmentAmount?: number | string;
  installmentTerm?: number;
  deliverTime?: string;
  curpLast4?: string;
}

export type StoreProgressStep =
  | 'CREATED'
  | 'PENDING_PAYMENT'
  | 'READY'
  | 'COLLECTION_PENDING'
  | 'PAID'
  | 'DELIVERY'
  | 'DELIVERY_PENDING'
  | 'DELIVERY_CONFIRMED'
  | 'DISBURSEMENT'
  | 'REPAYMENT'
  | 'COMPLETED'
  | 'EXCEPTION'
  | 'CANCELLED'
  | 'REJECTED'
  | 'UNKNOWN';

export interface StoreTimelineItem {
  eventId: string;
  step: StoreProgressStep;
  status: string;
  occurredAt: string;
  occurredAtEpochMs?: number;
  version: number;
  reached: boolean;
  description?: string;
}

export interface StoreTimelineEntry {
  code: string;
  label: string;
  rank: number;
  reached: boolean;
  occurredAt?: string;
  occurredAtEpochMs?: number;
}

export interface StoreTimelineResponse {
  orderNo: string;
  currentStatus: string;
  currentStep?: StoreProgressStep;
  currentRank: number;
  entries: StoreTimelineEntry[];
}

export type EvidenceImageCode = 'VIN' | 'STAMP' | 'FRONT' | 'REAR' | 'LEFT' | 'RIGHT';

/** 与 RemoteStoreEvidenceFile 一致，不包含永久 URL。 */
export interface StoreEvidenceFile {
  resourceRef: string;
  sha256: string;
  evidenceType: EvidenceImageCode;
  size: number;
}

export interface EvidenceDraft {
  orderNo: string;
  vin: string;
  images: Partial<Record<EvidenceImageCode, string>>;
  emergencyContactName: string;
  emergencyContactPhone: string;
  emergencyContactRelationship?: string;
  authorizationConfirmed: boolean;
  version: number;
  previousVersion?: number;
  status?: 'DRAFT' | 'LOCKED' | 'CORRECTION';
  correctionReason?: string;
}

/** 全款收款尝试的可见事实，与后端 CollectionVo 对齐。 */
export interface StoreCollection {
  collectionId: StoreId;
  collectionNo?: string;
  orderId?: StoreId;
  orderNo: string;
  storeId?: StoreId;
  sourceType: 'OFFLINE' | 'ONLINE' | string;
  channel: string;
  provider?: string;
  amount: number | string;
  currency: string;
  status: string;
  requestId?: string;
  evidenceRef?: string;
  paidAt?: string;
  registeredAt?: string;
  failureMessage?: string;
  rejectReason?: string;
}

export interface DeliveryCheck {
  canDeliver: boolean;
  missingItems: string[];
  blockers: string[];
  confirmationToken?: string;
  evidenceVersion?: number;
}

export type DeliveryStatus = 'PENDING' | 'ACCEPTED' | 'CONFIRMED' | 'PROCESSING' | 'SUCCESS' | 'FAILED' | 'UNKNOWN';

export interface StoreDelivery {
  orderNo: string;
  deliveryRequestId: string;
  status: DeliveryStatus;
  evidenceVersion?: number;
  loanRequestId?: string;
  billNo?: string;
  recoveryReason?: string;
}

/** 页面投影；原始字段来自 OrderSummary，进度只来自 TimelineResponse。 */
export interface StoreOrder extends StoreOrderSummary {
  currentStep: StoreProgressStep;
  version: number;
  timeline: StoreTimelineItem[];
  /** 服务端返回的完整节点（含未到达节点），用于代客订单八节点只读时间线。 */
  timelineEntries?: StoreTimelineEntry[];
  evidence?: EvidenceDraft;
  deliveryCheck?: DeliveryCheck;
  delivery?: StoreDelivery;
}

export interface StoreOrderQuery {
  status?: string;
  orderNo?: string;
  pickupOnly?: boolean;
  customer?: string;
  beginTime?: string;
  endTime?: string;
}

export interface StoreOverview {
  totalOrders: number;
  pendingCredit: number;
  readyToDeliver: number;
  disbursing: number;
  repaying: number;
  todayAssistedOrders?: number;
  pendingCustomerAction?: number;
  readyForPickup?: number;
  deliveredThisMonth?: number;
  inProgressOrders?: StoreOrderSummary[];
}

export type UploadTicketStatus = 'NONE' | 'NEW' | 'ACTIVE' | 'USED' | 'EXPIRED' | 'REVOKED';

export interface UploadTicket {
  orderNo: string;
  ticket: string;
  status: UploadTicketStatus;
  generation: number;
  expiresAt: string;
  expiresAtEpochMs?: number;
  usedAt?: string;
  revokedAt?: string;
}

export interface UploadSession {
  uploadSession: string;
  orderNo: string;
  expiresAt: string;
  expiresAtEpochMs?: number;
  evidence: EvidenceDraft;
}

export interface EvidenceSaveCommand {
  orderNo: string;
  expectedVersion: number;
  vin: string;
  emergencyContactName: string;
  emergencyContactPhone: string;
  emergencyContactRelationship?: string;
  authorizationConfirmed: boolean;
  images: Partial<Record<EvidenceImageCode, string>>;
  correctionReason?: string;
}

export interface DeliveryCommand {
  deliveryRequestId: string;
  evidenceVersion: number;
  confirmationToken: string;
}

export interface StoreCatalogItem {
  goodsId: StoreId;
  modelNameZh?: string;
  modelNameEs?: string;
  modelNameEn?: string;
  model?: string;
  configuration?: string;
  colors?: string[];
  price?: number | string;
  currency?: string;
  minDownPayment?: number | string;
  source?: string;
  realtime?: boolean;
  snapshotAt?: string;
}

export interface StoreCatalogResponse {
  items: StoreCatalogItem[];
  source: 'FOAL' | 'LOCAL' | string;
  realtime: boolean;
  snapshotAt?: string;
  message?: string;
}

export interface StoreAssistedResult {
  order: StoreOrderSummary;
  claimUrl: string;
  appDownloadUrl: string;
}

export interface StorePickupCommand {
  deliveryRequestId: string;
  expectedVersion?: number;
  vin: string;
  identityConfirmed: boolean;
  downPaymentConfirmed: boolean;
  emergencyContactName?: string;
  emergencyContactPhone?: string;
  emergencyContactRelationship?: string;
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
