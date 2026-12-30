import { createMemoryHistory, createRouter } from 'vue-router';
import { describe, expect, it, vi } from 'vitest';

vi.mock('@/layout/index.vue', () => ({ default: { name: 'Layout', render: () => null } }));
vi.mock('@/shop/router', () => ({ shopRoutes: [] }));
vi.mock('@/store/router', () => ({ storeRoutes: [] }));
vi.mock('vue-router', async importOriginal => {
  const actual = await importOriginal<typeof import('vue-router')>();
  return { ...actual, createWebHistory: actual.createMemoryHistory };
});

import { dynamicRoutes } from '@/router';

describe('后台隐藏动态路由', () => {
  it('每个父路由都有唯一名称，重复登录注册后子页面仍可匹配', () => {
    const names = dynamicRoutes.map(route => route.name);
    expect(names.every(name => typeof name === 'string' && name.length > 0)).toBe(true);
    expect(new Set(names).size).toBe(names.length);

    const router = createRouter({
      history: createMemoryHistory(),
      routes: [{ path: '/:pathMatch(.*)*', component: { render: () => null } }]
    });
    dynamicRoutes.forEach(route => router.addRoute(route));
    dynamicRoutes.forEach(route => router.addRoute(route));

    for (const path of [
      '/risk/decision/detail/1',
      '/credit/payment',
      '/credit/customer/1',
      '/credit/intake/1',
      '/credit/grant/1',
      '/credit/line/1',
      '/credit/loan/1',
      '/credit/collection/1'
    ]) {
      const resolved = router.resolve(path);
      expect(resolved.matched).toHaveLength(2);
      expect(resolved.matched[1].components?.default).toBeTypeOf('function');
    }
  });
});
