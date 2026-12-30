import type { PageResult } from '@/api/types';
import type { AxiosPromise } from '@/utils/api-types';
import request from '@/utils/request';
import type {
  MallCollectionOrderId,
  MallCollectionOrderOpsDetailVO,
  MallCollectionOrderOpsVO,
  MallCollectionOrderQuery
} from './types';

const base = '/mall/collection/order';

/** 商城全款收款后台只读查询，与信贷 payment/order 相互独立。 */
export function listMallCollectionOrder(query?: MallCollectionOrderQuery): AxiosPromise<PageResult<MallCollectionOrderOpsVO>> {
  return request({ url: `${base}/list`, method: 'get', params: query });
}

export function getMallCollectionOrder(collectionId: MallCollectionOrderId): AxiosPromise<MallCollectionOrderOpsDetailVO> {
  return request({ url: `${base}/${collectionId}`, method: 'get' });
}
