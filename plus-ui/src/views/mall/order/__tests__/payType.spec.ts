import { describe, expect, it } from 'vitest';
import { mallPayTypeOptions } from '../payType';

describe('后台订单支付方式展示选项', () => {
  it('旧字典缺少 FULL 时补齐全款标签并保留已有字典项', () => {
    const options = mallPayTypeOptions([
      { value: 'CASH_ON_PICKUP', label: '到店付款', elTagType: 'primary', elTagClass: '' },
      { value: 'INSTALLMENT', label: '分期', elTagType: 'success', elTagClass: '' }
    ]);
    expect(options).toEqual([
      { value: 'CASH_ON_PICKUP', label: '到店付款', elTagType: 'primary', elTagClass: '' },
      { value: 'INSTALLMENT', label: '分期', elTagType: 'success', elTagClass: '' },
      { value: 'FULL', label: '全款', elTagType: 'primary', elTagClass: '' }
    ]);
  });

  it('字典已含 FULL 时不重复追加，空值也能兜底', () => {
    const dict = [{ value: 'FULL', label: '自定义全款', elTagType: 'primary', elTagClass: '' }];
    const merged = mallPayTypeOptions(dict);
    expect(merged.filter(item => item.value === 'FULL')).toEqual([dict[0]]);
    const complete = [
      { value: 'FULL', label: '全款', elTagType: 'primary', elTagClass: '' },
      { value: 'INSTALLMENT', label: '分期', elTagType: 'success', elTagClass: '' },
      { value: 'CASH_ON_PICKUP', label: '到店付款', elTagType: 'primary', elTagClass: '' }
    ];
    expect(mallPayTypeOptions(complete)).toBe(complete);
    expect(mallPayTypeOptions(null).map(item => item.label)).toEqual(['全款', '分期', '到店付款']);
  });
});
