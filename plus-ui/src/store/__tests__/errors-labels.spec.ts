import { describe, expect, it } from 'vitest';
import { isDeliveryNotFound, isStoreAccessRevoked, isUploadSessionInvalid, storeErrorStatus } from '@/store/utils/errors';
import {
  STORE_BLOCKER_CODES,
  STORE_DELIVERY_STATUS_CODES,
  STORE_MISSING_CODES,
  STORE_STATUS_CODES,
  STORE_PAY_TYPE_CODES,
  STORE_STEP_CODES,
  storeLabelKey
} from '@/store/utils/labels';
import es from '../i18n/es';
import en from '../i18n/en';
import zh from '../i18n/zh';

function lookup(messages: Record<string, unknown>, key: string): unknown {
  return key.split('.').reduce<unknown>((value, segment) => {
    if (!value || typeof value !== 'object') return undefined;
    return (value as Record<string, unknown>)[segment];
  }, { storeWorkbench: messages });
}

describe('门店业务错误分类（全局拦截器丢失业务 code 时的兜底）', () => {
  it('识别门店停用/会话失效与上传短会吊销，不误伤普通权限不足', () => {
    expect(isStoreAccessRevoked(new Error('门店已停用或员工访问权限已撤销'))).toBe(true);
    expect(isStoreAccessRevoked(new Error('门店会话无效'))).toBe(true);
    expect(isStoreAccessRevoked(new Error('当前员工无该门店操作权限'))).toBe(false);
    expect(isUploadSessionInvalid(new Error('上传会话无效、过期或不具备该订单动作权限'))).toBe(true);
    expect(isUploadSessionInvalid(new Error('上传会话订单不存在'))).toBe(true);
    expect(isUploadSessionInvalid(new Error('上传凭证已使用、过期或撤销，请重新扫码'))).toBe(true);
    expect(isUploadSessionInvalid(new Error('证据已被其他页面更新，请刷新后重试'))).toBe(false);
    expect(isDeliveryNotFound(new Error('交付请求不存在'))).toBe(true);
    expect(isDeliveryNotFound(new Error('订单已交付或当前状态不允许交付'))).toBe(false);
  });

  it('保留 HTTP status 并兼容未来稳定业务 code', () => {
    expect(storeErrorStatus({ status: 401 })).toBe(401);
    expect(storeErrorStatus({ response: { status: 403 } })).toBe(403);
    expect(storeErrorStatus(new Error('x'))).toBeUndefined();
    expect(isUploadSessionInvalid({ code: 'UPLOAD_SESSION_INVALID' })).toBe(true);
    expect(isDeliveryNotFound({ code: 'DELIVERY_NOT_FOUND' })).toBe(true);
    expect(isStoreAccessRevoked({ code: 'STORE_ACCESS_REVOKED' })).toBe(true);
  });
});

describe('门店状态/缺失项三语映射完整性', () => {
  const groups = [
    ['status', STORE_STATUS_CODES],
    ['step', STORE_STEP_CODES],
    ['payType', STORE_PAY_TYPE_CODES],
    ['missing', STORE_MISSING_CODES],
    ['blocker', STORE_BLOCKER_CODES],
    ['deliveryStatus', STORE_DELIVERY_STATUS_CODES]
  ] as const;

  it.each([['zh', zh], ['en', en], ['es', es]] as const)('%s 覆盖所有展示码', (_name, messages) => {
    for (const [group, codes] of groups) {
      for (const code of codes) {
        const key = storeLabelKey(group, code);
        const value = lookup(messages as Record<string, unknown>, key);
        expect(typeof value, key).toBe('string');
        expect(String(value).length, key).toBeGreaterThan(0);
      }
    }
    for (const key of ['storeWorkbench.ticket.regenerateRequired', 'storeWorkbench.delivery.evidenceVersion', 'storeWorkbench.overview.repaying']) {
      expect(lookup(messages as Record<string, unknown>, key), key).toBeTruthy();
    }
  });
});
