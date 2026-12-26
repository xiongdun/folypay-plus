import { readdirSync, readFileSync, statSync } from 'node:fs';
import { join } from 'node:path';
import { fileURLToPath } from 'node:url';
import { compileScript, compileTemplate, parse } from '@vue/compiler-sfc';
import { describe, expect, it } from 'vitest';
import {
  buildBarOption,
  buildDonutOption,
  colorForIndex,
  defaultTrendRange,
  isTrendDateDisabled,
  normalizeTrendRange,
  percentLabel,
  readChartPalette,
  summaryCenter
} from '../chart';
import {
  CHART_METRICS,
  DASHBOARD_BLOCKS,
  DEFAULT_QUICK_MENU_PATHS,
  MAX_QUICK_MENU_ITEMS,
  STATUS_PANELS,
  TODO_TILES
} from '../config';
import { buildGreeting, greetingForHour } from '../greeting';
import { filterByPermission, hasAnyPermission, hasPermission, isSuperAdmin } from '../permissions';
import {
  buildQuickMenuItems,
  collectAccessibleRoutes,
  loadQuickMenuPaths,
  quickMenuStorageKey,
  saveQuickMenuPaths,
  type QuickMenuStorage,
  type RouteLike
} from '../quickMenu';

const viewRoot = fileURLToPath(new URL('../..', import.meta.url));

function collectVueFiles(directory: string): string[] {
  return readdirSync(directory).flatMap(name => {
    if (name === '__tests__') return [];
    const path = join(directory, name);
    return statSync(path).isDirectory() ? collectVueFiles(path) : path.endsWith('.vue') ? [path] : [];
  });
}

const vueFiles = [...collectVueFiles(join(viewRoot, 'dashboard')), join(viewRoot, 'index.vue')];

function memoryStorage(): QuickMenuStorage & { data: Map<string, unknown> } {
  const data = new Map<string, unknown>();
  return {
    data,
    getJSON: (key: string) => (data.has(key) ? JSON.parse(JSON.stringify(data.get(key))) : null),
    setJSON: (key: string, value: unknown) => {
      data.set(key, JSON.parse(JSON.stringify(value)));
    }
  };
}

describe('首页权限裁剪', () => {
  const ctx = { permissions: ['credit:loan:apply:list', 'risk:review:list'], roles: [] };

  it('任意权限命中即可展示区块与待办', () => {
    expect(hasPermission(ctx, 'credit:loan:apply:list')).toBe(true);
    expect(hasPermission(ctx, 'mall:order:list')).toBe(false);
    expect(hasAnyPermission(ctx, ['credit:loan:apply:list', 'risk:decision:list'])).toBe(true);
    expect(hasAnyPermission(ctx, ['risk:decision:list', 'mall:order:list'])).toBe(false);
    expect(hasAnyPermission(ctx, [])).toBe(true);
  });

  it('超管通过 *:*:* 或 admin 角色放行', () => {
    expect(isSuperAdmin({ permissions: ['*:*:*'], roles: [] })).toBe(true);
    expect(isSuperAdmin({ permissions: [], roles: ['admin'] })).toBe(true);
    expect(hasPermission({ permissions: ['*:*:*'], roles: [] }, 'mall:order:list')).toBe(true);
    expect(hasPermission({ permissions: [], roles: ['admin'] }, 'mall:order:list')).toBe(true);
  });

  it('区块、待办与图表指标按权限过滤且无业务权限时只剩问候与快捷菜单', () => {
    const none = { permissions: [], roles: ['common'] };
    const visibleBlocks = DASHBOARD_BLOCKS.filter(block => hasAnyPermission(none, block.permissions)).map(
      block => block.key
    );
    expect(visibleBlocks).toEqual(['greeting', 'quickMenu']);

    expect(filterByPermission(TODO_TILES, ctx).map(tile => tile.key)).toEqual(['creditLoan', 'riskReview']);
    expect(filterByPermission(STATUS_PANELS, ctx).map(panel => panel.key)).toEqual(['creditLoan']);
    expect(filterByPermission(CHART_METRICS, ctx).map(metric => metric.key)).toEqual(['credit-loan']);
  });

  it('全权限角色看到全部业务区块与指标', () => {
    const all = { permissions: ['*:*:*'], roles: [] };
    expect(DASHBOARD_BLOCKS.filter(block => hasAnyPermission(all, block.permissions))).toHaveLength(6);
    expect(filterByPermission(TODO_TILES, all)).toHaveLength(TODO_TILES.length);
    expect(filterByPermission(CHART_METRICS, all)).toHaveLength(CHART_METRICS.length);
  });
});

describe('问候语与快捷菜单', () => {
  it('问候语按本地时间段切换并显示昵称', () => {
    expect(greetingForHour(3)).toBe('凌晨好');
    expect(greetingForHour(9)).toBe('上午好');
    expect(greetingForHour(12)).toBe('中午好');
    expect(greetingForHour(16)).toBe('下午好');
    expect(greetingForHour(21)).toBe('晚上好');
    expect(buildGreeting(new Date(2026, 11, 26, 15, 0), '风控专员')).toBe('下午好，风控专员！');
    expect(buildGreeting(new Date(2026, 11, 26, 15, 0), '  ')).toContain('欢迎回来');
  });

  it('从可访问菜单路由提取内部叶子入口，跳过隐藏、外链、首页与重复项', () => {
    const routes: RouteLike[] = [
      { path: '/index', meta: { title: '首页' }, hidden: false },
      { path: '/credit', meta: { title: '信贷运营' }, children: [
        { path: 'intake', meta: { title: '进件运营', icon: 'documentation' } },
        { path: 'hidden', meta: { title: '隐藏页' }, hidden: true },
        { path: 'grant', meta: { title: '授信运营' } },
        { path: 'grant', meta: { title: '授信运营重复' } }
      ] },
      { path: '/task', meta: { title: '我的任务' }, children: [
        { path: 'taskWaiting', meta: { title: '我的待办' } }
      ] },
      { path: 'https://example.com', meta: { title: '外链' } },
      { path: '/plain', meta: { title: '无图标页' } }
    ];
    const accessible = collectAccessibleRoutes(routes);
    expect(accessible.map(route => route.path)).toEqual([
      '/credit/intake',
      '/credit/grant',
      '/task/taskWaiting',
      '/plain'
    ]);
    expect(accessible[0]).toMatchObject({ title: '进件运营', icon: 'documentation', moduleKey: 'credit' });
    expect(accessible[2].moduleKey).toBe('workflow');
  });

  it('默认快捷菜单按偏好与业务模块排序并最多 10 项', () => {
    const accessible = buildQuickMenuItems(
      collectAccessibleRoutes([
        { path: '/credit', children: [
          { path: 'intake', meta: { title: '进件运营' } },
          { path: 'grant', meta: { title: '授信运营' } },
          { path: 'loan', meta: { title: '用信管理' } }
        ] },
        { path: '/risk', children: [
          { path: 'review', meta: { title: '人工复审' } },
          { path: 'decision', meta: { title: '风险决策' } }
        ] },
        { path: '/system', children: [
          { path: 'user', meta: { title: '用户管理' } },
          { path: 'role', meta: { title: '角色管理' } },
          { path: 'menu', meta: { title: '菜单管理' } },
          { path: 'dept', meta: { title: '部门管理' } },
          { path: 'post', meta: { title: '岗位管理' } },
          { path: 'dict', meta: { title: '字典管理' } }
        ] }
      ]),
      null
    );
    expect(accessible.length).toBeLessThanOrEqual(MAX_QUICK_MENU_ITEMS);
    expect(accessible.slice(0, 5).map(item => item.path)).toEqual([
      '/credit/intake',
      '/credit/grant',
      '/credit/loan',
      '/risk/review',
      '/risk/decision'
    ]);
    expect(DEFAULT_QUICK_MENU_PATHS).toContain('/task/taskWaiting');
  });

  it('已保存配置严格按顺序过滤失效与无权限入口，不自动补默认项', () => {
    const accessible = collectAccessibleRoutes([
      { path: '/credit', children: [
        { path: 'intake', meta: { title: '进件运营' } },
        { path: 'loan', meta: { title: '用信管理' } }
      ] }
    ]);
    const items = buildQuickMenuItems(accessible, [
      '/risk/review',
      '/credit/loan',
      '/credit/loan',
      '/credit/intake',
      '/removed/page'
    ]);
    expect(items.map(item => item.path)).toEqual(['/credit/loan', '/credit/intake']);
    expect(buildQuickMenuItems(accessible, [])).toEqual([]);
  });

  it('快捷菜单配置按用户隔离持久化并容错异常数据', () => {
    const storage = memoryStorage();
    expect(loadQuickMenuPaths(storage, 1001)).toBeNull();
    saveQuickMenuPaths(storage, 1001, ['/credit/intake', '/credit/loan', '/credit/intake']);
    saveQuickMenuPaths(storage, 1002, ['/risk/review']);
    expect(loadQuickMenuPaths(storage, 1001)).toEqual(['/credit/intake', '/credit/loan']);
    expect(loadQuickMenuPaths(storage, 1002)).toEqual(['/risk/review']);
    expect(storage.data.has(quickMenuStorageKey(1001))).toBe(true);
    expect(loadQuickMenuPaths(storage, '')).toBeNull();

    storage.data.set(quickMenuStorageKey(1003), '{broken');
    expect(() => loadQuickMenuPaths(storage, 1003)).not.toThrow();
    expect(loadQuickMenuPaths(storage, 1003)).toBeNull();

    const tooMany = Array.from({ length: 14 }, (_, index) => `/p/${index}`);
    expect(saveQuickMenuPaths(storage, 1004, tooMany)).toHaveLength(MAX_QUICK_MENU_ITEMS);
  });
});

describe('图表日期边界与配置', () => {
  it('默认近 14 天，空值与非法格式回退默认区间', () => {
    const today = new Date(2026, 11, 26, 10, 0);
    expect(defaultTrendRange(today)).toEqual({ beginDate: '2026-12-13', endDate: '2026-12-26' });
    expect(normalizeTrendRange(undefined, undefined, today)).toMatchObject({
      beginDate: '2026-12-13',
      endDate: '2026-12-26',
      adjusted: false
    });
    const invalid = normalizeTrendRange('2026/12/01', '2026-12-10', today);
    expect(invalid.adjusted).toBe(true);
    expect(invalid.beginDate).toBe('2026-12-13');
    expect(invalid.message).toBeTruthy();
  });

  it('倒序自动交换，31 天内允许，超过 31 天保留结束日期自动截断并提示', () => {
    const reversed = normalizeTrendRange('2026-12-10', '2026-12-01');
    expect(reversed).toMatchObject({ beginDate: '2026-12-01', endDate: '2026-12-10', adjusted: true });
    const max = normalizeTrendRange('2026-12-01', '2026-12-31');
    expect(max.adjusted).toBe(false);
    expect(max.beginDate).toBe('2026-12-01');
    const overflow = normalizeTrendRange('2026-12-01', '2027-01-01');
    expect(overflow.adjusted).toBe(true);
    expect(overflow.endDate).toBe('2027-01-01');
    expect(overflow.beginDate).toBe('2026-12-02');
    expect(overflow.message).toContain('31');
  });

  it('日期选择器禁用超过 31 天或倒序的日期', () => {
    expect(isTrendDateDisabled(new Date(2026, 10, 10), '2026-12-10', '2026-12-20', 'begin')).toBe(true);
    expect(isTrendDateDisabled(new Date(2026, 11, 1), '2026-12-10', '2026-12-20', 'begin')).toBe(false);
    expect(isTrendDateDisabled(new Date(2026, 11, 1), '2026-12-01', '2026-12-31', 'begin')).toBe(false);
    expect(isTrendDateDisabled(new Date(2027, 0, 2), '2026-12-01', '2027-01-01', 'begin')).toBe(true);
    expect(isTrendDateDisabled(new Date(2026, 11, 21), '2026-12-10', '2026-12-20', 'end')).toBe(false);
    expect(isTrendDateDisabled(new Date(2027, 0, 15), '2026-12-10', '2026-12-20', 'end')).toBe(true);
    expect(isTrendDateDisabled(new Date(2026, 11, 9), '2026-12-10', '2026-12-20', 'end')).toBe(true);
    expect(isTrendDateDisabled(new Date(2026, 11, 10), '2026-12-10', '2026-12-20', 'end')).toBe(false);
  });

  it('环形图与柱状图数据转换、百分比和空数据汇总', () => {
    expect(percentLabel(1, 3)).toBe('33%');
    expect(percentLabel(0, 3)).toBe('0%');
    expect(percentLabel(1, 1000)).toBe('<1%');
    expect(percentLabel(1, 0)).toBe('0%');
    const data = [
      { code: 'PASS', label: '通过', count: 8, color: colorForIndex(0) },
      { code: 'REJECT', label: '拒绝', count: 2, color: colorForIndex(1) }
    ];
    expect(summaryCenter(data)).toEqual({ value: '80%', label: '通过' });
    expect(summaryCenter([])).toEqual({ value: '0%', label: '暂无数据' });

    const palette = readChartPalette();
    const donut = buildDonutOption(data, palette) as any;
    expect(donut.series[0].data).toEqual([
      { name: '通过', value: 8 },
      { name: '拒绝', value: 2 }
    ]);
    expect(donut.color).toEqual([data[0].color, data[1].color]);

    const bar = buildBarOption(
      [
        { date: '2026-12-25', count: 3 },
        { date: '2026-12-26', count: 5 }
      ],
      palette
    ) as any;
    expect(bar.xAxis.data).toEqual(['12-25', '12-26']);
    expect(bar.series[0].data).toEqual([3, 5]);
  });
});

describe('首页组件 SFC 与结构约束', () => {
  it.each(vueFiles)('%s script setup 与模板可编译', filename => {
    const source = readFileSync(filename, 'utf8');
    const { descriptor, errors } = parse(source, { filename });
    expect(errors).toEqual([]);
    expect(descriptor.scriptSetup?.lang).toBe('ts');
    const id = `dashboard-${filename.replace(/[^a-zA-Z0-9]/g, '-')}`;
    expect(() => compileScript(descriptor, { id })).not.toThrow();
    if (descriptor.template) {
      expect(compileTemplate({ source: descriptor.template.content, filename, id }).errors).toEqual([]);
    }
  });

  it('首页壳仅包含六个区块并替换旧宣传页', () => {
    const home = readFileSync(join(viewRoot, 'index.vue'), 'utf8');
    for (const component of [
      'DashboardHero',
      'QuickMenuCard',
      'BusinessStatusPanel',
      'TodoTileGrid',
      'MonthlyCompositionCard',
      'DailyTrendCard'
    ]) {
      expect(home).toContain(component);
    }
    expect(home).not.toContain('项目矩阵');
    expect(home).not.toContain('RuoYi-Vue-Plus');
    expect(home).not.toContain('能力地图');
  });

  it('首页组件独立管理加载/失败/重试，并对用户输入日期再次校正', () => {
    const status = readFileSync(join(viewRoot, 'dashboard/components/BusinessStatusPanel.vue'), 'utf8');
    const todo = readFileSync(join(viewRoot, 'dashboard/components/TodoTileGrid.vue'), 'utf8');
    const hero = readFileSync(join(viewRoot, 'dashboard/components/DashboardHero.vue'), 'utf8');
    const daily = readFileSync(join(viewRoot, 'dashboard/components/DailyTrendCard.vue'), 'utf8');
    const monthly = readFileSync(join(viewRoot, 'dashboard/components/MonthlyCompositionCard.vue'), 'utf8');
    const state = readFileSync(join(viewRoot, 'dashboard/components/DashboardState.vue'), 'utf8');
    expect(state).toContain('重试');
    for (const source of [status, monthly, daily]) {
      expect(source).toContain('DashboardState');
    }
    for (const source of [todo, hero]) {
      expect(source).toContain('重试');
    }
    expect(status).toContain('DashboardState');
    expect(daily).toContain('normalizeTrendRange');
    expect(daily).toContain('isTrendDateDisabled');
    expect(todo).toContain('pendingLoaders');
    expect(hero).toContain('initMessageBox');
    expect(hero).toContain('pageByTaskWait');
    expect(hero).toContain('消息盒子');
  });
});
