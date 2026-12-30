import { readFileSync } from 'node:fs';
import { fileURLToPath } from 'node:url';
import { compileScript, compileTemplate, parse } from '@vue/compiler-sfc';
import { describe, expect, it } from 'vitest';
import { customerNextStep, customerOrderStatus } from '../purchase/next-step';
import { purchaseEn, purchaseEs, purchaseZh } from '../purchase/i18n';
import type { Collection, Delivery, PurchaseOrder } from '../purchase/types';

const order = (overrides: Partial<PurchaseOrder> = {}): PurchaseOrder => ({
  orderId: 1,
  orderNo: 'MP1',
  processNo: 'PP1',
  payType: 'FULL',
  status: 'UNPAID',
  totalAmount: '100.00',
  ...overrides
});

const collection = (status: string): Collection => ({
  collectionId: 1,
  orderNo: 'MP1',
  sourceType: 'OFFLINE',
  channel: 'CASH',
  amount: '100.00',
  currency: 'MXN',
  status
});

const delivery = (status: string): Delivery => ({
  deliveryId: 1,
  orderNo: 'MP1',
  profileType: 'STANDARD',
  status,
  recipientName: 'Customer'
});

const STEPS = ['WAIT_STAFF_COLLECTION', 'CONFIRM_COLLECTION', 'WAIT_STAFF_DELIVERY', 'CONFIRM_DELIVERY', 'COMPLETED', 'CANCELLED'] as const;

describe('客户流程订单取货码与下一步提示', () => {
  it('待客户确认收款提示确认收款，不提前显示已收款', () => {
    expect(customerNextStep(order(), [collection('WAIT_CONFIRM')], [], { lifecycleStatus: 'ACTIVE' })).toBe('CONFIRM_COLLECTION');
  });

  it('已确认收款且未登记交付时提示等待门店交付', () => {
    expect(customerNextStep(order(), [collection('SUCCESS')], [], { lifecycleStatus: 'ACTIVE' })).toBe('WAIT_STAFF_DELIVERY');
  });

  it('全款已收款待交付时展示已付款而不是待付款', () => {
    expect(customerOrderStatus(order(), [collection('SUCCESS')])).toBe('PAID_WAIT_DELIVERY');
    expect(customerOrderStatus(order(), [collection('WAIT_CONFIRM')])).toBe('UNPAID');
    expect(customerOrderStatus(order({ status: 'COMPLETED' }), [collection('SUCCESS')])).toBe('COMPLETED');
  });

  it('门店登记交付待确认时提示确认收到商品', () => {
    const pending = [collection('SUCCESS')];
    expect(customerNextStep(order(), pending, [delivery('WAIT_CUSTOMER_CONFIRM')], { lifecycleStatus: 'ACTIVE' })).toBe('CONFIRM_DELIVERY');
  });

  it('订单与流程服务端完成或客户已确认交付并已收款时提示已完成', () => {
    expect(customerNextStep(order({ status: 'COMPLETED' }), [collection('SUCCESS')], [delivery('CONFIRMED')], { lifecycleStatus: 'WON' }))
      .toBe('COMPLETED');
    expect(customerNextStep(order(), [collection('SUCCESS')], [delivery('CONFIRMED')], { lifecycleStatus: 'WON' }))
      .toBe('COMPLETED');
  });

  it('未登记收款、取消订单与分期订单按服务端事实区分', () => {
    expect(customerNextStep(order(), [], [], { lifecycleStatus: 'IN_TRADE' })).toBe('WAIT_STAFF_COLLECTION');
    expect(customerNextStep(order({ status: 'CANCELLED' }), [], [], { lifecycleStatus: 'ACTIVE' })).toBe('CANCELLED');
    expect(customerNextStep(order({ payType: 'INSTALLMENT', status: 'PENDING_CREDIT' }), [], [], { lifecycleStatus: 'ACTIVE' })).toBeNull();
  });

  it('流程页展示取货码并基于服务端事实展示下一步提示', () => {
    const filename = fileURLToPath(new URL('../purchase/views/process.vue', import.meta.url));
    const source = readFileSync(filename, 'utf8');
    const parsed = parse(source, { filename });
    expect(parsed.errors).toEqual([]);
    expect(() => compileScript(parsed.descriptor, { id: 'purchase-process-guidance' })).not.toThrow();
    const template = compileTemplate({ source: parsed.descriptor.template!.content, filename, id: 'purchase-process-guidance' });
    expect(template.errors).toEqual([]);
    expect(source).toContain('order.pickupCode');
    expect(source).toContain("t('shop.purchase.orderPickupCode')");
    expect(source).toContain("t('shop.purchase.orderPickupCodeHint')");
    expect(source).toContain("t('shop.purchase.customerNextStep.title')");
    expect(source).toContain('nextStepHint(order)');
    expect(source).toContain('customerNextStep(order, state.collections[order.orderNo]');
  });

  it('线上全款Mock支付复用已有尝试并调用本地成功入账', () => {
    const filename = fileURLToPath(new URL('../purchase/views/process.vue', import.meta.url));
    const source = readFileSync(filename, 'utf8');
    const helper = readFileSync(fileURLToPath(new URL('../purchase/full-pay.ts', import.meta.url)), 'utf8');
    expect(source).toContain('startOnlineCollection');
    expect(source).toContain('recoverOnlineCollection');
    expect(helper).toContain('mockOnlineCollectionSuccess(orderNo, collection.collectionId)');
    expect(helper).toContain("collection.provider === 'MALL_MOCK'");
    expect(helper).toContain('ACTIVE_ONLINE_STATUSES');
  });

  it('三语均包含取货码与下一步提示文案', () => {
    for (const messages of [purchaseZh, purchaseEn, purchaseEs]) {
      expect(messages.orderPickupCode.length).toBeGreaterThan(0);
      expect(messages.orderPickupCodeHint.length).toBeGreaterThan(0);
      expect(messages.onlinePaymentSuccess.length).toBeGreaterThan(0);
      expect(messages.customerNextStep.title.length).toBeGreaterThan(0);
      for (const step of STEPS) {
        expect(messages.customerNextStep[step].length).toBeGreaterThan(0);
      }
    }
  });
});
