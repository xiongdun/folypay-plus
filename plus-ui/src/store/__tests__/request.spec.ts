import { beforeEach, describe, expect, it, vi } from 'vitest';
import request from '@/utils/request';
import { publicUploadRequest, storeRequest } from '@/store/utils/request';
import { STORE_TOKEN_KEY } from '@/store/constants';
import { MemoryStorage } from './testUtils';

vi.mock('@/utils/request', () => ({ default: vi.fn((config: unknown) => Promise.resolve({ data: config })) }));

describe('门店请求身份隔离', () => {
  beforeEach(() => {
    vi.stubGlobal('localStorage', new MemoryStorage());
    vi.clearAllMocks();
  });
  it('只发送门店 Token，并显式禁止全局 Token 与通用防重', async () => {
    localStorage.setItem(STORE_TOKEN_KEY, 'store-only');
    localStorage.setItem('Admin-Token', 'other-session');
    await storeRequest({ url: '/store/workbench/orders', method: 'post', data: {}, headers: { repeatSubmit: false } });
    const config = vi.mocked(request).mock.calls[0][0] as any;
    expect(config.headers.Authorization).toBe('Bearer store-only');
    expect(config.headers.Authorization).not.toContain('other-session');
    expect(config.headers.isToken).toBe(false);
    expect(config.headers.repeatSubmit).toBe(false);
    expect(config.headers.skipAuthRedirect).toBe('true');
  });
  it('公开兑换无会话；上传只使用独立短会头，不带门店或客户 Authorization', async () => {
    localStorage.setItem(STORE_TOKEN_KEY, 'store-only');
    await publicUploadRequest({ url: '/store/upload/exchange', method: 'post', data: { ticket: 'one-time' } });
    await publicUploadRequest({ url: '/store/upload/evidence', method: 'get', headers: { 'X-Store-Upload-Session': 'short-session' } });
    const [exchange, evidence] = vi.mocked(request).mock.calls.map(call => call[0] as any);
    expect(exchange.headers.Authorization).toBeUndefined();
    expect(exchange.headers['X-Store-Upload-Session']).toBeUndefined();
    expect(evidence.headers.Authorization).toBeUndefined();
    expect(evidence.headers['X-Store-Upload-Session']).toBe('short-session');
    expect(evidence.headers.isToken).toBe(false);
  });
});
