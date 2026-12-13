/**
 * 商城本地化格式化方法
 */

const PRICE_SYMBOL = '$';

/**
 * 按墨西哥习惯格式化比索价格:千位逗号、两位小数(整数时不带小数)
 * 例如 12999 -> $12,999,12999.5 -> $12,999.50
 */
export function formatPrice(value?: number | string | null): string {
  if (value === undefined || value === null || value === '') {
    return '';
  }
  const num = Number(value);
  if (Number.isNaN(num)) {
    return '';
  }
  const fixed = Number.isInteger(num) ? num.toString() : num.toFixed(2);
  const [integer, decimal] = fixed.split('.');
  const grouped = integer.replace(/\B(?=(\d{3})+(?!\d))/g, ',');
  return PRICE_SYMBOL + (decimal ? `${grouped}.${decimal}` : grouped);
}

function pad(value: number): string {
  return String(value).padStart(2, '0');
}

/**
 * 按日、月、年的顺序格式化日期时间,例如 2026-12-13 09:05:00 -> 13/12/2026 09:05
 */
export function formatDateTime(value?: string | number | Date | null): string {
  if (!value) {
    return '';
  }
  const date = value instanceof Date ? value : new Date(value);
  if (Number.isNaN(date.getTime())) {
    return '';
  }
  return `${pad(date.getDate())}/${pad(date.getMonth() + 1)}/${date.getFullYear()} ${pad(date.getHours())}:${pad(date.getMinutes())}`;
}

/**
 * 按日、月、年的顺序格式化日期
 */
export function formatDate(value?: string | number | Date | null): string {
  return formatDateTime(value).split(' ')[0] || '';
}
