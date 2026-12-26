import { describe, expect, it } from 'vitest';
import { readFileSync } from 'node:fs';

describe('online-offline purchase routing', () => {
  it('requires shop login before opening a purchase process', () => {
    const source = readFileSync(new URL('../router.ts', import.meta.url), 'utf8');
    expect(source).toMatch(/path:\s*'purchase\/:processNo'[\s\S]*?name:\s*'ShopPurchaseProcess'[\s\S]*?meta:\s*\{\s*requiresAuth:\s*true\s*\}/);
  });

  it('redirects legacy checkout links to the goods detail page instead of creating direct orders', () => {
    const source = readFileSync(new URL('../router.ts', import.meta.url), 'utf8');
    expect(source).toMatch(
      /path:\s*'checkout\/:goodsId'[\s\S]*?name:\s*'ShopCheckout'[\s\S]*?redirect:\s*to\s*=>\s*\(\{\s*name:\s*'ShopGoods',\s*params:\s*\{\s*goodsId:\s*to\.params\.goodsId\s*\}\s*\}\)/
    );
    expect(source).not.toContain("import('@/shop/views/checkout.vue')");
  });

  it('requires shop login before resuming versioned credit for a process order', () => {
    const source = readFileSync(new URL('../router.ts', import.meta.url), 'utf8');
    expect(source).toMatch(/path:\s*'purchase\/:processNo\/credit\/:orderNo'[\s\S]*?name:\s*'ShopPurchaseCredit'[\s\S]*?meta:\s*\{\s*requiresAuth:\s*true\s*\}/);
  });
});
