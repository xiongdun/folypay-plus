import { readFileSync } from 'node:fs';
import { fileURLToPath } from 'node:url';
import { compileScript, compileTemplate, parse } from '@vue/compiler-sfc';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { createPinia, setActivePinia } from 'pinia';
import { MemoryStorage } from '@/store/__tests__/testUtils';
import { useShopStore } from '@/shop/store/shop';
import { parsePurchaseEntry } from '@/shop/purchase/entry';
import type { AppStore } from '@/shop/api/types';
import en from '@/shop/i18n/en';
import es from '@/shop/i18n/es';
import zh from '@/shop/i18n/zh';

const read = (relativePath: string) => readFileSync(fileURLToPath(new URL(relativePath, import.meta.url)), 'utf8');

function storeOf(storeId: string): AppStore {
  return { storeId, name: `Store ${storeId}` } as AppStore;
}

describe('商城门店选择状态', () => {
  beforeEach(() => {
    vi.stubGlobal('localStorage', new MemoryStorage());
    vi.stubGlobal('sessionStorage', new MemoryStorage());
    setActivePinia(createPinia());
  });

  it('当前目标门店优先级为已选门店、账号常用门店、最近门店', () => {
    const shop = useShopStore();
    expect(shop.currentStoreId).toBeNull();

    shop.setNearestStore(storeOf('N1'));
    expect(shop.currentStoreId).toBe('N1');

    shop.defaultStoreId = 'D1';
    expect(shop.currentStoreId).toBe('D1');

    shop.setSelectedStore(storeOf('S1'));
    expect(shop.currentStoreId).toBe('S1');

    shop.setSelectedStore(null);
    expect(shop.currentStoreId).toBe('D1');

    shop.defaultStoreId = null;
    expect(shop.currentStoreId).toBe('N1');

    shop.setNearestStore(null);
    expect(shop.currentStoreId).toBeNull();
  });

  it('只接受合法的到店入口参数', () => {
    expect(parsePurchaseEntry('APPOINTMENT_VISIT')).toBe('APPOINTMENT_VISIT');
    expect(parsePurchaseEntry('BUY_IN_STORE')).toBe('BUY_IN_STORE');
    expect(parsePurchaseEntry('OTHER')).toBeNull();
    expect(parsePurchaseEntry(['BUY_IN_STORE'])).toBeNull();
    expect(parsePurchaseEntry(undefined)).toBeNull();
  });

  it('三语均包含门店选择文案', () => {
    for (const messages of [zh, en, es]) {
      expect(messages.store.select.length).toBeGreaterThan(0);
      expect(messages.store.selected.length).toBeGreaterThan(0);
      expect(messages.store.selectedMsg).toContain('{name}');
    }
  });
});

describe('门店选择与到店入口续接', () => {
  it('门店页提供设为目标门店操作并同步账号偏好与回跳', () => {
    const source = read('../views/stores.vue');
    expect(source).toContain("t('shop.store.select')");
    expect(source).toContain("t('shop.store.selected')");
    expect(source).toContain('@click="selectStore(store)"');
    expect(source).toContain('@click="selectStore(nearest)"');
    expect(source).toContain('shop.setSelectedStore(store)');
    expect(source).toContain('shop.selectedStore?.storeId ?? shop.defaultStoreId');
    expect(source).toContain('saveMyPreference({ defaultStoreId: store.storeId })');
    expect(source).toContain('parsePurchaseEntry(route.query.entry)');
    expect(source).toContain('safeShopRedirect(route.query.redirect');
  });

  it('商品页解析统一目标门店并携带入口回跳', () => {
    const source = read('../views/goods.vue');
    expect(source).toContain('const storeId = shop.currentStoreId');
    expect(source).not.toContain('shop.defaultStoreId ?? shop.nearestStore');
    expect(source).toContain('redirect: encodeURIComponent(route.path), entry: entryType');
    expect(source).toContain("name: 'ShopStores', query: { redirect: route.path, entry: entryType }");
    expect(source).toContain('router.replace({ path: route.path, query: {} })');
    expect(source).toContain('parsePurchaseEntry(route.query.entry)');
  });

  it('商品页立即购买复用销售流程入口且不回退旧直接下单', () => {
    const source = read('../views/goods.vue');
    expect(source).toContain('@click="handleBuy"');
    expect(source).toContain("const handleBuy = () => startPurchase('BUY_IN_STORE')");
    expect(source).not.toContain("name: 'ShopCheckout'");
    expect(source).not.toContain('createOrder(');
    expect(source).toContain("t('shop.purchase.startFailed')");
    expect(source).not.toContain('router.push({ name: \'ShopCheckout\'');
  });

  it('登录后保留合法到店入口参数', () => {
    const source = read('../views/login.vue');
    expect(source).toContain('parsePurchaseEntry(route.query.entry)');
    expect(source).toContain('entry ? { path: target, query: { entry } } : target');
  });

  it('下单页、首页与个人中心共用目标门店状态', () => {
    const checkout = read('../views/checkout.vue');
    expect(checkout).toContain('const preferred = shop.currentStoreId');
    const home = read('../views/home.vue');
    expect(home).toContain('shop.selectedStore ?? shop.nearestStore');
    const account = read('../views/account.vue');
    expect(account).toContain('shop.setSelectedStore(null)');
  });

  it.each(['../views/stores.vue', '../views/goods.vue', '../views/login.vue', '../views/checkout.vue', '../views/home.vue', '../views/account.vue'])(
    '%s 的 script setup TypeScript 和模板可编译',
    relativePath => {
      const filename = fileURLToPath(new URL(relativePath, import.meta.url));
      const source = read(relativePath);
      const { descriptor, errors } = parse(source, { filename });
      expect(errors).toEqual([]);
      const id = `store-selection-${relativePath.replace(/[^a-zA-Z0-9]/g, '-')}`;
      expect(() => compileScript(descriptor, { id })).not.toThrow();
      if (descriptor.template) expect(compileTemplate({ source: descriptor.template.content, filename, id }).errors).toEqual([]);
    }
  );
});
