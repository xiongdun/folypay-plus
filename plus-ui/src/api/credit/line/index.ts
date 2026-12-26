import type { AxiosPromise } from '@/utils/api-types';
import type { PageResult } from '@/api/types';
import request from '@/utils/request';
import type { CreditAdminReviewVO, CreditCommandReceiptVO, CreditLineLogVO, CreditLineVO, CreditReviewDecision } from '../common/types';
import type { CreditLineAdjustCommand, CreditLineAdminDetailVO, CreditLineCommand, CreditLineQuery } from './types';

const base = '/credit/admin/line';

export const listCreditLine = (query?: CreditLineQuery): AxiosPromise<PageResult<CreditLineVO>> =>
  request({ url: `${base}/list`, method: 'get', params: query });

export const getCreditLine = (lineId: string | number): AxiosPromise<CreditLineAdminDetailVO> =>
  request({ url: `${base}/${lineId}`, method: 'get' });

export const listCreditLineLogs = (lineId: string | number): AxiosPromise<CreditLineLogVO[]> =>
  request({ url: `${base}/${lineId}/logs`, method: 'get' });

export const requestCreditLineAdjust = (lineId: string | number, data: CreditLineAdjustCommand): AxiosPromise<CreditAdminReviewVO> =>
  request({ url: `${base}/${lineId}/adjust`, method: 'post', data });

export const decideCreditLineAdjust = (reviewId: string | number, data: CreditReviewDecision): AxiosPromise<CreditAdminReviewVO> =>
  request({ url: `${base}/reviews/${reviewId}/decide`, method: 'post', data });

export const freezeCreditLine = (lineId: string | number, data: CreditLineCommand): AxiosPromise<CreditCommandReceiptVO> =>
  request({ url: `${base}/${lineId}/freeze`, method: 'post', data });

export const unfreezeCreditLine = (lineId: string | number, data: CreditLineCommand): AxiosPromise<CreditCommandReceiptVO> =>
  request({ url: `${base}/${lineId}/unfreeze`, method: 'post', data });


export const requestCreditLineLimitAdjust = (data: Record<string, unknown>): AxiosPromise<Record<string, unknown>> =>
  request({ url: `${base}/limit-adjust`, method: 'post', data });

export const getCreditLineLimitAdjust = (requestId: string): AxiosPromise<Record<string, unknown>> =>
  request({ url: `${base}/limit-adjust/${encodeURIComponent(requestId)}`, method: 'get' });
