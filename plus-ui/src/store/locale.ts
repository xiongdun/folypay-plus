import i18n from '@/lang/index';
import { DEFAULT_STORE_LANG, STORE_LANGUAGE_KEY, type StoreLanguage } from '@/store/constants';
import { useAppStore } from '@/store/modules/app';

export function getStoreLanguage(): StoreLanguage {
  if (typeof localStorage === 'undefined') return DEFAULT_STORE_LANG;
  const value = localStorage.getItem(STORE_LANGUAGE_KEY);
  return value === 'zh_CN' || value === 'en_US' || value === 'es_MX' ? value : DEFAULT_STORE_LANG;
}

export function setStoreLanguage(language: StoreLanguage): void {
  if (typeof localStorage !== 'undefined') localStorage.setItem(STORE_LANGUAGE_KEY, language);
  i18n.global.locale.value = language;
}

export function applyStoreLanguage(): void {
  i18n.global.locale.value = getStoreLanguage();
}

export function restoreAdminLanguage(): void {
  i18n.global.locale.value = useAppStore().language as any;
}
