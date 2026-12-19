export const STORE_BASE_PATH = '/store';
export const STORE_LOGIN_PATH = `${STORE_BASE_PATH}/login`;
export const STORE_SELECT_PATH = `${STORE_BASE_PATH}/select`;
export const STORE_UPLOAD_PATH = `${STORE_BASE_PATH}/upload`;

export const STORE_TOKEN_KEY = 'folypay.store.token';
export const STORE_EMPLOYEE_KEY = 'folypay.store.employee';
export const STORE_CURRENT_KEY = 'folypay.store.current';
export const STORE_LOGIN_CONTEXT_KEY = 'folypay.store.login-context';
export const STORE_LANGUAGE_KEY = 'folypay.store.language';
export const STORE_CACHE_PREFIX = 'folypay.store.cache.';
export const STORE_UPLOAD_SESSION_KEY = 'folypay.store.upload-session';

export const STORE_CLIENT_ID: string = import.meta.env.VITE_APP_STORE_CLIENT_ID || 'store-pc';
export const DEFAULT_STORE_LANG = 'es_MX';
export type StoreLanguage = 'es_MX' | 'zh_CN' | 'en_US';

export const STORE_TOUCH_MIN_HEIGHT = '44px';
export const STORE_PAGE_SIZE = 20;
