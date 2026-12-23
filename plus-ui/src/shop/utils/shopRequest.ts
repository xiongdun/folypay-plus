import type { AxiosPromise } from '@/utils/api-types';
import request from '@/utils/request';
import { SHOP_CLIENT_ID } from '@/shop/constants';
import { getShopToken } from '@/shop/utils/auth';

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
  return request({
    ...config,
    headers
  });
}
