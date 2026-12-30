import { beforeEach, describe, expect, it, vi } from 'vitest';
import {
  confirmStoreDelivery, createStoreOrder, createUploadTicket, exchangeUploadTicket, getCurrentUploadTicket, getStoreDelivery, getStoreEvidenceFileUrl, getStoreOrders,
  publicApiGuard, storeApiGuard, getStoreCollections, registerStoreOfflineCollection, recoverStoreDelivery, revokeUploadTicket, saveUploadEvidence, selectStore, storeLogin, uploadStoreEvidenceFile
} from './api-test-imports';

vi.mock('@/store/utils/request', () => ({ storeRequest: vi.fn((config: unknown) => Promise.resolve({ data: config })), publicUploadRequest: vi.fn((config: unknown) => Promise.resolve({ data: config })) }));

describe('门店 API 与后端控制器契约', () => {
  beforeEach(() => vi.clearAllMocks());
  it('双阶段登录只使用 auth 实际路径', async () => {
    await storeLogin({ username: 'u', password: 'p' });
    await selectStore({ loginContext: 'context', storeId: 1, clientId: 'store-client' });
    expect(publicApiGuard).toHaveBeenNthCalledWith(1, expect.objectContaining({ url: '/auth/store/auth/login', method: 'post', data: { username: 'u', password: 'p', clientId: expect.any(String) } }));
    expect(publicApiGuard).toHaveBeenNthCalledWith(2, expect.objectContaining({ url: '/auth/store/auth/select-store', method: 'post', data: { loginContext: 'context', storeId: 1, clientId: 'store-client' } }));
  });
  it('建单、ticket 和交付均使用稳定请求号与实际 REST', async () => {
    const command = { requestId: 'R1', goodsId: 1, quantity: 1, customerName: 'C', customerPhone: 'P', documentType: 'INE', documentNumber: 'D', downPayment: 1, installmentTerm: 12, vin: 'V' };
    await createStoreOrder(command);
    await createUploadTicket('ORDER 1');
    await getCurrentUploadTicket('ORDER 1');
    await revokeUploadTicket('ORDER 1');
    await confirmStoreDelivery('ORDER 1', { deliveryRequestId: 'D1', evidenceVersion: 2, confirmationToken: 'C' });
    await getStoreDelivery('ORDER 1', 'D1');
    await recoverStoreDelivery('ORDER 1', 'D1');
    await getStoreOrders({ pickupOnly: true, customer: 'C', beginTime: '2026-12-19T00:00:00', endTime: '2026-12-19T23:59:59' });
    await getStoreEvidenceFileUrl('ORDER 1', 'oss://store/evidence/ORDER 1/front');
    expect(storeApiGuard).toHaveBeenNthCalledWith(1, expect.objectContaining({ url: '/mall/store/workbench/orders', method: 'post', data: command }));
    expect(storeApiGuard).toHaveBeenNthCalledWith(2, expect.objectContaining({ url: '/mall/store/workbench/orders/ORDER%201/upload-tickets', method: 'post' }));
    expect(storeApiGuard).toHaveBeenNthCalledWith(3, expect.objectContaining({ url: '/mall/store/workbench/orders/ORDER%201/upload-tickets/current', method: 'get' }));
    expect(storeApiGuard).toHaveBeenNthCalledWith(4, expect.objectContaining({ url: '/mall/store/workbench/orders/ORDER%201/upload-tickets/current', method: 'delete' }));
    expect(storeApiGuard).toHaveBeenNthCalledWith(5, expect.objectContaining({ url: '/mall/store/workbench/orders/ORDER%201/delivery', method: 'post', data: { deliveryRequestId: 'D1', evidenceVersion: 2, confirmationToken: 'C' } }));
    expect(storeApiGuard).toHaveBeenNthCalledWith(6, expect.objectContaining({ url: '/mall/store/workbench/orders/ORDER%201/delivery', method: 'get', params: { deliveryRequestId: 'D1' } }));
    expect(storeApiGuard).toHaveBeenNthCalledWith(7, expect.objectContaining({ url: '/mall/store/workbench/orders/ORDER%201/delivery/recover', method: 'post', params: { deliveryRequestId: 'D1' } }));
    expect(storeApiGuard).toHaveBeenNthCalledWith(8, expect.objectContaining({ url: '/mall/store/workbench/orders', method: 'get', params: { pickupOnly: true, customer: 'C', beginTime: '2026-12-19T00:00:00', endTime: '2026-12-19T23:59:59' } }));
    expect(storeApiGuard).toHaveBeenNthCalledWith(9, expect.objectContaining({ url: '/resource/store/workbench/files/url', method: 'get', params: { mallOrderNo: 'ORDER 1', resourceRef: 'oss://store/evidence/ORDER 1/front' } }));
  });
  it('代客全款收款读取与线下登记使用工作台实际路径', async () => {
    await getStoreCollections('ORDER 1');
    await registerStoreOfflineCollection('ORDER 1', { requestId: 'R2', channel: 'CASH', amount: 100, currency: 'MXN', evidenceRef: 'REC-1' });
    expect(storeApiGuard).toHaveBeenNthCalledWith(1, expect.objectContaining({ url: '/mall/store/workbench/orders/ORDER%201/collections', method: 'get' }));
    expect(storeApiGuard).toHaveBeenNthCalledWith(2, expect.objectContaining({
      url: '/mall/store/workbench/purchase-collections/orders/ORDER%201/offline',
      method: 'post',
      data: { requestId: 'R2', channel: 'CASH', amount: 100, currency: 'MXN', evidenceRef: 'REC-1' }
    }));
  });
  it('公开上传仅调用 exchange/evidence/files，短会只进入专用头', async () => {
    await exchangeUploadTicket('ticket');
    await saveUploadEvidence('short', { orderNo: 'O1', expectedVersion: 1, vin: 'V', emergencyContactName: 'N', emergencyContactPhone: 'P', authorizationConfirmed: true, images: {} });
    await uploadStoreEvidenceFile('short', new File(['x'], 'x.jpg', { type: 'image/jpeg' }), 'FRONT', 'O1');
    expect(publicApiGuard).toHaveBeenCalledWith(expect.objectContaining({ url: '/mall/store/upload/exchange', method: 'post', data: { ticket: 'ticket' } }));
    expect(publicApiGuard).toHaveBeenCalledWith(expect.objectContaining({ url: '/mall/store/upload/evidence', method: 'put', headers: expect.objectContaining({ 'X-Store-Upload-Session': 'short' }) }));
    expect(publicApiGuard).toHaveBeenCalledWith(expect.objectContaining({ url: '/resource/store/upload/files', method: 'post' }));
  });
});
