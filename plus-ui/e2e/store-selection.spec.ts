import { expect, test, type Page } from '@playwright/test';

type Wrapper<T> = { code: number; msg: string; data: T };
const ok = <T>(data: T): Wrapper<T> => ({ code: 200, msg: 'ok', data });

const stores = [
  {
    storeId: 301,
    name: 'FolyPay 历史中心店',
    phone: '5550000000',
    whatsapp: '',
    businessHours: 'Lun-Sab 10:00-20:00',
    state: 'CDMX',
    municipality: 'Cuauhtemoc',
    colonia: 'Centro',
    street: 'Calle 5 de Febrero',
    numExterior: '205',
    numInterior: '',
    postalCode: '06000',
    addressReference: '',
    fullAddress: 'Calle 5 de Febrero 205, Centro, CDMX',
    latitude: 19.43,
    longitude: -99.13,
    ivaRate: 16,
    supportPickup: '1'
  },
  {
    storeId: 302,
    name: 'FolyPay 波兰科店',
    phone: '5550000001',
    whatsapp: '',
    businessHours: 'Lun-Sab 11:00-21:00',
    state: 'CDMX',
    municipality: 'Miguel Hidalgo',
    colonia: 'Polanco',
    street: 'Av. Presidente Masaryk',
    numExterior: '315',
    numInterior: '',
    postalCode: '11560',
    addressReference: '',
    fullAddress: 'Av. Presidente Masaryk 315, Polanco, CDMX',
    latitude: 19.43,
    longitude: -99.2,
    ivaRate: 16,
    supportPickup: '1'
  }
];

const goods = {
  goodsId: 9001,
  categoryId: 1,
  categoryName: '手机',
  name: 'FolyPay Phone X',
  description: 'Demo',
  price: 12999,
  currency: 'MXN',
  inStock: true,
  brand: 'FolyPay',
  model: 'X',
  warrantyMonths: 12,
  coverUrl: '',
  imageUrls: ''
};

async function denyGeolocation(page: Page) {
  await page.addInitScript(() => {
    localStorage.setItem('shopLanguage', 'zh_CN');
    Object.defineProperty(navigator, 'geolocation', {
      configurable: true,
      value: { getCurrentPosition: (_success: unknown, error?: (err: unknown) => void) => error?.(new Error('denied')) }
    });
  });
}

async function installApi(page: Page) {
  const created: Array<Record<string, unknown>> = [];
  const preferences: Array<Record<string, unknown>> = [];
  const legacyOrders: Array<Record<string, unknown>> = [];
  await page.route('**/dev-api/**', async route => {
    const request = route.request();
    const path = new URL(request.url()).pathname.replace(/^\/dev-api/, '');
    const method = request.method();
    let data: unknown = {};
    if (path === '/mall/app/goods/9001') data = goods;
    else if (path === '/mall/app/store/list') data = stores;
    else if (path === '/auth/code') data = { captchaEnabled: false };
    else if (path === '/auth/login') data = { access_token: 'e2e-login-token', tokenType: 'Bearer', expiresIn: 3600 };
    else if (path === '/mall/app/member/preference' && method === 'GET') data = { lang: 'zh_CN', defaultStoreId: null };
    else if (path === '/mall/app/member/preference' && method === 'PUT') {
      preferences.push(JSON.parse(request.postData() || '{}'));
      data = null;
    } else if (path === '/mall/app/purchase-process' && method === 'POST') {
      const body = JSON.parse(request.postData() || '{}');
      created.push(body);
      data = {
        processId: 12,
        processNo: 'P2',
        customerUserId: 7,
        entryType: body.entryType,
        targetStoreId: body.targetStoreId,
        targetGoodsId: body.targetGoodsId,
        lifecycleStatus: 'ACTIVE',
        currentStage: 'INTENT',
        version: 1,
        createTime: '2026-12-24T08:00:00Z'
      };
    } else if (path === '/mall/app/purchase-process/P2') {
      data = {
        processId: 12,
        processNo: 'P2',
        customerUserId: 7,
        entryType: 'BUY_IN_STORE',
        targetStoreId: 301,
        targetGoodsId: 9001,
        lifecycleStatus: 'ACTIVE',
        currentStage: 'INTENT',
        version: 1,
        createTime: '2026-12-24T08:00:00Z'
      };
    } else if (path === '/mall/app/purchase-process/P2/progress') {
      data = { processNo: 'P2', lifecycleStatus: 'ACTIVE', stage: 'INTENT', nextAction: 'WAIT_STORE_VISIT', allowedActions: [], orders: [] };
    }
    await route.fulfill({ status: 200, contentType: 'application/json', body: JSON.stringify(ok(data)) });
  });
  return { created, preferences, legacyOrders };
}

test('定位失败后在门店页设为目标门店并自动续接到店购买', async ({ page }) => {
  await denyGeolocation(page);
  await page.addInitScript(() => localStorage.setItem('folypay.shop.token', 'browser-e2e-shop-token'));
  const { created, preferences } = await installApi(page);

  await page.setViewportSize({ width: 375, height: 812 });
  await page.goto('/shop/goods/9001');
  await expect(page.getByRole('heading', { level: 1 })).toHaveText('FolyPay Phone X');

  await page.getByRole('button', { name: '到店购买' }).click();
  await expect(page).toHaveURL(/\/shop\/stores\?.*entry=BUY_IN_STORE/);
  await expect(page.getByText('未能获取您的位置')).toBeVisible();

  const selectButton = page.getByRole('button', { name: '设为目标门店' }).first();
  expect((await selectButton.boundingBox())!.height).toBeGreaterThanOrEqual(44);
  await selectButton.click();

  await expect(page).toHaveURL(/\/shop\/purchase\/P2$/);
  expect(created).toHaveLength(1);
  expect(created[0]).toMatchObject({ entryType: 'BUY_IN_STORE', targetStoreId: 301, targetGoodsId: 9001 });
  expect(preferences).toContainEqual({ defaultStoreId: 301 });
});

test('未登录客户登录后继续到店购买，选完门店自动建单', async ({ page }) => {
  await denyGeolocation(page);
  const { created } = await installApi(page);

  await page.goto('/shop/goods/9001');
  await expect(page.getByRole('heading', { level: 1 })).toHaveText('FolyPay Phone X');
  await page.getByRole('button', { name: '到店购买' }).click();

  await expect(page).toHaveURL(/\/shop\/login\?.*entry=BUY_IN_STORE/);
  await page.locator('input[autocomplete="username"]').fill('customer');
  await page.locator('input[autocomplete="current-password"]').fill('secret123');
  await page.getByRole('button', { name: '登录', exact: true }).click();

  await expect(page).toHaveURL(/\/shop\/stores\?.*entry=BUY_IN_STORE/);
  await page.getByRole('button', { name: '设为目标门店' }).first().click();

  await expect(page).toHaveURL(/\/shop\/purchase\/P2$/);
  expect(created).toHaveLength(1);
  expect(created[0]).toMatchObject({ entryType: 'BUY_IN_STORE', targetStoreId: 301, targetGoodsId: 9001 });
});


test('已登录客户点击立即购买统一进入销售流程，不调用旧直接下单', async ({ page }) => {
  await denyGeolocation(page);
  await page.addInitScript(() => localStorage.setItem('folypay.shop.token', 'browser-e2e-shop-token'));
  const { created, legacyOrders } = await installApi(page);

  await page.setViewportSize({ width: 375, height: 812 });
  await page.goto('/shop/goods/9001');
  await expect(page.getByRole('heading', { level: 1 })).toHaveText('FolyPay Phone X');

  await page.getByRole('button', { name: '立即购买' }).click();
  await expect(page).toHaveURL(/\/shop\/stores\?.*entry=BUY_IN_STORE/);
  await page.getByRole('button', { name: '设为目标门店' }).first().click();

  await expect(page).toHaveURL(/\/shop\/purchase\/P2$/);
  expect(created).toHaveLength(1);
  expect(created[0]).toMatchObject({ entryType: 'BUY_IN_STORE', targetStoreId: 301, targetGoodsId: 9001 });
  expect(legacyOrders).toHaveLength(0);
});

test('旧 checkout 书签重定向到商品详情，不再创建直接订单', async ({ page }) => {
  await denyGeolocation(page);
  const { legacyOrders } = await installApi(page);

  await page.goto('/shop/checkout/9001');
  await expect(page).toHaveURL(/\/shop\/goods\/9001$/);
  await expect(page.getByRole('heading', { level: 1 })).toHaveText('FolyPay Phone X');
  expect(legacyOrders).toHaveLength(0);
});
