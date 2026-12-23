import type {
  CreditApplyVO,
  CreditCommand,
  CreditCommandReceiptVO,
  CreditContractVO,
  CreditLineVO,
  CreditRemoteSummaryVO,
  LoanApplyVO,
  LoanContractVO,
  RepayApplyVO,
  RepayScheduleVO
} from '../common/types';
import type { CreditPaymentOrderVO } from '../payment/types';

export interface CreditLoanQuery extends PageQuery {
  applyNo?: string;
  partnerReqNo?: string;
  customerId?: string | number;
  creditContractId?: string | number;
  processStatus?: string;
  bizStatus?: string;
  params?: Record<string, any>;
}

export interface CreditLoanDetailVO {
  apply: LoanApplyVO;
  applyVersion?: string;
  creditApply?: CreditApplyVO;
  creditContract?: CreditContractVO;
  line?: CreditLineVO;
  loanContracts: LoanContractVO[];
  schedules: RepayScheduleVO[];
  repayApplies: RepayApplyVO[];
  paymentOrders: CreditPaymentOrderVO[];
  riskSummary?: CreditRemoteSummaryVO;
  mallSummary?: CreditRemoteSummaryVO;
}

export interface CreditLoanApproveCommand extends CreditCommand {
  opinion?: string;
}

export interface CreditLoanDisburseCommand extends CreditCommand {}

export type CreditLoanCommandReceipt = CreditCommandReceiptVO;
