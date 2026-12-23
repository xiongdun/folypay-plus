import type {
  CreditAdminReviewVO,
  CreditCommand,
  CreditCommandReceiptVO,
  CreditContractVO,
  CreditLineLogVO,
  CreditLineVO
} from '../common/types';

export interface CreditLineQuery extends PageQuery {
  customerId?: string | number;
  creditContractId?: string | number;
  productId?: string | number;
  bizStatus?: string;
  params?: Record<string, any>;
}

export interface CreditLineAdminDetailVO {
  line: CreditLineVO;
  contract?: CreditContractVO;
  logs: CreditLineLogVO[];
  reviews: CreditAdminReviewVO[];
}

export interface CreditLineAdjustCommand extends CreditCommand {
  targetTotal: number;
}

export type CreditLineCommand = CreditCommand;
export type CreditLineCommandReceipt = CreditCommandReceiptVO;
