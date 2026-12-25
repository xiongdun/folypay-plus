import { describe, expect, it, vi } from 'vitest';
import { canPrepareDelivery, canRequestDelivery, canOrdinaryCancel, mergeDelivery, shouldPollDelivery, shouldRecoverDelivery } from '@/store/utils/delivery';
import { canShowRepayment, isDeliveryProcessing, mergeServerProgress, projectStoreOrder } from '@/store/utils/progress';
import { createStoreRequestId, StableRequest, stableCommandKey } from '@/store/utils/idempotency';
import { order } from './testUtils';

describe('进度和交付状态机', () => {
  it('低版本和乱序较旧进度不能覆盖服务端较新状态，但保留原始事件', () => {
    const current = order({ currentStep: 'DELIVERY', version: 4, timeline: [{ eventId: 'new', step: 'DELIVERY', status: 'CONFIRMED', occurredAt: '2026-12-19T12:00:00Z', version: 4 }] });
    const old = order({ currentStep: 'RISK', version: 3, timeline: [{ eventId: 'old', step: 'RISK', status: 'PASS', occurredAt: '2026-12-19T11:00:00Z', version: 3 }] });
    const merged = mergeServerProgress(current, old);
    expect(merged.currentStep).toBe('DELIVERY');
    expect(merged.version).toBe(4);
    expect(merged.timeline.map(item => item.eventId)).toEqual(['old', 'new']);
    expect(mergeServerProgress(current, order({ orderNo: 'OTHER' })).orderNo).toBe('OTHER');
  });

  it('CREDIT_REJECTED 投影为 REJECTED 且覆盖较早的 CREATED 进度', () => {
    const summary = order({ status: 'CREDIT_REJECTED', currentStep: 'CREATED', version: 10, timeline: [] });
    const timeline = {
      orderNo: 'ORDER-1', currentStatus: 'CREDIT_REJECTED', currentRank: 10,
      entries: [{ code: 'PENDING_CREDIT', label: '待授信', rank: 10, reached: true }]
    };
    const incoming = projectStoreOrder(summary, timeline);
    expect(incoming.currentStep).toBe('REJECTED');
    const merged = mergeServerProgress(order({ currentStep: 'CREATED', version: 10, timeline: [] }), incoming);
    expect(merged.currentStep).toBe('REJECTED');
  });

  it('最终放款前不能显示还款中，处理中原请求可恢复', () => {
    expect(isDeliveryProcessing('ACCEPTED')).toBe(true);
    expect(isDeliveryProcessing('UNKNOWN')).toBe(true);
    expect(canShowRepayment(order({ status: 'DISBURSING', currentStep: 'DISBURSEMENT', delivery: { orderNo: 'ORDER-1', deliveryRequestId: 'D1', status: 'SUCCESS' } }))).toBe(false);
    expect(canShowRepayment(order({ status: 'REPAYING', currentStep: 'REPAYMENT', delivery: { orderNo: 'ORDER-1', deliveryRequestId: 'D1', status: 'SUCCESS' } }))).toBe(true);
    expect(canShowRepayment(order({ status: 'COMPLETED', currentStep: 'COMPLETED', delivery: { orderNo: 'ORDER-1', deliveryRequestId: 'D1', status: 'SUCCESS' } }))).toBe(true);
    expect(shouldRecoverDelivery({ orderNo: 'ORDER-1', deliveryRequestId: 'D1', status: 'PROCESSING' })).toBe(true);
    expect(canPrepareDelivery(undefined)).toBe(true);
    expect(canPrepareDelivery({ orderNo: 'ORDER-1', deliveryRequestId: 'D1', status: 'FAILED' })).toBe(true);
    expect(canPrepareDelivery({ orderNo: 'ORDER-1', deliveryRequestId: 'D1', status: 'PROCESSING' })).toBe(false);
    expect(canPrepareDelivery({ orderNo: 'ORDER-1', deliveryRequestId: 'D1', status: 'UNKNOWN' }, true)).toBe(true);
    expect(shouldPollDelivery({ orderNo: 'ORDER-1', deliveryRequestId: 'D1', status: 'UNKNOWN' })).toBe(true);
    expect(shouldPollDelivery({ orderNo: 'ORDER-1', deliveryRequestId: 'D1', status: 'UNKNOWN' }, true)).toBe(false);
    expect(canOrdinaryCancel({ orderNo: 'ORDER-1', deliveryRequestId: 'D1', status: 'SUCCESS' })).toBe(false);
    expect(canOrdinaryCancel({ orderNo: 'ORDER-1', deliveryRequestId: 'D1', status: 'CONFIRMED' })).toBe(false);
  });

  it('必须第一次确认且条件完整才允许第二次确认；最终成功不倒退', () => {
    const check = { orderNo: 'ORDER-1', canDeliver: true, missingItems: [], blockers: [], evidenceVersion: 2, confirmationToken: 'confirm' };
    expect(canRequestDelivery(check, 'IDLE')).toBe(false);
    expect(canRequestDelivery(check, 'FIRST_CONFIRMED')).toBe(true);
    expect(canRequestDelivery({ ...check, missingItems: ['VIN'] }, 'FIRST_CONFIRMED')).toBe(false);
    const success = { orderNo: 'ORDER-1', deliveryRequestId: 'D1', status: 'SUCCESS' } as const;
    expect(mergeDelivery(success, { ...success, status: 'PROCESSING' })).toBe(success);
    const processing = { orderNo: 'ORDER-1', deliveryRequestId: 'D1', status: 'PROCESSING' } as const;
    expect(mergeDelivery(processing, { ...processing, status: 'ACCEPTED' })).toBe(processing);
    expect(mergeDelivery(processing, { ...processing, status: 'SUCCESS' }).status).toBe('SUCCESS');
  });
});

describe('稳定请求号', () => {
  it('重复执行共享同一 Promise 与业务命令', async () => {
    let resolve!: (value: string) => void;
    const action = vi.fn((command: { requestId: string }) => new Promise<string>(done => { resolve = done; }));
    const stable = new StableRequest({ requestId: 'order-R1', value: 1 }, action);
    const first = stable.execute();
    const second = stable.execute();
    expect(second).toBe(first);
    expect(action).toHaveBeenCalledTimes(1);
    expect(stable.requestId).toBe('order-R1');
    resolve('ORDER-1');
    expect(await first).toBe('ORDER-1');
    expect(createStoreRequestId('delivery')).toMatch(/^delivery-[0-9a-f-]{36}$/);
    expect(stableCommandKey({ b: 1, a: { y: 2, x: 1 } })).toBe(stableCommandKey({ a: { x: 1, y: 2 }, b: 1 }));
    expect(stableCommandKey({ a: 1 })).not.toBe(stableCommandKey({ a: 2 }));
  });
});
