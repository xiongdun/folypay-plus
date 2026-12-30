import type { AxiosPromise } from '@/utils/api-types';
import type { OrderEvidenceCatalog } from '@/types/orderEvidence';
import { STORE_CLIENT_ID } from '@/store/constants';
import { publicUploadRequest, storeRequest } from '@/store/utils/request';
import type {
  DeliveryCheck,
  DeliveryCommand,
  EvidenceDraft,
  StoreEvidenceFile,
  EvidenceImageCode,
  EvidenceSaveCommand,
  StoreLoginCommand,
  StoreLoginResult,
  StoreOrderCommand,
  StoreOrderQuery,
  StoreOrderSummary,
  StoreOverview,
  StoreSelectCommand,
  StoreSession,
  StoreDelivery,
  StoreTimelineResponse,
  UploadSession,
  StoreCatalogResponse,
  StoreAssistedResult,
  StoreCollection,
  StorePickupCommand
} from './types';

const workbench = '/mall/store/workbench';
const upload = '/mall/store/upload';
const auth = '/auth/store/auth';

export function storeLogin(data: StoreLoginCommand): AxiosPromise<StoreLoginResult> {
  return publicUploadRequest<StoreLoginResult>({
    url: `${auth}/login`,
    method: 'post',
    data: { ...data, clientId: STORE_CLIENT_ID },
    headers: { isEncrypt: 'true', repeatSubmit: false }
  });
}

export function selectStore(data: StoreSelectCommand): AxiosPromise<StoreSession> {
  return publicUploadRequest<StoreSession>({
    url: `${auth}/select-store`,
    method: 'post',
    data,
    headers: { isEncrypt: 'true', repeatSubmit: false }
  });
}

export function storeLogout(): AxiosPromise<void> {
  return storeRequest<void>({ url: `${auth}/logout`, method: 'post', headers: { repeatSubmit: false } });
}

export function getStoreOverview(): AxiosPromise<StoreOverview> {
  return storeRequest<StoreOverview>({ url: `${workbench}/overview`, method: 'get' });
}

export function getStoreOrders(query: StoreOrderQuery): AxiosPromise<StoreOrderSummary[]> {
  return storeRequest<StoreOrderSummary[]>({ url: `${workbench}/orders`, method: 'get', params: query });
}

export function createStoreOrder(data: StoreOrderCommand): AxiosPromise<StoreOrderSummary> {
  return storeRequest<StoreOrderSummary>({
    url: `${workbench}/orders`,
    method: 'post',
    data,
    headers: { isEncrypt: 'true', repeatSubmit: false }
  });
}

export function getStoreOrder(orderNo: string): AxiosPromise<StoreOrderSummary> {
  return storeRequest<StoreOrderSummary>({ url: `${workbench}/orders/${encodeURIComponent(orderNo)}`, method: 'get' });
}

export function getStoreCatalog(): AxiosPromise<StoreCatalogResponse> {
  return storeRequest<StoreCatalogResponse>({ url: `${workbench}/catalog`, method: 'get' });
}

export function getStoreAssistedResult(orderNo: string): AxiosPromise<StoreAssistedResult> {
  return storeRequest<StoreAssistedResult>({ url: `${workbench}/orders/${encodeURIComponent(orderNo)}/result`, method: 'get' });
}

export function getStoreCollections(orderNo: string): AxiosPromise<StoreCollection[]> {
  return storeRequest<StoreCollection[]>({ url: `${workbench}/orders/${encodeURIComponent(orderNo)}/collections`, method: 'get' });
}

export function registerStoreOfflineCollection(
  orderNo: string,
  data: { requestId: string; channel: string; amount: number; currency: string; evidenceRef: string }
): AxiosPromise<StoreCollection> {
  return storeRequest<StoreCollection>({
    url: `${workbench}/purchase-collections/orders/${encodeURIComponent(orderNo)}/offline`,
    method: 'post',
    data,
    headers: { repeatSubmit: false }
  });
}

export function confirmStorePickup(orderNo: string, data: StorePickupCommand): AxiosPromise<StoreDelivery> {
  return storeRequest<StoreDelivery>({
    url: `${workbench}/orders/${encodeURIComponent(orderNo)}/pickup`,
    method: 'post',
    data,
    headers: { isEncrypt: 'true', repeatSubmit: false }
  });
}

export function getStoreTimeline(orderNo: string): AxiosPromise<StoreTimelineResponse> {
  return storeRequest<StoreTimelineResponse>({ url: `${workbench}/orders/${encodeURIComponent(orderNo)}/timeline`, method: 'get' });
}

export function getCurrentUploadTicket(orderNo: string): AxiosPromise<{ status: 'NONE' | 'NEW' | 'USED' | 'EXPIRED' | 'REVOKED'; expiresAt?: string; expiresAtEpochMs?: number; generation?: number }> {
  return storeRequest({ url: `${workbench}/orders/${encodeURIComponent(orderNo)}/upload-tickets/current`, method: 'get' });
}

export function createUploadTicket(orderNo: string): AxiosPromise<{ ticket: string; expiresAt: string; expiresAtEpochMs?: number; generation: number }> {
  return storeRequest({
    url: `${workbench}/orders/${encodeURIComponent(orderNo)}/upload-tickets`,
    method: 'post',
    data: {},
    headers: { repeatSubmit: false }
  });
}

export function revokeUploadTicket(orderNo: string): AxiosPromise<void> {
  return storeRequest<void>({ url: `${workbench}/orders/${encodeURIComponent(orderNo)}/upload-tickets/current`, method: 'delete' });
}

export function getStoreEvidence(orderNo: string): AxiosPromise<EvidenceDraft> {
  return storeRequest<EvidenceDraft>({ url: `${workbench}/orders/${encodeURIComponent(orderNo)}/evidence`, method: 'get' });
}

export function saveStoreEvidence(orderNo: string, data: EvidenceSaveCommand): AxiosPromise<EvidenceDraft> {
  return storeRequest<EvidenceDraft>({
    url: `${workbench}/orders/${encodeURIComponent(orderNo)}/evidence`,
    method: 'put',
    data,
    headers: { repeatSubmit: false }
  });
}

export function correctStoreEvidence(orderNo: string, data: EvidenceSaveCommand): AxiosPromise<EvidenceDraft> {
  return storeRequest<EvidenceDraft>({
    url: `${workbench}/orders/${encodeURIComponent(orderNo)}/evidence/corrections`,
    method: 'post',
    data,
    headers: { repeatSubmit: false }
  });
}

export function getDeliveryPrecheck(orderNo: string): AxiosPromise<DeliveryCheck> {
  return storeRequest<DeliveryCheck>({ url: `${workbench}/orders/${encodeURIComponent(orderNo)}/delivery/precheck`, method: 'get' });
}

export function confirmStoreDelivery(orderNo: string, data: DeliveryCommand): AxiosPromise<StoreDelivery> {
  return storeRequest<StoreDelivery>({
    url: `${workbench}/orders/${encodeURIComponent(orderNo)}/delivery`,
    method: 'post',
    data,
    headers: { isEncrypt: 'true', repeatSubmit: false }
  });
}

export function getStoreDelivery(orderNo: string, deliveryRequestId: string): AxiosPromise<StoreDelivery> {
  return storeRequest<StoreDelivery>({
    url: `${workbench}/orders/${encodeURIComponent(orderNo)}/delivery`,
    method: 'get',
    params: { deliveryRequestId }
  });
}

export function recoverStoreDelivery(orderNo: string, deliveryRequestId: string): AxiosPromise<StoreDelivery> {
  return storeRequest<StoreDelivery>({
    url: `${workbench}/orders/${encodeURIComponent(orderNo)}/delivery/recover`,
    method: 'post',
    params: { deliveryRequestId },
    headers: { repeatSubmit: false }
  });
}

export function getStoreEvidenceFileUrl(mallOrderNo: string, resourceRef: string): AxiosPromise<string> {
  return storeRequest<string>({ url: '/resource/store/workbench/files/url', method: 'get', params: { mallOrderNo, resourceRef } });
}

export function getStoreEvidenceAssets(orderNo: string): AxiosPromise<OrderEvidenceCatalog> {
  return storeRequest<OrderEvidenceCatalog>({
    url: `${workbench}/orders/${encodeURIComponent(orderNo)}/evidence-assets`,
    method: 'get'
  });
}

/** 携带门店会话读取订单影像内容，避免依赖 img 匿名请求被网关登录校验拦截。 */
export async function fetchStoreEvidencePreview(url: string): Promise<Blob> {
  return (await storeRequest<Blob>({ url, method: 'get', responseType: 'blob' })) as unknown as Blob;
}

export function exchangeUploadTicket(ticket: string): AxiosPromise<UploadSession> {
  return publicUploadRequest<UploadSession>({ url: `${upload}/exchange`, method: 'post', data: { ticket }, headers: { repeatSubmit: false } });
}

export function getUploadEvidence(sessionToken: string, orderNo: string): AxiosPromise<EvidenceDraft> {
  return publicUploadRequest<EvidenceDraft>({
    url: `${upload}/evidence`,
    method: 'get',
    params: { orderNo },
    headers: { 'X-Store-Upload-Session': sessionToken }
  });
}

export function saveUploadEvidence(sessionToken: string, data: EvidenceSaveCommand): AxiosPromise<EvidenceDraft> {
  return publicUploadRequest<EvidenceDraft>({
    url: `${upload}/evidence`,
    method: 'put',
    data,
    headers: { 'X-Store-Upload-Session': sessionToken, repeatSubmit: false }
  });
}

export function uploadStoreEvidenceFile(
  sessionToken: string,
  file: File,
  evidenceType: EvidenceImageCode,
  mallOrderNo: string
): AxiosPromise<StoreEvidenceFile> {
  const data = new FormData();
  data.append('file', file);
  data.append('evidenceType', evidenceType);
  data.append('mallOrderNo', mallOrderNo);
  return publicUploadRequest<StoreEvidenceFile>({
    url: '/resource/store/upload/files',
    method: 'post',
    data,
    headers: { 'X-Store-Upload-Session': sessionToken, repeatSubmit: false }
  });
}

export function getUploadEvidenceFileUrl(sessionToken: string, mallOrderNo: string, resourceRef: string): AxiosPromise<string> {
  return publicUploadRequest<string>({
    url: '/resource/store/upload/files/url',
    method: 'get',
    params: { mallOrderNo, resourceRef },
    headers: { 'X-Store-Upload-Session': sessionToken }
  });
}
