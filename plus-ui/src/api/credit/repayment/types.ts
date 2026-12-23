import type {
  CreditCommand,
  CreditCommandReceiptVO,
  LoanContractVO,
  RepayApplyVO,
  RepayRecordVO,
  RepayScheduleVO
} from '../common/types';
import type { CreditPaymentOrderVO } from '../payment/types';

export interface CreditRepayScheduleQuery extends PageQuery {
  loanContractId?: string | number;
  creditContractId?: string | number;
  period?: number;
  bizStatus?: string;
  params?: Record<string, any>;
}

export interface CreditRepayApplyQuery extends PageQuery {
  applyNo?: string;
  partnerReqNo?: string;
  loanContractId?: string | number;
  creditContractId?: string | number;
  customerId?: string | number;
  processStatus?: string;
  bizStatus?: string;
  params?: Record<string, any>;
}

export interface CreditRepayRecordQuery extends PageQuery {
  repayApplyId?: string | number;
  loanContractId?: string | number;
  creditContractId?: string | number;
  customerId?: string | number;
  payChannel?: string;
  transNo?: string;
  params?: Record<string, any>;
}

export interface CreditRepayDetailVO {
  apply: RepayApplyVO;
  applyVersion?: string;
  loanContract?: LoanContractVO;
  schedules: RepayScheduleVO[];
  paymentOrders: CreditPaymentOrderVO[];
  records: RepayRecordVO[];
}

export interface CreditRepayCommand extends CreditCommand {}

export type CreditRepayCommandReceipt = CreditCommandReceiptVO;
