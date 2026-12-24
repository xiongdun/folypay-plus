import { expect, test } from '@playwright/test';

type Wrapper<T> = { code: number; msg: string; data: T };
const ok = <T>(data: T): Wrapper<T> => ({ code: 200, msg: 'ok', data });

const MP_ORDER = 'MP2136031195010490369';

function listItem(overrides: Record<string, unknown> = {}) {
  return {
    mallOrderNo: MP_ORDER,
    processNo: 'P1',
    orderStatus: 'PENDING_CREDIT',
    downPaymentStatus: 'NOT_STARTED',
    totalAmount: 9499,
    currency: 'MXN',
    createTime: '2026-12-24T08:00:00Z',
    ...overrides
  };
}

function creditState() {
  return {
    applyNo: 'CA1',
    latestVersion: 1,
    latestVersionStatus: 'DRAFT',
    nextStep: 'SUBMIT'
  };
}

async function installApi(page: import('@playwright/test').Page, journey: Record<string, unknown> | null, state: unknown = creditState()) {
  await page.addInitScript(() => {
    localStorage.setItem('folypay.shop.token', 'browser-e2e-shop-token');
    localStorage.setItem('shopLanguage', 'zh_CN');
  });
  await page.route('**/dev-api/**', async route => {
    const request = route.request();
    const path = new URL(request.url()).pathname.replace(/^\/dev-api/, '');
    let data: unknown = {};
    if (path === '/mall/app/installment/list') data = { rows: [listItem()], total: 1 };
    else if (path === `/mall/app/installment/${MP_ORDER}/journey` && journey) data = journey;
    else if (path === `/mall/app/purchase-credit/${MP_ORDER}/state`) data = state;
    else if (path === '/mall/app/purchase-process/P1/progress') {
      data = { processNo: 'P1', lifecycleStatus: 'ACTIVE', stage: 'IN_TRADE', nextAction: 'SUBMIT_APPLICATION', allowedActions: [], creditNextStep: 'SUBMIT', orders: [] };
    }
    await route.fulfill({ status: 200, contentType: 'application/json', body: JSON.stringify(ok(data)) });
  });
}

test('我的分期点击员工创建的分期订单进入版本化授信页', async ({ page }) => {
  await installApi(page, null);
  await page.goto('/shop/installments');
  await expect(page.getByRole('heading', { name: '我的分期' })).toBeVisible();

  await page.getByRole('button', { name: new RegExp(MP_ORDER) }).click();

  await expect(page).toHaveURL(new RegExp(`/shop/purchase/P1/credit/${MP_ORDER}$`));
  await expect(page.getByRole('heading', { name: '分期授信申请' })).toBeVisible();
  await expect(page.getByText('服务端尚未提供安全继续所需的金额或资源')).toHaveCount(0);
});

test('旧旅程链接打开流程订单时自动跳转到版本化授信页', async ({ page }) => {
  await installApi(page, {
    mallOrderNo: MP_ORDER,
    processNo: 'P1',
    orderStatus: 'PENDING_CREDIT',
    processStatus: 'UNKNOWN',
    bizStatus: 'UNKNOWN',
    riskStatus: 'UNKNOWN',
    kycStatus: 'UNKNOWN',
    creditAvailability: 'PURCHASE_FLOW',
    currentStep: 'UNKNOWN',
    allowedActions: [],
    requiredVerificationTypes: [],
    requiredSupplements: [],
    verifications: [],
    availablePlans: [],
    downPaymentStatus: 'NOT_STARTED',
    version: 1,
    queriedAt: '2026-12-24T08:00:00Z'
  });
  await page.goto(`/shop/installment/${MP_ORDER}/unknown`);

  await expect(page).toHaveURL(new RegExp(`/shop/purchase/P1/credit/${MP_ORDER}$`));
  await expect(page.getByRole('heading', { name: '分期授信申请' })).toBeVisible();
  await expect(page.getByText('无法恢复申请')).toHaveCount(0);
  await expect(page.getByText('服务端尚未提供安全继续所需的金额或资源')).toHaveCount(0);
});

test('授信草稿尚未建立时展示等待态并允许刷新', async ({ page }) => {
  await installApi(page, null, null);
  await page.goto(`/shop/purchase/P1/credit/${MP_ORDER}`);

  await expect(page.getByRole('heading', { name: '分期授信申请' })).toBeVisible();
  await expect(page.getByRole('heading', { name: '等待处理' })).toBeVisible();
  await expect(page.getByText('授信申请正在生成中，请稍后刷新重试。')).toBeVisible();
  await expect(page.getByRole('button', { name: '刷新' })).toBeVisible();
  await expect(page.getByText(/加载失败/)).toHaveCount(0);
});

test('流程详情在订单尚无授信编号时也会查询授信状态并提供继续入口', async ({ page }) => {
  await page.addInitScript(() => {
    localStorage.setItem('folypay.shop.token', 'browser-e2e-shop-token');
    localStorage.setItem('shopLanguage', 'zh_CN');
  });
  let stateCalls = 0;
  await page.route('**/dev-api/**', async route => {
    const request = route.request();
    const path = new URL(request.url()).pathname.replace(/^\/dev-api/, '');
    let data: unknown = [];
    if (path === '/mall/app/purchase-process/P1') {
      data = {
        processNo: 'P1', customerUserId: 7, entryType: 'BUY_IN_STORE', targetStoreId: 301, targetGoodsId: 9001,
        lifecycleStatus: 'ACTIVE', currentStage: 'IN_TRADE', version: 1
      };
    } else if (path === '/mall/app/purchase-process/P1/progress') {
      data = { processNo: 'P1', lifecycleStatus: 'ACTIVE', stage: 'IN_TRADE', nextAction: 'SUBMIT_APPLICATION', allowedActions: [], creditNextStep: 'SUBMIT', orders: [] };
    } else if (path === '/mall/app/purchase-process/P1/orders') {
      data = [{ orderId: 101, orderNo: MP_ORDER, processNo: 'P1', payType: 'INSTALLMENT', status: 'PENDING_CREDIT', totalAmount: 9499, downPayment: 2000, installmentAmount: 7499, installmentTerm: 12 }];
    } else if (path === `/mall/app/purchase-credit/${MP_ORDER}/state`) {
      stateCalls += 1;
      data = creditState();
    } else if (path.startsWith('/mall/app/purchase-collections/orders/') || path.startsWith('/mall/app/purchase-deliveries/orders/')) {
      data = [];
    }
    await route.fulfill({ status: 200, contentType: 'application/json', body: JSON.stringify(ok(data)) });
  });

  await page.goto('/shop/purchase/P1');
  await expect(page.getByRole('button', { name: '继续办理分期授信' })).toBeVisible();
  expect(stateCalls).toBe(1);
  await page.getByRole('button', { name: '继续办理分期授信' }).click();
  await expect(page).toHaveURL(new RegExp(`/shop/purchase/P1/credit/${MP_ORDER}$`));
  await expect(page.getByRole('heading', { name: '分期授信申请' })).toBeVisible();
});
test('部分填写后保存草稿可成功并显示提示', async ({ page }) => {
  await page.addInitScript(() => {
    localStorage.setItem('folypay.shop.token', 'browser-e2e-shop-token');
    localStorage.setItem('shopLanguage', 'zh_CN');
  });
  let draftBody: Record<string, any> | null = null;
  await page.route('**/dev-api/**', async route => {
    const request = route.request();
    const path = new URL(request.url()).pathname.replace(/^\/dev-api/, '');
    let data: unknown = {};
    if (path === `/mall/app/purchase-credit/${MP_ORDER}/state`) data = creditState();
    else if (path === '/mall/app/purchase-process/P1/progress') {
      data = { processNo: 'P1', lifecycleStatus: 'ACTIVE', stage: 'IN_TRADE', nextAction: 'SUBMIT_APPLICATION', allowedActions: [], creditNextStep: 'SUBMIT', orders: [] };
    } else if (path === `/mall/app/purchase-credit/${MP_ORDER}/draft`) {
      draftBody = JSON.parse(request.postData() || '{}');
      data = { applyNo: 'CA1', latestVersion: 2, latestVersionStatus: 'DRAFT' };
    }
    await route.fulfill({ status: 200, contentType: 'application/json', body: JSON.stringify(ok(data)) });
  });

  await page.goto(`/shop/purchase/P1/credit/${MP_ORDER}`);
  await expect(page.getByRole('heading', { name: '分期授信申请' })).toBeVisible();
  await page.locator('.purchase-credit input').first().fill('Partial Name');
  await page.getByRole('button', { name: '保存草稿' }).click();

  await expect(page.getByText('草稿已保存，可继续补充资料').first()).toBeVisible();
  expect(draftBody?.application?.customerInfo?.customerName).toBe('Partial Name');
  await expect(page.getByText(/请补全资料/)).toHaveCount(0);
});
test('返回授信页时回显服务端已保存的草稿资料', async ({ page }) => {
  await page.addInitScript(() => {
    localStorage.setItem('folypay.shop.token', 'browser-e2e-shop-token');
    localStorage.setItem('shopLanguage', 'zh_CN');
  });
  await page.route('**/dev-api/**', async route => {
    const request = route.request();
    const path = new URL(request.url()).pathname.replace(/^\/dev-api/, '');
    let data: unknown = {};
    if (path === `/mall/app/purchase-credit/${MP_ORDER}/state`) {
      data = { applyNo: 'CA1', latestVersion: 3, latestVersionStatus: 'DRAFT', nextStep: 'IDENTITY', requiredConsentType: 'IDENTITY_VERIFICATION' };
    } else if (path === '/mall/app/purchase-process/P1/progress') {
      data = { processNo: 'P1', lifecycleStatus: 'ACTIVE', stage: 'IN_TRADE', nextAction: 'COMPLETE_IDENTITY', allowedActions: [], creditNextStep: 'IDENTITY', orders: [] };
    } else if (path === `/mall/app/purchase-credit/${MP_ORDER}/draft` && request.method() === 'GET') {
      data = {
        applyNo: 'CA1', version: 3, status: 'DRAFT',
        application: {
          customerInfo: { customerName: 'Sofía Restaurada', mobile: '+525512345678' },
          addresses: [{ state: 'CDMX', postalCode: '03100' }],
          contacts: [{ firstName: 'Juan Prueba' }],
          documents: []
        }
      };
    }
    await route.fulfill({ status: 200, contentType: 'application/json', body: JSON.stringify(ok(data)) });
  });

  await page.goto(`/shop/purchase/P1/credit/${MP_ORDER}`);

  await expect(page.locator('.purchase-credit input').first()).toHaveValue('Sofía Restaurada');
  await expect(page.locator('.purchase-credit input').nth(1)).toHaveValue('+525512345678');
  await expect(page.getByRole('button', { name: '保存并验证身份' })).toBeVisible();
});
test('完成身份验证后正式提交会携带当前要求的授权类型和证据', async ({ page }) => {
  await page.addInitScript(() => {
    localStorage.setItem('folypay.shop.token', 'browser-e2e-shop-token');
    localStorage.setItem('shopLanguage', 'zh_CN');
  });
  let submitBody: Record<string, any> | null = null;
  const savedApplication = {
    customerInfo: {
      customerName: 'Sofía Prueba', mobile: '+525512345678', curp: 'HERS900101MDFRMF05', rfc: 'HERS900101AB1',
      ine: 'DEMO900101001', documentNumber: 'DEMO900101001', birthday: '1990-01-01', email: 'sofia.prueba@example.invalid'
    },
    addresses: [{ state: 'CDMX', municipality: 'Benito Juárez', colonia: 'Del Valle', street: 'Calle Prueba', numExterior: '123', postalCode: '03100' }],
    employments: [{ employmentType: 'formal', occupation: 'Ingeniera de software' }],
    finances: [{ financeType: 'INCOME', amount: 18000 }],
    contacts: [{ contactRole: 'PERSONAL_REFERENCE', firstName: 'Juan Pérez López', relationship: 'Amigo', mobile: '+525587654321', informed: true }],
    banks: [{ clabe: '002000000001234569', bankCode: '002' }],
    documents: [
      { docType: 'INE_FRONT', fileUrl: 'oss://credit/identity/test/front.png', evidenceSha256: 'a'.repeat(64), documentHash: 'b'.repeat(64) },
      { docType: 'INE_BACK', fileUrl: 'oss://credit/identity/test/back.png', evidenceSha256: 'c'.repeat(64), documentHash: 'b'.repeat(64) }
    ],
    consents: [{ consentType: 'IDENTITY_VERIFICATION', noticeVersion: 'v1', consentMethod: 'EXPRESS', consentTime: '2026-12-24T10:00:00Z', evidence: 'previous-evidence' }]
  };
  await page.route('**/dev-api/**', async route => {
    const request = route.request();
    const path = new URL(request.url()).pathname.replace(/^\/dev-api/, '');
    let data: unknown = {};
    if (path === `/mall/app/purchase-credit/${MP_ORDER}/state`) {
      data = { applyNo: 'CA1', latestVersion: 3, latestVersionStatus: 'DRAFT', nextStep: 'SUBMIT', requiredConsentType: 'IDENTITY_VERIFICATION' };
    } else if (path === '/mall/app/purchase-process/P1/progress') {
      data = { processNo: 'P1', lifecycleStatus: 'ACTIVE', stage: 'IN_TRADE', nextAction: 'SUBMIT_APPLICATION', allowedActions: [], creditNextStep: 'SUBMIT', orders: [] };
    } else if (path === `/mall/app/purchase-credit/${MP_ORDER}/draft` && request.method() === 'GET') {
      data = { applyNo: 'CA1', version: 3, status: 'DRAFT', application: savedApplication };
    } else if (path === `/mall/app/purchase-credit/${MP_ORDER}/submit`) {
      submitBody = JSON.parse(request.postData() || '{}');
      data = { applyNo: 'CA1', version: 3, status: 'FROZEN' };
    }
    await route.fulfill({ status: 200, contentType: 'application/json', body: JSON.stringify(ok(data)) });
  });

  await page.goto(`/shop/purchase/P1/credit/${MP_ORDER}`);
  await page.getByRole('button', { name: '正式提交申请' }).click();

  await expect(page.getByText('资料已正式提交，等待风控').first()).toBeVisible();
  expect(submitBody?.application?.consents).toHaveLength(1);
  expect(submitBody?.application?.consents?.[0]).toMatchObject({
    consentType: 'IDENTITY_VERIFICATION', noticeVersion: 'v1', consentMethod: 'EXPRESS'
  });
  expect(submitBody?.application?.consents?.[0]?.evidence).toMatch(/^web-checkbox:v1:/);
  expect(submitBody?.application?.documents?.[0]).toMatchObject({ evidenceSha256: 'a'.repeat(64), documentHash: 'b'.repeat(64) });
});
test('证件上传区域使用统一卡片样式并展示预览', async ({ page }) => {
  await page.addInitScript(() => {
    localStorage.setItem('folypay.shop.token', 'browser-e2e-shop-token');
    localStorage.setItem('shopLanguage', 'zh_CN');
  });
  await page.route('**/dev-api/**', async route => {
    const request = route.request();
    const path = new URL(request.url()).pathname.replace(/^\/dev-api/, '');
    let data: unknown = {};
    if (path === `/mall/app/purchase-credit/${MP_ORDER}/state`) data = creditState();
    else if (path === '/mall/app/purchase-process/P1/progress') {
      data = { processNo: 'P1', lifecycleStatus: 'ACTIVE', stage: 'IN_TRADE', nextAction: 'SUBMIT_APPLICATION', allowedActions: [], creditNextStep: 'SUBMIT', orders: [] };
    } else if (path === '/resource/app/installment-files/upload') {
      data = { evidenceResourceRef: 'oss://credit/identity/test.png', evidenceSha256: 'a'.repeat(64), documentHash: 'b'.repeat(64) };
    }
    await route.fulfill({ status: 200, contentType: 'application/json', body: JSON.stringify(ok(data)) });
  });

  await page.goto(`/shop/purchase/P1/credit/${MP_ORDER}`);
  const uploads = page.locator('.credit-uploads .upload-tile');
  await expect(uploads).toHaveCount(2);
  await expect(page.getByText('未选择任何文件')).toHaveCount(0);

  const png = Buffer.from('iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mNk+A8AAQUBAScY42YAAAAASUVORK5CYII=', 'base64');
  await page.locator('.credit-uploads input[type="file"]').first().setInputFiles({ name: 'ine-front.png', mimeType: 'image/png', buffer: png });

  await expect(uploads.first()).toHaveClass(/is-uploaded/);
  await expect(uploads.first().getByText('替换图片')).toBeVisible();
  await expect(uploads.first().getByText('ine-front.png')).toBeVisible();
  await expect(uploads.first().locator('img.upload-tile__preview')).toBeVisible();
});
