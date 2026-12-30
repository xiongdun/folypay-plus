import { createPinia, setActivePinia } from 'pinia';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { confirmStoreDelivery, createStoreOrder, getDeliveryPrecheck, getStoreAssistedResult, getStoreCollections, getStoreDelivery, getStoreEvidence, getStoreOrder, getStoreOrders, getStoreOverview, getStoreTimeline, recoverStoreDelivery, registerStoreOfflineCollection } from '@/store/api';
import { useStoreSession } from '@/store/stores/session';
import { useStoreWorkbench } from '@/store/stores/workbench';
import { saveStoreSession } from '@/store/utils/storage';
import { MemoryStorage, order } from './testUtils';

vi.mock('@/store/api', () => ({
  confirmStoreDelivery: vi.fn(), createStoreOrder: vi.fn(), getDeliveryPrecheck: vi.fn(), getStoreDelivery: vi.fn(), recoverStoreDelivery: vi.fn(),
  getStoreEvidence: vi.fn(), getStoreOrder: vi.fn(), getStoreOrders: vi.fn(), getStoreOverview: vi.fn(), getStoreTimeline: vi.fn(),
  getStoreAssistedResult: vi.fn(), getStoreCollections: vi.fn(), registerStoreOfflineCollection: vi.fn()
}));

const createOrder = vi.mocked(createStoreOrder);
const precheck = vi.mocked(getDeliveryPrecheck);
const confirm = vi.mocked(confirmStoreDelivery);
const getDelivery = vi.mocked(getStoreDelivery);
const recover = vi.mocked(recoverStoreDelivery);
const getCollections = vi.mocked(getStoreCollections);
const registerOffline = vi.mocked(registerStoreOfflineCollection);
const getAssistedResult = vi.mocked(getStoreAssistedResult);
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
    expect(getStoreEvidence).toHaveBeenCalledWith('ORDER-1');
    expect(precheck).toHaveBeenCalledWith('ORDER-1');
    expect(store.order.currentStep).toBe('DISBURSEMENT');
    expect(store.order.delivery?.deliveryRequestId).toBe('D-ORIGINAL');
    expect(getDelivery).toHaveBeenCalledWith('ORDER-1', 'D-ORIGINAL');
    vi.mocked(getStoreTimeline).mockResolvedValue({ data: { orderNo: 'ORDER-1', currentStatus: 'CREDIT_APPROVED', currentRank: 20, entries: [{ code: 'CREDIT_APPROVED', label: 'Approved', rank: 20, reached: true }] } } as any);
    await store.loadOrder('ORDER-1');
    expect(store.order.currentStep).toBe('DISBURSEMENT');
    expect(store.order.version).toBe(30);
    expect(store.order.delivery?.deliveryRequestId).toBe('D-ORIGINAL');
  });

  it('建单失败后表单内容变化使用新请求号和新内容，相同内容仍复用原请求号', async () => {
    const store = useStoreWorkbench();
    createOrder.mockRejectedValueOnce(new Error('business rejected'));
    await expect(store.createAssistedOrder(createCommand)).rejects.toThrow('business rejected');
    const firstRequestId = createOrder.mock.calls[0][0].requestId;
    createOrder.mockResolvedValueOnce({ data: order({ orderNo: 'ORDER-2' }) } as any);
    const changed = { ...createCommand, customerName: 'Corrected' };
    const receipt = await store.createAssistedOrder(changed);
    expect(receipt.orderNo).toBe('ORDER-2');
    const second = createOrder.mock.calls[1][0];
    expect(second.requestId).not.toBe(firstRequestId);
    expect(second.customerName).toBe('Corrected');
  });

  it('FAILED 交付重新 precheck 后用新请求号重试，不复用失败请求号', async () => {
    const store = useStoreWorkbench();
    store.order = order({ delivery: { orderNo: 'ORDER-1', deliveryRequestId: 'D-FAILED', status: 'FAILED', evidenceVersion: 1 } });
    localStorage.setItem('folypay.store.cache.delivery:10:ORDER-1', 'D-FAILED');
    precheck.mockResolvedValue({ data: { orderNo: 'ORDER-1', canDeliver: true, missingItems: [], blockers: [], evidenceVersion: 2, confirmationToken: 'new-token' } } as any);
    expect(await store.prepareDelivery()).toBe(true);
    expect(store.openDeliveryConfirmation(true)).toBe(true);
    confirm.mockImplementation(async (_orderNo, command) => ({ data: { orderNo: 'ORDER-1', deliveryRequestId: command.deliveryRequestId, status: 'PROCESSING' } }) as any);
    const result = await store.confirmDelivery();
    expect(result?.status).toBe('PROCESSING');
    const command = confirm.mock.calls[0][1];
    expect(command.deliveryRequestId).not.toBe('D-FAILED');
    expect(command.evidenceVersion).toBe(2);
    expect(command.confirmationToken).toBe('new-token');
    expect(localStorage.getItem('folypay.store.cache.delivery:10:ORDER-1')).toBe(command.deliveryRequestId);
  });

  it('UNKNOWN 查单确认交付记录不存在时标记 deliveryMissing，并可原请求号重新 precheck 重试', async () => {
    const store = useStoreWorkbench();
    store.order = order({ delivery: { orderNo: 'ORDER-1', deliveryRequestId: 'D-UNKNOWN', status: 'UNKNOWN' } });
    getDelivery.mockRejectedValue(new Error('交付请求不存在'));
    expect(await store.recoverDelivery()).toBeNull();
    expect(store.deliveryMissing).toBe(true);
    precheck.mockResolvedValue({ data: { orderNo: 'ORDER-1', canDeliver: true, missingItems: [], blockers: [], evidenceVersion: 2, confirmationToken: 'retry-token' } } as any);
    expect(await store.prepareDelivery()).toBe(true);
    expect(store.deliveryMissing).toBe(false);
    expect(store.openDeliveryConfirmation(true)).toBe(true);
    confirm.mockImplementation(async (_orderNo, command) => ({ data: { orderNo: 'ORDER-1', deliveryRequestId: command.deliveryRequestId, status: 'PROCESSING' } }) as any);
    const result = await store.confirmDelivery();
    expect(confirm.mock.calls[0][1].deliveryRequestId).toBe('D-UNKNOWN');
    expect(result?.status).toBe('PROCESSING');
    expect(store.deliveryMissing).toBe(false);
  });

  it('概览加载未完成时仍能加载详情，不再因共享 busy 静默丢弃', async () => {
    const store = useStoreWorkbench();
    let resolveOverview!: (value: any) => void;
    vi.mocked(getStoreOverview).mockImplementation(() => new Promise(done => { resolveOverview = done; }) as any);
    vi.mocked(getStoreOrder).mockResolvedValue({ data: order({ loanRequestId: undefined }) } as any);
    vi.mocked(getStoreTimeline).mockResolvedValue({ data: { orderNo: 'ORDER-1', currentStatus: 'PENDING_CREDIT', currentRank: 10, entries: [] } } as any);
    vi.mocked(getStoreEvidence).mockResolvedValue({ data: order().evidence } as any);
    precheck.mockResolvedValue({ data: { orderNo: 'ORDER-1', canDeliver: false, missingItems: [], blockers: [], evidenceVersion: 0 } } as any);
    const overviewPromise = store.loadOverview();
    expect(await store.loadOrder('ORDER-1')).toBe(true);
    expect(store.order?.orderNo).toBe('ORDER-1');
    resolveOverview({ data: { totalOrders: 3, pendingCredit: 1, readyToDeliver: 1, disbursing: 1, repaying: 0 } });
    expect(await overviewPromise).toBe(true);
    expect(store.overview?.totalOrders).toBe(3);
    expect(store.busy).toBe(false);
  });

  it('流程订单详情只加载摘要和时间线，不调用旧证据、旧预检和旧交付接口', async () => {
    const store = useStoreWorkbench();
    vi.mocked(getStoreOrder).mockResolvedValue({ data: order({
      orderNo: 'MP1', status: 'UNPAID', payType: 'FULL', purchaseProcessId: 9, processNo: 'PP1',
      goodsNameZh: '手机', goodsNameEs: 'Teléfono', goodsNameEn: 'Phone', goodsQuantity: 1
    }) } as any);
    vi.mocked(getStoreTimeline).mockResolvedValue({ data: {
      orderNo: 'MP1', currentStatus: 'UNPAID', currentStep: 'PENDING_PAYMENT', currentRank: 30,
      entries: [
        { code: 'VISITED', label: '已核验到店', rank: 10, reached: true },
        { code: 'CREATED', label: '已建单', rank: 20, reached: true },
        { code: 'PENDING_PAYMENT', label: '待付款或待登记收款', rank: 30, reached: true }
      ]
    } } as any);
    expect(await store.loadOrder('MP1')).toBe(true);
    expect(store.order?.processNo).toBe('PP1');
    expect(store.order?.payType).toBe('FULL');
    expect(store.order?.currentStep).toBe('PENDING_PAYMENT');
    expect(store.order?.timeline.map(item => item.eventId)).toEqual(['VISITED', 'CREATED', 'PENDING_PAYMENT']);
    expect(store.order?.evidence).toBeUndefined();
    expect(store.order?.deliveryCheck).toBeUndefined();
    expect(getStoreEvidence).not.toHaveBeenCalled();
    expect(precheck).not.toHaveBeenCalled();
    expect(getDelivery).not.toHaveBeenCalled();

    vi.mocked(getStoreOrder).mockResolvedValue({ data: order({
      orderNo: 'MP2', status: 'DISBURSING', payType: 'INSTALLMENT', purchaseProcessId: 9, processNo: 'PP2',
      loanRequestId: 'FLOW:5'
    }) } as any);
    vi.mocked(getStoreTimeline).mockResolvedValue({ data: {
      orderNo: 'MP2', currentStatus: 'DISBURSING', currentStep: 'DISBURSEMENT', currentRank: 30,
      entries: [{ code: 'DISBURSING', label: '放款处理中', rank: 30, reached: true }]
    } } as any);
    expect(await store.loadOrder('MP2')).toBe(true);
    expect(store.order?.currentStep).toBe('DISBURSEMENT');
    expect(getStoreEvidence).not.toHaveBeenCalled();
    expect(precheck).not.toHaveBeenCalled();
    expect(getDelivery).not.toHaveBeenCalled();
  });

  it('旧现金订单详情不加载旧分期证据与交付面板数据', async () => {
    const store = useStoreWorkbench();
    vi.mocked(getStoreOrder).mockResolvedValue({ data: order({
      orderNo: 'MO1', status: 'UNPAID', payType: 'CASH_ON_PICKUP', purchaseProcessId: null
    }) } as any);
    vi.mocked(getStoreTimeline).mockResolvedValue({ data: {
      orderNo: 'MO1', currentStatus: 'UNPAID', currentStep: 'PENDING_PAYMENT', currentRank: 10,
      entries: [{ code: 'PENDING_PAYMENT', label: '待付款', rank: 10, reached: true }]
    } } as any);
    expect(await store.loadOrder('MO1')).toBe(true);
    expect(store.order?.currentStep).toBe('PENDING_PAYMENT');
    expect(store.precheck).toBeNull();
    expect(getStoreEvidence).not.toHaveBeenCalled();
    expect(precheck).not.toHaveBeenCalled();
    expect(getDelivery).not.toHaveBeenCalled();
  });

  it('session.clear 统一清理 workbench 内存数据（切店/退出/过期共用）', () => {
    const store = useStoreWorkbench();
    store.order = order();
    store.orders = [order({ orderNo: 'ORDER-1' })];
    vi.mocked(getStoreOrders).mockResolvedValue({ data: [] } as any);
    useStoreSession().clear();
    expect(store.order).toBeNull();
    expect(store.orders).toEqual([]);
  });
  it('代客全款订单加载收款事实，登记线下收款复用请求号并在成功后刷新收款列表', async () => {
    const store = useStoreWorkbench();
    const summary = order({
      orderNo: 'MP1', source: 'STORE_ASSISTED', payType: 'FULL', status: 'UNPAID', totalAmount: '12000',
      purchaseProcessId: null, processNo: null
    });
    vi.mocked(getStoreOrder).mockResolvedValue({ data: summary } as any);
    vi.mocked(getStoreTimeline).mockResolvedValue({ data: {
      orderNo: 'MP1', currentStatus: 'UNPAID', currentStep: 'PENDING_PAYMENT', currentRank: 20,
      entries: [
        { code: 'PUSHED', label: '已推送', rank: 10, reached: true },
        { code: 'PENDING_PAYMENT', label: '待付款', rank: 20, reached: true }
      ]
    } } as any);
    vi.mocked(getStoreEvidence).mockResolvedValue({ data: order().evidence } as any);
    precheck.mockResolvedValue({ data: { orderNo: 'MP1', canDeliver: false, missingItems: [], blockers: ['FULL_PAYMENT_NOT_CONFIRMED'], evidenceVersion: 1 } } as any);
    getAssistedResult.mockResolvedValue({ data: { order: summary, claimUrl: '', appDownloadUrl: '' } } as any);
    getCollections.mockResolvedValue({ data: [] } as any);
    expect(await store.loadOrder('MP1')).toBe(true);
    expect(getCollections).toHaveBeenCalledWith('MP1');
    expect(store.collections).toEqual([]);
    expect(store.precheck?.blockers).toContain('FULL_PAYMENT_NOT_CONFIRMED');

    const command = { amount: 12000, currency: 'MXN', channel: 'CASH', evidenceRef: 'REC-1' };
    registerOffline.mockRejectedValueOnce(new Error('timeout'));
    await expect(store.registerOfflineCollection('MP1', command)).rejects.toThrow('timeout');
    const firstRequestId = registerOffline.mock.calls[0][1].requestId;
    expect(firstRequestId).toContain('collect-');
    registerOffline.mockResolvedValueOnce({ data: { collectionId: 99, orderNo: 'MP1', status: 'WAIT_CONFIRM' } } as any);
    getCollections.mockResolvedValue({ data: [{
      collectionId: 99, orderNo: 'MP1', sourceType: 'OFFLINE', channel: 'CASH', amount: '12000', currency: 'MXN', status: 'WAIT_CONFIRM', evidenceRef: 'REC-1'
    }] } as any);
    expect(await store.registerOfflineCollection('MP1', command)).toBe(true);
    expect(registerOffline.mock.calls[1][1]).toEqual({ ...command, requestId: firstRequestId });
    expect(store.collections).toHaveLength(1);
    expect(store.collections[0].status).toBe('WAIT_CONFIRM');
    expect(localStorage.getItem('folypay.store.cache.collect:10:MP1')).toBeNull();
  });

});
