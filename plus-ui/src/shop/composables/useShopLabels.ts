import { useI18n } from 'vue-i18n';
import { orderStatusLabelKey, shopLabelKey, type ShopLabelGroup } from '@/shop/utils/labels';

/**
 * 商城业务码文案：优先取当前语言的翻译，未覆盖的未知 code 保留原始值，便于排查。
 */
export function useShopLabels() {
  const { t, te } = useI18n();

  function label(key: string, code: string): string {
    return te(key) ? t(key) : code;
  }

  function orderStatusLabel(code?: string): string {
    if (!code) return '-';
    return label(orderStatusLabelKey(code), code);
  }

  function codeLabel(group: ShopLabelGroup, code?: string): string {
    if (!code) return '-';
    return label(shopLabelKey(group, code), code);
  }

  return { orderStatusLabel, codeLabel };
}
