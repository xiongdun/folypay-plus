import { DEFAULT_STORE_LANG, STORE_LANGUAGE_KEY, type StoreLanguage } from '@/store/constants';

/** 读取门店工作台自己的语言偏好，不依赖后台或商城语言存储。 */
export function getStoreLanguage(): StoreLanguage {
  if (typeof localStorage === 'undefined') return DEFAULT_STORE_LANG;
  const value = localStorage.getItem(STORE_LANGUAGE_KEY);
  return value === 'zh_CN' || value === 'en_US' || value === 'es_MX' ? value : DEFAULT_STORE_LANG;
}

