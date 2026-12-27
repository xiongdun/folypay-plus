import type { AxiosPromise } from '@/utils/api-types';
import { storeRequest } from '@/store/utils/request';
import { createRequestId } from '@/utils/crypto';

const base = '/mall/store/workbench';

export interface StoreGoodsOption {
  goodsId: string | number;
  goodsCode?: string;
  brand?: string;
  nameEs?: string;
  nameZh?: string;
  nameEn?: string;
  price?: number | string;
  stockQuantity?: number;
}

export function listFlowGoods(): AxiosPromise<StoreGoodsOption[]> {
  return storeRequest({ url: `${base}/purchase-goods/options`, method: 'get' });
}

export function getFlowStatus(processNo: string): AxiosPromise<{ processNo: string; code: string; label: string; orderNo?: string }> {
  return storeRequest({ url: `${base}/purchase-processes/${encodeURIComponent(processNo)}/status`, method: 'get' });
}

export function verifyPurchaseVisit(processNo: string, data: { passCode: string; requestId: string }): AxiosPromise<any> {
  return storeRequest({ url: `${base}/purchase-processes/${encodeURIComponent(processNo)}/visit-passes/verify`, method: 'post', data, headers: { repeatSubmit: false } });
}
export function createFlowOrder(processNo: string, data: Record<string, unknown>): AxiosPromise<any> {
  return storeRequest({ url: `${base}/purchase-processes/${encodeURIComponent(processNo)}/orders`, method: 'post', data, headers: { repeatSubmit: false } });
}
export function registerFlowOfflineCollection(orderNo: string, data: Record<string, unknown>): AxiosPromise<any> {
  return storeRequest({ url: `${base}/purchase-collections/orders/${encodeURIComponent(orderNo)}/offline`, method: 'post', data, headers: { repeatSubmit: false } });
}
export function registerFlowDelivery(processNo: string, orderNo: string, data: Record<string, unknown>): AxiosPromise<any> {
  return storeRequest({ url: `${base}/purchase-processes/${encodeURIComponent(processNo)}/orders/${encodeURIComponent(orderNo)}/deliveries`, method: 'post', data, headers: { repeatSubmit: false } });
}

export function registerFlowOnlineRefund(orderNo: string, collectionId: string | number, data: Record<string, unknown>): AxiosPromise<any> {
  return storeRequest({ url: `${base}/purchase-collections/orders/${encodeURIComponent(orderNo)}/online-refunds/${collectionId}`, method: 'post', data, headers: { repeatSubmit: false } });
}

export function flowRequestId(prefix: string): string {
  return createRequestId(prefix);
}
