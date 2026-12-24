import { beforeEach, describe, expect, it, vi } from 'vitest';
import { computed } from 'vue';
import request from '@/utils/request';
import { MemoryStorage } from '@/store/__tests__/testUtils';
import { SHOP_CLIENT_ID, SHOP_TOKEN_KEY } from '@/shop/constants';
import { getShopToken, removeShopToken, setShopToken } from '@/shop/utils/auth';
import { shopRequest } from '@/shop/utils/shopRequest';

const shopMocks = vi.hoisted(() => ({
  warning: vi.fn(),
  t: vi.fn((key: string) => key),
  replace: vi.fn(() => Promise.resolve()),
  route: { path: '/shop/checkout/1', fullPath: '/shop/checkout/1?from=test' }
}));

vi.mock('@/router', () => ({
  default: {
    currentRoute: { value: shopMocks.route },
    replace: shopMocks.replace
  }
}));
vi.mock('@/shop/router', () => ({ SHOP_LOGIN_PATH: '/shop/login' }));
vi.mock('@/lang/index', () => ({ default: { global: { t: shopMocks.t } } }));
vi.mock('element-plus/es', () => ({ ElMessage: { warning: shopMocks.warning } }));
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

  it('业务 401 时清理商城 token、提示登录失效并跳转商城登录页，不影响后台会话', async () => {
    setShopToken('frozen-shop-token');
    vi.mocked(request).mockRejectedValueOnce({ status: 401, message: 'token 已被冻结：frozen-shop-token' });

    await expect(shopRequest({ url: '/mall/app/order', method: 'post', data: {} })).rejects.toMatchObject({ status: 401 });

    expect(getShopToken()).toBe('');
    expect(localStorage.getItem(SHOP_TOKEN_KEY)).toBeNull();
    expect(localStorage.getItem('Admin-Token')).toBe('admin-session');
    expect(shopMocks.warning).toHaveBeenCalledWith('shop.auth.loginExpired');
    expect(shopMocks.replace).toHaveBeenCalledWith({
      path: '/shop/login',
      query: { redirect: encodeURIComponent('/shop/checkout/1?from=test') }
    });
  });

  it('网关返回 HTTP 502 但业务 code=401 时同样按登录失效处理', async () => {
    setShopToken('frozen-shop-token');
    vi.mocked(request).mockRejectedValueOnce({
      response: { status: 502, data: { code: 401, msg: 'token 已被冻结：frozen-shop-token' } }
    });

    await expect(shopRequest({ url: '/mall/app/order', method: 'post', data: {} })).rejects.toBeDefined();

    expect(getShopToken()).toBe('');
    expect(shopMocks.warning).toHaveBeenCalledWith('shop.auth.loginExpired');
    expect(shopMocks.replace).toHaveBeenCalledTimes(1);
  });

  it('登录接口自身返回 401 时不按 token 失效处理，避免登录页循环跳转', async () => {
    setShopToken('frozen-shop-token');
    vi.mocked(request).mockRejectedValueOnce({ status: 401, message: 'invalid credentials' });

    await expect(
      shopRequest({ url: '/auth/login', method: 'post', data: {}, headers: { isToken: false } })
    ).rejects.toMatchObject({ status: 401 });

    expect(getShopToken()).toBe('frozen-shop-token');
    expect(shopMocks.warning).not.toHaveBeenCalled();
    expect(shopMocks.replace).not.toHaveBeenCalled();
  });

  it('非登录失效错误不清理 token、不跳转', async () => {
    setShopToken('shop-session');
    vi.mocked(request).mockRejectedValueOnce({ response: { status: 500, data: { code: 500 } } });

    await expect(shopRequest({ url: '/mall/app/order', method: 'post', data: {} })).rejects.toBeDefined();

    expect(getShopToken()).toBe('shop-session');
    expect(shopMocks.replace).not.toHaveBeenCalled();
  });
});
