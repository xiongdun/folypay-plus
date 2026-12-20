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
