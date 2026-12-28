import { describe, expect, it, vi } from 'vitest';
import { canPrepareDelivery, canRequestDelivery, canOrdinaryCancel, mergeDelivery, shouldPollDelivery, shouldRecoverDelivery } from '@/store/utils/delivery';
import { canShowRepayment, isDeliveryProcessing, mergeServerProgress, mergeTimeline, progressStep, projectStoreOrder } from '@/store/utils/progress';
import { formatStoreTime } from '@/store/utils/format';
import type { StoreProgressStep } from '@/store/api/types';
import storeEn from '@/store/i18n/en';
import storeEs from '@/store/i18n/es';
import storeZh from '@/store/i18n/zh';
import { createStoreRequestId, StableRequest, stableCommandKey } from '@/store/utils/idempotency';
import { order } from './testUtils';

describe('进度和交付状态机', () => {
  it('时间线按绝对时间戳排序并按浏览器本地时区统一展示', () => {
    const early = Date.UTC(2026, 11, 28, 10, 6, 37);
    const late = Date.UTC(2026, 11, 28, 10, 10, 58);
    const sorted = mergeTimeline(
      [{ eventId: 'signed', step: 'READY', status: 'CONTRACT_SIGNED', occurredAt: '2026-12-28 04:10:58', occurredAtEpochMs: late, version: 60 }],
      [{ eventId: 'submitted', step: 'CREATED', status: 'PROFILE_SUBMITTED', occurredAt: '2026-12-28 10:06:37', occurredAtEpochMs: early, version: 20 }]
    );
    expect(sorted.map(item => item.eventId)).toEqual(['submitted', 'signed']);
    const date = new Date(early);
    const pad = (value: number) => String(value).padStart(2, '0');
    expect(formatStoreTime('2026-12-28 10:06:37', early)).toBe(
      `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())} ${pad(date.getHours())}:${pad(date.getMinutes())}:${pad(date.getSeconds())}`
    );
    expect(formatStoreTime('2026-12-28 10:06:37')).toBe('2026-12-28 10:06:37');
  });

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

describe('门店订单真实进度投影', () => {
  it('流程全款阶段按服务端 currentStep 投影并过滤未到达节点', () => {
    const stages: Array<[StoreProgressStep, string[]]> = [
      ['PENDING_PAYMENT', ['VISITED', 'CREATED', 'PENDING_PAYMENT']],
      ['COLLECTION_PENDING', ['VISITED', 'CREATED', 'COLLECTION_PENDING']],
      ['PAID', ['VISITED', 'CREATED', 'PAID']],
      ['DELIVERY_PENDING', ['VISITED', 'CREATED', 'PAID', 'DELIVERY_PENDING']],
      ['DELIVERY_CONFIRMED', ['VISITED', 'CREATED', 'PAID', 'DELIVERY_CONFIRMED']],
      ['COMPLETED', ['VISITED', 'CREATED', 'PAID', 'DELIVERY_CONFIRMED', 'COMPLETED']]
    ];
    for (const [currentStep, expectedCodes] of stages) {
      const projected = projectStoreOrder(order({ status: 'UNPAID', payType: 'FULL', purchaseProcessId: 9, processNo: 'PP1' }), {
        orderNo: 'ORDER-1',
        currentStatus: 'UNPAID',
        currentStep,
        currentRank: 30,
        entries: [
          { code: 'VISITED', label: '已核验到店', rank: 10, reached: true },
          ...expectedCodes.filter(code => code !== 'VISITED').map((code, index) => ({ code, label: code, rank: (index + 2) * 10, reached: true })),
          { code: 'REPAYMENT', label: '还款中', rank: 60, reached: false }
        ]
      });
      expect(projected.currentStep).toBe(currentStep);
      expect(projected.timeline.map(item => item.eventId)).toEqual(expectedCodes);
      expect(projected.timeline.every(item => item.reached)).toBe(true);
      expect(projected.timeline.some(item => item.eventId === 'REPAYMENT')).toBe(false);
    }
  });

  it('旧直接订单待付款映射为 PENDING_PAYMENT，不再显示未知进度', () => {
    expect(progressStep('UNPAID')).toBe('PENDING_PAYMENT');
    expect(progressStep('PENDING_PAYMENT')).toBe('PENDING_PAYMENT');
    expect(progressStep('COLLECTION_PENDING')).toBe('COLLECTION_PENDING');
    expect(progressStep('PAID')).toBe('PAID');
    expect(progressStep('DELIVERY_PENDING')).toBe('DELIVERY_PENDING');
    expect(progressStep('DELIVERY_CONFIRMED')).toBe('DELIVERY_CONFIRMED');
    expect(progressStep('EXCEPTION')).toBe('EXCEPTION');
    const legacy = projectStoreOrder(order({ status: 'UNPAID', payType: 'CASH_ON_PICKUP', purchaseProcessId: null }), {
      orderNo: 'MO1',
      currentStatus: 'UNPAID',
      currentRank: 10,
      entries: [{ code: 'PENDING_PAYMENT', label: '待付款', rank: 10, reached: true }]
    });
    expect(legacy.currentStep).toBe('PENDING_PAYMENT');
    expect(legacy.timeline[0].step).toBe('PENDING_PAYMENT');
  });

  it('流程全款相同版本号下按真实阶段前进且旧阶段不能覆盖较新阶段', () => {
    const base = order({ status: 'UNPAID', payType: 'FULL', purchaseProcessId: 9 });
    const stage = (currentStep: StoreProgressStep, code: string) => projectStoreOrder(base, {
      orderNo: 'ORDER-1', currentStatus: 'UNPAID', currentStep, currentRank: 30,
      entries: [{ code, label: code, rank: 30, reached: true }]
    });
    const pendingPayment = stage('PENDING_PAYMENT', 'PENDING_PAYMENT');
    const collectionPending = stage('COLLECTION_PENDING', 'COLLECTION_PENDING');
    const paid = stage('PAID', 'PAID');
    expect(mergeServerProgress(pendingPayment, collectionPending).currentStep).toBe('COLLECTION_PENDING');
    expect(mergeServerProgress(collectionPending, paid).currentStep).toBe('PAID');
    expect(mergeServerProgress(paid, pendingPayment).currentStep).toBe('PAID');
  });

  it('三语均包含流程全款与异常阶段文案', () => {
    const codes: StoreProgressStep[] = ['PENDING_PAYMENT', 'COLLECTION_PENDING', 'PAID', 'DELIVERY_PENDING', 'DELIVERY_CONFIRMED', 'EXCEPTION'];
    for (const messages of [storeZh, storeEn, storeEs]) {
      for (const code of codes) {
        expect(messages.step[code].length).toBeGreaterThan(0);
      }
    }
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
