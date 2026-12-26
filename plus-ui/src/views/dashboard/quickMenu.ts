import {
  BUSINESS_ROUTE_PREFIXES,
  DEFAULT_QUICK_MENU_PATHS,
  MAX_QUICK_MENU_ITEMS,
  resolveModuleKey
} from './config';

export interface RouteLike {
  path?: string;
  hidden?: boolean;
  meta?: { title?: string; icon?: string; link?: string } | null;
  children?: RouteLike[];
}

export interface QuickMenuRoute {
  path: string;
  title: string;
  icon?: string;
  moduleKey: string;
}

export interface QuickMenuStorage {
  getJSON(key: string): unknown;
  setJSON(key: string, value: unknown): void;
}

export const quickMenuStorageKey = (userId: string | number): string => {
  return `folypay:admin:dashboard:quick-menu:${userId}`;
};

const isExternalPath = (path: string): boolean => /^https?:\/\//i.test(path) || path.startsWith('//');

const normalizePath = (path: string): string => {
  const withLeading = path.startsWith('/') ? path : `/${path}`;
  return withLeading.replace(/\/+/g, '/').replace(/\/$/, '') || '/';
};

const joinPath = (base: string, path: string): string => {
  if (!path) {
    return base;
  }
  if (path.startsWith('/') || isExternalPath(path)) {
    return path;
  }
  return `${base.replace(/\/$/, '')}/${path}`;
};

/** 从当前用户可访问的动态菜单路由中提取叶子页面入口。 */
export const collectAccessibleRoutes = (routes: RouteLike[], basePath = ''): QuickMenuRoute[] => {
  const result: QuickMenuRoute[] = [];
  const seen = new Set<string>();
  const visit = (items: RouteLike[], base: string) => {
    (items || []).forEach(item => {
      if (!item || item.hidden) {
        return;
      }
      const rawPath = (item.path || '').trim();
      const path = rawPath.startsWith('/') || isExternalPath(rawPath) ? rawPath : joinPath(base, rawPath);
      const children = item.children || [];
      if (children.length > 0) {
        visit(children, normalizePath(path));
        return;
      }
      const title = item.meta?.title?.trim();
      if (!title || !rawPath || isExternalPath(path) || item.meta?.link) {
        return;
      }
      const normalized = normalizePath(path);
      if (normalized === '/' || normalized === '/index' || seen.has(normalized)) {
        return;
      }
      seen.add(normalized);
      result.push({ path: normalized, title, icon: item.meta?.icon, moduleKey: resolveModuleKey(normalized) });
    });
  };
  visit(routes, basePath);
  return result;
};

/**
 * 已保存配置时严格按配置过滤（失效/无权限入口剔除，不自动补默认）；
 * 未保存配置时按默认偏好与业务模块生成最多 10 个入口。
 */
export const buildQuickMenuItems = (
  accessible: QuickMenuRoute[],
  configuredPaths?: string[] | null
): QuickMenuRoute[] => {
  const byPath = new Map(accessible.map(route => [route.path, route]));
  if (Array.isArray(configuredPaths)) {
    const seen = new Set<string>();
    const items: QuickMenuRoute[] = [];
    for (const path of configuredPaths) {
      if (seen.has(path) || items.length >= MAX_QUICK_MENU_ITEMS) {
        continue;
      }
      const route = byPath.get(path);
      if (!route) {
        continue;
      }
      seen.add(path);
      items.push(route);
    }
    return items;
  }
  const seen = new Set<string>();
  const items: QuickMenuRoute[] = [];
  const add = (route?: QuickMenuRoute) => {
    if (!route || seen.has(route.path) || items.length >= MAX_QUICK_MENU_ITEMS) {
      return;
    }
    seen.add(route.path);
    items.push(route);
  };
  DEFAULT_QUICK_MENU_PATHS.forEach(path => add(byPath.get(path)));
  accessible
    .filter(route => BUSINESS_ROUTE_PREFIXES.some(prefix => route.path === prefix || route.path.startsWith(`${prefix}/`)))
    .forEach(add);
  accessible.forEach(add);
  return items;
};

export const loadQuickMenuPaths = (
  storage: QuickMenuStorage,
  userId?: string | number
): string[] | null => {
  if (userId === undefined || userId === null || userId === '') {
    return null;
  }
  try {
    const parsed = storage.getJSON(quickMenuStorageKey(userId));
    if (!Array.isArray(parsed)) {
      return null;
    }
    return parsed.filter((item): item is string => typeof item === 'string');
  } catch {
    return null;
  }
};

export const saveQuickMenuPaths = (
  storage: QuickMenuStorage,
  userId: string | number,
  paths: string[]
): string[] => {
  if (userId === undefined || userId === null || userId === '') {
    return [];
  }
  const normalized: string[] = [];
  paths.forEach(path => {
    if (typeof path === 'string' && path.trim() && !normalized.includes(path) && normalized.length < MAX_QUICK_MENU_ITEMS) {
      normalized.push(path);
    }
  });
  storage.setJSON(quickMenuStorageKey(userId), normalized);
  return normalized;
};
