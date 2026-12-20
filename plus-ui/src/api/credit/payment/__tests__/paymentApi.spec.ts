import { readFileSync } from 'node:fs';
import { beforeEach, describe, expect, it, vi } from 'vitest';

const requestMock = vi.hoisted(() => vi.fn().mockResolvedValue({ code: 200, data: {} }));
vi.mock('@/utils/request', () => ({ default: requestMock }));

import {
  getPaymentOrder,
  getPaymentOrderMonitoring,
  listPaymentManualQueue,
  listPaymentOrder,
  listPaymentOrderAttempts,
  listPaymentOrderEvents,
  listPaymentReconActions,
  listPaymentReconBatchDiffs,
  listPaymentReconBatches,
  listPaymentReconDiffs,
  recoverPaymentOrder,
  refreshPaymentOrderInstruction,
  requestPaymentDiffRecovery,
  resolvePaymentDiff,
  retryPaymentOrderPosting,
  reviewPaymentDiffRecovery,
  runPaymentRecon
} from '@/api/credit/payment';
import { IdempotentRequestIds } from '@/views/credit/payment/paymentBusiness';

const lastRequest = () => requestMock.mock.calls[requestMock.mock.calls.length - 1][0];

beforeEach(() => {
  requestMock.mockClear();
});

describe('支付运营 API 契约（credit 前缀）', () => {
  it('订单分页、详情、尝试、事件与监控/人工队列路径正确', async () => {
    const query = { paymentType: 'DISBURSEMENT', status: 'UNKNOWN', businessNo: 'MALL-1', pageNum: 1, pageSize: 10 };
    await listPaymentOrder(query);
    expect(lastRequest()).toMatchObject({ url: '/credit/payment/order/list', method: 'get', params: query });
    await getPaymentOrder(9);
    expect(lastRequest()).toMatchObject({ url: '/credit/payment/order/9', method: 'get' });
    await listPaymentOrderAttempts(9);
    expect(lastRequest()).toMatchObject({ url: '/credit/payment/order/9/attempts', method: 'get' });
    await listPaymentOrderEvents(9);
    expect(lastRequest()).toMatchObject({ url: '/credit/payment/order/9/events', method: 'get' });
    await getPaymentOrderMonitoring();
    expect(lastRequest()).toMatchObject({ url: '/credit/payment/order/monitoring', method: 'get' });
    await listPaymentManualQueue();
    expect(lastRequest()).toMatchObject({ url: '/credit/payment/order/manual-queue', method: 'get' });
  });

  it('查单恢复、指令刷新、本地联动重试均为只按原交易的受控 POST', async () => {
    await recoverPaymentOrder(9);
    expect(lastRequest()).toMatchObject({ url: '/credit/payment/order/9/recover', method: 'post' });
    await refreshPaymentOrderInstruction(9);
    expect(lastRequest()).toMatchObject({ url: '/credit/payment/order/9/instruction', method: 'post' });
    await retryPaymentOrderPosting(9);
    expect(lastRequest()).toMatchObject({ url: '/credit/payment/order/9/retry-posting', method: 'post' });
    for (const call of requestMock.mock.calls) {
      expect(String(call[0].url)).not.toMatch(/success|force|status.*put/i);
      expect(call[0].method).not.toBe('put');
    }
  });

  it('对账运行、批次、差异与审计动作路径和参数正确', async () => {
    const command = { channel: 'SPEI', merchantId: 'M-1', businessDate: '2026-12-19', timezone: 'America/Mexico_City', paymentType: 'DISBURSEMENT' };
    await runPaymentRecon(command);
    expect(lastRequest()).toMatchObject({ url: '/credit/payment/recon/run', method: 'post', data: command });
    await listPaymentReconBatches({ status: 'COMPLETED', pageNum: 2, pageSize: 20 });
    expect(lastRequest()).toMatchObject({
      url: '/credit/payment/recon/batches', method: 'get', params: { status: 'COMPLETED', pageNum: 2, pageSize: 20 }
    });
    await listPaymentReconBatchDiffs(7, 'OPEN');
    expect(lastRequest()).toMatchObject({ url: '/credit/payment/recon/batches/7/diffs', method: 'get', params: { status: 'OPEN' } });
    await listPaymentReconDiffs();
    expect(lastRequest()).toMatchObject({ url: '/credit/payment/recon/diffs', method: 'get' });
    expect(lastRequest().params).toBeUndefined();
    await listPaymentReconActions(55);
    expect(lastRequest()).toMatchObject({ url: '/credit/payment/recon/diffs/55/actions', method: 'get' });
  });

  it('恢复申请、复核与人工核对带幂等 requestId 且不直接改状态字段', async () => {
    await requestPaymentDiffRecovery(55, { requestId: 'REQ-1' });
    expect(lastRequest()).toMatchObject({
      url: '/credit/payment/recon/diffs/55/recovery/request', method: 'post', data: { requestId: 'REQ-1' }
    });
    await reviewPaymentDiffRecovery(55, { requestId: 'REVIEW-1', approved: true, note: '证据一致' });
    expect(lastRequest()).toMatchObject({
      url: '/credit/payment/recon/diffs/55/recovery/review', method: 'post',
      data: { requestId: 'REVIEW-1', approved: true, note: '证据一致' }
    });
    await reviewPaymentDiffRecovery(55, { requestId: 'REVIEW-2', approved: false, note: '拒绝' });
    expect(lastRequest()).toMatchObject({
      url: '/credit/payment/recon/diffs/55/recovery/review', method: 'post',
      data: { requestId: 'REVIEW-2', approved: false, note: '拒绝' }
    });
    await resolvePaymentDiff(55, { requestId: 'RESOLVE-1', note: '人工核对一致' });
    expect(lastRequest()).toMatchObject({
      url: '/credit/payment/recon/diffs/55/resolve', method: 'post', data: { requestId: 'RESOLVE-1', note: '人工核对一致' }
    });
  });

  it('批准恢复失败重试复用同一幂等 requestId 且调用正确复核请求', async () => {
    const ids = new IdempotentRequestIds();
    const scope = 'review:55:approve';
    const send = () => reviewPaymentDiffRecovery(55, {
      requestId: ids.get(scope, 'pay-review'),
      approved: true,
      note: '金额币种一致，同意恢复'
    });
    const firstId = ids.get(scope, 'pay-review');
    requestMock.mockRejectedValueOnce(new Error('timeout'));
    await expect(send()).rejects.toThrow('timeout');
    await send();
    expect(requestMock.mock.calls[0][0]).toMatchObject({
      url: '/credit/payment/recon/diffs/55/recovery/review',
      method: 'post',
      data: { requestId: firstId, approved: true, note: '金额币种一致，同意恢复' }
    });
    expect(requestMock.mock.calls[1][0].data.requestId).toBe(firstId);
    ids.clear(scope);
    expect(ids.get(scope, 'pay-review')).not.toBe(firstId);
  });

  it('API 不暴露强制成功或篡改账务结果的方法', () => {
    const source = readFileSync(new URL('../index.ts', import.meta.url), 'utf8');
    const exported = [...source.matchAll(/export const (\w+)/g)].map(match => match[1]);
    expect(exported.length).toBeGreaterThanOrEqual(16);
    expect(exported.join(',')).not.toMatch(/force|markSuccess|setStatus/i);
    expect(source).not.toMatch(/method:\s*['"](?:put|delete|patch)['"]/i);
  });
});
