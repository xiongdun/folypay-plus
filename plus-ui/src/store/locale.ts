import i18n from '@/lang/index';
import { STORE_LANGUAGE_KEY, type StoreLanguage } from '@/store/constants';
import { useAppStore } from '@/store/modules/app';
import { getStoreLanguage } from '@/store/utils/language';

export { getStoreLanguage };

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
