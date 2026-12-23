import type { AxiosPromise } from '@/utils/api-types';
import type { PageResult } from '@/api/types';
import request from '@/utils/request';
import type { CreditCommand, CreditCommandReceiptVO } from '../common/types';
import type { CreditProductForm, CreditProductQuery, CreditProductVO } from './types';

const base = '/credit/admin/product';

export const listCreditProduct = (query?: CreditProductQuery): AxiosPromise<PageResult<CreditProductVO>> =>
  request({ url: `${base}/list`, method: 'get', params: query });

export const getCreditProduct = (productId: string | number): AxiosPromise<CreditProductVO> =>
  request({ url: `${base}/${productId}`, method: 'get' });

export const addCreditProduct = (data: CreditProductForm): AxiosPromise<void> =>
  request({ url: base, method: 'post', data });

export const updateCreditProduct = (data: CreditProductForm): AxiosPromise<void> =>
  request({ url: base, method: 'put', data });

export const onShelfCreditProduct = (productId: string | number, data: CreditCommand): AxiosPromise<CreditCommandReceiptVO> =>
  request({ url: `${base}/${productId}/on-shelf`, method: 'post', data });

export const offShelfCreditProduct = (productId: string | number, data: CreditCommand): AxiosPromise<CreditCommandReceiptVO> =>
  request({ url: `${base}/${productId}/off-shelf`, method: 'post', data });

export const archiveCreditProduct = (productId: string | number, data: CreditCommand): AxiosPromise<CreditCommandReceiptVO> =>
  request({ url: `${base}/${productId}/archive`, method: 'post', data });
