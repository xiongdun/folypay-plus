import type {
  CollectionRecordVO,
  CreditCommandReceiptVO,
  LoanContractVO,
  RepayScheduleVO
} from '../common/types';

export interface CreditCollectionQueueQuery extends PageQuery {
  loanContractId?: string | number;
  customerId?: string | number;
  billNo?: string;
  ownerId?: string;
  caseStatus?: string;
  sortField?: string;
}

export interface CreditCollectionQueueItemVO {
  loanContractId: string | number;
  billNo?: string;
  customerId?: string | number;
  principal?: number;
  currency?: string;
  loanStatus?: string;
  overdueScheduleCount?: number;
  earliestDueDate?: string;
  overdueAmount?: number;
  maxOverdueDays?: number;
  caseStatus?: string;
  ownerId?: string;
  ownerName?: string;
  assignedTime?: string;
  nextFollowTime?: string;
  caseVersion?: number;
  latestPromiseDate?: string;
  lastFollowTime?: string;
  lastCollectionTime?: string;
}

export interface CreditCollectionCaseVO {
  caseId?: string | number;
  loanContractId?: string | number;
  status?: string;
  ownerId?: string;
  ownerName?: string;
  assignedTime?: string;
  nextFollowTime?: string;
  version?: number;
  updateTime?: string;
}

export interface CreditCollectionDetailVO {
  loanContract: LoanContractVO;
  collectionCase?: CreditCollectionCaseVO;
  schedules: RepayScheduleVO[];
  records: CollectionRecordVO[];
}

export interface CreditCollectionAttachmentVO {
  recordId: string | number;
  loanContractId?: string | number;
  collectionType?: string;
  collectionResult?: string;
  attachmentUrl?: string;
  recordSource?: string;
  deliveryStatus?: string;
  collectionTime?: string;
}

export interface CreditCollectionClaimCommand {
  requestId: string;
}

export interface CreditCollectionAssignCommand extends CreditCollectionClaimCommand {
  ownerId: string;
  ownerName?: string;
}

export interface CreditCollectionFollowupCommand {
  requestId: string;
  scheduleId?: string | number;
  collectionType: string;
  collectionResult: string;
  promiseDate?: string;
  content: string;
  attachmentUrl?: string;
  nextFollowTime?: string;
  remark?: string;
}

export type CreditCollectionReceipt = CreditCommandReceiptVO;


export interface CreditCollectionAssignStrategyVO extends BaseEntity {
  strategyId: string | number;
  strategyCode: string;
  strategyName?: string;
  versionNo: string;
  conditionJson: string;
  targetOwnerType?: string;
  targetQueueCode?: string;
  targetOwnerId?: string;
  maxCapacity?: number;
  priority?: number;
  strategyStatus?: string;
  effectiveTime?: string;
  remark?: string;
}

export interface CreditCollectionAssignStrategyForm {
  strategyCode: string;
  strategyName?: string;
  versionNo: string;
  conditionJson: string;
  targetOwnerType?: string;
  targetQueueCode?: string;
  targetOwnerId?: string;
  maxCapacity?: number;
  priority?: number;
  remark?: string;
}

export interface CreditCollectionAssignmentVO extends BaseEntity {
  assignmentId: string | number;
  caseId: string | number;
  assignmentType?: string;
  fromOwnerId?: string;
  fromQueueCode?: string;
  toOwnerId?: string;
  toQueueCode?: string;
  toOwnerType?: string;
  strategyVersion?: string;
  reasonCode?: string;
  reason?: string;
  assignedBy?: string;
  assignedTime?: string;
  receiptNo?: string;
  remark?: string;
}

export interface CreditCollectionPromiseVO extends BaseEntity {
  promiseId: string | number;
  promiseNo?: string;
  caseId: string | number;
  loanContractId: string | number;
  customerId?: string | number;
  promiseDate?: string;
  promiseAmount?: number;
  currency?: string;
  contactChannel?: string;
  promiseStatus?: string;
  collectorId?: string;
  keptTime?: string;
  brokenTime?: string;
  remark?: string;
}

export interface CreditCollectionPromiseForm {
  promiseId?: string | number;
  caseId: string | number;
  loanContractId: string | number;
  customerId?: string | number;
  promiseDate?: string;
  promiseAmount?: number;
  contactChannel?: string;
  collectorId?: string;
  operator?: string;
  reason?: string;
  repaidAmount?: number;
  paidTime?: string;
}

export interface StructuredCollectionRecordForm {
  requestId: string;
  caseId?: string | number;
  loanContractId: string | number;
  customerId?: string | number;
  scheduleId?: string | number;
  overdueDays?: number;
  collectionType: string;
  collectionChannel?: string;
  collector?: string;
  contactIdentity: string;
  contactResult: string;
  collectionResult?: string;
  rejectReason?: string;
  promiseDate?: string;
  promiseAmount?: number;
  complaintFlag?: boolean;
  lostContactFlag?: boolean;
  wrongNumberFlag?: boolean;
  partialRepaymentFlag?: boolean;
  nonSelfFlag?: boolean;
  nextFollowTime?: string;
  content?: string;
  attachmentUrl?: string;
  remark?: string;
}

export interface CollectionPerformanceQuery {
  fromTime?: string;
  toTime?: string;
  dimension?: "COLLECTOR" | "TEAM" | "AGENCY";
  agingBucket?: string;
  ownerType?: string;
}

export interface CollectionPerformanceVO {
  dimension: string;
  groupKey: string;
  groupName?: string;
  ownerType?: string;
  caseCount: number;
  activeCaseCount: number;
  closedCaseCount: number;
  contactedCaseCount: number;
  complaintCaseCount: number;
  promiseCount: number;
  keptPromiseCount: number;
  brokenPromiseCount: number;
  contactRate: number;
  promiseRate: number;
  keptRate: number;
  migrationRate: number;
  complaintRate: number;
  overdueAmount: number;
  recoveredAmount: number;
  recoveryRate: number;
  averageHandleHours: number;
}

export interface CollectionPerformanceDetailVO {
  caseId: string | number;
  loanContractRef?: string;
  customerRef?: string;
  ownerId?: string;
  ownerType?: string;
  queueCode?: string;
  caseStatus?: string;
  overdueDays?: number;
  overdueAmount?: number;
  recoveredAmount?: number;
  promiseCount?: number;
  keptPromiseCount?: number;
  complaintFlag?: boolean;
  lastCollectionResult?: string;
  contactMasked?: string;
  sensitiveMasked?: boolean;
}
