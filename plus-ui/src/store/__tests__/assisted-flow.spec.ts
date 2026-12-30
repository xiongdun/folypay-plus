import { readFileSync } from 'node:fs';
import { fileURLToPath } from 'node:url';
import { compileScript, compileTemplate, parse } from '@vue/compiler-sfc';
import { describe, expect, it } from 'vitest';
import es from '../i18n/es';
import en from '../i18n/en';
import zh from '../i18n/zh';
import { evidenceMissingItems, isValidVin } from '../utils/evidence';
import { formatStorePrice } from '../utils/format';

const read = (relativePath: string) => readFileSync(fileURLToPath(new URL(relativePath, import.meta.url)), 'utf8');
function compileSfc(relativePath: string): string {
  const filename = fileURLToPath(new URL(relativePath, import.meta.url));
  const source = read(relativePath);
  const { descriptor, errors } = parse(source, { filename });
  expect(errors).toEqual([]);
  const id = `assisted-${relativePath.replace(/[^a-zA-Z0-9]/g, '-')}`;
  expect(() => compileScript(descriptor, { id })).not.toThrow();
  if (descriptor.template) {
    expect(compileTemplate({ source: descriptor.template.content, filename, id }).errors).toEqual([]);
  }
  return source;
}

describe('门店代客下单工作台新流程', () => {
  it('登录页支持多门店弹窗、地址展示、上次门店预选与统一失败文案，页头不提供切换门店', () => {
    const login = compileSfc('../views/login.vue');
    expect(login).toContain('<el-dialog v-model="storeDialog"');
    expect(login).toContain('store.address');
    expect(login).toContain('getLastStoreId');
    expect(login).toContain('stores.length === 1');
    expect(login).toContain("openStoreDialog");
    expect(login).toContain("t('storeWorkbench.auth.badCredentials')");
    expect(login).toContain('chooseStore');
    const select = compileSfc('../views/select-store.vue');
    expect(select).toContain('getLastStoreId');
    expect(select).toContain('store.address');
    const header = compileSfc('../components/StoreHeader.vue');
    expect(header).not.toContain('switchStore');
    expect(header).not.toContain('select-store');
    expect(header).toContain("t('storeWorkbench.action.logout')");
  });

  it('三步轻量建单只收集车型/付款方式/两次手机号，支持草稿、幂等提交和在途拒绝提示', () => {
    const source = compileSfc('../views/order-create.vue');
    for (const token of ['stepLabels', 'stepModel', 'stepPhone', 'stepConfirm', 'selectModel', 'payType',
      'phoneRules', 'customerPhoneConfirm', 'createAssistedOrder', 'saveDraft', 'draftRestored',
      "payType: 'INSTALLMENT'", "value=\"FULL\"", 'if (busy.value) return',
      '@submit.prevent="goNextPhone"', 'step.value = 2']) {
      expect(source).toContain(token);
    }
    expect(source).toContain('localStorage.setItem(draftKey()');
    expect(source).not.toContain('form.customerName');
    expect(source).not.toContain('form.documentType');
    expect(source).not.toContain('form.documentNumber');
    expect(source).not.toContain('form.vin');
    expect(source).not.toContain('form.downPayment');
    expect(source).not.toContain('form.installmentTerm');
    expect(source).toContain('customerPhone: form.customerPhone.trim()');
    expect(source).toContain('customerPhoneConfirm: form.customerPhoneConfirm.trim()');
    expect(source).not.toContain('customerName:');
    expect(source).toContain('class="catalog-select store-tap"');
    expect(source).toContain('filterable');
    expect(source).toContain('fit-input-width');
    expect(source).toContain('popper-class="catalog-select-popper"');
    expect(source).toContain(':filter-method="filterCatalog"');
    expect(source).toContain('v-for="item in filteredCatalogItems"');
    expect(source).toContain('normalizeSearch(catalogSearchText(item)).includes(query)');
    expect(source).not.toContain('class="catalog-card');
    const theme = read('../styles/theme.scss');
    expect(theme).toContain('.catalog-select-popper { max-width: calc(100vw - 24px); }');
    expect(theme).toContain('.catalog-select-popper .el-select-dropdown__item');
    expect(theme).toContain('white-space: normal;');
  });

  it('待客户办理结果页展示订单摘要、二维码、复制链接和办理三步，不预填首付或期数', () => {
    const source = compileSfc('../views/order-created.vue');
    for (const token of ['QRCode.toCanvas', 'claimUrl', 'copyLink', 'navigator.clipboard.writeText',
      'storeWorkbench.created.stepsTitle', 'storeWorkbench.created.noPrefill', 'openDetail', 'backToCreate']) {
      expect(source).toContain(token);
    }
    expect(source).not.toContain('downPayment');
    expect(source).not.toContain('installmentTerm');
    expect(source).not.toContain(':value="order');
    expect(source).toContain('order.orderNo');
    expect(source).toContain('formatStorePrice(order.totalAmount)');
  });

  it('概览展示四项 KPI 与进行中订单表，并可从代客订单进入办理结果或详情', () => {
    const source = compileSfc('../views/overview.vue');
    for (const token of ['todayAssisted', 'pendingCustomerAction', 'readyForPickup', 'deliveredThisMonth',
      'data-kpi', 'inProgressOrders', 'updatedAt', 'viewResult', 'orders/new']) {
      expect(source).toContain(token);
    }
    expect(source).toContain("order.source === 'STORE_ASSISTED'");
    expect(source).toContain('/created');
    expect(source).toContain("codeLabel('status', order.status)");
    expect(source).toContain("codeLabel('payType', order.payType)");
    expect(source).toContain('class="store-stat-grid overview-stats"');
    expect(source).toContain('.overview-stats { grid-template-columns: repeat(4, minmax(0, 1fr)); }');
    expect(source).toContain('@media (max-width: 960px) { .overview-stats { grid-template-columns: repeat(2, minmax(0, 1fr)); } }');
    expect(source).toContain('@media (max-width: 480px) { .overview-stats { grid-template-columns: minmax(0, 1fr); } }');
  });

  it('订单详情提供八节点只读时间线、方案金额、CURP 后四位、复制办理链接与提车入口', () => {
    const source = compileSfc('../views/order-detail.vue');
    for (const token of ['assistedEntries', 'timelineEntries', 'isAssisted', 'amount', 'downPayment',
      'installmentAmount', 'installmentTerm', 'curpLast4', 'copyClaimLink', 'openResult',
      'canPickup', 'PickupModal', 'EvidenceSummary', 'UploadTicketPanel', ':evidence="workbench.order.evidence"']) {
      expect(source).toContain(token);
    }
    expect(source).toContain("current.status === 'UNPAID'");
    expect(source).toContain("current.status === 'CREDIT_APPROVED'");
    expect(source).toContain('deliverTime');
    expect(source).toContain('openDone');
    expect(source).not.toContain('updateStatus');
  });

  it('代客全款订单详情展示线上/线下收款事实并提供线下登记与刷新', () => {
    const detail = compileSfc('../views/order-detail.vue');
    for (const token of [
      "t('storeWorkbench.order.paymentStatus')",
      'isAssistedFull',
      'workbench.collections',
      "t('storeWorkbench.collection.title')",
      "t('storeWorkbench.collection.online')",
      "t('storeWorkbench.collection.offline')",
      "codeLabel('collectionStatus', latestCollection.status)",
      "codeLabel('channel', item.channel)",
      'canRegisterOffline',
      'submitOfflineCollection',
      'registerOfflineCollection',
      "t('storeWorkbench.collection.evidenceRef')",
      "t('storeWorkbench.collection.refresh')"
    ]) {
      expect(detail).toContain(token);
    }
    expect(detail).toContain("workbench.order?.status === 'UNPAID'");
    expect(detail).toContain('hasSuccessCollection');
  });

  it('提车核销弹层展示身份/方案/CURP/VIN 照片状态，校验两项勾选与 VIN，并可修改 VIN 原请求重试', () => {
    const modal = compileSfc('../components/PickupModal.vue');
    for (const token of ['order.curpLast4', 'order.customerName', 'order.customerPhone', 'planSummary',
      'vinPhotoStatus', 'notCaptured', 'isValidVin', 'identityConfirmed', 'downPaymentConfirmed',
      'confirmBoth', 'emergencyContactName', 'emergencyContactPhone', 'emergencyContactRelationship',
      'if (!deliveryRequestId) deliveryRequestId = createStoreRequestId', 'errorMessage.value = error instanceof Error']) {
      expect(modal).toContain(token);
    }
    expect(modal).toContain('maxlength="17"');
    expect(modal).toContain('autocomplete="off"');
    expect(modal).toContain("errorMessage ? t('storeWorkbench.action.retry') : t('storeWorkbench.pickup.submit')");
    expect(modal).toContain('precheck && !precheck.canDeliver');
    expect(modal).toContain("codeLabel('blocker', item)");
    expect(modal).toContain("codeLabel('missing', item)");
  });

  it('提车完成页区分全款完成、放款处理中、放款成功与放款异常，且提供打印', () => {
    const done = compileSfc('../views/order-done.vue');
    for (const token of ['doneState', 'fullSuccess', 'loanProcessing', 'loanSuccess', 'loanFailed',
      'LOAN_REJECTED', 'REPAYING', 'DISBURSING', 'window.print', 'timelineEntries', 'formatStorePrice(order.totalAmount)',
      'el-alert', 'backDetail']) {
      expect(done).toContain(token);
    }
    expect(done).toContain('@media print');
    expect(done).toContain("t('storeWorkbench.done.print')");
  });

  it('手机上传页按三步引导，允许跳过 VIN，手工修改 VIN，四向缺失时阻断确认并回显缩略图', () => {
    const upload = compileSfc('../views/upload.vue');
    for (const token of ['stepLabels', 'stepVin', 'stepPhotos', 'stepReview', 'skipVin', 'saveVin',
      'savePhotos', 'REQUIRED_EVIDENCE_IMAGES', 'missingPhotos', 'vinEditHint',
      'emergencyContactRelationship', 'store.imageUrls[code]', ':src="store.imageUrls[code]"',
      'normalizeVin', 'maxlength="17"', 'photosIncomplete']) {
      expect(upload).toContain(token);
    }
    expect(upload).toContain('if (missingPhotos.length)');
    expect(upload).toMatch(/function skipVin\(\): void \{[\s\S]*store\.draft\.vin = ''/);
    const panel = compileSfc('../components/UploadTicketPanel.vue');
    for (const token of ['ticket-canvas-button', 'previewOpen', 'qrPreviewUrl', 'toDataURL',
      'stepVin', 'stepPhotos', 'stepReview', 'el-dialog']) {
      expect(panel).toContain(token);
    }
    for (const duplicated of ['hasEvidencePhotos', 'evidenceImageUrls', 'getStoreEvidenceFileUrl',
      'ticket-evidence', 'evidence?: EvidenceDraft']) {
      expect(panel).not.toContain(duplicated);
    }
    const detail = compileSfc('../views/order-detail.vue');
    expect(detail).not.toContain('<UploadTicketPanel v-if="!terminalAssisted" :order-no="orderNo" :disabled="ticketDisabled" :evidence=');
  });

  it('证据与格式化纯函数覆盖四向必传、VIN 可跳过和价格展示', () => {
    const onlyFourAngles = {
      orderNo: 'ORDER-1',
      vin: '',
      images: {
        STAMP: 'oss://store/evidence/ORDER-1/STAMP/a.enc',
        FRONT: 'oss://store/evidence/ORDER-1/FRONT/a.enc',
        REAR: 'oss://store/evidence/ORDER-1/REAR/a.enc',
        LEFT: 'oss://store/evidence/ORDER-1/LEFT/a.enc',
        RIGHT: 'oss://store/evidence/ORDER-1/RIGHT/a.enc'
      },
      emergencyContactName: '',
      emergencyContactPhone: '',
      version: 1
    };
    expect(evidenceMissingItems(onlyFourAngles)).toEqual([]);
    delete onlyFourAngles.images.RIGHT;
    expect(evidenceMissingItems(onlyFourAngles)).toEqual(['RIGHT']);
    expect(isValidVin('1HGCM82633A004352')).toBe(true);
    expect(isValidVin('1HGCM82633A00435I')).toBe(false);
    expect(formatStorePrice(12999)).toContain('12,999');
  });

  it('三语包含 new-flow done/upload/pickup/create 文案', () => {
    for (const messages of [zh, en, es]) {
      for (const key of ['title', 'subtitle', 'print', 'backDetail', 'fullSuccess', 'fullSuccessHint',
        'loanProcessing', 'loanProcessingHint', 'loanSuccess', 'loanSuccessHint', 'loanFailed', 'loanFailedHint'] as const) {
        expect(messages.done[key].length).toBeGreaterThan(0);
      }
      for (const key of ['skipVin', 'photosHint', 'required', 'photosIncomplete', 'vinEditHint'] as const) {
        expect(messages.upload[key].length).toBeGreaterThan(0);
      }
      expect(messages.pickup.vinPhotoStatus).toContain('{status}');
      expect(messages.evidence.contactRelationship.length).toBeGreaterThan(0);
      expect(messages.evidence.notCaptured.length).toBeGreaterThan(0);
      expect(messages.blocker.FULL_PAYMENT_NOT_CONFIRMED.length).toBeGreaterThan(0);
      expect(messages.collection.successHint.length).toBeGreaterThan(0);
      expect(messages.collection.register.length).toBeGreaterThan(0);
      expect(messages.collection.evidenceRef.length).toBeGreaterThan(0);
      expect(messages.collectionStatus.SUCCESS.length).toBeGreaterThan(0);
      expect(messages.channel.CASH.length).toBeGreaterThan(0);
    }
  });
});
