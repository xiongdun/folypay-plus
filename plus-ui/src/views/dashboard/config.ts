/** 首页区块、待办卡与图表指标的权限声明清单。 */
export interface PermissionScopedConfig {
  permissions: string[];
}

export type DashboardBlockKey = 'greeting' | 'quickMenu' | 'status' | 'todo' | 'monthly' | 'daily';

export interface DashboardBlockConfig extends PermissionScopedConfig {
  key: DashboardBlockKey;
  title: string;
}

export const DASHBOARD_BLOCKS: DashboardBlockConfig[] = [
  { key: 'greeting', title: '问候与待办', permissions: [] },
  { key: 'quickMenu', title: '快捷菜单', permissions: [] },
  {
    key: 'status',
    title: '业务状态',
    permissions: ['credit:loan:apply:list', 'risk:decision:list']
  },
  {
    key: 'todo',
    title: '待办工单',
    permissions: [
      'credit:intake:list',
      'credit:grant:apply:list',
      'credit:loan:apply:list',
      'credit:collection:list',
      'risk:review:list',
      'risk:alert:list',
      'mall:order:list'
    ]
  },
  {
    key: 'monthly',
    title: '月度业务构成',
    permissions: ['credit:loan:apply:list', 'risk:decision:list', 'mall:order:list']
  },
  {
    key: 'daily',
    title: '每日业务趋势',
    permissions: ['credit:loan:apply:list', 'risk:decision:list', 'mall:order:list']
  }
];

export type TodoTileKey =
  | 'creditIntake'
  | 'creditGrant'
  | 'creditLoan'
  | 'creditCollection'
  | 'riskReview'
  | 'riskAlert'
  | 'mallOrder';

export interface TodoTileConfig extends PermissionScopedConfig {
  key: TodoTileKey;
  label: string;
  icon: string;
  moduleKey: 'credit' | 'risk' | 'mall';
  route: string;
}

export const TODO_TILES: TodoTileConfig[] = [
  {
    key: 'creditIntake',
    label: '进件待处理',
    icon: 'Document',
    moduleKey: 'credit',
    permissions: ['credit:intake:list'],
    route: '/credit/intake'
  },
  {
    key: 'creditGrant',
    label: '授信待处理',
    icon: 'Checked',
    moduleKey: 'credit',
    permissions: ['credit:grant:apply:list'],
    route: '/credit/grant'
  },
  {
    key: 'creditLoan',
    label: '用信放款待处理',
    icon: 'Wallet',
    moduleKey: 'credit',
    permissions: ['credit:loan:apply:list'],
    route: '/credit/loan'
  },
  {
    key: 'creditCollection',
    label: '催收待办',
    icon: 'Phone',
    moduleKey: 'credit',
    permissions: ['credit:collection:list'],
    route: '/credit/collection'
  },
  {
    key: 'riskReview',
    label: '人工复审待处理',
    icon: 'UserFilled',
    moduleKey: 'risk',
    permissions: ['risk:review:list'],
    route: '/risk/review'
  },
  {
    key: 'riskAlert',
    label: '风险预警待处理',
    icon: 'Bell',
    moduleKey: 'risk',
    permissions: ['risk:alert:list'],
    route: '/risk/alert'
  },
  {
    key: 'mallOrder',
    label: '商城待处理订单',
    icon: 'ShoppingCart',
    moduleKey: 'mall',
    permissions: ['mall:order:list'],
    route: '/mall/order'
  }
];

export type StatusPanelKey = 'creditLoan' | 'riskDecision';

export interface StatusPanelConfig extends PermissionScopedConfig {
  key: StatusPanelKey;
  title: string;
}

export const STATUS_PANELS: StatusPanelConfig[] = [
  { key: 'creditLoan', title: '信贷业务状态', permissions: ['credit:loan:apply:list'] },
  { key: 'riskDecision', title: '风险决策结果', permissions: ['risk:decision:list'] }
];

export type ChartDomain = 'credit' | 'risk' | 'mall';

export interface ChartMetricConfig extends PermissionScopedConfig {
  key: 'credit-loan' | 'risk-decision' | 'mall-order';
  label: string;
  trendLabel: string;
  domain: ChartDomain;
}

export const CHART_METRICS: ChartMetricConfig[] = [
  {
    key: 'credit-loan',
    label: '用信申请',
    trendLabel: '每日用信申请量',
    domain: 'credit',
    permissions: ['credit:loan:apply:list']
  },
  {
    key: 'risk-decision',
    label: '风险决策',
    trendLabel: '每日风险决策量',
    domain: 'risk',
    permissions: ['risk:decision:list']
  },
  {
    key: 'mall-order',
    label: '商城订单',
    trendLabel: '每日订单量',
    domain: 'mall',
    permissions: ['mall:order:list']
  }
];

/** 默认快捷入口优先顺序，仅保留当前用户可访问的入口。 */
export const DEFAULT_QUICK_MENU_PATHS = [
  '/credit/intake',
  '/credit/grant',
  '/credit/loan',
  '/credit/repayment',
  '/credit/collection',
  '/risk/review',
  '/risk/decision',
  '/risk/alert',
  '/mall/order',
  '/task/taskWaiting'
];

export const BUSINESS_ROUTE_PREFIXES = ['/credit', '/risk', '/mall', '/task', '/workflow'];
export const MAX_QUICK_MENU_ITEMS = 10;

/** 快捷菜单模块配色与兜底图标。 */
export interface ModuleVisual {
  color: string;
  softColor: string;
  icon: string;
}

export const MODULE_VISUALS: Record<string, ModuleVisual> = {
  credit: { color: '#2563eb', softColor: 'rgba(37, 99, 235, 0.12)', icon: 'Wallet' },
  risk: { color: '#7c3aed', softColor: 'rgba(124, 58, 237, 0.12)', icon: 'Monitor' },
  mall: { color: '#0d9488', softColor: 'rgba(13, 148, 136, 0.12)', icon: 'ShoppingCart' },
  workflow: { color: '#d97706', softColor: 'rgba(217, 119, 6, 0.12)', icon: 'List' },
  system: { color: '#64748b', softColor: 'rgba(100, 116, 139, 0.12)', icon: 'Setting' }
};

export const resolveModuleKey = (path: string): string => {
  const first = path.split('/').filter(Boolean)[0] || '';
  if (first === 'task' || first === 'workflow') {
    return 'workflow';
  }
  return MODULE_VISUALS[first] ? first : 'system';
};
