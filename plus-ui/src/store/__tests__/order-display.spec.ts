import { readFileSync } from 'node:fs';
import { fileURLToPath } from 'node:url';
import { compileScript, compileTemplate, parse } from '@vue/compiler-sfc';
import { describe, expect, it } from 'vitest';
import es from '@/store/i18n/es';
import en from '@/store/i18n/en';
import zh from '@/store/i18n/zh';
import { localizedGoodsName, orderSource } from '@/store/utils/order';
import type { StoreOrderSummary } from '@/store/api/types';

const read = (relativePath: string) => readFileSync(fileURLToPath(new URL(relativePath, import.meta.url)), 'utf8');

function summary(overrides: Partial<StoreOrderSummary> = {}): StoreOrderSummary {
  return {
    orderId: 1,
    orderNo: 'ORDER-1',
    status: 'UNPAID',
    customerName: 'A*',
    customerPhone: '555****67',
    storeId: 10,
    employeeId: 7,
    source: 'PURCHASE_FLOW',
    vin: '***',
    createTime: '2026-12-20T10:00:00Z',
    ...overrides
  };
}

function compileSfc(relativePath: string): string {
  const filename = fileURLToPath(new URL(relativePath, import.meta.url));
  const source = read(relativePath);
  const { descriptor, errors } = parse(source, { filename });
  expect(errors).toEqual([]);
  const id = `order-display-${relativePath.replace(/[^a-zA-Z0-9]/g, '-')}`;
  expect(() => compileScript(descriptor, { id })).not.toThrow();
  if (descriptor.template) {
    expect(compileTemplate({ source: descriptor.template.content, filename, id }).errors).toEqual([]);
  }
  return source;
}

describe('门店订单来源展示', () => {
  it('区分流程订单、旧现金订单与旧分期订单', () => {
    expect(orderSource(summary({ purchaseProcessId: 9, payType: 'FULL' }))).toBe('FLOW');
    expect(orderSource(summary({ purchaseProcessId: 9, payType: 'INSTALLMENT' }))).toBe('FLOW');
    expect(orderSource(summary({ purchaseProcessId: null, payType: 'CASH_ON_PICKUP' }))).toBe('LEGACY_CASH');
    expect(orderSource(summary({ purchaseProcessId: null, payType: 'INSTALLMENT' }))).toBe('LEGACY_INSTALLMENT');
    expect(orderSource(summary({ purchaseProcessId: null }))).toBe('LEGACY_CASH');
  });

  it('商品名称优先按当前语言读取下单快照并回退其他语言', () => {
    const order = summary({ goodsNameZh: '手机', goodsNameEs: 'Teléfono', goodsNameEn: 'Phone' });
    expect(localizedGoodsName(order, 'zh_CN')).toBe('手机');
    expect(localizedGoodsName(order, 'en_US')).toBe('Phone');
    expect(localizedGoodsName(order, 'es_MX')).toBe('Teléfono');
    expect(localizedGoodsName(summary({ goodsNameEn: 'Only EN' }), 'zh_CN')).toBe('Only EN');
    expect(localizedGoodsName(summary({}), 'zh_CN')).toBe('');
  });

  it('订单详情按来源展示流程信息、继续办理与旧现金降级，并仅在旧分期显示旧面板', () => {
    const source = compileSfc('../views/order-detail.vue');
    expect(source).toContain('orderSource(workbench.order)');
    expect(source).toContain('localizedGoodsName(current, locale.value)');
    expect(source).toContain("t('storeWorkbench.order.processNo')");
    expect(source).toContain("codeLabel('payType', workbench.order.payType)");
    expect(source).toContain("t('storeWorkbench.order.legacyCash')");
    expect(source).toContain("t('storeWorkbench.order.legacyCashHint')");
    expect(source).toContain('continueHandling');
    expect(source).toContain('`${STORE_BASE_PATH}/purchase`');
    expect(source).toContain('query: { processNo }');
    expect(source).toContain('event.description || codeLabel');
    expect(source).toMatch(/<template v-if="isLegacyInstallment">[\s\S]*UploadTicketPanel[\s\S]*EvidenceSummary[\s\S]*DeliveryPanel/);
    expect(source).toContain('<dd>{{ goodsDisplay }}');
    expect(source).toContain("<dt>{{ t('storeWorkbench.order.vin') }}</dt><dd>{{ workbench.order.vin }}</dd>");
  });

  it('订单列表状态筛选包含 UNPAID 并展示商品名称、付款方式与流程号', () => {
    const orders = compileSfc('../views/orders.vue');
    expect(orders).toContain("['UNPAID', 'PENDING_CREDIT'");
    const list = compileSfc('../components/StoreOrderList.vue');
    expect(list).toContain('localizedGoodsName(order, locale.value)');
    expect(list).toContain('order.goodsQuantity');
    expect(list).toContain("codeLabel('payType', order.payType)");
    expect(list).toContain('order.processNo');
    expect(list).not.toContain('<dd>{{ order.vin }}</dd>');
  });

  it('三语均包含付款方式、继续办理与旧现金提示文案', () => {
    for (const messages of [zh, en, es]) {
      for (const code of ['FULL', 'INSTALLMENT', 'CASH_ON_PICKUP'] as const) {
        expect(messages.payType[code].length).toBeGreaterThan(0);
      }
      expect(messages.action.continue.length).toBeGreaterThan(0);
      expect(messages.order.processNo.length).toBeGreaterThan(0);
      expect(messages.order.payType.length).toBeGreaterThan(0);
      expect(messages.order.legacyCash.length).toBeGreaterThan(0);
      expect(messages.order.legacyCashHint.length).toBeGreaterThan(0);
    }
  });
});
