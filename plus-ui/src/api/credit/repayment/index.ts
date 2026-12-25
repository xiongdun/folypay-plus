import type { AxiosPromise } from '@/utils/api-types';
import type { PageResult } from '@/api/types';
import request from '@/utils/request';
import type { CreditCommandReceiptVO, RepayApplyVO, RepayRecordVO, RepayScheduleVO } from '../common/types';
import type {
  CreditRepayApplyQuery,
  CreditRepayCommand,
  CreditRepayDetailVO,
  CreditRepayRecordQuery,
  CreditRepayScheduleQuery
} from './types';

const base = '/credit/admin/repayment';

export const listCreditRepaySchedule = (query?: CreditRepayScheduleQuery): AxiosPromise<PageResult<RepayScheduleVO>> =>
  request({ url: `${base}/schedule/list`, method: 'get', params: query });

export const listCreditOverdueSchedule = (query?: CreditRepayScheduleQuery): AxiosPromise<PageResult<RepayScheduleVO>> =>
  request({ url: `${base}/overdue/list`, method: 'get', params: query });

export const listCreditRepayApply = (query?: CreditRepayApplyQuery): AxiosPromise<PageResult<RepayApplyVO>> =>
  request({ url: `${base}/apply/list`, method: 'get', params: query });

export const listCreditPendingPosting = (query?: CreditRepayApplyQuery): AxiosPromise<PageResult<RepayApplyVO>> =>
  request({ url: `${base}/pending-posting`, method: 'get', params: query });

export const getCreditRepay = (repayApplyId: string | number): AxiosPromise<CreditRepayDetailVO> =>
  request({ url: `${base}/apply/${repayApplyId}`, method: 'get' });

export const listCreditRepayRecord = (query?: CreditRepayRecordQuery): AxiosPromise<PageResult<RepayRecordVO>> =>
  request({ url: `${base}/record/list`, method: 'get', params: query });

export const verifyCreditRepay = (repayApplyId: string | number, data: CreditRepayCommand): AxiosPromise<CreditCommandReceiptVO> =>
  request({ url: `${base}/apply/${repayApplyId}/verify`, method: 'post', data });

export const deductCreditRepay = (repayApplyId: string | number, data: CreditRepayCommand): AxiosPromise<Record<string, any>> =>
  request({ url: `${base}/apply/${repayApplyId}/deduct`, method: 'post', data });

export const cancelCreditRepay = (repayApplyId: string | number, data: CreditRepayCommand): AxiosPromise<CreditCommandReceiptVO> =>
  request({ url: `${base}/apply/${repayApplyId}/cancel`, method: 'post', data });
