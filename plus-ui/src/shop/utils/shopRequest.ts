import type { AxiosPromise } from '@/utils/api-types';
import request from '@/utils/request';
import { SHOP_CLIENT_ID } from '@/shop/constants';
import { getShopToken, removeShopToken } from '@/shop/utils/auth';

let handlingShopAuthFailure = false;

/**
 * 兼容两种失败形态：业务封装的 401，以及网关/代理返回的非 2xx 响应。
 */
function isShopUnauthorized(error: any): boolean {
  const businessCode = error?.response?.data?.code ?? error?.code;
  return (
    error?.status === 401 ||
    error?.response?.status === 401 ||
    businessCode === 401 ||
    businessCode === '401'
  );
}

/**
 * 商城会话失效：只清理商城 token 并回到商城登录页，不能触发后台登录弹窗。
 */
async function handleShopSessionExpired(): Promise<void> {
  if (handlingShopAuthFailure) return;
  handlingShopAuthFailure = true;
  try {
    removeShopToken();
    const [{ default: router }, { default: i18n }, { SHOP_LOGIN_PATH }, { ElMessage }] = await Promise.all([
      import('@/router'),
      import('@/lang/index'),
      import('@/shop/router'),
      import('element-plus/es')
    ]);
    const current = router.currentRoute.value;
    if (current.path === SHOP_LOGIN_PATH) return;
    ElMessage.warning(i18n.global.t('shop.auth.loginExpired'));
    await router.replace({ path: SHOP_LOGIN_PATH, query: { redirect: encodeURIComponent(current.fullPath) } });
  } finally {
    handlingShopAuthFailure = false;
  }
}

/**
 * 商城请求:在项目请求封装的基础上携带商城客户端标识与独立的商城会话。
 * 必须关闭全局 Token 附加，避免把同源后台或门店会话带给商城接口。
 * 登录状态失效时不弹后台的重新登录框,由商城页面自行处理。
 */
export function shopRequest<T = any>(config: any): AxiosPromise<T> {
  const headers: Record<string, any> = {
    ...config.headers,
    clientid: SHOP_CLIENT_ID,
    isToken: false,
    skipAuthRedirect: 'true'
  };
  const token = config.headers?.isToken === false ? '' : getShopToken();
  if (token) {
    headers.Authorization = `Bearer ${token}`;
  } else {
    delete headers.Authorization;
  }
  const requestConfig = {
    ...config,
    headers
  };
  if (config.headers?.isToken === false) {
    return request(requestConfig);
  }
  return request(requestConfig).catch(async (error: unknown) => {
    if (isShopUnauthorized(error)) {
      try {
        await handleShopSessionExpired();
      } catch {
        // 会话跳转失败时仍抛出原始错误，交给调用方收尾。
      }
    }
    throw error;
  });
}
