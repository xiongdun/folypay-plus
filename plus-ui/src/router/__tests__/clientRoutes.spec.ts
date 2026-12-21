import { describe, expect, it, vi } from 'vitest';

vi.mock('@/shop/layout/ShopLayout.vue', () => ({ default: {} }));

import { shopRoutes } from '@/shop/router';
import { storeRoutes } from '@/store/router';

describe('客户端路由不进入后台侧栏', () => {
  it.each([...shopRoutes, ...storeRoutes].map(route => [route.path, route] as const))('%s 标记 hidden', (_path, route) => {
    expect(route.hidden).toBe(true);
  });
});
