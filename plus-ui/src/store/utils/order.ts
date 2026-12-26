import type { StoreOrderSummary } from '@/store/api/types';

export type StoreOrderSource = 'FLOW' | 'LEGACY_CASH' | 'LEGACY_INSTALLMENT';

export function orderSource(order: Pick<StoreOrderSummary, 'purchaseProcessId' | 'payType'>): StoreOrderSource {
  if (order.purchaseProcessId !== null && order.purchaseProcessId !== undefined) return 'FLOW';
  return order.payType === 'INSTALLMENT' ? 'LEGACY_INSTALLMENT' : 'LEGACY_CASH';
}

export function localizedGoodsName(
  order: Pick<StoreOrderSummary, 'goodsNameZh' | 'goodsNameEs' | 'goodsNameEn'>,
  language: string
): string {
  const lang = (language || '').toLowerCase();
  if (lang.startsWith('zh')) return order.goodsNameZh || order.goodsNameEs || order.goodsNameEn || '';
  if (lang.startsWith('en')) return order.goodsNameEn || order.goodsNameEs || order.goodsNameZh || '';
  return order.goodsNameEs || order.goodsNameZh || order.goodsNameEn || '';
}
