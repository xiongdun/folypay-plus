import { readFileSync } from 'node:fs';
import { beforeEach, describe, expect, it, vi } from 'vitest';

const mocks = vi.hoisted(() => ({ request: vi.fn() }));
vi.mock('@/shop/utils/shopRequest', () => ({ shopRequest: mocks.request }));

import { reportCreditBehaviorEvents, reportCreditDevice } from '../purchase/api';

describe('版本化授信 H5 设备与行为事件接口契约', () => {
  beforeEach(() => {
    mocks.request.mockReset();
    mocks.request.mockImplementation(config => Promise.resolve({ data: config.data }));
  });

  it('设备与行为上报使用本人订单路径且载荷不含客户身份或授权记录ID', async () => {
    await reportCreditDevice('ORDER 1', { device: { deviceId: 'device-1', captureSource: 'H5', captureVersion: 'h5-1.0' } });
    await reportCreditBehaviorEvents('ORDER 1', {
      batchNo: 'B1', sessionId: 'S1', sourcePlatform: 'H5', sdkVersion: 'h5-1.0', deviceId: 'device-1',
      events: [{ eventNo: 'E1', eventType: 'FIELD_CHANGE', pageCode: 'purchase_credit_form', fieldCode: 'customerInfo-mobile', eventTime: '2026-12-27T10:00:00.000', clientTime: '2026-12-27T10:00:00.000', attributes: { modifyCount: 1 } }]
    });

    expect(mocks.request.mock.calls.map(call => call[0].url)).toEqual([
      '/mall/app/purchase-credit/ORDER%201/device',
      '/mall/app/purchase-credit/ORDER%201/behavior/events'
    ]);
    expect(mocks.request.mock.calls[0][0].data).toEqual({ device: expect.objectContaining({ captureSource: 'H5' }) });
    expect(mocks.request.mock.calls[0][0].data.device).not.toHaveProperty('rooted');
    expect(mocks.request.mock.calls[1][0].data).not.toHaveProperty('customerUserId');
    expect(mocks.request.mock.calls[1][0].data).not.toHaveProperty('consentId');
    expect(mocks.request.mock.calls[1][0].data.events[0].fieldCode).toBe('customerInfo-mobile');
  });

  it('旧分期表单接入行为采集授权与真实字段/剪贴板事件，不记录字段值', () => {
    const form = readFileSync(new URL('../installment/components/ApplicationForm.vue', import.meta.url), 'utf8');
    expect(form).toContain('@change="onFieldChange"');
    expect(form).toContain('@copy="onClipboard"');
    expect(form).toContain('@paste="onClipboard"');
    expect(form).toContain("setConsent('BEHAVIOR_EVENT'");
    expect(form).toContain('shop.installment.consent.behaviorEvent');
    expect(form).toContain('store.startBehaviorTracking');
    expect(form).toContain('store.trackBehaviorFieldChange');
    expect(form).toContain('fieldCodeFromTarget');
  });
});
