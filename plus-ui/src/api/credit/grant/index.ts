import type { AxiosPromise } from '@/utils/api-types';
import type { PageResult } from '@/api/types';
import request from '@/utils/request';
import type {
  CreditAdminReviewVO,
  CreditApplyVO,
  CreditCommandReceiptVO,
  CreditReviewDecision
} from '../common/types';
import type { CreditGrantCommand, CreditGrantDetailVO, CreditGrantQuery } from './types';

const base = '/credit/admin/grant';

export const listCreditGrant = (query?: CreditGrantQuery): AxiosPromise<PageResult<CreditApplyVO>> =>
  request({ url: `${base}/list`, method: 'get', params: query });

export const getCreditGrant = (applyId: string | number): AxiosPromise<CreditGrantDetailVO> =>
  request({ url: `${base}/${applyId}`, method: 'get' });

export const approveCreditGrant = (applyId: string | number, data: CreditGrantCommand): AxiosPromise<CreditCommandReceiptVO> =>
  request({ url: `${base}/${applyId}/approve`, method: 'post', data });

export const rejectCreditGrant = (applyId: string | number, data: CreditGrantCommand): AxiosPromise<CreditCommandReceiptVO> =>
  request({ url: `${base}/${applyId}/reject`, method: 'post', data });

export const requestCreditGrantOverride = (applyId: string | number, data: CreditGrantCommand): AxiosPromise<CreditAdminReviewVO> =>
  request({ url: `${base}/${applyId}/override/request`, method: 'post', data });

export const decideCreditGrantOverride = (reviewId: string | number, data: CreditReviewDecision): AxiosPromise<CreditAdminReviewVO> =>
  request({ url: `${base}/reviews/${reviewId}/decide`, method: 'post', data });
