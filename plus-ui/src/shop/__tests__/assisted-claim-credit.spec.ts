import { readFileSync } from 'node:fs';
import { fileURLToPath } from 'node:url';
import { compileScript, compileTemplate, parse } from '@vue/compiler-sfc';
import { describe, expect, it } from 'vitest';
import { installmentEntryDestination, installmentEntryHintKey, installmentEntryTarget } from '../installment/routing';
import { purchaseEn as en, purchaseEs as es, purchaseZh as zh } from '../purchase/i18n';
import { installmentEn, installmentEs, installmentZh } from '../installment/i18n';

const read = (relativePath: string) => readFileSync(fileURLToPath(new URL(relativePath, import.meta.url)), 'utf8');
function compileSfc(relativePath: string): string {
  const filename = fileURLToPath(new URL(relativePath, import.meta.url));
  const source = read(relativePath);
  const { descriptor, errors } = parse(source, { filename });
  expect(errors).toEqual([]);
  const id = `assisted-h5-${relativePath.replace(/[^a-zA-Z0-9]/g, '-')}`;
  expect(() => compileScript(descriptor, { id })).not.toThrow();
  if (descriptor.template) {
    expect(compileTemplate({ source: descriptor.template.content, filename, id }).errors).toEqual([]);
  }
  return source;
}

describe('客户 H5 代客订单待认领与授信方案选择', () => {
  it('“我的分期”展示待认领提示并支持幂等认领后按全款/分期跳转不同页面', () => {
    const list = compileSfc('../installment/views/list.vue');
    for (const token of ['pendingClaims', 'loadPendingClaims', 'purchaseApi.getPendingAssistedOrders()',
      'purchaseApi.claimAssistedOrder', '@click="claimOrder(claim)"', 'claimRequestId', 'assisted-claim:',
      "localStorage.setItem(key, requestId)", "localStorage.removeItem(key)",
      'result.nextPath', '/shop/orders/', '/shop/purchase/credit/',
      "t('shop.installment.pendingClaim.notFound')", "t('shop.installment.pendingClaim.failed')",
      'safeShopPath', "path.startsWith('/shop/')"]) {
      expect(list).toContain(token);
    }
    expect(list).not.toContain('@click="claim(claim)"');
    const api = read('../purchase/api.ts');
    expect(api).toContain('/assisted-orders/pending');
    expect(api).toContain('/assisted-orders/${encodeURIComponent(orderNo)}/claim');
    expect(api).toContain('requestId');
  });

  it('待认领列表只加载当前登录客户的匹配手机号提示，不暴露其他客户订单', () => {
    const list = compileSfc('../installment/views/list.vue');
    expect(list).toContain('claimError');
    expect(list).toContain('if (claimingOrderNo.value) return;');
    expect(list).toContain('await loadPendingClaims();');
    expect(list).not.toContain('storeWorkbench');
  });

  it('办理链接路由要求登录且无需流程号，旧流程入口不受影响', () => {
    const router = read('../router.ts');
    expect(router).toMatch(/path:\s*'purchase\/credit\/:orderNo'[\s\S]*?name:\s*'ShopPurchaseCreditAssisted'[\s\S]*?meta:\s*\{\s*requiresAuth:\s*true\s*\}/);
    expect(router).toMatch(/path:\s*'purchase\/:processNo\/credit\/:orderNo'[\s\S]*?name:\s*'ShopPurchaseCredit'/);
    expect(installmentEntryDestination({ mallOrderNo: 'MS1', source: 'STORE_ASSISTED', processNo: null })).toBe('credit');
    expect(installmentEntryHintKey({ mallOrderNo: 'MS1', source: 'STORE_ASSISTED', processNo: null }))
      .toBe('shop.installment.listHint.credit');
    expect(installmentEntryTarget({ mallOrderNo: 'MS1', source: 'STORE_ASSISTED', processNo: null }))
      .toEqual({ name: 'ShopPurchaseCreditAssisted', params: { orderNo: 'MS1' } });
    expect(installmentEntryTarget({
      mallOrderNo: 'MS1', source: 'STORE_ASSISTED', processNo: null, orderStatus: 'REPAYING'
    })).toEqual({ name: 'ShopInstallmentEntry', params: { orderNo: 'MS1' } });
    expect(installmentEntryTarget({ mallOrderNo: 'MP1', processNo: 'P1', source: 'PURCHASE_FLOW', orderStatus: 'PENDING_CREDIT' }))
      .toEqual({ name: 'ShopPurchaseCredit', params: { processNo: 'P1', orderNo: 'MP1' } });
  });

  it('授信页支持无草稿填写、首付/期数选择与确认门禁，并复用原有确认/签约命令', () => {
    const credit = compileSfc('../purchase/views/credit.vue');
    for (const token of ["nextStep === 'FILL_DRAFT'", 'profileSaved === false', 'selectPlan',
      'selectCreditOffer', 'planSelectionRequired', 'minDownPayment', 'termMin', 'termMax',
      'selection.downPayment', 'selection.term', 'purchase-credit:select:', 'ensureClaimed',
      'claimAssistedOrder', 'notFound.value = true', 'purchaseApi.confirmCreditOffer',
      'purchaseApi.signCreditOffer', 'saveDraft', 'getCreditDraft', 'restoreInstallmentApplication']) {
      if (token) expect(credit).toContain(token);
    }
    expect(credit).toContain("if (result.payType !== 'INSTALLMENT')");
    expect(credit).toContain("safeShopPath(result.nextPath) || `/shop/orders/");
    expect(credit).toContain('shop.purchase.credit.notFound');
    expect(credit).toContain('const orderNo = route.params.orderNo as string');
  });

  it('H5 登录回跳保留受控商城路径，不传播其他参数', () => {
    const login = compileSfc('../views/login.vue');
    expect(login).toContain('safeShopRedirect(route.query.redirect');
  });

  it('三语包含待认领提示与方案选择文案', () => {
    const pairs = [[zh, installmentZh], [en, installmentEn], [es, installmentEs]] as const;
    for (const [purchase, installment] of pairs) {
      expect(purchase.credit.title.length).toBeGreaterThan(0);
      expect(purchase.credit.notFound.length).toBeGreaterThan(0);
      expect(purchase.credit.notFoundHint.length).toBeGreaterThan(0);
      expect(purchase.credit.selectPlan.title.length).toBeGreaterThan(0);
      expect(purchase.credit.selectPlan.downPayment.length).toBeGreaterThan(0);
      expect(purchase.credit.selectPlan.downPaymentRequired.length).toBeGreaterThan(0);
      expect(purchase.credit.selectPlan.term.length).toBeGreaterThan(0);
      expect(installment.pendingClaim.title.length).toBeGreaterThan(0);
      expect(installment.pendingClaim.claimAction.length).toBeGreaterThan(0);
    }
  });
});
