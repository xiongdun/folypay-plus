import { beforeEach, describe, expect, it, vi } from 'vitest';

const mocks = vi.hoisted(() => ({ request: vi.fn() }));
vi.mock('@/shop/utils/shopRequest', () => ({ shopRequest: mocks.request }));

import {
  getInstallmentPayment,
  getInstallmentPayments,
  recoverInstallmentPayment,
  startInstallmentDownPayment,
  startInstallmentRepayment
} from '../api';

describe('首付/还款支付 REST 契约', () => {
  beforeEach(() => {
    mocks.request.mockReset();
    mocks.request.mockImplementation(config => Promise.resolve({ data: config.data }));
  });

  it('首付与还款发起到既有订单路径并携带 requestId/channel', async () => {
    await startInstallmentDownPayment('ORDER 1', { requestId: 'DOWN-1', channel: 'SPEI' });
    await startInstallmentRepayment('ORDER 1', {
      requestId: 'REPAY-1', channel: 'OXXO', amount: 123.45, billNo: 'BILL-1', periodNo: 2
    });
    expect(mocks.request.mock.calls.map(call => call[0].url)).toEqual([
      '/mall/app/installment/ORDER%201/down-payment',
      '/mall/app/installment/ORDER%201/repayments'
    ]);
    expect(mocks.request.mock.calls[0][0]).toMatchObject({
      method: 'post', data: { requestId: 'DOWN-1', channel: 'SPEI' }, headers: { repeatSubmit: false }
    });
    expect(mocks.request.mock.calls[1][0]).toMatchObject({
      method: 'post',
      data: { requestId: 'REPAY-1', channel: 'OXXO', amount: 123.45, billNo: 'BILL-1', periodNo: 2 },
      headers: { repeatSubmit: false }
    });
  });

  it('列表按 paymentType 查询，单笔查询与 recover 使用原 paymentNo', async () => {
    await getInstallmentPayments('O 1', 'DOWN_PAYMENT');
    await getInstallmentPayments('O 1', 'REPAYMENT');
    await getInstallmentPayment('O 1', 'PAY/1');
    await recoverInstallmentPayment('O 1', 'PAY/1');
    expect(mocks.request.mock.calls.map(call => call[0].url)).toEqual([
      '/mall/app/installment/O%201/payments',
      '/mall/app/installment/O%201/payments',
      '/mall/app/installment/O%201/payments/PAY%2F1',
      '/mall/app/installment/O%201/payments/PAY%2F1/recover'
    ]);
    expect(mocks.request.mock.calls[0][0]).toMatchObject({ method: 'get', params: { paymentType: 'DOWN_PAYMENT' } });
    expect(mocks.request.mock.calls[1][0]).toMatchObject({ method: 'get', params: { paymentType: 'REPAYMENT' } });
    expect(mocks.request.mock.calls[3][0]).toMatchObject({
      method: 'post', data: {}, headers: { repeatSubmit: false }
    });
  });

  it('列表不带 paymentType 时请求全部类型且没有虚构的后台或强制成功接口', async () => {
    await getInstallmentPayments('O1');
    const config = mocks.request.mock.calls[0][0];
    expect(config.url).toBe('/mall/app/installment/O1/payments');
    expect(config.params).toBeUndefined();
    expect(JSON.stringify(mocks.request.mock.calls)).not.toMatch(/force|success.*post/i);
  });
});
