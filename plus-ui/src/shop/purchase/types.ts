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
}

export interface Collection {
  collectionId: string | number;
  orderNo: string;
  sourceType: 'OFFLINE' | 'ONLINE';
  channel: string;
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

export interface CreditGrantState {
  applyNo?: string;
  latestVersion?: number;
  latestVersionStatus?: string;
  riskStatus?: string;
  riskResult?: string;
  riskFinal?: boolean;
  offerId?: number;
  offerStatus?: string;
  plan?: { amount?: number; term?: number; interestRate?: number; expireTime?: string };
  accepted?: boolean;
  signed?: boolean;
  contractId?: number;
  contractVersion?: number;
  contractEffective?: boolean;
  nextStep?: string;
  requiredConsentType?: string;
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
