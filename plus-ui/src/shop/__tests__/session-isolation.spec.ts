import { beforeEach, describe, expect, it, vi } from 'vitest';
import { computed } from 'vue';
import request from '@/utils/request';
import { MemoryStorage } from '@/store/__tests__/testUtils';
import { SHOP_CLIENT_ID, SHOP_TOKEN_KEY } from '@/shop/constants';
import { getShopToken, removeShopToken, setShopToken } from '@/shop/utils/auth';
import { shopRequest } from '@/shop/utils/shopRequest';

vi.mock('@/utils/request', () => ({ default: vi.fn((config: unknown) => Promise.resolve({ data: config })) }));

describe('商城客户会话隔离', () => {
  beforeEach(() => {
    vi.stubGlobal('localStorage', new MemoryStorage());
    localStorage.setItem('Admin-Token', 'admin-session');
    vi.clearAllMocks();
  });

  it('保存和退出商城会话不覆盖或清除后台会话', () => {
    const isLoggedIn = computed(() => !!getShopToken());
    setShopToken('shop-session');

    expect(isLoggedIn.value).toBe(true);
    expect(getShopToken()).toBe('shop-session');
    expect(localStorage.getItem(SHOP_TOKEN_KEY)).toBe('shop-session');
    expect(localStorage.getItem('Admin-Token')).toBe('admin-session');

    removeShopToken();
    expect(isLoggedIn.value).toBe(false);
    expect(getShopToken()).toBe('');
    expect(localStorage.getItem('Admin-Token')).toBe('admin-session');
  });

  it('商城请求只携带商城令牌，并关闭全局拦截器的后台令牌附加', async () => {
    setShopToken('shop-session');

    await shopRequest({ url: '/mall/app/purchase-process', method: 'post', data: {} });

    const config = vi.mocked(request).mock.calls[0][0] as any;
    expect(config.headers.Authorization).toBe('Bearer shop-session');
    expect(config.headers.Authorization).not.toContain('admin-session');
    expect(config.headers.clientid).toBe(SHOP_CLIENT_ID);
    expect(config.headers.isToken).toBe(false);
    expect(config.headers.skipAuthRedirect).toBe('true');
  });

  it('只有后台令牌时，商城请求不携带 Authorization', async () => {
    await shopRequest({ url: '/mall/app/purchase-process', method: 'post', data: {} });

    const config = vi.mocked(request).mock.calls[0][0] as any;
    expect(config.headers.Authorization).toBeUndefined();
    expect(config.headers.isToken).toBe(false);
  });

  it('登录等显式 isToken:false 的商城请求不带旧商城令牌', async () => {
    setShopToken('shop-session');

    await shopRequest({ url: '/auth/login', method: 'post', data: {}, headers: { isToken: false } });

    const config = vi.mocked(request).mock.calls[0][0] as any;
    expect(config.headers.Authorization).toBeUndefined();
    expect(config.headers.isToken).toBe(false);
  });
});
