import { readFileSync } from 'node:fs';
import { describe, expect, it } from 'vitest';
import es from '../i18n/es';
import en from '../i18n/en';
import zh from '../i18n/zh';
import { ORDER_STATUS_CODES, SHOP_LABEL_GROUPS, orderStatusLabelKey, shopLabelKey } from '../utils/labels';

function lookup(messages: Record<string, unknown>, key: string): unknown {
  return key.split('.').reduce<unknown>((value, segment) => {
    if (!value || typeof value !== 'object') return undefined;
    return (value as Record<string, unknown>)[segment];
  }, { shop: messages });
}

describe('商城国际化标签覆盖', () => {
  it.each([['zh', zh], ['en', en], ['es', es]] as const)('%s 覆盖全部订单状态与业务码', (_name, messages) => {
    for (const code of ORDER_STATUS_CODES) {
      const key = orderStatusLabelKey(code);
      expect(typeof lookup(messages as Record<string, unknown>, key), key).toBe('string');
      expect(String(lookup(messages as Record<string, unknown>, key)).length, key).toBeGreaterThan(0);
    }
    for (const [group, definition] of Object.entries(SHOP_LABEL_GROUPS)) {
      for (const code of definition.codes) {
        const key = shopLabelKey(group as keyof typeof SHOP_LABEL_GROUPS, code);
        const value = lookup(messages as Record<string, unknown>, key);
        expect(typeof value, key).toBe('string');
        expect(String(value).length, key).toBeGreaterThan(0);
      }
    }
  });

  it('订单筛选标签经过 t() 翻译，而不是直接渲染 key', () => {
    const source = readFileSync(new URL('../views/orders.vue', import.meta.url), 'utf8');
    expect(source).toContain('{{ t(item.label) }}');
    expect(source).not.toContain('{{ item.label }}');
  });
});
