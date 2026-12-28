import type { AxiosPromise } from '@/utils/api-types';
import { shopRequest } from '@/shop/utils/shopRequest';
import { createRequestId } from '@/utils/crypto';
import type { AssistedClaimResult, Collection, CreditDraft, CreditGrantState, Delivery, PendingAssistedOrder, PurchaseOrder, PurchaseProcess, PurchaseProgress, Refund, VehicleEvidence, VisitPass } from './types';
import type { InstallmentBehaviorReport, InstallmentDeviceInfo } from '@/shop/installment/types';

const base = '/mall/app';

export function createPurchaseProcess(data: {
  requestId: string;
  entryType: 'APPOINTMENT_VISIT' | 'BUY_IN_STORE';
  targetStoreId: string | number;
  targetGoodsId: string | number;
  intendedPayType?: 'FULL' | 'INSTALLMENT';
}): AxiosPromise<PurchaseProcess> {
  return shopRequest({ url: `${base}/purchase-process`, method: 'post', data, headers: { repeatSubmit: false } });
}

export function getPurchaseProcess(processNo: string): AxiosPromise<PurchaseProcess> {
  return shopRequest({ url: `${base}/purchase-process/${encodeURIComponent(processNo)}`, method: 'get' });
}

export function generateVisitPass(processNo: string): AxiosPromise<VisitPass> {
  return shopRequest({ url: `${base}/purchase-process/${encodeURIComponent(processNo)}/visit-pass`, method: 'post', data: {} });
}

export function getProcessOrders(processNo: string): AxiosPromise<PurchaseOrder[]> {
  return shopRequest({ url: `${base}/purchase-process/${encodeURIComponent(processNo)}/orders`, method: 'get' });
}

export function getPurchaseProgress(processNo: string): AxiosPromise<PurchaseProgress> {
  return shopRequest({ url: `${base}/purchase-process/${encodeURIComponent(processNo)}/progress`, method: 'get' });
}

export function retryPurchaseLoan(processNo: string, orderNo: string): AxiosPromise<PurchaseProgress> {
  return shopRequest({
    url: `${base}/purchase-process/${encodeURIComponent(processNo)}/orders/${encodeURIComponent(orderNo)}/loan/retry`,
    method: 'post',
    data: {}
  });
}

export function getCollections(orderNo: string): AxiosPromise<Collection[]> {
  return shopRequest({ url: `${base}/purchase-collections/orders/${encodeURIComponent(orderNo)}/collections`, method: 'get' });
}

export function decideCollection(orderNo: string, collectionId: string | number, data: { requestId: string; confirmed: boolean; reason?: string }): AxiosPromise<Collection> {
  return shopRequest({ url: `${base}/purchase-collections/orders/${encodeURIComponent(orderNo)}/collections/${collectionId}/decision`, method: 'post', data });
}

export function createOnlineCollection(orderNo: string, data: { requestId: string; channel: string }): AxiosPromise<Collection> {
  return shopRequest({ url: `${base}/purchase-online-collections/orders/${encodeURIComponent(orderNo)}`, method: 'post', data });
}

export function recoverOnlineCollection(orderNo: string, collectionId: string | number): AxiosPromise<Collection> {
  return shopRequest({ url: `${base}/purchase-online-collections/orders/${encodeURIComponent(orderNo)}/${collectionId}/recover`, method: 'post', data: {} });
}

/** 本地Mock渠道模拟渠道最终成功，仅后端显式开启Mock时可用 */
export function mockOnlineCollectionSuccess(orderNo: string, collectionId: string | number): AxiosPromise<Collection> {
  return shopRequest({ url: `${base}/purchase-online-collections/orders/${encodeURIComponent(orderNo)}/${collectionId}/mock-success`, method: 'post', data: {} });
}

export function recoverOnlineRefund(orderNo: string, refundId: string | number): AxiosPromise<Refund> {
  return shopRequest({ url: `${base}/purchase-online-collections/orders/${encodeURIComponent(orderNo)}/refunds/${refundId}/recover`, method: 'post', data: {} });
}

export function getDeliveries(orderNo: string): AxiosPromise<Delivery[]> {
  return shopRequest({ url: `${base}/purchase-deliveries/orders/${encodeURIComponent(orderNo)}`, method: 'get' });
}

export function decideDelivery(orderNo: string, deliveryId: string | number, data: { requestId: string; confirmed: boolean; reason?: string }): AxiosPromise<Delivery> {
  return shopRequest({ url: `${base}/purchase-deliveries/orders/${encodeURIComponent(orderNo)}/${deliveryId}/decision`, method: 'post', data });
}

export function getRefunds(orderNo: string): AxiosPromise<Refund[]> {
  return shopRequest({ url: `${base}/purchase-collections/orders/${encodeURIComponent(orderNo)}/refunds`, method: 'get' });
}

export function decideRefund(orderNo: string, refundId: string | number, data: { requestId: string; confirmed: boolean; reason?: string }): AxiosPromise<Refund> {
  return shopRequest({ url: `${base}/purchase-collections/orders/${encodeURIComponent(orderNo)}/refunds/${refundId}/decision`, method: 'post', data });
}

export function getCreditGrantState(orderNo: string): AxiosPromise<CreditGrantState> {
  return shopRequest({ url: `${base}/purchase-credit/${encodeURIComponent(orderNo)}/state`, method: 'get' });
}

export function getCreditDraft(orderNo: string): AxiosPromise<CreditDraft> {
  return shopRequest({ url: `${base}/purchase-credit/${encodeURIComponent(orderNo)}/draft`, method: 'get' });
}

export function confirmCreditOffer(orderNo: string, data: { requestId: string; offerId: number; offerVersion: number }) {
  return shopRequest({ url: `${base}/purchase-credit/${encodeURIComponent(orderNo)}/offer/confirm`, method: 'post', data });
}

export function renewCreditOffer(orderNo: string, data: { requestId: string; offerId: number; offerVersion: number }) {
  return shopRequest({ url: `${base}/purchase-credit/${encodeURIComponent(orderNo)}/offer/renew`, method: 'post', data });
}

export function selectCreditOffer(orderNo: string, data: { requestId: string; downPayment: number; term: number }) {
  return shopRequest({ url: `${base}/purchase-credit/${encodeURIComponent(orderNo)}/offer/select`, method: 'post', data });
}

export function getVehicleEvidence(orderNo: string): AxiosPromise<VehicleEvidence> {
  return shopRequest<VehicleEvidence>({ url: `${base}/purchase-credit/${encodeURIComponent(orderNo)}/vehicle-evidence`, method: 'get' });
}

export function saveVehicleEvidence(orderNo: string, data: { expectedVersion: number; images: Record<string, string> }): AxiosPromise<VehicleEvidence> {
  return shopRequest<VehicleEvidence>({ url: `${base}/purchase-credit/${encodeURIComponent(orderNo)}/vehicle-evidence`, method: 'put', data });
}

export function getPendingAssistedOrders(): AxiosPromise<PendingAssistedOrder[]> {
  return shopRequest<PendingAssistedOrder[]>({ url: `${base}/assisted-orders/pending`, method: 'get' });
}

export function claimAssistedOrder(orderNo: string, requestId: string): AxiosPromise<AssistedClaimResult> {
  return shopRequest<AssistedClaimResult>({
    url: `${base}/assisted-orders/${encodeURIComponent(orderNo)}/claim`,
    method: 'post',
    data: { requestId },
    headers: { repeatSubmit: false }
  });
}

export function saveCreditDraft(orderNo: string, data: { requestId: string; application: unknown }) {
  return shopRequest({ url: `${base}/purchase-credit/${encodeURIComponent(orderNo)}/draft`, method: 'post', data });
}

export function submitCreditApplication(orderNo: string, data: { requestId: string; application: unknown }) {
  return shopRequest({ url: `${base}/purchase-credit/${encodeURIComponent(orderNo)}/submit`, method: 'post', data });
}

export function reportCreditDevice(orderNo: string, data: { device: InstallmentDeviceInfo }) {
  return shopRequest({ url: `${base}/purchase-credit/${encodeURIComponent(orderNo)}/device`, method: 'post', data, headers: { repeatSubmit: false }, timeout: 3000 });
}

export function reportCreditBehaviorEvents(orderNo: string, data: InstallmentBehaviorReport) {
  return shopRequest({ url: `${base}/purchase-credit/${encodeURIComponent(orderNo)}/behavior/events`, method: 'post', data, headers: { repeatSubmit: false }, timeout: 3000 });
}

export function signCreditOffer(orderNo: string, data: { requestId: string; offerId: number; offerVersion: number; contractId: number; contractVersion: number; evidenceResourceRef: string; evidenceSha256: string; contractReadConfirmed: boolean; contractContentSha256: string }) {
  return shopRequest({ url: `${base}/purchase-credit/${encodeURIComponent(orderNo)}/offer/sign`, method: 'post', data });
}

export function purchaseRequestId(prefix: string): string {
  return createRequestId(prefix);
}
