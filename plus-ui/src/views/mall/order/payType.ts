const PAY_TYPE_FALLBACKS: DictDataOption[] = [
  { value: 'FULL', label: '全款', elTagType: 'primary', elTagClass: '' },
  { value: 'INSTALLMENT', label: '分期', elTagType: 'success', elTagClass: '' },
  { value: 'CASH_ON_PICKUP', label: '到店付款', elTagType: 'primary', elTagClass: '' }
];

/** 合并字典与当前支付方式枚举兜底，避免旧字典缺少 FULL 时回退展示原始码值。 */
export function mallPayTypeOptions(options?: DictDataOption[] | null): DictDataOption[] {
  const current = Array.isArray(options) ? options : [];
  const missing = PAY_TYPE_FALLBACKS.filter(
    fallback => !current.some(option => String(option.value) === String(fallback.value))
  );
  return missing.length ? [...current, ...missing] : current;
}
