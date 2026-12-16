import { describe, expect, it } from 'vitest';
import { formatDate, formatDateTime, formatPrice } from '../format';

describe('商城本地化格式化', () => {
  it('价格按比索格式化,千位用逗号', () => {
    expect(formatPrice(12999)).toBe('$12,999');
    expect(formatPrice('12999.5')).toBe('$12,999.50');
    expect(formatPrice(0)).toBe('$0');
    expect(formatPrice(undefined)).toBe('');
    expect(formatPrice('abc')).toBe('');
  });

  it('日期按日、月、年的顺序显示', () => {
    const value = new Date(2026, 11, 13, 9, 5, 0);
    expect(formatDateTime(value)).toBe('13/12/2026 09:05');
    expect(formatDate(value)).toBe('13/12/2026');
    expect(formatDate(null)).toBe('');
  });
});
