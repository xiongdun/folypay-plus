import type {
  ApproveLogVO,
  CreditAdminReviewVO,
  CreditApplyVO,
  CreditCommand,
  CreditCommandReceiptVO,
  CreditContractVO,
  CreditLineVO,
  CreditRemoteSummaryVO
} from '../common/types';

export interface CreditGrantQuery extends PageQuery {
  applyNo?: string;
  partnerReqNo?: string;
  mallOrderNo?: string;
  customerId?: string | number;
  productId?: string | number;
  processStatus?: string;
  bizStatus?: string;
  riskResult?: string;
  riskFinalFlag?: string;
  params?: Record<string, any>;
}

export interface CreditGrantDetailVO {
  apply: CreditApplyVO;
  applyVersion?: string;
  currentOfferStatus?: string;
  currentOfferVersion?: number;
  currentOfferDeadline?: string;
  currentOfferCanRenew?: boolean;
  serverTime?: string;
  contract?: CreditContractVO;
  line?: CreditLineVO;
  approvals: ApproveLogVO[];
  riskSummary?: CreditRemoteSummaryVO;
  mallSummary?: CreditRemoteSummaryVO;
  reviews: CreditAdminReviewVO[];
}

export interface CreditGrantCommand extends CreditCommand {
  opinion?: string;
  approveAmount?: number;
  approveTerm?: number;
  approveRate?: number;
  adjustReason?: string;
}

export type CreditGrantCommandReceipt = CreditCommandReceiptVO;
