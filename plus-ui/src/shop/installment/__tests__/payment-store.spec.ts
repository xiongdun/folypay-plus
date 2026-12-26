import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { createPinia, setActivePinia } from 'pinia';

const mocks = vi.hoisted(() => ({
  getJourney: vi.fn(),
  getDrafts: vi.fn(),
  getRepaymentPlan: vi.fn(),
  startDownPayment: vi.fn(),
  startRepayment: vi.fn(),
  getPayments: vi.fn(),
  getPayment: vi.fn(),
  recoverPayment: vi.fn(),
  replace: vi.fn(),
  removeToken: vi.fn()
}));

vi.mock('@/shop/installment/api', () => ({
  getInstallmentJourney: mocks.getJourney,
  getInstallmentDrafts: mocks.getDrafts,
  getInstallmentRepaymentPlan: mocks.getRepaymentPlan,
  startInstallmentDownPayment: mocks.startDownPayment,
  startInstallmentRepayment: mocks.startRepayment,
  getInstallmentPayments: mocks.getPayments,
  getInstallmentPayment: mocks.getPayment,
  recoverInstallmentPayment: mocks.recoverPayment
}));
vi.mock('@/router', () => ({ default: { currentRoute: { value: { fullPath: '/shop/installment/ORDER-1/progress' } }, replace: mocks.replace } }));
vi.mock('@/shop/router', () => ({ SHOP_LOGIN_PATH: '/shop/login' }));
vi.mock('@/shop/utils/auth', () => ({ removeShopToken: mocks.removeToken }));
vi.mock('@/shop/store/shop', () => ({ useShopStore: () => ({ apiLang: () => 'es' }) }));

import { useInstallmentStore } from '@/shop/store/installment';
import { isPaymentFinalSuccess, isPaymentPostingComplete, isPeriodPayable, paymentViewState } from '../presentation';
import { makeJourney, makePayment } from './fixtures';
import type { InstallmentJourney, RepaymentScheduleItem } from '../types';

function journeyResponse(value: Partial<InstallmentJourney> = {}) {
  return { data: makeJourney(value) };
}

function dueSchedule(overrides: Partial<RepaymentScheduleItem> = {}): RepaymentScheduleItem {
  return { period: 1, dueDate: '2027-01-01', principal: 400, interest: 50, fee: 10, tax: 8, remainAmount: 468, bizStatus: 'DUE', ...overrides };
}

const repaymentJourney: Partial<InstallmentJourney> = {
  currentStep: 'REPAYMENT',
  orderStatus: 'REPAYING',
  billNo: 'BILL-1',
  allowedActions: ['START_REPAYMENT', 'QUERY_PAYMENT', 'RECOVER_PAYMENT'],
  version: 2
};

beforeEach(() => {
  setActivePinia(createPinia());
  for (const mock of Object.values(mocks)) mock.mockReset();
  mocks.getJourney.mockImplementation(() => Promise.resolve(journeyResponse()));
  mocks.getDrafts.mockResolvedValue({ data: [] });
  mocks.getRepaymentPlan.mockResolvedValue({
    data: { mallOrderNo: 'ORDER-1', billNo: 'BILL-1', loanStatus: 'REPAYING', currency: 'MXN', schedules: [dueSchedule()], queriedAt: '2026-12-20T10:00:00' }
  });
});

afterEach(() => {
  vi.useRealTimers();
});

describe('首付/还款支付 store', () => {
  it('支付列表只接受当前订单，归属冲突时降级为未确认状态', async () => {
    const store = useInstallmentStore();
    store.activate('ORDER-1');
    mocks.getPayments.mockResolvedValueOnce({ data: [makePayment({ status: 'PROCESSING' })] });
    expect(await store.loadPayments('DOWN_PAYMENT')).toBe(true);
    expect(mocks.getPayments).toHaveBeenLastCalledWith('ORDER-1', 'DOWN_PAYMENT');
    expect(store.payments).toHaveLength(1);
    expect(store.paymentsLoaded).toBe(true);
    expect(store.paymentPolling).toBe(true);
    expect(isPaymentFinalSuccess(store.payments[0])).toBe(false);
    stop(store);

    mocks.getPayments.mockResolvedValueOnce({ data: [makePayment({ mallOrderNo: 'ORDER-2', status: 'SUCCESS', finalFlag: 'Y' })] });
    expect(await store.loadPayments('DOWN_PAYMENT')).toBe(false);
    expect(store.errorCode).toBe('OWNERSHIP_CONFLICT');
    expect(store.paymentsStale).toBe(true);
    expect(store.payments.some(item => item.mallOrderNo === 'ORDER-2')).toBe(false);
    expect(paymentViewState(store.payments[0], { stale: store.paymentsStale })).not.toBe('success');
  });

  it('外部返回只按原支付单 recover，不重新创建支付，并以服务端结果刷新旅程', async () => {
    mocks.getJourney.mockResolvedValueOnce(journeyResponse({
      currentStep: 'DOWN_PAYMENT', orderStatus: 'UNPAID', allowedActions: ['PAY_DOWN_PAYMENT', 'QUERY_PAYMENT'], version: 2
    }));
    const store = useInstallmentStore();
    store.activate('ORDER-1');
    await store.load();
    mocks.getPayments.mockResolvedValueOnce({ data: [makePayment({ paymentNo: 'PAY-1', status: 'UNKNOWN', finalFlag: 'N' })] });
    await store.loadPayments('DOWN_PAYMENT');
    mocks.getJourney.mockResolvedValue(journeyResponse({ currentStep: 'DELIVERY', allowedActions: ['VIEW_ORDER'], version: 3 }));
    mocks.recoverPayment.mockResolvedValueOnce({
      data: makePayment({ paymentNo: 'PAY-1', status: 'SUCCESS', finalFlag: 'Y', localPostingStatus: 'PENDING' })
    });

    expect(await store.recoverExternalReturn('PAY-1')).toBe(true);
    expect(mocks.recoverPayment).toHaveBeenCalledWith('ORDER-1', 'PAY-1');
    expect(mocks.startDownPayment).not.toHaveBeenCalled();
    const payment = store.payments.find(item => item.paymentNo === 'PAY-1');
    expect(payment?.status).toBe('SUCCESS');
    expect(isPaymentFinalSuccess(payment)).toBe(true);
    expect(isPaymentPostingComplete(payment)).toBe(false);
    expect(store.journey?.currentStep).toBe('DELIVERY');
    stop(store);
  });

  it('外部返回未携带单号时只恢复列表中可恢复的原交易', async () => {
    const store = useInstallmentStore();
    store.activate('ORDER-1');
    mocks.getPayments.mockResolvedValueOnce({ data: [makePayment({ paymentNo: 'PAY-9', status: 'WAIT_PAY', finalFlag: 'N' })] });
    await store.loadPayments('DOWN_PAYMENT');
    mocks.recoverPayment.mockResolvedValueOnce({ data: makePayment({ paymentNo: 'PAY-9', status: 'SUCCESS', finalFlag: 'Y' }) });

    expect(await store.recoverExternalReturn()).toBe(true);
    expect(mocks.recoverPayment).toHaveBeenCalledWith('ORDER-1', 'PAY-9');
    expect(mocks.startDownPayment).not.toHaveBeenCalled();
    expect(mocks.getPayment).not.toHaveBeenCalled();
    stop(store);
  });

  it('刷新单笔失败降级为未确认，成功刷新后才恢复服务端最终状态', async () => {
    const store = useInstallmentStore();
    store.activate('ORDER-1');
    mocks.getPayments.mockResolvedValueOnce({ data: [makePayment({ status: 'SUCCESS', finalFlag: 'Y' })] });
    await store.loadPayments('DOWN_PAYMENT');
    expect(paymentViewState(store.payments[0], { stale: store.paymentsStale })).toBe('success');

    mocks.getPayment.mockRejectedValueOnce(new Error('network down'));
    expect(await store.refreshPayment('PAY-1')).toBe(false);
    expect(mocks.getPayment).toHaveBeenCalledWith('ORDER-1', 'PAY-1');
    expect(store.paymentsStale).toBe(true);
    expect(paymentViewState(store.payments[0], { stale: store.paymentsStale })).toBe('stale');

    mocks.getPayment.mockResolvedValueOnce({ data: makePayment({ status: 'SUCCESS', finalFlag: 'Y' }) });
    expect(await store.refreshPayment('PAY-1')).toBe(true);
    expect(store.paymentsStale).toBe(false);
    expect(paymentViewState(store.payments[0], { stale: store.paymentsStale })).toBe('success');
  });

  it('只对中间态轮询并读取服务端状态，终态停止且不再请求', async () => {
    vi.useFakeTimers();
    mocks.getJourney.mockResolvedValue(journeyResponse({ currentStep: 'DELIVERY', allowedActions: ['VIEW_ORDER'], version: 2 }));
    const store = useInstallmentStore();
    store.activate('ORDER-1');
    mocks.getPayments.mockResolvedValueOnce({ data: [makePayment({ status: 'WAIT_PAY' })] });
    await store.loadPayments('DOWN_PAYMENT');
    expect(store.paymentPolling).toBe(true);
    mocks.getPayment.mockResolvedValueOnce({ data: makePayment({ status: 'SUCCESS', finalFlag: 'Y' }) });
    await vi.advanceTimersByTimeAsync(3000);
    expect(mocks.getPayment).toHaveBeenCalledTimes(1);
    expect(mocks.getPayment).toHaveBeenCalledWith('ORDER-1', 'PAY-1');
    expect(store.payments[0].status).toBe('SUCCESS');
    expect(store.paymentPolling).toBe(false);
    await vi.advanceTimersByTimeAsync(9000);
    expect(mocks.getPayment).toHaveBeenCalledTimes(1);

    mocks.getPayments.mockResolvedValueOnce({ data: [makePayment({ status: 'FAILED', finalFlag: 'Y' })] });
    await store.loadPayments('DOWN_PAYMENT');
    expect(store.payments[0].status).toBe('FAILED');
    expect(store.paymentPolling).toBe(false);
    await vi.advanceTimersByTimeAsync(9000);
    expect(mocks.getPayment).toHaveBeenCalledTimes(1);
  });

  it('轮询达到上限后停止并标记未决，不把未知结果展示为成功', async () => {
    vi.useFakeTimers();
    const store = useInstallmentStore();
    store.activate('ORDER-1');
    mocks.getPayments.mockResolvedValueOnce({ data: [makePayment({ status: 'UNKNOWN', finalFlag: 'N' })] });
    await store.loadPayments('DOWN_PAYMENT');
    mocks.getPayment.mockResolvedValue({ data: makePayment({ status: 'UNKNOWN', finalFlag: 'N' }) });
    for (let index = 0; index < 20; index += 1) await vi.advanceTimersByTimeAsync(3000);
    expect(mocks.getPayment).toHaveBeenCalledTimes(20);
    expect(store.paymentPolling).toBe(false);
    expect(store.paymentPollingExhausted).toBe(true);
    expect(isPaymentFinalSuccess(store.payments[0])).toBe(false);
    expect(paymentViewState(store.payments[0])).toBe('pending');
  });

  it('首付同一动作重试保持 requestId，切换渠道生成新请求号', async () => {
    mocks.getJourney.mockResolvedValue(journeyResponse({
      currentStep: 'DOWN_PAYMENT', orderStatus: 'UNPAID', allowedActions: ['PAY_DOWN_PAYMENT', 'QUERY_PAYMENT'], version: 2
    }));
    const store = useInstallmentStore();
    store.activate('ORDER-1');
    await store.load();

    mocks.startDownPayment.mockRejectedValueOnce(new Error('timeout'));
    expect(await store.startDownPayment('SPEI')).toBe(false);
    mocks.startDownPayment.mockResolvedValueOnce({ data: makePayment({ paymentNo: 'PAY-1', status: 'UNKNOWN', finalFlag: 'N' }) });
    expect(await store.startDownPayment('SPEI')).toBe(true);
    expect(mocks.startDownPayment.mock.calls[0][1]).toEqual(mocks.startDownPayment.mock.calls[1][1]);
    const firstId = mocks.startDownPayment.mock.calls[1][1].requestId;
    expect(firstId).toMatch(/^down-/);
    expect(mocks.startDownPayment.mock.calls[1]).toEqual(['ORDER-1', { requestId: firstId, channel: 'SPEI' }]);

    mocks.startDownPayment.mockResolvedValueOnce({
      data: makePayment({ paymentNo: 'PAY-2', status: 'WAIT_PAY', finalFlag: 'N', channel: 'OXXO' })
    });
    expect(await store.startDownPayment('OXXO')).toBe(true);
    expect(mocks.startDownPayment.mock.calls[2][1].requestId).not.toBe(firstId);
    expect(mocks.startDownPayment.mock.calls[2][1].channel).toBe('OXXO');
    stop(store);
  });

  it('还款发起携带金额/期次/借据号，同一动作重试复用 requestId，最终成功后新动作更换', async () => {
    mocks.getJourney.mockResolvedValue(journeyResponse(repaymentJourney));
    const store = useInstallmentStore();
    store.activate('ORDER-1');
    await store.load();
    await store.loadRepaymentPlan();

    mocks.startRepayment.mockRejectedValueOnce(new Error('timeout'));
    expect(await store.startRepayment({ amount: '468', channel: 'OXXO', periodNo: 1 })).toBe(false);
    expect(mocks.startRepayment.mock.calls[0][1]).toMatchObject({ channel: 'OXXO', amount: 468, billNo: 'BILL-1', periodNo: 1 });
    mocks.startRepayment.mockResolvedValueOnce({
      data: makePayment({ paymentNo: 'PAY-R1', paymentType: 'REPAYMENT', status: 'PROCESSING', finalFlag: 'N', amount: 468, periodNo: 1 })
    });
    expect(await store.startRepayment({ amount: 468, channel: 'OXXO', periodNo: 1 })).toBe(true);
    const firstId = mocks.startRepayment.mock.calls[1][1].requestId;
    expect(firstId).toBe(mocks.startRepayment.mock.calls[0][1].requestId);
    expect(firstId).toMatch(/^repay-/);

    mocks.startRepayment.mockResolvedValueOnce({
      data: makePayment({ paymentNo: 'PAY-R2', paymentType: 'REPAYMENT', status: 'SUCCESS', finalFlag: 'Y', amount: 468, periodNo: 1, localPostingStatus: 'PENDING' })
    });
    expect(await store.startRepayment({ amount: 468, channel: 'OXXO', periodNo: 1 })).toBe(true);
    expect(mocks.startRepayment.mock.calls[2][1].requestId).toBe(firstId);

    mocks.startRepayment.mockResolvedValueOnce({
      data: makePayment({ paymentNo: 'PAY-R3', paymentType: 'REPAYMENT', status: 'WAIT_PAY', finalFlag: 'N', amount: 468, periodNo: 1 })
    });
    expect(await store.startRepayment({ amount: 468, channel: 'OXXO', periodNo: 1 })).toBe(true);
    expect(mocks.startRepayment.mock.calls[3][1].requestId).not.toBe(firstId);
    stop(store);
  });

  it('渠道成功但本地入账处理中不会把期次标为已还；只有服务端计划结清后才不可还', async () => {
    mocks.getJourney.mockResolvedValue(journeyResponse(repaymentJourney));
    const store = useInstallmentStore();
    store.activate('ORDER-1');
    await store.load();
    await store.loadRepaymentPlan();
    expect(isPeriodPayable(store.repaymentPlan?.schedules[0])).toBe(true);

    mocks.getPayments.mockResolvedValueOnce({
      data: [makePayment({ paymentNo: 'PAY-R9', paymentType: 'REPAYMENT', status: 'PROCESSING', amount: 468, periodNo: 1 })]
    });
    await store.loadPayments('REPAYMENT');
    mocks.recoverPayment.mockResolvedValueOnce({
      data: makePayment({ paymentNo: 'PAY-R9', paymentType: 'REPAYMENT', status: 'SUCCESS', finalFlag: 'Y', amount: 468, periodNo: 1, localPostingStatus: 'PENDING' })
    });
    expect(await store.recoverPayment('PAY-R9')).toBe(true);
    const payment = store.payments.find(item => item.paymentNo === 'PAY-R9');
    expect(isPaymentFinalSuccess(payment)).toBe(true);
    expect(isPaymentPostingComplete(payment)).toBe(false);
    expect(store.repaymentPlan?.schedules[0].bizStatus).toBe('DUE');
    expect(store.repaymentPlan?.schedules[0].remainAmount).toBe(468);
    expect(isPeriodPayable(store.repaymentPlan?.schedules[0])).toBe(true);

    mocks.getJourney.mockResolvedValue(journeyResponse({ ...repaymentJourney, version: 3 }));
    mocks.getRepaymentPlan.mockResolvedValueOnce({
      data: {
        mallOrderNo: 'ORDER-1', billNo: 'BILL-1', loanStatus: 'REPAYING', currency: 'MXN',
        schedules: [dueSchedule({ remainAmount: 0, bizStatus: 'SETTLED', settleDate: '2026-12-20' })],
        queriedAt: '2026-12-20T10:01:00'
      }
    });
    await store.loadRepaymentPlan();
    expect(isPeriodPayable(store.repaymentPlan?.schedules[0])).toBe(false);
    stop(store);
  });

  it('提前结清携带显式意图与全部未还金额且不携带期次，重试复用 requestId，普通还款使用新请求号', async () => {
    mocks.getJourney.mockResolvedValue(journeyResponse(repaymentJourney));
    const store = useInstallmentStore();
    store.activate('ORDER-1');
    await store.load();
    await store.loadRepaymentPlan();

    mocks.startRepayment.mockRejectedValueOnce(new Error('timeout'));
    expect(await store.startRepayment({ amount: '468', channel: 'SPEI', earlySettlement: true })).toBe(false);
    expect(mocks.startRepayment.mock.calls[0][1]).toMatchObject({
      channel: 'SPEI', amount: 468, billNo: 'BILL-1', earlySettlement: true
    });
    expect(mocks.startRepayment.mock.calls[0][1]).not.toHaveProperty('periodNo');
    mocks.startRepayment.mockResolvedValueOnce({
      data: makePayment({ paymentNo: 'PAY-E1', paymentType: 'REPAYMENT', status: 'WAIT_PAY', finalFlag: 'N', amount: 468 })
    });
    expect(await store.startRepayment({ amount: 468, channel: 'SPEI', earlySettlement: true })).toBe(true);
    const earlyId = mocks.startRepayment.mock.calls[1][1].requestId;
    expect(earlyId).toBe(mocks.startRepayment.mock.calls[0][1].requestId);
    expect(earlyId).toMatch(/^repay-/);

    mocks.startRepayment.mockResolvedValueOnce({
      data: makePayment({ paymentNo: 'PAY-N1', paymentType: 'REPAYMENT', status: 'WAIT_PAY', finalFlag: 'N', amount: 468, periodNo: 1 })
    });
    expect(await store.startRepayment({ amount: 468, channel: 'SPEI', periodNo: 1 })).toBe(true);
    const normalCommand = mocks.startRepayment.mock.calls[2][1];
    expect(normalCommand.requestId).not.toBe(earlyId);
    expect(normalCommand.periodNo).toBe(1);
    expect(normalCommand).not.toHaveProperty('earlySettlement');
    stop(store);
  });

  it('提前结清不可同时指定期次', async () => {
    mocks.getJourney.mockResolvedValue(journeyResponse(repaymentJourney));
    const store = useInstallmentStore();
    store.activate('ORDER-1');
    await store.load();

    expect(await store.startRepayment({ amount: '468', channel: 'SPEI', periodNo: 1, earlySettlement: true })).toBe(false);
    expect(store.errorCode).toBe('EARLY_REPAYMENT_PERIOD_INVALID');
    expect(mocks.startRepayment).not.toHaveBeenCalled();
    stop(store);
  });

  it('还款发起前校验金额、渠道和借据号，不合法时不发起请求', async () => {
    mocks.getJourney.mockResolvedValue(journeyResponse({ currentStep: 'REPAYMENT', orderStatus: 'REPAYING', allowedActions: ['START_REPAYMENT'], version: 2 }));
    const store = useInstallmentStore();
    store.activate('ORDER-1');
    await store.load();

    expect(await store.startRepayment({ amount: 0, channel: 'SPEI' })).toBe(false);
    expect(store.errorCode).toBe('PAYMENT_AMOUNT_INVALID');
    expect(await store.startRepayment({ amount: '10.123', channel: 'SPEI' })).toBe(false);
    expect(store.errorCode).toBe('PAYMENT_AMOUNT_INVALID');
    expect(await store.startRepayment({ amount: 10, channel: 'PAYPAL' })).toBe(false);
    expect(store.errorCode).toBe('PAYMENT_CHANNEL_INVALID');
    expect(await store.startRepayment({ amount: 10, channel: 'SPEI' })).toBe(false);
    expect(store.errorCode).toBe('REPAYMENT_BILL_UNAVAILABLE');
    expect(await store.startRepayment({ amount: '468', channel: 'SPEI', periodNo: 1, earlySettlement: true })).toBe(false);
    expect(store.errorCode).toBe('EARLY_REPAYMENT_PERIOD_INVALID');
    expect(mocks.startRepayment).not.toHaveBeenCalled();
  });
});

function stop(store: ReturnType<typeof useInstallmentStore>) {
  store.stopPaymentPolling();
  store.stopPolling();
}
