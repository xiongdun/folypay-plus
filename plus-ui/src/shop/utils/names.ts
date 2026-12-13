import { useShopStore } from '@/shop/store/shop';

interface LocalizedNames {
  es?: string;
  zh?: string;
  en?: string;
}

/**
 * 订单中的商品名称与门店名称按客户当前界面语言显示。
 * 三种语言的名称在下单时保存在订单中,缺失时回落西班牙语。
 */
export function orderName(es?: string, zh?: string, en?: string): string {
  const lang = useShopStore().lang;
  const names: LocalizedNames = { es, zh, en };
  const key = lang === 'zh_CN' ? 'zh' : lang === 'en_US' ? 'en' : 'es';
  return names[key] || names.es || '';
}
