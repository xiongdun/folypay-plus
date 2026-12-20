import type { AxiosPromise } from '@/utils/api-types';
import type { PageResult } from '@/api/types';
import request from '@/utils/request';
import type { CreditCommandReceiptVO, LoanApplyVO } from '../common/types';
import type {
  CreditLoanApproveCommand,
  CreditLoanDetailVO,
  CreditLoanDisburseCommand,
  CreditLoanQuery
} from './types';

const base = '/credit/admin/loan';

export const listCreditLoan = (query?: CreditLoanQuery): AxiosPromise<PageResult<LoanApplyVO>> =>
  request({ url: `${base}/list`, method: 'get', params: query });

export const getCreditLoan = (loanApplyId: string | number): AxiosPromise<CreditLoanDetailVO> =>
  request({ url: `${base}/${loanApplyId}`, method: 'get' });

export const approveCreditLoan = (loanApplyId: string | number, data: CreditLoanApproveCommand): AxiosPromise<CreditCommandReceiptVO> =>
  request({ url: `${base}/${loanApplyId}/approve`, method: 'post', data });

export const disburseCreditLoan = (
  loanApplyId: string | number,
  data: CreditLoanDisburseCommand
): AxiosPromise<Record<string, any>> =>
  request({ url: `${base}/${loanApplyId}/disburse`, method: 'post', data });
