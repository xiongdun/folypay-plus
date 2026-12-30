import { readFileSync } from 'node:fs';
import { fileURLToPath } from 'node:url';
import { compileScript, compileTemplate, parse } from '@vue/compiler-sfc';
import { describe, expect, it } from 'vitest';
import en from '../i18n/en';
import es from '../i18n/es';
import zh from '../i18n/zh';
import {
  ACTIVE_ONLINE_STATUSES,
  FULL_PAY_STEPS,
  activeOnlineCollection,
  findBlockingCollection,
  pendingOfflineCollection
} from '../purchase/full-pay-state';
import type { Collection } from '../purchase/types';

const read = (relativePath: string) =>
  readFileSync(fileURLToPath(new URL(relativePath, import.meta.url)), 'utf8');

const collection = (overrides: Partial<Collection> = {}): Collection => ({
  collectionId: 1,
  orderNo: 'MP1',
  sourceType: 'OFFLINE',
  channel: 'CASH',
  amount: '100.00',
  currency: 'MXN',
  status: 'WAIT_CONFIRM',
  ...overrides
});

function compileSfc(relativePath: string) {
  const filename = fileURLToPath(new URL(relativePath, import.meta.url));
  const source = read(relativePath);
  const { descriptor, errors } = parse(source, { filename });
  expect(errors).toEqual([]);
  expect(() => compileScript(descriptor, { id: `full-pay-${relativePath.replace(/[^a-zA-Z0-9]/g, '-')}` })).not.toThrow();
  if (descriptor.template) {
    expect(compileTemplate({ source: descriptor.template.content, filename, id: 'full-pay' }).errors).toEqual([]);
  }
  return source;
}

describe('全款订单进度与支付方式', () => {
  it('阶段条组件参数化后默认仍为分期八阶段，并支持传入步骤与文案前缀', () => {
    const progress = read('../installment/components/InstallmentProgress.vue');
    expect(progress).toContain('INSTALLMENT_STEPS');
    expect(progress).toContain('steps?: string[]');
    expect(progress).toContain('labelKeyPrefix?: string');
    expect(progress).toContain('steps: () => INSTALLMENT_STEPS');
    expect(progress).toContain('repeat(8, minmax(0, 1fr))');
    expect(progress).toContain('repeat(var(--progress-columns, 8), minmax(0, 1fr))');
    expect(progress).toContain("labelKeyPrefix ? t(`${labelKeyPrefix}.${item.toLowerCase()}`) : t(`shop.installment.step.${item.toLowerCase()}`)");
    expect(FULL_PAY_STEPS).toEqual(['PENDING_PAYMENT', 'PAYMENT_CONFIRM', 'DELIVERY', 'COMPLETED']);
  });

  it('订单详情顶部展示服务端全款阶段，取消订单展示取消结果而非停滞进度', () => {
    const source = compileSfc('../views/order-detail.vue');
    expect(source).toContain("import InstallmentProgress from '@/shop/installment/components/InstallmentProgress.vue'");
    expect(source).toContain(':steps="FULL_PAY_STEPS"');
    expect(source).toContain(':current-stage="order.fullPayStage"');
    expect(source).toContain('label-key-prefix="shop.order.fullPayStage"');
    expect(source).toContain("order.status === 'CANCELLED'");
    expect(source).toContain("t('shop.order.cancelledResult')");
  });

  it('订单详情提供线下与线上支付选择、待确认收款操作与已付款提示', () => {
    const source = compileSfc('../views/order-detail.vue');
    for (const token of [
      "'shop.order.payOffline'",
      "'shop.order.payOnline'",
      "'shop.order.offlinePayHint'",
      "'shop.order.collectionPendingHint'",
      "'shop.order.confirmCollection'",
      "'shop.order.refreshPayment'",
      "'shop.order.paidWaitPickup'",
      'startOnlineCollection',
      'recoverOnlineCollection',
      'decideCollection',
      'purchaseRequestId',
      'shop-full-pay:online:',
      'shop-full-pay:collect:',
      'pendingOfflineCollection',
      'activeOnlineCollection',
      'findBlockingCollection'
    ]) {
      expect(source).toContain(token);
    }
    expect(source).toContain("order.value.payType === 'FULL'");
    expect(source).not.toContain("order.value.payType === 'FULL' && order.value.status === 'UNPAID'");
  });

  it('存在处理中或已成功收款时隐藏取消订单按钮', () => {
    const source = compileSfc('../views/order-detail.vue');
    expect(source).toContain("v-if=\"orderDisplayStatus === 'UNPAID' && !hasBlockingCollection\"");
    expect(source).toContain('const hasBlockingCollection = computed(() => Boolean(findBlockingCollection(collections.value)));');
  });

  it('客户端工具正确识别待确认线下收款、进行中线上收款和阻塞取消的收款', () => {
    expect(pendingOfflineCollection([collection()])?.status).toBe('WAIT_CONFIRM');
    expect(pendingOfflineCollection([collection({ sourceType: 'ONLINE', status: 'WAIT_CONFIRM' })])).toBeUndefined();
    for (const status of ACTIVE_ONLINE_STATUSES) {
      expect(activeOnlineCollection([collection({ sourceType: 'ONLINE', status })])?.status).toBe(status);
    }
    expect(activeOnlineCollection([collection({ sourceType: 'OFFLINE', status: 'WAIT_CONFIRM' })])).toBeUndefined();
    expect(findBlockingCollection([collection({ status: 'SUCCESS' })])?.status).toBe('SUCCESS');
    expect(findBlockingCollection([collection({ status: 'WAIT_CONFIRM' })])?.status).toBe('WAIT_CONFIRM');
    expect(findBlockingCollection([collection({ status: 'FAILED' })])).toBeUndefined();
    expect(findBlockingCollection([collection({ status: 'EXPIRED' })])).toBeUndefined();
  });

  it('已付款全款订单详情提供车辆照片上传入口并复用分期影像能力', () => {
    const source = compileSfc('../views/order-detail.vue');
    for (const token of [
      "import UploadTile from '@/shop/purchase/components/UploadTile.vue'",
      "import { uploadInstallmentFile } from '@/shop/installment/api'",
      "import { InstallmentImageError, prepareInstallmentImage } from '@/shop/installment/media'",
      'getVehicleEvidence',
      'saveVehicleEvidence',
      "order.value.fullPayStage === 'DELIVERY'",
      "['STAMP', 'FRONT', 'REAR', 'LEFT', 'RIGHT']",
      'uploadVehicleEvidence',
      'vehicleEvidenceMissingText',
      "shop.purchase.credit.vehicleEvidence.title",
      "shop.purchase.credit.vehicleEvidence.uploaded",
      "shop.purchase.credit.vehicleEvidence.missing",
      "shop.purchase.credit.vehicleEvidence.complete"
    ]) {
      expect(source).toContain(token);
    }
  });

  it('三种语言的订单全款阶段与支付文案键完整', () => {
    const keys = [
      'cancelledResult',
      'payMethodTitle',
      'payMethodHint',
      'payOffline',
      'payOnline',
      'offlinePayHint',
      'collectionPendingHint',
      'paymentAmount',
      'paymentChannel',
      'paymentStatus',
      'onlinePayHint',
      'refreshPayment',
      'paidWaitPickup',
      'confirmCollection',
      'collectionConfirmed',
      'collectionRejected',
      'paymentFailed'
    ];
    const stages = ['pending_payment', 'payment_confirm', 'delivery', 'completed'];
    for (const messages of [zh, en, es]) {
      for (const key of keys) {
        expect(typeof messages.order[key]).toBe('string');
        expect(messages.order[key].length).toBeGreaterThan(0);
      }
      for (const stage of stages) {
        expect(messages.order.fullPayStage[stage].length).toBeGreaterThan(0);
      }
    }
  });
});
