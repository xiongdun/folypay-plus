import type { AxiosPromise } from '@/utils/api-types';
import request from '@/utils/request';
import { SHOP_CLIENT_ID } from '@/shop/constants';

/**
 * 商城请求:在项目请求封装的基础上携带商城客户端标识。
 * 登录状态失效时不弹后台的重新登录框,由商城页面自行处理。
 */
export function shopRequest<T = any>(config: any): AxiosPromise<T> {
  return request({
    ...config,
    headers: {
      ...config.headers,
      clientid: SHOP_CLIENT_ID,
      skipAuthRedirect: 'true'
    }
  });
}
