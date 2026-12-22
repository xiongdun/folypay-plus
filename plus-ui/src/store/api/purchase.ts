import type { AxiosPromise } from '@/utils/api-types';
import { storeRequest } from '@/store/utils/request';

const base = '/mall/store/workbench';

export function verifyPurchaseVisit(processNo: string, data: { passCode: string; requestId: string }): AxiosPromise<any> {
  return storeRequest({ url: `${base}/purchase-processes/${encodeURIComponent(processNo)}/visit-passes/verify`, method: 'post', data });
}
export function createFlowOrder(processNo: string, data: Record<string, unknown>): AxiosPromise<any> {
  return storeRequest({ url: `${base}/purchase-processes/${encodeURIComponent(processNo)}/orders`, method: 'post', data });
}
export function registerFlowOfflineCollection(orderNo: string, data: Record<string, unknown>): AxiosPromise<any> {
  return storeRequest({ url: `${base}/purchase-collections/orders/${encodeURIComponent(orderNo)}/offline`, method: 'post', data });
}
export function registerFlowDelivery(processNo: string, orderNo: string, data: Record<string, unknown>): AxiosPromise<any> {
  return storeRequest({ url: `${base}/purchase-processes/${encodeURIComponent(processNo)}/orders/${encodeURIComponent(orderNo)}/deliveries`, method: 'post', data });
}

export function flowRequestId(prefix: string): string {
  return `${prefix}-${crypto.randomUUID()}`;
}
