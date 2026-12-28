/** 门店价格格式化：不带货币符号，按本地化千分位保留最多两位小数。 */
export function formatStorePrice(value?: number | string | null): string {
  if (value === undefined || value === null || value === '') return '-';
  const num = Number(value);
  if (!Number.isFinite(num)) return String(value);
  return num.toLocaleString('es-MX', { maximumFractionDigits: 2 });
}
