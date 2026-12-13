import i18n from '@/lang/index';
import { useAppStore } from '@/store/modules/app';
import { useShopStore } from '@/shop/store/shop';

/**
 * 商城语言与后台语言隔离:
 * 进入商城路由时把当前语言切换为商城语言,离开商城路由时恢复为后台语言。
 */
export function applyShopLanguage(): void {
  i18n.global.locale.value = useShopStore().lang;
}

/**
 * 离开商城路由时恢复后台语言
 */
export function restoreAdminLanguage(): void {
  i18n.global.locale.value = useAppStore().language as any;
}
