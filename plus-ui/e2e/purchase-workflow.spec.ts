import { expect, test, type Page } from '@playwright/test';
import AxeBuilder from '@axe-core/playwright';

type Wrapper<T> = { code: number; msg: string; data: T };
const ok = <T>(data: T): Wrapper<T> => ({ code: 200, msg: 'ok', data });

async function expectNoSeriousAccessibilityIssues(page: Page) {
  await expect(page.locator('.bar')).toHaveCount(0);
  await page.waitForTimeout(350);
  const result = await new AxeBuilder({ page }).withTags(['wcag2a', 'wcag2aa']).analyze();
  const blocking = result.violations.filter(item => item.impact === 'serious' || item.impact === 'critical');
  expect(blocking, JSON.stringify(blocking.map(item => ({ id: item.id, help: item.help, nodes: item.nodes.length })))).toEqual([]);
}

async function shopSession(page: Page) {
  await page.addInitScript(() => {
    localStorage.setItem('folypay.shop.token', 'browser-e2e-shop-token');
    localStorage.setItem('shopLanguage', 'zh_CN');
  });
}

async function storeSession(page: Page) {
  await page.addInitScript(() => {
    localStorage.setItem('folypay.store.language', 'zh_CN');
    localStorage.setItem('folypay.store.token', 'browser-e2e-store-token');
    localStorage.setItem('folypay.store.employee', JSON.stringify({ employeeId: 55, employeeName: 'Ana' }));
    localStorage.setItem('folypay.store.current', JSON.stringify({ storeId: 301, storeName: 'Centro', status: 'ENABLE' }));
  });
}

async function installShopApi(page: Page, stage = 'AT_STORE') {
  const state = {
    decided: false,
    decisions: [] as Array<Record<string, unknown>>,
    passRequests: [] as string[],
  };
  const process = () => ({
    processId: 11, processNo: 'P1', customerUserId: 7, entryType: 'BUY_IN_STORE',
    targetStoreId: 301, targetGoodsId: 9001, lifecycleStatus: 'ACTIVE', currentStage: stage,
    currentEmployeeId: 55, version: 2, createTime: '2026-12-22T08:00:00Z',
  });
  const collections = () => [{
    collectionId: 41, orderNo: 'O1', sourceType: 'OFFLINE', channel: 'CASH',
    amount: 12000, currency: 'MXN', status: state.decided ? 'SUCCESS' : 'WAIT_CONFIRM',
  }];
  await page.route('**/dev-api/**', async route => {
    const request = route.request();
    const path = new URL(request.url()).pathname.replace(/^\/dev-api/, '');
    const method = request.method();
    const body = request.postData();
    let data: unknown = [];
    if (path === '/mall/app/purchase-process/P1') data = process();
    else if (path === '/mall/app/purchase-process/P1/progress') data = {
      processNo: 'P1', lifecycleStatus: 'ACTIVE', stage: 'AT_STORE', nextAction: 'CONFIRM_COLLECTION',
      allowedActions: ['CONFIRM_COLLECTION', 'REJECT_COLLECTION'], pendingCollectionId: 41, orders: [],
    };
    else if (path === '/mall/app/purchase-process/P1/orders') data = [{
      orderId: 21, orderNo: 'O1', processNo: 'P1', customerUserId: 7, payType: 'FULL', status: 'UNPAID',
      totalAmount: 12000, storeId: 301, employeeId: 55, pickupCode: 'PK-482913',
    }];
    else if (path === '/auth/code') data = { captchaEnabled: false };
    else if (path === '/auth/login') data = { access_token: 'e2e-login-token', tokenType: 'Bearer', expiresIn: 3600 };
    else if (path === '/mall/app/member/preference') data = { lang: 'zh_CN', defaultStoreId: null };
    else if (path === '/mall/app/purchase-collections/orders/O1/collections') data = collections();
    else if (path === '/mall/app/purchase-deliveries/orders/O1') data = [];
    else if (path === '/mall/app/purchase-collections/orders/O1/refunds') data = [];
    else if (path === '/mall/app/purchase-process/P1/visit-pass' && method === 'POST') {
      state.passRequests.push(String(body));
      data = { passCode: '482913', expiresAt: '2099-01-01T00:00:00Z' };
    } else if (path === '/mall/app/purchase-collections/orders/O1/collections/41/decision') {
      state.decisions.push(JSON.parse(body || '{}'));
      state.decided = true;
      data = { collectionId: 41, status: 'SUCCESS' };
    } else if (path === '/mall/app/purchase-process/P1/credit/O1/state' || path === '/mall/app/purchase-credit/O1/state') {
      data = { latestVersion: 1, latestVersionStatus: 'DRAFT', nextStep: 'SUBMIT', plan: { amount: 12000, term: 6 } };
    } else {
      data = {};
    }
    await route.fulfill({ status: 200, contentType: 'application/json', body: JSON.stringify(ok(data)) });
  });
  return state;
}

test('H5 375px and desktop: keyboard confirmation, server result persists after refresh, no overflow', async ({ page }) => {
  await shopSession(page);
  const api = await installShopApi(page);
  await page.setViewportSize({ width: 375, height: 812 });
  await page.goto('/shop/purchase/P1');
  await expect(page.getByRole('heading', { level: 1 })).toBeVisible();
  await expectNoSeriousAccessibilityIssues(page);
  await expect(page.getByText('PK-482913')).toBeVisible();
  await expect(page.getByText('取货码')).toBeVisible();
  await expect(page.getByText('门店已登记收款，请确认是否已付款')).toBeVisible();
  await expect(page.getByText('确认已收款')).toBeVisible();
  await expect.poll(() => page.evaluate(() => document.documentElement.scrollWidth <= window.innerWidth)).toBe(true);
  const button = page.getByRole('button', { name: '确认已收款' });
  expect((await button.boundingBox())!.height).toBeGreaterThanOrEqual(44);
  await button.focus();
  await page.keyboard.press('Enter');
  await expect(page.getByText(/SUCCESS|收款成功/)).toBeVisible();
  expect(api.decisions).toHaveLength(1);
  expect(api.decisions[0].confirmed).toBe(true);
  expect(api.decisions[0].requestId).toMatch(/^collect-/);

  await page.reload();
  await expect(page.getByText(/SUCCESS|收款成功/)).toBeVisible();
  await expect(page.getByRole('button', { name: '确认已收款' })).toHaveCount(0);
  expect(api.decisions).toHaveLength(1);

  await page.setViewportSize({ width: 1440, height: 900 });
  await expect.poll(() => page.evaluate(() => document.documentElement.scrollWidth <= window.innerWidth)).toBe(true);
  await page.getByRole('button', { name: '我的分期与还款' }).click();
  await expect(page).toHaveURL(/\/shop\/installments/);
});

test('H5 requires login and returns to the original flow after sign-in', async ({ page }) => {
  await installShopApi(page);
  await page.addInitScript(() => localStorage.setItem('shopLanguage', 'zh_CN'));
  await page.setViewportSize({ width: 375, height: 812 });
  await page.goto('/shop/purchase/P1');
  await expect(page).toHaveURL(/\/shop\/login\?redirect=/);
  expect(decodeURIComponent(new URL(page.url()).searchParams.get('redirect')!)).toBe('/shop/purchase/P1');
  await expect(page.getByRole('heading', { level: 1 })).toBeVisible();
  await page.locator('input[autocomplete="username"]').fill('demo');
  await page.locator('input[autocomplete="current-password"]').fill('secret');
  await page.getByRole('button', { name: '登录' }).click();
  await expect(page).toHaveURL(/\/shop\/purchase\/P1$/);
  await expect(page.getByText('确认已收款')).toBeVisible();
});

test('H5 visit pass generation uses one stable request and displays once', async ({ page }) => {
  await shopSession(page);
  const api = await installShopApi(page, 'INTENT');
  const browserLogs: string[] = [];
  page.on('console', message => browserLogs.push(message.text()));
  await page.setViewportSize({ width: 375, height: 812 });
  await page.goto('/shop/purchase/P1');
  const generate = page.getByRole('button', { name: /生成到店凭证|重新生成凭证/ });
  await expect(generate).toBeVisible();
  await generate.click();
  await expect(page.getByText('482913', { exact: true })).toBeVisible();
  expect(api.passRequests).toHaveLength(1);
  expect(await page.evaluate(() => document.body.innerText.includes('482913'))).toBe(true);
  expect(browserLogs.join('\n')).not.toContain('482913');
  expect(browserLogs.join('\n')).not.toContain('browser-e2e-shop-token');
});

test('Store workbench reports real error, retries with same request id, and restores context after refresh', async ({ page }) => {
  await storeSession(page);
  await page.setViewportSize({ width: 375, height: 812 });
  let verifyCalls = 0;
  let orderCalls = 0;
  let workflowStatus = 'PENDING';
  const verifyBodies: string[] = [];
  const offlineBodies: string[] = [];
  const deliveryBodies: string[] = [];
  await page.route('**/dev-api/mall/store/workbench/**', async route => {
    const request = route.request();
    const path = new URL(request.url()).pathname.replace(/^\/dev-api\/mall\/store\/workbench/, '');
    if (path.endsWith('/status')) {
      await route.fulfill({ status: 200, contentType: 'application/json', body: JSON.stringify(ok({ processNo: 'P1', code: workflowStatus, label: workflowStatus, orderNo: orderCalls > 0 ? 'O1' : null })) });
      return;
    }
    if (path.endsWith('/purchase-goods/options')) {
      await route.fulfill({ status: 200, contentType: 'application/json', body: JSON.stringify(ok([
        { goodsId: '910000000000005700', goodsCode: 'FOL-SM-A55-256', brand: 'Samsung', nameZh: '三星 Galaxy A55 5G 256GB', price: 12999, stockQuantity: 32 }
      ])) });
      return;
    }
    if (path.endsWith('/visit-passes/verify')) {
      verifyCalls += 1;
      const body = request.postData() || '';
      verifyBodies.push(body);
      if (verifyCalls === 1) {
        await route.fulfill({ status: 200, contentType: 'application/json', body: JSON.stringify({ code: 500, msg: '到店码无效或不属于当前门店', data: null }) });
        return;
      }
      workflowStatus = 'PROCESSING';
      await route.fulfill({ status: 200, contentType: 'application/json', body: JSON.stringify(ok({ visitId: 71, processNo: 'P1', storeId: 301 })) });
      return;
    }
    if (path.endsWith('/offline')) {
      offlineBodies.push(request.postData() || '{}');
      workflowStatus = 'WAITING_CUSTOMER';
      await route.fulfill({ status: 200, contentType: 'application/json', body: JSON.stringify(ok({ collectionId: 41, status: 'WAIT_CONFIRM' })) });
      return;
    }
    if (path.endsWith('/deliveries')) {
      deliveryBodies.push(request.postData() || '{}');
      workflowStatus = 'COMPLETED';
      await route.fulfill({ status: 200, contentType: 'application/json', body: JSON.stringify(ok({ deliveryId: 31, status: 'WAIT_CUSTOMER_CONFIRM' })) });
      return;
    }
    if (path.endsWith('/orders')) {
      orderCalls += 1;
      await route.fulfill({ status: 200, contentType: 'application/json', body: JSON.stringify(ok({ orderId: 21, orderNo: 'O1', customerUserId: 7 })) });
      return;
    }
    await route.fulfill({ status: 200, contentType: 'application/json', body: JSON.stringify(ok({})) });
  });
  await page.goto('/store/purchase');
  await expect(page.getByRole('heading', { name: '到店成交流程' })).toBeVisible();
  await expectNoSeriousAccessibilityIssues(page);
  const inputs = page.locator('section').filter({ has: page.getByRole('heading', { name: '1. 核验客户到店' }) }).locator('input');
  await expect(inputs).toHaveCount(2);
  await inputs.nth(0).fill('P1');
  await inputs.nth(1).fill('482913');
  await page.getByRole('button', { name: '核验并开始接待' }).click();
  await expect(page.getByText('到店码无效或不属于当前门店')).toBeVisible();
  await expect(page.getByRole('status')).toHaveText('异常待处理');
  expect(orderCalls).toBe(0);
  await page.getByRole('button', { name: '核验并开始接待' }).click();
  await expect(page.getByRole('heading', { name: '2. 发起订单' })).toBeVisible();
  await expect(page.getByRole('status')).toHaveText('处理中');
  expect(verifyCalls).toBe(2);
  expect(JSON.parse(verifyBodies[0]).requestId).toBe(JSON.parse(verifyBodies[1]).requestId);

  await page.getByRole('button', { name: '创建订单' }).click();
  await expect(page.locator('.el-message__content', { hasText: '请选择在售商品' })).toBeVisible();
  expect(orderCalls).toBe(0);
  await page.locator('section').filter({ has: page.getByRole('heading', { name: '2. 发起订单' }) })
    .locator('.el-select').first().click();
  await page.getByRole('option', { name: /三星 Galaxy A55/ }).click();
  await page.getByRole('button', { name: '创建订单' }).click();
  await expect(page.getByText('订单：O1')).toBeVisible();
  await expect(page.getByRole('button', { name: '创建订单' })).toBeDisabled();
  expect(orderCalls).toBe(1);
  await expect(page.getByRole('status')).toHaveText('处理中');

  await page.reload();
  await expect(page.getByRole('heading', { name: '2. 发起订单' })).toBeVisible();
  await expect(page.getByText('订单：O1')).toBeVisible();
  await expect(page.getByRole('heading', { name: '3. 全款线下收款登记' })).toBeVisible();
  expect(await page.getByRole('button', { name: '创建订单' }).isDisabled()).toBe(true);
  const collectionSection = page.locator('section').filter({ has: page.getByRole('heading', { name: '3. 全款线下收款登记' }) });
  await collectionSection.getByLabel('实收金额').fill('12000');
  await collectionSection.getByLabel('凭证引用').fill('receipt://store/301/web-1');
  await collectionSection.getByRole('button', { name: '登记收款，等待客户确认' }).click();
  await expect(page.getByRole('status')).toHaveText('待客户确认');
  expect(offlineBodies).toHaveLength(1);
  expect(JSON.parse(offlineBodies[0]).amount).toBe('12000');

  const deliverySection = page.locator('section').filter({ has: page.getByRole('heading', { name: '5. 登记交付材料' }) });
  await deliverySection.getByLabel('订单取货码').fill('PICKUP-1');
  await deliverySection.getByLabel('领取人').fill('Ana');
  await deliverySection.getByLabel('IMEI/序列号').fill('IMEI-1, IMEI-2');
  await deliverySection.getByLabel('凭证引用').fill('delivery://store/301/web-1');
  await deliverySection.getByRole('button', { name: '登记交付，等待客户确认' }).click();
  await expect(page.getByRole('status')).toHaveText('完成');
  expect(deliveryBodies).toHaveLength(1);
  expect(JSON.parse(deliveryBodies[0]).itemIdentifiers).toEqual(['IMEI-1', 'IMEI-2']);

  await page.getByRole('button', { name: '刷新办理状态' }).click();
  await expect(page.getByRole('status')).toHaveText('完成');
  await expect.poll(() => page.evaluate(() => document.documentElement.scrollWidth <= window.innerWidth)).toBe(true);
  await page.setViewportSize({ width: 1440, height: 900 });
  await expect.poll(() => page.evaluate(() => document.documentElement.scrollWidth <= window.innerWidth)).toBe(true);
  await expectNoSeriousAccessibilityIssues(page);
});

test('Store workbench requires a store session', async ({ page }) => {
  await page.goto('/store/purchase');
  await expect(page).toHaveURL(/\/store\/login/);
});

test('Store workbench clears stale order context when verifying a different process', async ({ page }) => {
  await storeSession(page);
  await page.addInitScript(() => {
    sessionStorage.setItem('store-purchase-resume', JSON.stringify({ processNo: 'P_OLD', verified: true, orderNo: 'MP-OLD' }));
    sessionStorage.setItem('store-purchase-request-ids', JSON.stringify({ 'visit:P_OLD': 'old-visit', 'collect:MP-OLD': 'old-collect' }));
  });
  let verifiedNew = false;
  let orderCreated = false;
  await page.route('**/dev-api/mall/store/workbench/**', async route => {
    const request = route.request();
    const path = new URL(request.url()).pathname.replace(/^\/dev-api\/mall\/store\/workbench/, '');
    const orderNo = orderCreated ? 'MP-NEW' : null;
    if (path.endsWith('/status')) {
      const processNo = path.includes('P_NEW') ? 'P_NEW' : 'P_OLD';
      if (processNo === 'P_NEW') {
        await route.fulfill({ status: 200, contentType: 'application/json', body: JSON.stringify(ok({ processNo, code: verifiedNew ? 'PROCESSING' : 'PENDING', label: verifiedNew ? '处理中' : '待办理', orderNo })) });
      } else {
        await route.fulfill({ status: 200, contentType: 'application/json', body: JSON.stringify(ok({ processNo, code: 'PROCESSING', label: '处理中', orderNo: 'MP-OLD' })) });
      }
      return;
    }
    if (path.endsWith('/purchase-goods/options')) {
      await route.fulfill({ status: 200, contentType: 'application/json', body: JSON.stringify(ok([
        { goodsId: '910000000000005700', goodsCode: 'FOL-SM-A55-256', brand: 'Samsung', nameZh: '三星 Galaxy A55 5G 256GB', price: 12999, stockQuantity: 32 }
      ])) });
      return;
    }
    if (path.endsWith('/visit-passes/verify')) {
      verifiedNew = true;
      await route.fulfill({ status: 200, contentType: 'application/json', body: JSON.stringify(ok({ visitId: 72, processNo: 'P_NEW', storeId: 301 })) });
      return;
    }
    if (path.endsWith('/orders')) {
      orderCreated = true;
      await route.fulfill({ status: 200, contentType: 'application/json', body: JSON.stringify(ok({ orderId: 22, orderNo: 'MP-NEW', customerUserId: 7 })) });
      return;
    }
    await route.fulfill({ status: 200, contentType: 'application/json', body: JSON.stringify(ok({})) });
  });

  await page.goto('/store/purchase');
  await expect(page.getByText('订单：MP-OLD')).toBeVisible();
  await expect(page.getByRole('button', { name: '创建订单' })).toBeDisabled();

  const inputs = page.locator('section').filter({ has: page.getByRole('heading', { name: '1. 核验客户到店' }) }).locator('input');
  await inputs.nth(0).fill('P_NEW');
  await expect(page.getByText('订单：MP-OLD')).toHaveCount(0);
  await expect(page.getByRole('heading', { name: '2. 发起订单' })).toHaveCount(0);
  await expect(page).toHaveURL(/\/store\/purchase\?processNo=P_NEW$/);
  expect(await page.evaluate(() => sessionStorage.getItem('store-purchase-request-ids'))).toBeNull();
  await inputs.nth(1).fill('654321');
  await page.getByRole('button', { name: '核验并开始接待' }).click();

  await expect(page.getByRole('heading', { name: '2. 发起订单' })).toBeVisible();
  await expect(page.getByRole('button', { name: '创建订单' })).toBeEnabled();
  await page.locator('section').filter({ has: page.getByRole('heading', { name: '2. 发起订单' }) })
    .locator('.el-select').first().click();
  await page.getByRole('option', { name: /三星 Galaxy A55/ }).click();
  await page.getByRole('button', { name: '创建订单' }).click();
  await expect(page.getByText('订单：MP-NEW')).toBeVisible();
  await expect(page.getByRole('button', { name: '创建订单' })).toBeDisabled();
});


test('Store workbench restores verified state and active order from process query on a new session', async ({ page }) => {
  await storeSession(page);
  await page.setViewportSize({ width: 375, height: 812 });
  await page.route('**/dev-api/mall/store/workbench/**', async route => {
    const path = new URL(route.request().url()).pathname.replace(/^\/dev-api\/mall\/store\/workbench/, '');
    let data: unknown = {};
    if (path === '/purchase-processes/P1/status') {
      data = { processNo: 'P1', code: 'PROCESSING', label: '处理中', orderNo: 'MP-Q1' };
    } else if (path === '/purchase-goods/options') {
      data = [{ goodsId: 9001, nameZh: 'FolyPay Phone X', price: 12999, stockQuantity: 3 }];
    }
    await route.fulfill({ status: 200, contentType: 'application/json', body: JSON.stringify(ok(data)) });
  });

  await page.goto('/store/purchase?processNo=P1');
  await expect(page.getByRole('heading', { name: '2. 发起订单' })).toBeVisible();
  await expect(page.getByText('订单：MP-Q1')).toBeVisible();
  await expect(page.getByRole('button', { name: '创建订单' })).toBeDisabled();
  await expect(page.getByRole('heading', { name: '3. 全款线下收款登记' })).toBeVisible();
});

test('Store workbench flow order detail shows real progress and continue handling; legacy cash shows fallback', async ({ page }) => {
  await storeSession(page);
  await page.setViewportSize({ width: 375, height: 812 });
  const legacyCalls: string[] = [];
  await page.route('**/dev-api/mall/store/workbench/**', async route => {
    const path = new URL(route.request().url()).pathname.replace(/^\/dev-api\/mall\/store\/workbench/, '');
    let data: unknown = {};
    if (path === '/orders/MP1') {
      data = {
        orderId: 21, orderNo: 'MP1', status: 'UNPAID', customerName: 'A*', customerPhone: '555****67',
        storeId: 301, employeeId: 55, source: 'PURCHASE_FLOW', vin: '***', purchaseProcessId: 11,
        processNo: 'PP1', payType: 'FULL', goodsNameZh: 'FolyPay Phone X', goodsNameEs: 'FolyPay Phone X',
        goodsNameEn: 'FolyPay Phone X', goodsQuantity: 1, createTime: '2026-12-20T10:00:00Z'
      };
    } else if (path === '/orders/MP1/timeline') {
      data = {
        orderNo: 'MP1', currentStatus: 'UNPAID', currentStep: 'COLLECTION_PENDING', currentRank: 30,
        entries: [
          { code: 'VISITED', label: '已核验到店', rank: 10, reached: true, occurredAt: '2026-12-20T09:50:00Z' },
          { code: 'CREATED', label: '已建单', rank: 20, reached: true, occurredAt: '2026-12-20T10:00:00Z' },
          { code: 'COLLECTION_PENDING', label: '收款待客户确认', rank: 30, reached: true, occurredAt: '2026-12-20T10:05:00Z' }
        ]
      };
    } else if (path === '/orders/MO1') {
      data = {
        orderId: 22, orderNo: 'MO1', status: 'UNPAID', customerName: 'B*', customerPhone: '555****88',
        storeId: 301, employeeId: 55, source: 'CUSTOMER', vin: '***', purchaseProcessId: null,
        processNo: null, payType: 'CASH_ON_PICKUP', goodsNameZh: '旧款手机', goodsNameEs: 'Teléfono antiguo',
        goodsNameEn: 'Legacy phone', goodsQuantity: 1, createTime: '2026-12-19T10:00:00Z'
      };
    } else if (path === '/orders/MO1/timeline') {
      data = {
        orderNo: 'MO1', currentStatus: 'UNPAID', currentStep: 'PENDING_PAYMENT', currentRank: 10,
        entries: [{ code: 'PENDING_PAYMENT', label: '待付款', rank: 10, reached: true, occurredAt: '2026-12-19T10:00:00Z' }]
      };
    } else if (path.includes('/evidence') || path.includes('/delivery')) {
      legacyCalls.push(path);
      data = {};
    } else if (path === '/purchase-processes/PP1/status') {
      data = { processNo: 'PP1', code: 'PROCESSING', label: '处理中', orderNo: 'MP1' };
    } else if (path === '/purchase-goods/options') {
      data = [{ goodsId: 9001, nameZh: 'FolyPay Phone X', price: 12999, stockQuantity: 3 }];
    }
    await route.fulfill({ status: 200, contentType: 'application/json', body: JSON.stringify(ok(data)) });
  });

  await page.goto('/store/orders/MP1');
  await expect(page.getByText('FolyPay Phone X').first()).toBeVisible();
  await expect(page.getByText('PP1')).toBeVisible();
  await expect(page.getByText('全款')).toBeVisible();
  await expect(page.getByText('收款待客户确认').first()).toBeVisible();
  await expect(page.getByRole('heading', { name: '手机上传二维码' })).toHaveCount(0);
  await expect(page.getByRole('heading', { name: '车辆证据' })).toHaveCount(0);
  await expect(page.getByRole('heading', { name: '交付确认' })).toHaveCount(0);
  expect(legacyCalls).toEqual([]);

  await page.getByRole('button', { name: '继续办理' }).click();
  await expect(page).toHaveURL(/\/store\/purchase\?processNo=PP1$/);
  await expect(page.getByRole('heading', { name: '2. 发起订单' })).toBeVisible();
  await expect(page.getByText('订单：MP1')).toBeVisible();

  await page.goto('/store/orders/MO1');
  await expect(page.getByText('旧版到店付款订单')).toBeVisible();
  await expect(page.getByText(/请到后台/)).toBeVisible();
  await expect(page.getByText('待付款').first()).toBeVisible();
  await expect(page.getByRole('heading', { name: '手机上传二维码' })).toHaveCount(0);
  await expect(page.getByRole('heading', { name: '车辆证据' })).toHaveCount(0);
  await expect(page.getByRole('heading', { name: '交付确认' })).toHaveCount(0);
  expect(legacyCalls).toEqual([]);
});
