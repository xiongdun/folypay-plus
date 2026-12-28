import { afterEach, describe, expect, it, vi } from 'vitest';
import { collectShopDeviceInfo } from '../deviceSignals';
import {
  createBehaviorTracker,
  fieldCodeFromTarget,
  formatLocalDateTime,
  sanitizeFieldCode
} from '../behaviorTracker';

class MemoryStorage {
  private values = new Map<string, string>();
  get length() { return this.values.size; }
  clear() { this.values.clear(); }
  getItem(key: string) { return this.values.has(key) ? this.values.get(key)! : null; }
  key(index: number) { return [...this.values.keys()][index] ?? null; }
  removeItem(key: string) { this.values.delete(key); }
  setItem(key: string, value: string) { this.values.set(key, String(value)); }
}

function installBrowserGlobals(options: { userAgent: string; online?: boolean; effectiveType?: string; location?: string }) {
  const local = new MemoryStorage();
  const session = new MemoryStorage();
  if (options.location) session.setItem('shopLocation', options.location);
  vi.stubGlobal('localStorage', local);
  vi.stubGlobal('sessionStorage', session);
  vi.stubGlobal('navigator', {
    userAgent: options.userAgent,
    onLine: options.online ?? true,
    connection: options.effectiveType ? { effectiveType: options.effectiveType } : undefined
  });
  return { local, session };
}

afterEach(() => {
  vi.unstubAllGlobals();
});

describe('H5 设备基础信号采集', () => {
  it('只上报浏览器真实可获得字段，并稳定复用本机安装标识', () => {
    const { local } = installBrowserGlobals({
      userAgent: 'Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36',
      effectiveType: '4g'
    });

    const first = collectShopDeviceInfo();
    const second = collectShopDeviceInfo();

    expect(first.deviceId).toBeTruthy();
    expect(first.deviceId).toBe(second.deviceId);
    expect(local.getItem('shopDeviceId')).toBe(first.deviceId);
    expect(first).toMatchObject({
      captureSource: 'H5',
      captureVersion: 'h5-1.0',
      os: 'Android',
      osVersion: '14',
      networkType: '4g'
    });
    for (const unknown of ['rooted', 'emulator', 'tampered', 'hook', 'proxy', 'sensorConsistent']) {
      expect(first).not.toHaveProperty(unknown);
    }
  });

  it('推导 iOS 版本并只读取会话缓存位置，不主动请求定位授权', () => {
    installBrowserGlobals({
      userAgent: 'Mozilla/5.0 (iPhone; CPU iPhone OS 17_4 like Mac OS X) AppleWebKit/605.1.15',
      online: false,
      location: JSON.stringify({ latitude: 19.4326, longitude: -99.1332 })
    });

    const device = collectShopDeviceInfo();

    expect(device).toMatchObject({
      os: 'iOS',
      osVersion: '17.4',
      networkType: 'offline',
      latitude: 19.4326,
      longitude: -99.1332
    });
  });
});

describe('申请行为追踪器', () => {
  it('记录页面进入、真实字段变更和复制粘贴，提交批次带停留时长且不含输入值', () => {
    let now = new Date(2026, 11, 27, 10, 0, 0);
    let sequence = 0;
    const tracker = createBehaviorTracker({
      pageCode: 'purchase_credit_form',
      deviceId: 'device-1',
      sessionId: 'session-1',
      now: () => now,
      newId: prefix => `${prefix}-${++sequence}`
    });
    tracker.recordFieldChange('customerInfo-mobile');
    tracker.recordCopyPaste();
    now = new Date(2026, 11, 27, 10, 0, 5);

    const batch = tracker.takeBatch();

    expect(batch).toMatchObject({
      batchNo: 'behavior-4',
      sessionId: 'session-1',
      sourcePlatform: 'H5',
      sdkVersion: 'h5-1.0',
      deviceId: 'device-1'
    });
    expect(batch.events.map(event => event.eventType)).toEqual(['PAGE_ENTER', 'FIELD_CHANGE', 'COPY_PASTE']);
    expect(batch.events[0]).toMatchObject({
      pageCode: 'purchase_credit_form',
      eventTime: '2026-12-27T10:00:00.000',
      clientTime: '2026-12-27T10:00:00.000'
    });
    expect(batch.events[0].attributes.durationMs).toBe(5000);
    expect(batch.events[1]).toMatchObject({ fieldCode: 'customerInfo-mobile', attributes: { modifyCount: 1 } });
    expect(batch.events[2].attributes).toEqual({ copyCount: 1 });
    expect(JSON.stringify(batch)).not.toContain('secret');
    expect(tracker.pendingCount()).toBe(0);
  });

  it('字段编码仅取控件 id/name 并限制长度，忽略敏感属性', () => {
    expect(fieldCodeFromTarget({ id: 'customerInfo-mobile', value: '+525512345678' } as any))
      .toBe('customerInfo-mobile');
    expect(fieldCodeFromTarget({ id: '', getAttribute: () => 'customerInfo-curp' } as any))
      .toBe('customerInfo-curp');
    expect(fieldCodeFromTarget(null)).toBeUndefined();
    expect(sanitizeFieldCode('a b/c')).toBe('a_b_c');
    expect(sanitizeFieldCode('x'.repeat(100))).toHaveLength(64);
    expect(formatLocalDateTime(new Date(2026, 11, 27, 9, 5, 7, 8))).toBe('2026-12-27T09:05:07.008');
  });

  it('批次事件数量受上限保护且不伪造未发生事件', () => {
    const tracker = createBehaviorTracker({
      pageCode: 'purchase_credit_form',
      maxEvents: 2,
      newId: prefix => `${prefix}-fixed`
    });
    tracker.recordFieldChange('customerInfo-mobile');
    tracker.recordFieldChange('customerInfo-curp');
    tracker.recordCopyPaste();

    const batch = tracker.takeBatch();

    expect(batch.events).toHaveLength(2);
    expect(batch.events.map(event => event.eventType)).toEqual(['PAGE_ENTER', 'FIELD_CHANGE']);
  });
});
