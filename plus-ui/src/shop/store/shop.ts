import { defineStore } from 'pinia';
import { ref } from 'vue';
import type { AppStore } from '@/shop/api/types';
import { DEFAULT_SHOP_LANG, SHOP_LANGUAGE_KEY, type ShopLang } from '@/shop/constants';
import { getCachedLocation, type ShopLocation } from '@/shop/utils/geo';

/**
 * 商城状态:界面语言、定位、最近门店。
 * 语言单独存储,与后台语言互不影响;登录后随账号保存的偏好由页面在登录时同步进来。
 */
export const useShopStore = defineStore('shop', () => {
  const lang = ref<ShopLang>(readStoredLanguage());
  const location = ref<ShopLocation | null>(getCachedLocation());
  const nearestStore = ref<AppStore | null>(null);
  /** 常用门店(登录客户从账号偏好读取) */
  const defaultStoreId = ref<string | number | null>(null);
  /** 定位是否已尝试过,避免每次进页面都弹授权 */
  const locateAttempted = ref(false);

  /** 接口使用的语言参数 */
  const apiLang = (): string => {
    const map: Record<ShopLang, string> = { es_MX: 'es', zh_CN: 'zh', en_US: 'en' };
    return map[lang.value];
  };

  const setLanguage = (value: ShopLang) => {
    lang.value = value;
    localStorage.setItem(SHOP_LANGUAGE_KEY, value);
  };

  const setLocation = (value: ShopLocation | null) => {
    location.value = value;
  };

  const setNearestStore = (store: AppStore | null) => {
    nearestStore.value = store;
  };

  return { lang, apiLang, location, locateAttempted, nearestStore, defaultStoreId, setLanguage, setLocation, setNearestStore };
});

function readStoredLanguage(): ShopLang {
  const stored = localStorage.getItem(SHOP_LANGUAGE_KEY);
  return stored === 'zh_CN' || stored === 'en_US' || stored === 'es_MX' ? stored : DEFAULT_SHOP_LANG;
}
