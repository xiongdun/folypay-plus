import { expect, test, type Page, type Route } from '@playwright/test';

type PermissionProfile = {
  permissions: string[];
  roles: string[];
  nickName: string;
  routers: unknown[];
  failRiskDecision?: boolean;
};

const ok = (data: unknown) => ({
  status: 200,
  contentType: 'application/json',
  body: JSON.stringify({ code: 200, msg: 'ok', data })
});

const fail = () => ({
  status: 500,
  contentType: 'application/json',
  body: JSON.stringify({ code: 500, msg: '服务器错误', data: null })
});

const menuLeaf = (path: string, component: string, title: string, icon: string, name: string) => ({
  name,
  path,
  hidden: false,
  component,
  meta: { title, icon, noCache: false }
});

const creditMenu = (children: unknown[], name = 'CreditDir') => ({
  name,
  path: '/credit',
  hidden: false,
  redirect: 'noRedirect',
  component: 'Layout',
  alwaysShow: true,
  meta: { title: '信贷运营', icon: 'money' },
  children
});

const riskMenu = (children: unknown[], name = 'RiskDir') => ({
  name,
  path: '/risk',
  hidden: false,
  redirect: 'noRedirect',
  component: 'Layout',
  alwaysShow: true,
  meta: { title: '风险管理', icon: 'monitor' },
  children
});

const mallMenu = (children: unknown[], name = 'MallDir') => ({
  name,
  path: '/mall',
  hidden: false,
  redirect: 'noRedirect',
  component: 'Layout',
  alwaysShow: true,
  meta: { title: '商城管理', icon: 'shopping' },
  children
});

const taskMenu = () => ({
  name: 'TaskDir',
  path: '/task',
  hidden: false,
  redirect: 'noRedirect',
  component: 'Layout',
  alwaysShow: true,
  meta: { title: '我的任务', icon: 'my-task' },
  children: [menuLeaf('taskWaiting', 'workflow/task/taskWaiting', '我的待办', 'waiting', 'TaskWaiting')]
});

const fullRouters = [
  creditMenu([
    menuLeaf('intake', 'credit/intake/index', '进件运营', 'documentation', 'CreditIntake'),
    menuLeaf('grant', 'credit/grant/index', '授信运营', 'table', 'CreditGrant'),
    menuLeaf('loan', 'credit/loan/index', '用信管理', 'form', 'CreditLoan'),
    menuLeaf('repayment', 'credit/repayment/index', '还款管理', 'money', 'CreditRepayment'),
    menuLeaf('collection', 'credit/collection/index', '催收管理', 'message', 'CreditCollection')
  ]),
  riskMenu([
    menuLeaf('review', 'risk/review/index', '人工复审', 'peoples', 'RiskReview'),
    menuLeaf('decision', 'risk/decision/index', '风险决策', 'documentation', 'RiskDecision'),
    menuLeaf('alert', 'risk/alert/index', '风险预警', 'bell', 'RiskAlert')
  ]),
  mallMenu([menuLeaf('order', 'mall/order/index', '订单', 'list', 'MallOrder')]),
  taskMenu()
];

const creditOnlyRouters = [
  creditMenu(
    [
      menuLeaf('intake', 'credit/intake/index', '进件运营', 'documentation', 'CreditIntake'),
      menuLeaf('loan', 'credit/loan/index', '用信管理', 'form', 'CreditLoan')
    ],
    'CreditDirOnly'
  ),
  riskMenu(
    [
      menuLeaf('review', 'risk/review/index', '人工复审', 'peoples', 'RiskReview'),
      menuLeaf('decision', 'risk/decision/index', '风险决策', 'documentation', 'RiskDecision')
    ],
    'RiskDirOnly'
  ),
  taskMenu()
];

const profiles: Record<'admin' | 'creditRisk' | 'noBusiness', PermissionProfile> = {
  admin: {
    permissions: ['*:*:*'],
    roles: ['admin'],
    nickName: '系统管理员',
    routers: fullRouters
  },
  creditRisk: {
    permissions: ['credit:loan:apply:list', 'credit:intake:list', 'risk:review:list', 'risk:decision:list'],
    roles: ['credit_ops'],
    nickName: '信贷风控专员',
    routers: creditOnlyRouters
  },
  noBusiness: {
    permissions: [],
    roles: ['common'],
    nickName: '普通用户',
    routers: []
  }
};

const messageBox = {
  systemList: [
    {
      messageId: 1,
      category: 'system',
      type: 'message',
      source: 'backend',
      title: '系统消息',
      message: '系统维护通知',
      createTime: '2026-12-26 09:00:00'
    },
    {
      messageId: 2,
      category: 'system',
      type: 'message',
      source: 'backend',
      title: '系统消息',
      message: '待办提醒',
      createTime: '2026-12-26 09:10:00'
    }
  ],
  noticeList: [
    {
      messageId: 3,
      category: 'notice',
      type: 'notice',
      source: 'notice',
      title: '通知公告',
      message: '公告内容',
      createTime: '2026-12-26 09:20:00'
    }
  ],
  workflowList: []
};

const creditLoanDashboard = {
  statusCounts: [
    { code: 'APPLYING', label: '申请中', count: 4 },
    { code: 'TO_DISBURSE', label: '待放款', count: 2 },
    { code: 'REPAYING', label: '还款中', count: 6 }
  ],
  monthlyCounts: [
    { code: 'APPLYING', label: '申请中', count: 3 },
    { code: 'REPAYING', label: '还款中', count: 5 }
  ],
  dailyTrend: [
    { date: '2026-12-25', count: 3 },
    { date: '2026-12-26', count: 5 }
  ],
  pendingLoanCount: 7
};

const riskDecisionDashboard = {
  resultCounts: [
    { code: 'PASS', label: '通过', count: 8 },
    { code: 'REJECT', label: '拒绝', count: 2 },
    { code: 'MANUAL', label: '人工复审', count: 1 },
    { code: 'SUPPLEMENT', label: '补件', count: 0 }
  ],
  monthlyCounts: [
    { code: 'PASS', label: '通过', count: 8 },
    { code: 'REJECT', label: '拒绝', count: 2 }
  ],
  dailyTrend: [
    { date: '2026-12-25', count: 4 },
    { date: '2026-12-26', count: 6 }
  ]
};

const mallOrderDashboard = {
  statusCounts: [
    { code: 'PENDING_CREDIT', label: '待授信', count: 1 },
    { code: 'REPAYING', label: '还款中', count: 2 }
  ],
  monthlyCounts: [
    { code: 'PENDING_CREDIT', label: '待授信', count: 1 },
    { code: 'REPAYING', label: '还款中', count: 2 }
  ],
  dailyTrend: [
    { date: '2026-12-25', count: 1 },
    { date: '2026-12-26', count: 2 }
  ],
  pendingCount: 2
};

const setupDashboardMocks = async (page: Page, profile: PermissionProfile) => {
  await page.addInitScript(() => {
    localStorage.setItem('Admin-Token', JSON.stringify('mock-token'));
  });
  await page.route('**/dev-api/**', async (route: Route) => {
    const path = new URL(route.request().url()).pathname.replace(/^\/dev-api/, '');
    if (path === '/system/user/getInfo') {
      return route.fulfill(
        ok({
          user: {
            userId: 1001,
            userName: 'mock-user',
            nickName: profile.nickName,
            avatarUrl: '',
            deptId: 100
          },
          roles: profile.roles,
          permissions: profile.permissions
        })
      );
    }
    if (path === '/system/menu/getRouters') {
      return route.fulfill(ok(profile.routers));
    }
    if (path === '/resource/message/box') {
      return route.fulfill(ok(messageBox));
    }
    if (path === '/workflow/task/pageByTaskWait') {
      return route.fulfill(ok({ total: 5, rows: [] }));
    }
    if (path === '/credit/admin/dashboard/loan') {
      return route.fulfill(ok(creditLoanDashboard));
    }
    if (path === '/credit/admin/dashboard/intake') {
      return route.fulfill(ok({ pendingCount: 4 }));
    }
    if (path === '/credit/admin/dashboard/grant') {
      return route.fulfill(ok({ pendingCount: 6 }));
    }
    if (path === '/credit/admin/dashboard/collection') {
      return route.fulfill(ok({ pendingCount: 8 }));
    }
    if (path === '/risk/dashboard/decision') {
      return route.fulfill(profile.failRiskDecision ? fail() : ok(riskDecisionDashboard));
    }
    if (path === '/risk/dashboard/review') {
      return route.fulfill(ok({ pendingCount: 3 }));
    }
    if (path === '/risk/dashboard/alert') {
      return route.fulfill(ok({ pendingCount: 9 }));
    }
    if (path === '/mall/dashboard/order') {
      return route.fulfill(ok(mallOrderDashboard));
    }
    if (path.startsWith('/system/dict/') || path.startsWith('/system/config/')) {
      return route.fulfill(ok([]));
    }
    return route.fulfill(ok({ rows: [], total: 0 }));
  });
};

test('全权限管理员首页展示六个区块、快捷菜单与待办数量并可跳转', async ({ page }) => {
  await setupDashboardMocks(page, profiles.admin);
  await page.goto('/index');

  await expect(page.locator('.hero__title')).toContainText('系统管理员');
  await expect(page.locator('.hero-stat__value').nth(0)).toHaveText('3');
  await expect(page.locator('.hero-stat__value').nth(1)).toHaveText('5');

  for (const title of ['快捷菜单', '业务状态', '待办工单', '月度业务构成', '每日业务趋势']) {
    await expect(page.getByText(title, { exact: true }).first()).toBeVisible();
  }
  await expect(page.locator('.quick-menu__item')).toHaveCount(10);
  await expect(page.locator('.todo-tile')).toHaveCount(7);
  await expect(page.getByText('进件待处理')).toBeVisible();
  await expect(page.getByText('商城待处理订单')).toBeVisible();
  await expect(page.locator('.status-panel')).toHaveCount(2);
  await expect(page.locator('.dashboard-echart canvas').first()).toBeVisible();

  await page.getByText('进件待处理').click();
  await expect(page).toHaveURL(/\/credit\/intake$/);
});

test('信贷风控角色只展示有权限的区块与快捷入口', async ({ page }) => {
  await setupDashboardMocks(page, profiles.creditRisk);
  await page.goto('/index');

  await expect(page.locator('.hero__title')).toContainText('信贷风控专员');
  await expect(page.locator('.quick-menu__item')).toHaveCount(5);
  await expect(page.getByText('催收管理')).toHaveCount(0);
  await expect(page.getByText('订单', { exact: true })).toHaveCount(0);

  await expect(page.locator('.todo-tile')).toHaveCount(3);
  await expect(page.getByText('进件待处理')).toBeVisible();
  await expect(page.getByText('用信放款待处理')).toBeVisible();
  await expect(page.getByText('人工复审待处理')).toBeVisible();
  await expect(page.getByText('商城待处理订单')).toHaveCount(0);
  await expect(page.getByText('风险预警待处理')).toHaveCount(0);

  await expect(page.locator('.status-panel')).toHaveCount(2);
  await expect(page.getByText('月度业务构成')).toBeVisible();
  await expect(page.getByText('每日业务趋势')).toBeVisible();
});

test('无业务权限用户仅展示问候与空快捷菜单提示', async ({ page }) => {
  await setupDashboardMocks(page, profiles.noBusiness);
  await page.goto('/index');

  await expect(page.locator('.hero__title')).toContainText('普通用户');
  await expect(page.locator('.hero-stat__value').nth(0)).toHaveText('3');
  await expect(page.locator('.hero-stat')).toHaveCount(1);
  await expect(page.getByText('暂无可访问的业务入口')).toBeVisible();

  for (const title of ['业务状态', '待办工单', '月度业务构成', '每日业务趋势']) {
    await expect(page.getByText(title, { exact: true })).toHaveCount(0);
  }
});

test('快捷菜单配置保存后刷新保持并按当前用户过滤失效入口', async ({ page }) => {
  await setupDashboardMocks(page, profiles.admin);
  await page.goto('/index');
  await expect(page.locator('.quick-menu__item')).toHaveCount(10);
  await expect(page.locator('.quick-menu').getByText('进件运营')).toBeVisible();

  await page.getByRole('button', { name: '配置' }).click();
  const dialog = page.locator('.el-dialog').filter({ hasText: '配置快捷菜单' });
  await expect(dialog).toBeVisible();
  await dialog.getByText('进件运营', { exact: true }).locator('..').getByRole('button', { name: '移除' }).click();
  await dialog.getByRole('button', { name: '保存' }).click();

  await expect(page.locator('.quick-menu__item')).toHaveCount(9);
  await expect(page.locator('.quick-menu').getByText('进件运营')).toHaveCount(0);

  await page.evaluate(() => {
    const key = 'folypay:admin:dashboard:quick-menu:1001';
    const saved = JSON.parse(localStorage.getItem(key) || '[]');
    saved.push('/removed/page');
    localStorage.setItem(key, JSON.stringify(saved));
  });
  await page.reload();
  await expect(page.locator('.quick-menu__item')).toHaveCount(9);
  await expect(page.locator('.quick-menu').getByText('进件运营')).toHaveCount(0);
});

test('单个统计接口失败时仅该区块降级并支持重试', async ({ page }) => {
  await setupDashboardMocks(page, { ...profiles.admin, failRiskDecision: true });
  await page.goto('/index');

  await expect(page.getByText('风险决策加载失败')).toBeVisible();
  await expect(page.getByText('重试').first()).toBeVisible();
  await expect(page.locator('.status-bars__item')).toHaveCount(3);
  await expect(page.locator('.todo-tile')).toHaveCount(7);
  await expect(page.getByText('每日业务趋势')).toBeVisible();
});
