import type { AxiosPromise } from '@/utils/api-types';
import request from '@/utils/request';
import { STORE_CLIENT_ID } from '@/store/constants';
import { getStoreLanguage } from '@/store/utils/language';
import { getStoreToken } from '@/store/utils/storage';

export interface StoreRequestConfig {
  url: string;
  method: 'get' | 'post' | 'put' | 'delete';
  params?: object;
  data?: unknown;
  headers?: Record<string, unknown>;
  responseType?: 'blob' | 'arraybuffer';
}

/** 门店请求只携带门店会话，不允许全局拦截器附加后台或客户 Token。 */
export function storeRequest<T>(config: StoreRequestConfig): AxiosPromise<T> {
  const token = getStoreToken();
  const headers: Record<string, unknown> = {
    ...config.headers,
    clientid: STORE_CLIENT_ID,
    isToken: false,
    skipAuthRedirect: 'true',
    storeRequest: 'true',
    storeLang: getStoreLanguage()
  };
  if (token) headers.Authorization = `Bearer ${token}`;
  else delete headers.Authorization;
  return request({ ...config, headers });
}

/** 公开上传请求仅使用 ticket 兑换的短会 Token，不读取任何门店或客户会话。 */
export function publicUploadRequest<T>(config: StoreRequestConfig): AxiosPromise<T> {
  const headers: Record<string, unknown> = {
    ...config.headers,
    isToken: false,
    skipAuthRedirect: 'true',
    storeRequest: 'true',
    storeLang: getStoreLanguage(),
    clientid: STORE_CLIENT_ID
  };
  delete headers.Authorization;
  return request({ ...config, headers });
}
