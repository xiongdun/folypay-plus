import type { AxiosPromise } from '@/utils/api-types';
import type { PageResult } from '@/api/types';
import request from '@/utils/request';
import type {
  CreditCustomerDetailVO,
  CreditCustomerListItemVO,
  CreditCustomerQuery,
  CreditCustomerSensitiveVO
} from './types';

const base = '/credit/admin/customer';

export const listCreditCustomer = (query?: CreditCustomerQuery): AxiosPromise<PageResult<CreditCustomerListItemVO>> =>
  request({ url: `${base}/list`, method: 'get', params: query });

export const getCreditCustomer = (snapshotId: string | number): AxiosPromise<CreditCustomerDetailVO> =>
  request({ url: `${base}/${snapshotId}`, method: 'get' });

export const getCreditCustomerSensitive = (snapshotId: string | number): AxiosPromise<CreditCustomerSensitiveVO> =>
  request({ url: `${base}/${snapshotId}/sensitive`, method: 'get' });
