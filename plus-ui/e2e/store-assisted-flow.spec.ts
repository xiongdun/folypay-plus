import { expect, test, type Page } from '@playwright/test';
import { constants, createDecipheriv, createPrivateKey, privateDecrypt } from 'node:crypto';
import { readFileSync } from 'node:fs';
import { resolve } from 'node:path';

type Wrapper<T> = { code: number; msg: string; data: T };
const ok = <T>(data: T): Wrapper<T> => ({ code: 200, msg: 'ok', data });

function rsaPrivateKey() {
  const config = readFileSync(resolve(process.cwd(), '../script/config/nacos/application-common.yml'), 'utf8');
  const section = config.slice(config.indexOf('api-decrypt:'));
  const match = section.match(/^\s*privateKey:\s*(\S+)\s*$/m);
  if (!match) throw new Error('api-decrypt privateKey missing from application-common.yml');
  const der = Buffer.from(match[1], 'base64');
  try {
    return createPrivateKey({ key: der, format: 'der', type: 'pkcs8' });
  } catch {
    return createPrivateKey({ key: der, format: 'der', type: 'pkcs1' });
  }
}

/** 门店写接口开启请求体加密；测试内用开发环境私钥解码请求以核对业务命令。 */
function decodeRequestBody(raw: string | null, encryptKey: string | undefined): any {
  if (!raw) return null;
  if (!encryptKey) {
    try {
      return JSON.parse(raw);
    } catch {
      return raw;
    }
  }
  const aesKey = privateDecrypt(
    { key: rsaPrivateKey(), padding: constants.RSA_PKCS1_PADDING },
    Buffer.from(encryptKey, 'base64')
  ).toString('utf8');
  const decipher = createDecipheriv('aes-256-ecb', Buffer.from(aesKey, 'base64'), null);
  const plain = Buffer.concat([decipher.update(Buffer.from(raw, 'base64')), decipher.final()]).toString('utf8');
  return JSON.parse(plain);
}

const ASSISTED_ORDER_NO = 'MS-ASSIST-1';
const PICKUP_ORDER_NO = 'MS-PICK-1';
const VIN = '1HGCM82633A004352';

const timelineEntries = [
  { code: 'PUSHED', label: '已推送 Foly Pay', rank: 10, reached: true, occurredAt: '2026-12-24 09:00:00' },
  { code: 'PROFILE_SUBMITTED', label: '客户提交资料', rank: 20, reached: true, occurredAt: '2026-12-24 09:10:00' },
  { code: 'IDENTITY_VERIFIED', label: '人脸核身', rank: 30, reached: true, occurredAt: '2026-12-24 09:20:00' },
  { code: 'RISK_PASSED', label: '风控审核通过', rank: 40, reached: true, occurredAt: '2026-12-24 09:30:00' },
  { code: 'PLAN_SELECTED', label: '客户选定方案', rank: 50, reached: true, occurredAt: '2026-12-24 09:40:00' },
  { code: 'CONTRACT_SIGNED', label: '电子合同签署', rank: 60, reached: true, occurredAt: '2026-12-24 09:50:00' },
  { code: 'READY_PICKUP', label: '待到店提车', rank: 70, reached: true, occurredAt: '2026-12-24 09:55:00' },
  { code: 'PICKUP_COMPLETED', label: '提车完成', rank: 80, reached: true, occurredAt: '2026-12-24 10:00:00' }
];

const assistedSummary = {
  orderId: 501,
  orderNo: ASSISTED_ORDER_NO,
  status: 'UNPAID',
  customerName: 'Ana López',
  customerPhone: '+525512345678',
  storeId: 301,
  employeeId: 11,
  source: 'STORE_ASSISTED',
  vin: '',
  payType: 'FULL',
  goodsNameZh: 'FolyPay X1',
  goodsNameEs: 'FolyPay X1',
  goodsNameEn: 'FolyPay X1',
  goodsQuantity: 1,
  totalAmount: 12000,
  createTime: '2026-12-24 09:00:00',
  updatedAt: '2026-12-24 09:00:00',
  claimStatus: 'UNCLAIMED'
};

async function installStoreRoute(page: Page) {
  const requests: Array<{ path: string; method: string; headers: Record<string, string>; body: any }> = [];
  await page.route('**/dev-api/**', async route => {
    const request = route.request();
    const path = new URL(request.url()).pathname.replace(/^\/dev-api/, '');
    const method = request.method();
    const raw = request.postData();
    const headers = request.headers();
    const body = decodeRequestBody(raw, headers['encrypt-key']);
    requests.push({ path, method, headers, body });
    const reply = async (data: unknown, code = 200, msg = 'ok') => {
      await route.fulfill({ status: 200, contentType: 'application/json', body: JSON.stringify({ code, msg, data }) });
    };
    const pathName = path;
    if (pathName === '/auth/store/auth/login' && method === 'POST') {
      return reply({
        loginContext: 'login-ctx-1',
        expiresIn: 300,
        employeeId: 11,
        employeeName: 'Ana',
        stores: [
          { storeId: 301, storeName: '中心店', address: 'Calle Centro 1', status: 'ENABLED' },
          { storeId: 302, storeName: '波兰科店', address: 'Calle Polanco 2', status: 'ENABLED' }
        ],
        selectionRequired: true
      });
    }
    if (pathName === '/auth/store/auth/select-store' && method === 'POST') {
      return reply({ accessToken: 'store-token', expireIn: 3600, employeeId: 11, storeId: body?.storeId || 301, clientType: 'STORE_PC' });
    }
    if (pathName === '/mall/store/workbench/overview' && method === 'GET') {
      return reply({
        totalOrders: 1,
        pendingCredit: 0,
        readyToDeliver: 0,
        disbursing: 0,
        repaying: 0,
        todayAssistedOrders: 1,
        pendingCustomerAction: 1,
        readyForPickup: 0,
        deliveredThisMonth: 0,
        inProgressOrders: [assistedSummary]
      });
    }
    if (pathName === '/mall/store/workbench/catalog' && method === 'GET') {
      return reply({
        source: 'FOAL',
        realtime: true,
        items: [
          {
            goodsId: 9001,
            model: 'X1',
            modelNameZh: 'FolyPay X1',
            modelNameEs: 'FolyPay X1',
            modelNameEn: 'FolyPay X1',
            configuration: '8+256',
            colors: ['Negro'],
            price: 12000,
            currency: 'MXN',
            minDownPayment: 2000,
            source: 'FOAL'
          }
        ]
      });
    }
    if (pathName === '/mall/store/workbench/orders' && method === 'POST') {
      return reply({ ...assistedSummary, customerPhone: body?.customerPhone || assistedSummary.customerPhone });
    }
    if (pathName === `/mall/store/workbench/orders/${ASSISTED_ORDER_NO}/result` && method === 'GET') {
      return reply({
        order: assistedSummary,
        claimUrl: `https://h5.example/shop/purchase/credit/${ASSISTED_ORDER_NO}`,
        appDownloadUrl: 'https://app.example/download'
      });
    }
    if (pathName === `/mall/store/workbench/orders/${ASSISTED_ORDER_NO}` && method === 'GET') {
      return reply({
        ...assistedSummary,
        status: 'COMPLETED',
        vin: VIN,
        claimStatus: 'CLAIMED',
        curpLast4: '1234',
        deliverTime: '2026-12-24 10:00:00',
        updatedAt: '2026-12-24 10:00:00'
      });
    }
    if (pathName === `/mall/store/workbench/orders/${ASSISTED_ORDER_NO}/timeline` && method === 'GET') {
      return reply({
        orderNo: ASSISTED_ORDER_NO,
        currentStatus: 'COMPLETED',
        currentStep: 'COMPLETED',
        currentRank: 80,
        entries: timelineEntries
      });
    }
    if (pathName === `/mall/store/workbench/orders/${ASSISTED_ORDER_NO}/evidence` && method === 'GET') {
      return reply({
        orderNo: ASSISTED_ORDER_NO,
        vin: VIN,
        images: {},
        emergencyContactName: '',
        emergencyContactPhone: '',
        authorizationConfirmed: false,
        version: 1,
        status: 'LOCKED'
      });
    }
    if (pathName === `/mall/store/workbench/orders/${ASSISTED_ORDER_NO}/collections` && method === 'GET') {
      return reply([]);
    }
    if (pathName === `/mall/store/workbench/orders/${ASSISTED_ORDER_NO}/delivery/precheck` && method === 'GET') {
      return reply({ canDeliver: false, missingItems: [], blockers: [], evidenceVersion: 1 });
    }
    if (pathName === `/mall/store/workbench/orders/${ASSISTED_ORDER_NO}/upload-tickets/current` && method === 'GET') {
      return reply({ status: 'NONE' });
    }
    return reply({});
  });
  return { requests };
}

async function installPickupRoute(page: Page) {
  const pickupRequests: Array<{ body: any; authorization?: string }> = [];
  let pickedUp = false;
  let pickupAttempts = 0;
  await page.route('**/dev-api/**', async route => {
    const request = route.request();
    const path = new URL(request.url()).pathname.replace(/^\/dev-api/, '');
    const method = request.method();
    const raw = request.postData();
    const body = decodeRequestBody(raw, request.headers()['encrypt-key']);
    const reply = async (data: unknown, code = 200, msg = 'ok') => {
      await route.fulfill({ status: 200, contentType: 'application/json', body: JSON.stringify({ code, msg, data }) });
    };
    if (path === `/mall/store/workbench/orders/${PICKUP_ORDER_NO}` && method === 'GET') {
      return reply({
        orderId: 502,
        orderNo: PICKUP_ORDER_NO,
        status: pickedUp ? 'COMPLETED' : 'UNPAID',
        customerName: 'Ana López',
        customerPhone: '+525512345678',
        storeId: 301,
        employeeId: 11,
        source: 'STORE_ASSISTED',
        vin: pickedUp ? VIN : '',
        payType: 'FULL',
        goodsNameZh: 'FolyPay X1',
        goodsNameEs: 'FolyPay X1',
        goodsNameEn: 'FolyPay X1',
        goodsQuantity: 1,
        totalAmount: 12000,
        createTime: '2026-12-24 09:00:00',
        updatedAt: '2026-12-24 10:00:00',
        claimStatus: 'CLAIMED',
        curpLast4: '1234',
        deliverTime: pickedUp ? '2026-12-24 10:00:00' : undefined
      });
    }
    if (path === `/mall/store/workbench/orders/${PICKUP_ORDER_NO}/timeline` && method === 'GET') {
      return reply({
        orderNo: PICKUP_ORDER_NO,
        currentStatus: pickedUp ? 'COMPLETED' : 'UNPAID',
        currentStep: pickedUp ? 'COMPLETED' : 'PENDING_PAYMENT',
        currentRank: pickedUp ? 80 : 10,
        entries: timelineEntries.map(entry => ({
          ...entry,
          reached: pickedUp ? entry.reached : entry.code === 'PUSHED',
          occurredAt: pickedUp ? entry.occurredAt : entry.code === 'PUSHED' ? entry.occurredAt : undefined
        }))
      });
    }
    if (path === `/mall/store/workbench/orders/${PICKUP_ORDER_NO}/evidence` && method === 'GET') {
      return reply({
        orderNo: PICKUP_ORDER_NO,
        vin: '',
        images: {},
        emergencyContactName: '',
        emergencyContactPhone: '',
        authorizationConfirmed: false,
        version: 2,
        status: 'DRAFT'
      });
    }
    if (path === `/mall/store/workbench/orders/${PICKUP_ORDER_NO}/collections` && method === 'GET') {
      return reply([{
        collectionId: 41,
        orderNo: PICKUP_ORDER_NO,
        sourceType: 'ONLINE',
        channel: 'CARD',
        provider: 'MALL_MOCK',
        amount: 12000,
        currency: 'MXN',
        status: 'SUCCESS',
        paidAt: '2026-12-24 09:30:00'
      }]);
    }
    if (path === `/mall/store/workbench/orders/${PICKUP_ORDER_NO}/delivery/precheck` && method === 'GET') {
      return reply({ canDeliver: true, missingItems: [], blockers: [], evidenceVersion: 2 });
    }
    if (path === `/mall/store/workbench/orders/${PICKUP_ORDER_NO}/upload-tickets/current` && method === 'GET') {
      return reply({ status: 'NONE' });
    }
    if (path === `/mall/store/workbench/orders/${PICKUP_ORDER_NO}/result` && method === 'GET') {
      return reply({
        order: {
          ...assistedSummary,
          orderNo: PICKUP_ORDER_NO,
          createTime: '2026-12-24 09:00:00'
        },
        claimUrl: `https://h5.example/shop/orders/${PICKUP_ORDER_NO}`,
        appDownloadUrl: 'https://app.example/download'
      });
    }
    if (path === `/mall/store/workbench/orders/${PICKUP_ORDER_NO}/pickup` && method === 'POST') {
      pickupAttempts += 1;
      pickupRequests.push({ body, authorization: request.headers().authorization });
      if (pickupAttempts === 1) {
        return reply(null, 500, 'VIN校验失败：渠道车辆记录不一致，请核对钢印后修改VIN重试');
      }
      pickedUp = true;
      return reply({
        orderNo: PICKUP_ORDER_NO,
        deliveryRequestId: body?.deliveryRequestId,
        status: 'ACCEPTED',
        evidenceVersion: 2
      });
    }
    return reply({});
  });
  return { pickupRequests };
}

test('门店员工登录后创建全款代客订单、查看八节点进度并进入提车完成页', async ({ page }) => {
  await page.addInitScript(() => {
    localStorage.setItem('folypay.store.language', 'zh_CN');
  });
  const { requests } = await installStoreRoute(page);

  await page.goto('/store/login');
  await page.locator('input[autocomplete="username"]').fill('employee');
  await page.locator('input[autocomplete="current-password"]').fill('secret123');
  await page.getByRole('button', { name: '登录', exact: true }).click();

  const dialog = page.getByRole('dialog');
  await expect(dialog).toBeVisible();
  await dialog.getByText('中心店', { exact: true }).click();
  await dialog.getByRole('button', { name: '选择' }).click();

  await expect(page).toHaveURL(/\/store$/);
  await expect(page.getByRole('heading', { name: '门店概览' })).toBeVisible();
  await expect(page.getByText(ASSISTED_ORDER_NO)).toBeVisible();
  await expect(page.getByText('+525512345678')).toBeVisible();
  await expect(page.getByText('Ana López')).toBeVisible();
  const overviewRequest = requests.find(item => item.path === '/mall/store/workbench/overview');
  expect(overviewRequest?.headers.authorization).toBe('Bearer store-token');

  await page.getByRole('navigation', { name: '门店工作台导航' }).getByRole('link', { name: '代客下单' }).click();
  await expect(page.getByRole('heading', { name: '代客下单' })).toBeVisible();
  await page.locator('.catalog-select').click();
  await page.getByRole('option', { name: /FolyPay X1/ }).click();
  await page.getByText('全款：客户扫码认领后到店提车').click();
  await page.getByRole('button', { name: '下一步' }).click();

  const phoneInputs = page.locator('input[inputmode="tel"]');
  await phoneInputs.nth(0).fill('+52 55 1234 5678');
  await phoneInputs.nth(1).fill('+52 55 1234 5678');
  await page.getByRole('button', { name: '下一步' }).click();
  await expect(page.getByText('+52 55 1234 5678').last()).toBeVisible();
  await page.getByRole('button', { name: '创建订单' }).click();

  await expect(page).toHaveURL(new RegExp(`/store/orders/${ASSISTED_ORDER_NO}/created$`));
  const createRequest = requests.find(item => item.path === '/mall/store/workbench/orders' && item.method === 'POST');
  expect(createRequest?.body).toMatchObject({
    goodsId: '9001',
    quantity: 1,
    payType: 'FULL',
    customerPhone: '+52 55 1234 5678',
    customerPhoneConfirm: '+52 55 1234 5678'
  });
  expect(createRequest?.body.requestId).toBeTruthy();
  expect(createRequest?.body).not.toHaveProperty('customerName');
  expect(createRequest?.body).not.toHaveProperty('documentNumber');
  expect(createRequest?.body).not.toHaveProperty('vin');
  expect(createRequest?.body).not.toHaveProperty('downPayment');
  expect(createRequest?.body).not.toHaveProperty('installmentTerm');

  await expect(page.getByRole('heading', { name: '订单待客户办理' })).toBeVisible();
  await expect(page.locator('canvas.created-qr')).toBeVisible();
  await expect(page.locator('.created-link-input input')).toHaveValue(`https://h5.example/shop/purchase/credit/${ASSISTED_ORDER_NO}`);
  await expect(page.getByText('链接只携带订单号，客户需登录与下单手机号匹配的账号完成认领。')).toBeVisible();

  await page.getByRole('button', { name: '查看订单详情' }).click();
  await expect(page).toHaveURL(new RegExp(`/store/orders/${ASSISTED_ORDER_NO}$`));
  await expect(page.getByRole('heading', { name: '订单详情' })).toBeVisible();
  await expect(page.getByText('+525512345678')).toBeVisible();
  await expect(page.locator('ol.assisted-timeline li')).toHaveCount(8);
  await expect(page.locator('ol.assisted-timeline')).toContainText('已推送 Foly Pay');
  await expect(page.locator('ol.assisted-timeline')).toContainText('提车完成');
  await expect(page.getByText('证件号码')).toHaveCount(0);

  await page.getByRole('button', { name: '提车完成单' }).click();
  await expect(page).toHaveURL(new RegExp(`/store/orders/${ASSISTED_ORDER_NO}/done$`));
  await expect(page.getByRole('heading', { name: '提车完成单' })).toBeVisible();
  await expect(page.getByText('提车已完成')).toBeVisible();
  await expect(page.getByText('全款订单已完成提车归档，可打印留档。')).toBeVisible();
});

test('门店提车弹窗手输 VIN、校验失败保留输入并用同一请求号重试后进入完成页', async ({ page }) => {
  await page.setViewportSize({ width: 375, height: 812 });
  await page.addInitScript(() => {
    localStorage.setItem('folypay.store.language', 'zh_CN');
    localStorage.setItem('folypay.store.token', 'store-token');
    localStorage.setItem('folypay.store.employee', JSON.stringify({ employeeId: 11, employeeName: 'Ana' }));
    localStorage.setItem('folypay.store.current', JSON.stringify({ storeId: 301, storeName: '中心店', status: 'ENABLED' }));
  });
  const { pickupRequests } = await installPickupRoute(page);

  await page.goto(`/store/orders/${PICKUP_ORDER_NO}`);
  await expect(page.getByRole('heading', { name: '订单详情' })).toBeVisible();
  await expect(page.getByRole('heading', { name: '全款收款' })).toBeVisible();
  await expect(page.getByText('已确认收款，可继续核对提车。')).toBeVisible();
  await expect(page.locator('.collection-card')).toContainText('线上支付');
  await expect(page.locator('.collection-card')).toContainText('已成功');
  await page.getByRole('button', { name: '确认提车' }).click();

  const dialog = page.getByRole('dialog');
  await expect(dialog).toBeVisible();
  await expect(dialog.getByText('VIN 照片：未拍摄')).toBeVisible();
  const vinInput = dialog.locator('input[maxlength="17"]');
  await expect(vinInput).toHaveValue('');
  await vinInput.fill('ABC');
  await dialog.getByRole('button', { name: '确认提车' }).click();
  await expect(dialog.getByText('VIN 无效：须为 17 位且不含 I、O、Q。')).toBeVisible();
  expect(pickupRequests).toHaveLength(0);

  await vinInput.fill(VIN.toLowerCase());
  await expect(vinInput).toHaveValue(VIN);
  await dialog.getByText('我已核对提车人为客户本人（证件与 CURP 后四位一致）。').click();
  await dialog.getByText('我已确认收到客户首付款。').click();
  await dialog.getByRole('button', { name: '确认提车' }).click();

  await expect(dialog.getByText('VIN校验失败：渠道车辆记录不一致，请核对钢印后修改VIN重试')).toBeVisible();
  await expect(vinInput).toHaveValue(VIN);
  await dialog.getByRole('button', { name: '重试' }).click();

  await expect(page).toHaveURL(new RegExp(`/store/orders/${PICKUP_ORDER_NO}/done$`));
  await expect(page.getByRole('heading', { name: '提车完成单' })).toBeVisible();
  await expect(page.getByText('提车已完成')).toBeVisible();
  expect(pickupRequests).toHaveLength(2);
  const [first, second] = pickupRequests;
  expect(first.authorization).toBe('Bearer store-token');
  expect(second.authorization).toBe('Bearer store-token');
  expect(first.body.deliveryRequestId).toBeTruthy();
  expect(second.body.deliveryRequestId).toBe(first.body.deliveryRequestId);
  expect(first.body).toMatchObject({ vin: VIN, identityConfirmed: true, downPaymentConfirmed: true, expectedVersion: 2 });
  expect(second.body).toMatchObject({ vin: VIN, identityConfirmed: true, downPaymentConfirmed: true });
});

test('手机上传页在 375px 下跳过 VIN、阻断缺失钢印与四向照片、上传后手动修改 VIN', async ({ page }) => {
  await page.setViewportSize({ width: 375, height: 812 });
  await page.addInitScript(() => {
    localStorage.setItem('folypay.store.language', 'zh_CN');
    localStorage.setItem('Admin-Token', 'admin-token');
    localStorage.setItem('folypay.shop.token', 'shop-token');
  });
  const uploadOrderNo = 'MS-UPLOAD-1';
  const saveBodies: Array<Record<string, unknown>> = [];
  const uploadHeaders: Array<Record<string, string>> = [];
  const expiresAt = new Date(Date.now() + 30 * 60 * 1000).toISOString();
  let serverDraft: Record<string, any> = {
    orderNo: uploadOrderNo,
    vin: '',
    images: {},
    emergencyContactName: '',
    emergencyContactPhone: '',
    emergencyContactRelationship: '',
    authorizationConfirmed: false,
    version: 0,
    status: 'DRAFT'
  };
  await page.route('**/dev-api/**', async route => {
    const request = route.request();
    const path = new URL(request.url()).pathname.replace(/^\/dev-api/, '');
    const method = request.method();
    const raw = request.postData();
    const reply = async (data: unknown) => {
      await route.fulfill({ status: 200, contentType: 'application/json', body: JSON.stringify(ok(data)) });
    };
    if (path === '/mall/store/upload/exchange' && method === 'POST') {
      uploadHeaders.push(request.headers());
      return reply({
        uploadSession: 'upload-session-1',
        orderNo: uploadOrderNo,
        expiresAt,
        evidence: serverDraft
      });
    }
    if (path === '/mall/store/upload/evidence' && method === 'GET') {
      uploadHeaders.push(request.headers());
      return reply(serverDraft);
    }
    if (path === '/mall/store/upload/evidence' && method === 'PUT') {
      uploadHeaders.push(request.headers());
      const body = JSON.parse(raw || '{}');
      saveBodies.push(body);
      serverDraft = {
        ...serverDraft,
        vin: body.vin,
        images: body.images || {},
        emergencyContactName: body.emergencyContactName || '',
        emergencyContactPhone: body.emergencyContactPhone || '',
        emergencyContactRelationship: body.emergencyContactRelationship || '',
        authorizationConfirmed: body.authorizationConfirmed === true,
        version: (body.expectedVersion || 0) + 1
      };
      return reply(serverDraft);
    }
    if (path === '/resource/store/upload/files' && method === 'POST') {
      uploadHeaders.push(request.headers());
      const text = String(raw || '');
      const evidenceType = ['STAMP', 'FRONT', 'REAR', 'LEFT', 'RIGHT', 'VIN'].find(code => text.includes(code)) || 'STAMP';
      return reply({
        resourceRef: `oss://store/evidence/${uploadOrderNo}/${evidenceType}/obj-1`,
        sha256: 'a'.repeat(64),
        evidenceType,
        size: 68
      });
    }
    if (path === '/resource/store/upload/files/url' && method === 'GET') {
      uploadHeaders.push(request.headers());
      return reply('https://files.example/evidence');
    }
    return reply({});
  });

  const png = Buffer.from('iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mNk+A8AAQUBAScY42YAAAAASUVORK5CYII=', 'base64');
  await page.goto('/store/upload?ticket=t1');
  await expect(page.getByRole('heading', { name: '上传车辆证据' })).toBeVisible();
  await expect(page.getByText(new RegExp(uploadOrderNo))).toBeVisible();

  await page.getByRole('button', { name: '跳过 VIN' }).click();
  await expect(page.getByRole('heading', { name: '钢印与四向照片' })).toBeVisible();

  await page.getByRole('button', { name: '下一步' }).click();
  await expect(page.getByText(/图片未拍全/)).toBeVisible();
  await expect(page.getByRole('heading', { name: '钢印与四向照片' })).toBeVisible();

  for (const code of ['STAMP', 'FRONT', 'REAR', 'LEFT', 'RIGHT']) {
    await page.locator(`#evidence-${code}`).setInputFiles({ name: `${code.toLowerCase()}.png`, mimeType: 'image/png', buffer: png });
    await expect.poll(() => Boolean(serverDraft.images?.[code])).toBe(true);
  }
  await page.getByRole('button', { name: '下一步' }).click();
  await expect(page.getByRole('heading', { name: '核对' })).toBeVisible();
  await expect(page.getByText('必填证据已保存，门店将确认最终交付。')).toBeVisible();

  const vinInput = page.locator('input[maxlength="17"]');
  await vinInput.fill(VIN.toLowerCase());
  await expect(vinInput).toHaveValue(VIN);
  await page.getByRole('button', { name: '保存' }).click();
  await expect.poll(() => saveBodies.some(body => body.vin === VIN)).toBe(true);

  const finalSave = saveBodies[saveBodies.length - 1];
  expect(finalSave.vin).toBe(VIN);
  expect(finalSave.images).toMatchObject({
    STAMP: `oss://store/evidence/${uploadOrderNo}/STAMP/obj-1`,
    FRONT: `oss://store/evidence/${uploadOrderNo}/FRONT/obj-1`,
    REAR: `oss://store/evidence/${uploadOrderNo}/REAR/obj-1`,
    LEFT: `oss://store/evidence/${uploadOrderNo}/LEFT/obj-1`,
    RIGHT: `oss://store/evidence/${uploadOrderNo}/RIGHT/obj-1`
  });
  expect(finalSave.images).not.toHaveProperty('VIN');
  expect(uploadHeaders.length).toBeGreaterThan(0);
  expect(uploadHeaders.every(headers => headers.authorization === undefined)).toBe(true);
  const sessionHeaders = uploadHeaders.filter(headers => headers['x-store-upload-session']);
  expect(sessionHeaders.length).toBeGreaterThan(0);
  for (const headers of sessionHeaders) {
    expect(headers['x-store-upload-session']).toBe('upload-session-1');
  }
});

test('客户 H5 认领门店代客订单后选择首付期数并确认授信方案', async ({ page }) => {
  await page.setViewportSize({ width: 375, height: 812 });
  await page.addInitScript(() => {
    localStorage.setItem('folypay.shop.token', 'browser-e2e-shop-token');
    localStorage.setItem('shopLanguage', 'zh_CN');
  });
  const claimBodies: Array<Record<string, unknown>> = [];
  const selectBodies: Array<Record<string, unknown>> = [];
  const confirmBodies: Array<Record<string, unknown>> = [];
  let planSelected = false;

  await page.route('**/dev-api/**', async route => {
    const request = route.request();
    const path = new URL(request.url()).pathname.replace(/^\/dev-api/, '');
    const method = request.method();
    const body = request.postData() ? JSON.parse(request.postData() as string) : {};
    const reply = async (data: unknown) => {
      await route.fulfill({ status: 200, contentType: 'application/json', body: JSON.stringify(ok(data)) });
    };
    if (path === '/mall/app/installment/list' && method === 'GET') {
      return reply({ rows: [], total: 0 });
    }
    if (path === '/mall/app/assisted-orders/pending' && method === 'GET') {
      return reply([
        {
          orderNo: ASSISTED_ORDER_NO,
          storeName: '中心店',
          goodsNameZh: 'FolyPay X1',
          totalAmount: 12000,
          currency: 'MXN',
          payType: 'INSTALLMENT',
          createTime: '2026-12-24 09:00:00'
        }
      ]);
    }
    if (path === `/mall/app/assisted-orders/${ASSISTED_ORDER_NO}/claim` && method === 'POST') {
      claimBodies.push(body);
      return reply({
        orderNo: ASSISTED_ORDER_NO,
        payType: 'INSTALLMENT',
        status: 'PENDING_CREDIT',
        nextPath: `/shop/purchase/credit/${ASSISTED_ORDER_NO}`,
        idempotent: claimBodies.length > 1
      });
    }
    if (path === `/mall/app/purchase-credit/${ASSISTED_ORDER_NO}/state` && method === 'GET') {
      const base = {
        applyNo: 'CA-1',
        latestVersion: 1,
        latestVersionStatus: 'APPROVED',
        nextStep: 'CONFIRM',
        profileSaved: true,
        riskResult: 'PASS',
        goodsPrice: 12000,
        minDownPayment: 2000,
        minApplyAmount: 500,
        maxApplyAmount: 10000,
        minTerm: 3,
        maxTerm: 24,
        offerId: 5,
        plan: {
          planId: 'PLAN-1',
          planVersion: planSelected ? 2 : 1,
          status: 'AVAILABLE',
          amount: 10000,
          term: 12,
          interestRate: 0,
          feeAmount: 0,
          taxAmount: 0,
          totalAmount: 10000,
          currency: 'MXN',
          expireAt: '2027-12-24 23:59:59',
          repaymentPreview: [
            { period: 1, dueDate: '2027-01-24', principal: 10000, interest: 0, fee: 0, tax: 0, remainAmount: 10000 }
          ]
        }
      };
      if (!planSelected) {
        return reply({
          ...base,
          offerVersion: 1,
          canSelectPlan: true,
          planSelectionRequired: true,
          canConfirm: false
        });
      }
      return reply({
        ...base,
        offerId: 6,
        offerVersion: 2,
        canSelectPlan: false,
        planSelectionRequired: false,
        canConfirm: true
      });
    }
    if (path === `/mall/app/purchase-credit/${ASSISTED_ORDER_NO}/offer/select` && method === 'POST') {
      selectBodies.push(body);
      planSelected = true;
      return reply({ reason: '已生成方案，请核对后确认。' });
    }
    if (path === `/mall/app/purchase-credit/${ASSISTED_ORDER_NO}/offer/confirm` && method === 'POST') {
      confirmBodies.push(body);
      return reply({});
    }
    return reply({});
  });

  await page.goto('/shop/installments');
  await expect(page.getByRole('heading', { name: '我的分期' })).toBeVisible();
  await expect(page.getByText('门店代客订单待认领')).toBeVisible();
  await expect(page.getByText('中心店')).toBeVisible();
  await page.getByRole('button', { name: '认领订单' }).click();

  await expect(page).toHaveURL(new RegExp(`/shop/purchase/credit/${ASSISTED_ORDER_NO}$`));
  await expect(page.getByRole('heading', { name: '分期授信申请' })).toBeVisible();
  await expect(page.getByRole('heading', { name: '选择首付与期数' })).toBeVisible();
  await expect(page.getByText('请先选择首付与期数方案，再确认授信方案。')).toBeVisible();
  const confirmButton = page.getByRole('button', { name: '确认此方案版本' });
  await expect(confirmButton).toBeDisabled();

  await page.getByRole('button', { name: '生成方案' }).click();
  await expect.poll(() => selectBodies.length).toBe(1);
  expect(selectBodies[0]).toMatchObject({ downPayment: 2000, term: 12 });
  expect(selectBodies[0].requestId).toBeTruthy();
  await expect(page.getByText('请先选择首付与期数方案，再确认授信方案。')).toHaveCount(0);
  await expect(confirmButton).toBeEnabled();

  await confirmButton.click();
  await expect.poll(() => confirmBodies.length).toBe(1);
  expect(confirmBodies[0]).toMatchObject({ offerId: 6, offerVersion: 2 });
  expect(confirmBodies[0].requestId).toBeTruthy();
  expect(claimBodies.length).toBeGreaterThanOrEqual(2);
  expect(claimBodies[0].requestId).toBeTruthy();
  expect(claimBodies[1].requestId).not.toBe(claimBodies[0].requestId);
});

test('客户“我的订单”展示待认领代客订单并显式幂等认领且防重复点击', async ({ page }) => {
  await page.setViewportSize({ width: 375, height: 812 });
  await page.addInitScript(() => {
    localStorage.setItem('folypay.shop.token', 'browser-e2e-shop-token');
    localStorage.setItem('shopLanguage', 'zh_CN');
  });
  const pendingOrderNo = 'MS-ORDERS-CLAIM-1';
  const claimBodies: Array<Record<string, unknown>> = [];
  let releaseClaim!: () => void;
  const claimGate = new Promise<void>(resolve => {
    releaseClaim = resolve;
  });

  await page.route('**/dev-api/**', async route => {
    const request = route.request();
    const path = new URL(request.url()).pathname.replace(/^\/dev-api/, '');
    const method = request.method();
    const body = request.postData() ? JSON.parse(request.postData() as string) : {};
    const reply = async (data: unknown) => {
      await route.fulfill({ status: 200, contentType: 'application/json', body: JSON.stringify(ok(data)) });
    };
    if (path === '/mall/app/order/list' && method === 'GET') {
      return reply({ rows: [], total: 0 });
    }
    if (path === '/mall/app/assisted-orders/pending' && method === 'GET') {
      return reply([
        {
          orderNo: pendingOrderNo,
          storeName: '中心店',
          goodsNameZh: 'FolyPay X1',
          totalAmount: 12000,
          currency: 'MXN',
          payType: 'FULL',
          createTime: '2026-12-24 09:00:00'
        }
      ]);
    }
    if (path === `/mall/app/assisted-orders/${pendingOrderNo}/claim` && method === 'POST') {
      claimBodies.push(body);
      await claimGate;
      return reply({
        orderNo: pendingOrderNo,
        payType: 'FULL',
        status: 'UNPAID',
        nextPath: '/shop/orders/OD1',
        idempotent: claimBodies.length > 1
      });
    }
    if (path === `/mall/app/purchase-collections/orders/${pendingOrderNo}/collections` && method === 'GET') {
      return reply([]);
    }
    if (path === `/mall/app/purchase-deliveries/orders/${pendingOrderNo}` && method === 'GET') {
      return reply([]);
    }
    if (path === '/mall/app/order/OD1' && method === 'GET') {
      return reply({
        orderId: 'OD1',
        orderNo: pendingOrderNo,
        pickupCode: '',
        storeId: 1,
        storeNameEs: 'Centro',
        storeNameZh: '中心店',
        storeNameEn: 'Centro',
        contactName: 'Ana',
        contactPhone: '',
        totalAmount: 12000,
        ivaRate: 16,
        ivaAmount: 0,
        subtotalAmount: 12000,
        currency: 'MXN',
        invoiceRequired: '0',
        invoiceRfc: '',
        invoiceName: '',
        invoiceTaxRegime: '',
        invoicePostalCode: '',
        payType: 'FULL',
        status: 'UNPAID',
        finishTime: '',
        cancelTime: '',
        cancelBy: '',
        cancelReason: '',
        userRemark: '',
        items: [],
        createTime: '2026-12-24 09:00:00'
      });
    }
    return reply({});
  });

  await page.goto('/shop/orders');
  await expect(page.getByRole('heading', { name: '我的订单' })).toBeVisible();
  await expect(page.getByText('门店代客订单待认领')).toBeVisible();
  await expect(page.getByText('中心店')).toBeVisible();
  expect(claimBodies).toHaveLength(0);

  const claimButton = page.getByRole('button', { name: '认领订单' });
  await claimButton.evaluate(el => {
    const button = el as HTMLElement;
    button.dispatchEvent(new MouseEvent('click', { bubbles: true }));
    button.dispatchEvent(new MouseEvent('click', { bubbles: true }));
  });
  await expect.poll(() => claimBodies.length).toBe(1);
  await expect(claimButton).toBeDisabled();
  expect(claimBodies[0].requestId).toBeTruthy();
  const storedRequestId = await page.evaluate(orderNo => localStorage.getItem(`assisted-claim:${orderNo}`), pendingOrderNo);
  expect(storedRequestId).toBe(claimBodies[0].requestId);

  releaseClaim();
  await expect(page).toHaveURL(/\/shop\/orders\/OD1$/);
  expect(claimBodies).toHaveLength(1);
  const remainingRequestId = await page.evaluate(orderNo => localStorage.getItem(`assisted-claim:${orderNo}`), pendingOrderNo);
  expect(remainingRequestId).toBeNull();
});

test('“我的订单”待认领查询失败时保留普通订单并支持重试', async ({ page }) => {
  await page.setViewportSize({ width: 375, height: 812 });
  await page.addInitScript(() => {
    localStorage.setItem('folypay.shop.token', 'browser-e2e-shop-token');
    localStorage.setItem('shopLanguage', 'zh_CN');
  });
  let pendingCalls = 0;
  await page.route('**/dev-api/**', async route => {
    const request = route.request();
    const path = new URL(request.url()).pathname.replace(/^\/dev-api/, '');
    const method = request.method();
    const reply = async (data: unknown) => {
      await route.fulfill({ status: 200, contentType: 'application/json', body: JSON.stringify(ok(data)) });
    };
    if (path === '/mall/app/order/list' && method === 'GET') {
      return reply({
        rows: [
          {
            orderId: 'OD-ORDINARY',
            orderNo: 'MS-ORDINARY-1',
            pickupCode: '',
            storeId: 1,
            storeNameEs: 'Centro',
            storeNameZh: '中心店',
            storeNameEn: 'Centro',
            contactName: 'Ana',
            contactPhone: '',
            totalAmount: 5000,
            ivaRate: 16,
            ivaAmount: 0,
            subtotalAmount: 5000,
            currency: 'MXN',
            invoiceRequired: '0',
            invoiceRfc: '',
            invoiceName: '',
            invoiceTaxRegime: '',
            invoicePostalCode: '',
            payType: 'FULL',
            status: 'COMPLETED',
            finishTime: '',
            cancelTime: '',
            cancelBy: '',
            cancelReason: '',
            userRemark: '',
            items: [],
            createTime: '2026-12-20 09:00:00'
          }
        ],
        total: 1
      });
    }
    if (path === '/mall/app/assisted-orders/pending' && method === 'GET') {
      pendingCalls += 1;
      if (pendingCalls === 1) {
        return route.fulfill({
          status: 200,
          contentType: 'application/json',
          body: JSON.stringify({ code: 500, msg: '服务异常', data: null })
        });
      }
      return reply([
        {
          orderNo: 'MS-RETRY-CLAIM-1',
          storeName: '中心店',
          goodsNameZh: 'FolyPay X1',
          totalAmount: 12000,
          currency: 'MXN',
          payType: 'INSTALLMENT',
          createTime: '2026-12-24 09:00:00'
        }
      ]);
    }
    return reply({});
  });

  await page.goto('/shop/orders');
  await expect(page.getByText('MS-ORDINARY-1')).toBeVisible();
  await expect(page.getByText('待认领订单加载失败，请稍后重试。')).toBeVisible();
  await expect(page.getByRole('button', { name: '认领订单' })).toHaveCount(0);

  await page.getByRole('button', { name: '重试' }).click();
  await expect.poll(() => pendingCalls).toBe(2);
  await expect(page.getByText('MS-RETRY-CLAIM-1')).toBeVisible();
  await expect(page.getByRole('button', { name: '认领订单' })).toBeVisible();
  await expect(page.getByText('待认领订单加载失败，请稍后重试。')).toHaveCount(0);
  await expect(page.getByText('MS-ORDINARY-1')).toBeVisible();
});


test('客户 H5 认领全款订单后查看四阶段流程并完成线下收款确认', async ({ page }) => {
  await page.setViewportSize({ width: 375, height: 812 });
  await page.addInitScript(() => {
    localStorage.setItem('folypay.shop.token', 'browser-e2e-shop-token');
    localStorage.setItem('shopLanguage', 'zh_CN');
  });
  const orderNo = 'MS-FULL-OFFLINE-1';
  const orderId = 'OD-FULL-OFFLINE-1';
  const state: { status: 'NONE' | 'WAIT_CONFIRM' | 'SUCCESS' } = { status: 'NONE' };
  const decisions: Array<Record<string, unknown>> = [];
  const evidenceSaves: Array<Record<string, any>> = [];
  const vehicleEvidence = {
    version: 0,
    images: {} as Record<string, string>,
    missingItems: ['STAMP', 'FRONT', 'REAR', 'LEFT', 'RIGHT']
  };
  let uploadCalls = 0;
  const orderDetail = () => ({
    orderId,
    orderNo,
    pickupCode: '930646',
    storeId: 301,
    storeNameEs: 'Centro',
    storeNameZh: '中心店',
    storeNameEn: 'Centro',
    contactName: 'Ana',
    contactPhone: '+525512345678',
    totalAmount: 12000,
    ivaRate: 16,
    ivaAmount: 0,
    subtotalAmount: 12000,
    currency: 'MXN',
    invoiceRequired: '0',
    invoiceRfc: '',
    invoiceName: '',
    invoiceTaxRegime: '',
    invoicePostalCode: '',
    payType: 'FULL',
    source: 'STORE_ASSISTED',
    status: 'UNPAID',
    fullPayStage: state.status === 'SUCCESS' ? 'DELIVERY' : state.status === 'WAIT_CONFIRM' ? 'PAYMENT_CONFIRM' : 'PENDING_PAYMENT',
    finishTime: '',
    cancelTime: '',
    cancelBy: '',
    cancelReason: '',
    userRemark: '',
    items: [],
    createTime: '2026-12-24 09:00:00'
  });
  const collections = () => state.status === 'NONE' ? [] : [{
    collectionId: 77,
    orderNo,
    sourceType: 'OFFLINE',
    channel: 'CASH',
    amount: 12000,
    currency: 'MXN',
    status: state.status,
    evidenceRef: 'REC-77'
  }];

  await page.route('**/dev-api/**', async route => {
    const request = route.request();
    const path = new URL(request.url()).pathname.replace(/^\/dev-api/, '');
    const method = request.method();
    const isMultipart = (request.headers()['content-type'] || '').includes('multipart/form-data');
    const rawBody = request.postData();
    const body = rawBody && !isMultipart ? JSON.parse(rawBody) : {};
    const reply = async (data: unknown) => {
      await route.fulfill({ status: 200, contentType: 'application/json', body: JSON.stringify(ok(data)) });
    };
    if (path === '/mall/app/assisted-orders/pending' && method === 'GET') {
      return reply([{
        orderNo,
        storeName: '中心店',
        goodsNameZh: 'FolyPay X1',
        totalAmount: 12000,
        currency: 'MXN',
        payType: 'FULL',
        createTime: '2026-12-24 09:00:00'
      }]);
    }
    if (path === `/mall/app/assisted-orders/${orderNo}/claim` && method === 'POST') {
      return reply({ orderNo, payType: 'FULL', status: 'UNPAID', nextPath: `/shop/orders/${orderId}`, idempotent: false });
    }
    if (path === `/mall/app/order/${orderId}` && method === 'GET') return reply(orderDetail());
    if (path === `/mall/app/purchase-collections/orders/${orderNo}/collections` && method === 'GET') return reply(collections());
    if (path === `/mall/app/purchase-collections/orders/${orderNo}/collections/77/decision` && method === 'POST') {
      decisions.push(body);
      state.status = 'SUCCESS';
      return reply({ collectionId: 77, orderNo, status: 'SUCCESS' });
    }
    if (path === `/mall/app/purchase-credit/${orderNo}/vehicle-evidence` && method === 'GET') {
      return reply({ orderNo, ...vehicleEvidence });
    }
    if (path === `/mall/app/purchase-credit/${orderNo}/vehicle-evidence` && method === 'PUT') {
      evidenceSaves.push(body);
      vehicleEvidence.version += 1;
      vehicleEvidence.images = { ...vehicleEvidence.images, ...(body.images || {}) };
      vehicleEvidence.missingItems = ['STAMP', 'FRONT', 'REAR', 'LEFT', 'RIGHT']
        .filter(code => !vehicleEvidence.images[code]);
      return reply({ orderNo, ...vehicleEvidence });
    }
    if (path === '/resource/app/installment-files/upload' && method === 'POST') {
      uploadCalls += 1;
      return reply({
        evidenceResourceRef: `oss://store/evidence/${orderNo}/STAMP/0123456789abcdef0123456789abcdef.enc`,
        evidenceSha256: 'a'.repeat(64),
        documentHash: 'b'.repeat(64)
      });
    }
    if (path === `/mall/app/purchase-deliveries/orders/${orderNo}` && method === 'GET') return reply([]);
    return reply({});
  });

  await page.goto('/shop/orders');
  await page.getByRole('button', { name: '认领订单' }).click();
  await expect(page).toHaveURL(new RegExp(`/shop/orders/${orderId}$`));
  await expect(page.getByText('930646')).toBeVisible();
  const progress = page.locator('.installment-progress');
  await expect(progress).toContainText('待付款');
  await expect(progress).toContainText('付款确认');
  await expect(progress).toContainText('提车/交付');
  await expect(progress).toContainText('完成');
  await expect(page.getByRole('button', { name: '线下支付（到店付款）' })).toBeVisible();
  await expect(page.getByRole('button', { name: '线上支付' })).toBeVisible();
  await expect(page.getByRole('button', { name: '取消订单' })).toBeVisible();

  await page.getByRole('button', { name: '线下支付（到店付款）' }).click();
  await expect(page.getByText('请到店出示取货码付款，门店登记收款后请在此确认。')).toBeVisible();
  state.status = 'WAIT_CONFIRM';
  await page.getByRole('button', { name: '刷新支付状态' }).click();
  await expect(page.getByText('门店已登记收款，请核对金额与门店后确认。')).toBeVisible();
  await expect(page.getByRole('button', { name: '确认已收款' })).toBeVisible();
  await expect(page.getByRole('button', { name: '取消订单' })).toHaveCount(0);
  await expect(page.locator('.installment-progress li.is-current')).toContainText('付款确认');

  await page.getByRole('button', { name: '确认已收款' }).click();
  await expect.poll(() => decisions.length).toBe(1);
  expect(decisions[0]).toMatchObject({ confirmed: true });
  expect(decisions[0].requestId).toMatch(/^collect-/);
  await expect(page.getByText('已付款，等待门店提车/交付')).toBeVisible();
  await expect(page.getByRole('button', { name: '确认已收款' })).toHaveCount(0);
  await expect(page.getByRole('button', { name: '取消订单' })).toHaveCount(0);
  await expect(page.locator('.installment-progress li.is-current')).toContainText('提车/交付');
  await expect(page.getByText('车辆照片上传')).toBeVisible();
  await expect(page.locator('.order-detail__evidence-missing')).toContainText('钢印照片');
  const png = Buffer.from('iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mNk+A8AAQUBAScY42YAAAAASUVORK5CYII=', 'base64');
  await page.locator('.order-detail__evidence input[type="file"]').first().setInputFiles({
    name: 'stamp.png',
    mimeType: 'image/png',
    buffer: png
  });
  await expect.poll(() => evidenceSaves.length).toBe(1);
  expect(evidenceSaves[0]).toMatchObject({
    expectedVersion: 0,
    images: {
      STAMP: `oss://store/evidence/${orderNo}/STAMP/0123456789abcdef0123456789abcdef.enc`
    }
  });
  await expect(page.locator('.order-detail__evidence .upload-tile').first()).toHaveClass(/is-uploaded/);
  await expect(page.locator('.order-detail__evidence-missing')).not.toContainText('钢印照片');
  expect(uploadCalls).toBe(1);
});

test('客户 H5 全款订单线上 Mock 支付后进入待提车阶段', async ({ page }) => {
  await page.setViewportSize({ width: 375, height: 812 });
  await page.addInitScript(() => {
    localStorage.setItem('folypay.shop.token', 'browser-e2e-shop-token');
    localStorage.setItem('shopLanguage', 'zh_CN');
  });
  const orderNo = 'MS-FULL-ONLINE-1';
  const orderId = 'OD-FULL-ONLINE-1';
  const state = { paid: false };
  const createBodies: Array<Record<string, unknown>> = [];
  let mockSuccessCalls = 0;
  const collection = () => ({
    collectionId: 88,
    orderNo,
    sourceType: 'ONLINE',
    channel: 'CARD',
    provider: 'MALL_MOCK',
    amount: 12000,
    currency: 'MXN',
    status: state.paid ? 'SUCCESS' : 'WAIT_PAY'
  });

  await page.route('**/dev-api/**', async route => {
    const request = route.request();
    const path = new URL(request.url()).pathname.replace(/^\/dev-api/, '');
    const method = request.method();
    const body = request.postData() ? JSON.parse(request.postData() as string) : {};
    const reply = async (data: unknown) => {
      await route.fulfill({ status: 200, contentType: 'application/json', body: JSON.stringify(ok(data)) });
    };
    if (path === `/mall/app/order/${orderId}` && method === 'GET') {
      return reply({
        orderId,
        orderNo,
        pickupCode: '930647',
        storeId: 301,
        storeNameEs: 'Centro',
        storeNameZh: '中心店',
        storeNameEn: 'Centro',
        contactName: 'Ana',
        contactPhone: '+525512345678',
        totalAmount: 12000,
        ivaRate: 16,
        ivaAmount: 0,
        subtotalAmount: 12000,
        currency: 'MXN',
        invoiceRequired: '0',
        invoiceRfc: '',
        invoiceName: '',
        invoiceTaxRegime: '',
        invoicePostalCode: '',
        payType: 'FULL',
        source: 'STORE_ASSISTED',
        status: 'UNPAID',
        fullPayStage: state.paid ? 'DELIVERY' : 'PENDING_PAYMENT',
        finishTime: '',
        cancelTime: '',
        cancelBy: '',
        cancelReason: '',
        userRemark: '',
        items: [],
        createTime: '2026-12-24 09:00:00'
      });
    }
    if (path === `/mall/app/purchase-collections/orders/${orderNo}/collections` && method === 'GET') {
      return reply(state.paid ? [collection()] : []);
    }
    if (path === `/mall/app/purchase-online-collections/orders/${orderNo}` && method === 'POST') {
      createBodies.push(body);
      return reply(collection());
    }
    if (path === `/mall/app/purchase-online-collections/orders/${orderNo}/88/mock-success` && method === 'POST') {
      mockSuccessCalls += 1;
      state.paid = true;
      return reply(collection());
    }
    if (path === `/mall/app/purchase-deliveries/orders/${orderNo}` && method === 'GET') return reply([]);
    return reply({});
  });

  await page.goto(`/shop/orders/${orderId}`);
  await expect(page.locator('.installment-progress li.is-current')).toContainText('待付款');
  await page.getByRole('button', { name: '线上支付' }).click();
  await expect.poll(() => mockSuccessCalls).toBe(1);
  expect(createBodies).toHaveLength(1);
  expect(createBodies[0].requestId).toMatch(/^online-/);
  expect(createBodies[0].channel).toBe('CARD');
  await expect(page.getByText('已付款，等待门店提车/交付')).toBeVisible();
  await expect(page.locator('.installment-progress li.is-current')).toContainText('提车/交付');
  await expect(page.getByRole('button', { name: '取消订单' })).toHaveCount(0);
  await expect(page.getByRole('button', { name: '线上支付' })).toHaveCount(0);
});
