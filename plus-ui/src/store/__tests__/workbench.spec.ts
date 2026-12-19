import { createPinia, setActivePinia } from 'pinia';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { confirmStoreDelivery, createStoreOrder, getDeliveryPrecheck, getStoreDelivery, getStoreEvidence, getStoreOrder, getStoreTimeline, recoverStoreDelivery } from '@/store/api';
import { useStoreSession } from '@/store/stores/session';
import { useStoreWorkbench } from '@/store/stores/workbench';
import { saveStoreSession } from '@/store/utils/storage';
import { MemoryStorage, order } from './testUtils';

vi.mock('@/store/api', () => ({
  confirmStoreDelivery: vi.fn(), createStoreOrder: vi.fn(), getDeliveryPrecheck: vi.fn(), getStoreDelivery: vi.fn(), recoverStoreDelivery: vi.fn(),
  getStoreEvidence: vi.fn(), getStoreOrder: vi.fn(), getStoreOrders: vi.fn(), getStoreOverview: vi.fn(), getStoreTimeline: vi.fn()
}));

const createOrder = vi.mocked(createStoreOrder);
const precheck = vi.mocked(getDeliveryPrecheck);
const confirm = vi.mocked(confirmStoreDelivery);
const getDelivery = vi.mocked(getStoreDelivery);
const recover = vi.mocked(recoverStoreDelivery);
const createCommand = { goodsId: 1, quantity: 1, customerName: 'Customer', customerPhone: '+5200000000', documentType: 'INE', documentNumber: 'DOC', downPayment: 100, installmentTerm: 12, vin: '1HGCM82633A004352' };

function authenticate(): void {
  saveStoreSession({ accessToken: 'store-token', employee: { employeeId: 7, employeeName: 'Employee' }, store: { storeId: 10, storeName: 'Store' } });
  useStoreSession().syncFromStorage();
}

function deliveryReceipt(status: string, requestId: string) {
  return { data: { orderNo: 'ORDER-1', deliveryRequestId: requestId, status, evidenceVersion: 1 } } as any;
}

describe('代客下单与交付恢复', () => {
  beforeEach(() => {
    vi.stubGlobal('localStorage', new MemoryStorage());
    vi.stubGlobal('sessionStorage', new MemoryStorage());
    setActivePinia(createPinia());
    vi.clearAllMocks();
    authenticate();
  });

  it('重复建单并发只发送一次且使用稳定 requestId，超时后仍恢复原命令', async () => {
    let resolve!: (value: any) => void;
    createOrder.mockImplementation(() => new Promise(done => { resolve = done; }));
    const store = useStoreWorkbench();
    const first = store.createAssistedOrder(createCommand);
    const second = store.createAssistedOrder(createCommand);
    expect(second).toBeDefined();
    expect(createOrder).toHaveBeenCalledTimes(1);
    const command = createOrder.mock.calls[0][0];
    resolve({ data: order({ orderNo: 'ORDER-1', status: 'PENDING_CREDIT' }) });
    expect((await first).orderNo).toBe('ORDER-1');
    await store.createAssistedOrder(createCommand);
    expect(createOrder).toHaveBeenCalledTimes(1);
    store.resetOrderDraft();
    createOrder.mockRejectedValue(new Error('timeout'));
    await expect(store.createAssistedOrder(createCommand)).rejects.toThrow('timeout');
    const timedOutCommand = createOrder.mock.calls[1][0];
    await expect(store.createAssistedOrder(createCommand)).rejects.toThrow('timeout');
    expect(createOrder).toHaveBeenCalledTimes(3);
    expect(createOrder.mock.calls[2][0].requestId).toBe(timedOutCommand.requestId);
    expect(createOrder.mock.calls[2][0]).toEqual(timedOutCommand);
  });

  it('取消第一次或第二次确认均不产生交付请求', async () => {
    const store = useStoreWorkbench();
    store.order = order();
    precheck.mockResolvedValue({ data: { orderNo: 'ORDER-1', canDeliver: true, missingItems: [], blockers: [], evidenceVersion: 1, confirmationToken: 'token' } } as any);
    expect(await store.prepareDelivery()).toBe(true);
    expect(store.confirmationOpen).toBe(false);
    expect(store.openDeliveryConfirmation(false)).toBe(false);
    expect(store.confirmDelivery()).toBeUndefined();
    store.cancelDeliveryConfirmation();
    expect(store.openDeliveryConfirmation(true)).toBe(true);
    store.cancelDeliveryConfirmation();
    expect(store.confirmDelivery()).toBeUndefined();
    expect(confirm).not.toHaveBeenCalled();
  });

  it('第二次确认重复点击只交付一次，成功状态不被后续旧响应倒退', async () => {
    const store = useStoreWorkbench();
    store.order = order();
    store.precheck = { orderNo: 'ORDER-1', canDeliver: true, missingItems: [], blockers: [], evidenceVersion: 1, confirmationToken: 'token' };
    store.openDeliveryConfirmation(true);
    let resolve!: (value: any) => void;
    confirm.mockImplementation(() => new Promise(done => { resolve = done; }));
    const first = store.confirmDelivery();
    const second = store.confirmDelivery();
    expect(second).toBeDefined();
    expect(confirm).toHaveBeenCalledTimes(1);
    const command = confirm.mock.calls[0][1];
    resolve(deliveryReceipt('PROCESSING', command.deliveryRequestId));
    expect((await first)?.status).toBe('PROCESSING');
    expect(store.confirmDelivery()).toBeUndefined();
    expect(confirm).toHaveBeenCalledTimes(1);
    store.applyDelivery({ orderNo: 'ORDER-1', deliveryRequestId: command.deliveryRequestId, status: 'SUCCESS' });
    store.applyDelivery({ orderNo: 'ORDER-1', deliveryRequestId: command.deliveryRequestId, status: 'PROCESSING' });
    expect(store.order.delivery?.status).toBe('SUCCESS');
  });

  it('交付超时进入 UNKNOWN，查单和强制恢复始终使用原 deliveryRequestId', async () => {
    const store = useStoreWorkbench();
    store.order = order();
    store.precheck = { orderNo: 'ORDER-1', canDeliver: true, missingItems: [], blockers: [], evidenceVersion: 1, confirmationToken: 'token' };
    store.openDeliveryConfirmation(true);
    confirm.mockRejectedValue(new Error('timeout'));
    const action = store.confirmDelivery();
    expect(action).toBeDefined();
    await expect(action).rejects.toThrow('timeout');
    const requestId = confirm.mock.calls[0][1].deliveryRequestId;
    expect(store.order.delivery?.status).toBe('UNKNOWN');
    getDelivery.mockResolvedValue(deliveryReceipt('PROCESSING', requestId));
    await store.recoverDelivery();
    expect(getDelivery).toHaveBeenCalledWith('ORDER-1', requestId);
    recover.mockResolvedValue(deliveryReceipt('SUCCESS', requestId));
    await store.recoverDelivery(true);
    expect(recover).toHaveBeenCalledWith('ORDER-1', requestId);
    expect(store.order.delivery?.status).toBe('SUCCESS');
    expect(store.order.status).toBe('REPAYING');
    expect(store.order.currentStep).toBe('REPAYMENT');
    expect(confirm).toHaveBeenCalledTimes(1);
  });

  it('直接打开详情时从实际摘要、时间线和 loanRequestId 恢复，旧时间线不倒退', async () => {
    const store = useStoreWorkbench();
    vi.mocked(getStoreOrder).mockResolvedValue({ data: order({ loanRequestId: 'D-ORIGINAL' }) } as any);
    vi.mocked(getStoreEvidence).mockResolvedValue({ data: order().evidence } as any);
    vi.mocked(getStoreTimeline).mockResolvedValue({ data: { orderNo: 'ORDER-1', currentStatus: 'DISBURSING', currentRank: 30, entries: [{ code: 'DISBURSING', label: 'Disbursing', rank: 30, reached: true, occurredAt: '2026-12-19T12:00:00Z' }] } } as any);
    precheck.mockResolvedValue({ data: { canDeliver: false, missingItems: [], blockers: ['DISBURSING'], evidenceVersion: 1 } } as any);
    getDelivery.mockResolvedValue(deliveryReceipt('PROCESSING', 'D-ORIGINAL'));
    expect(await store.loadOrder('ORDER-1')).toBe(true);
    expect(store.order.currentStep).toBe('DISBURSEMENT');
    expect(store.order.delivery?.deliveryRequestId).toBe('D-ORIGINAL');
    expect(getDelivery).toHaveBeenCalledWith('ORDER-1', 'D-ORIGINAL');
    vi.mocked(getStoreTimeline).mockResolvedValue({ data: { orderNo: 'ORDER-1', currentStatus: 'CREDIT_APPROVED', currentRank: 20, entries: [{ code: 'CREDIT_APPROVED', label: 'Approved', rank: 20, reached: true }] } } as any);
    await store.loadOrder('ORDER-1');
    expect(store.order.currentStep).toBe('DISBURSEMENT');
    expect(store.order.version).toBe(30);
    expect(store.order.delivery?.deliveryRequestId).toBe('D-ORIGINAL');
  });
});
