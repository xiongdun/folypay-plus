import { readFileSync } from 'node:fs';
import { fileURLToPath } from 'node:url';
import { compileScript, compileTemplate, parse } from '@vue/compiler-sfc';
import { describe, expect, it } from 'vitest';
import en from '../i18n/en';
import es from '../i18n/es';
import zh from '../i18n/zh';

const read = (relativePath: string) =>
  readFileSync(fileURLToPath(new URL(relativePath, import.meta.url)), 'utf8');

function compileSfc(relativePath: string): string {
  const filename = fileURLToPath(new URL(relativePath, import.meta.url));
  const source = read(relativePath);
  const { descriptor, errors } = parse(source, { filename });
  expect(errors).toEqual([]);
  const id = `shop-account-${relativePath.replace(/[^a-zA-Z0-9]/g, '-')}`;
  expect(() => compileScript(descriptor, { id })).not.toThrow();
  if (descriptor.template) {
    expect(compileTemplate({ source: descriptor.template.content, filename, id }).errors).toEqual([]);
  }
  return source;
}

function lookup(messages: Record<string, unknown>, key: string): unknown {
  return key.split('.').reduce<unknown>((value, segment) => {
    if (!value || typeof value !== 'object') return undefined;
    return (value as Record<string, unknown>)[segment];
  }, messages);
}

describe('商城客户手机号注册、登录、绑定与待认领入口', () => {
  it('注册页要求手机号与短信验证码，成功后回显手机号到登录页', () => {
    const register = compileSfc('../views/register.vue');
    for (const token of [
      'form.phoneNumber',
      'form.smsCode',
      'handleSendCode',
      'sendSmsCode',
      'isValidShopPhone',
      'SHOP_PHONE_PATTERN',
      'smsSending',
      'countdown',
      'shopRegister({',
      'phoneNumber,',
      'smsCode: form.smsCode.trim()',
      "path: SHOP_LOGIN_PATH, query: { username: phoneNumber }"
    ]) {
      expect(register).toContain(token);
    }
    expect(register).not.toContain("username: form.username");
  });

  it('登录页密码登录提交账号或手机号，短信登录提交手机号与验证码并保留安全回跳', () => {
    const login = compileSfc('../views/login.vue');
    for (const token of [
      "t('shop.auth.accountPlaceholder')",
      "mode.value === 'password'",
      'username: form.username.trim()',
      'grantType: \'sms\', phoneNumber: form.phoneNumber.trim(), smsCode: form.smsCode',
      'isValidShopPhone',
      'smsSending',
      'safeShopRedirect(route.query.redirect'
    ]) {
      expect(login).toContain(token);
    }
  });

  it('个人中心展示绑定状态并支持短信验证码绑定或换绑', () => {
    const account = compileSfc('../views/account.vue');
    for (const token of [
      'phoneBinding',
      'getMyPhoneBinding',
      'bindMyPhone',
      'sendSmsCode',
      'openPhoneDialog',
      'submitPhone',
      'phoneSaving',
      'smsSending',
      'countdown',
      'phoneBoundSuccess',
      ':loading="phoneSaving"',
      ':disabled="countdown > 0"'
    ]) {
      expect(account).toContain(token);
    }
  });

  it('我的订单展示匹配的待认领订单并显式幂等认领，加载失败不隐藏普通订单', () => {
    const orders = compileSfc('../views/orders.vue');
    for (const token of [
      'pendingClaims',
      'pendingClaimsFailed',
      'claimingOrderNo',
      'purchaseApi.getPendingAssistedOrders()',
      'purchaseApi.claimAssistedOrder',
      'claimRequestId',
      'assisted-claim:',
      "localStorage.setItem(key, requestId)",
      "localStorage.removeItem(key)",
      'if (claimingOrderNo.value) return;',
      ':disabled="!!claimingOrderNo"',
      '@click="claimOrder(claim)"',
      'result.nextPath',
      'safeShopPath',
      "path.startsWith('/shop/')",
      "@click=\"loadPendingClaims\"",
      "t('shop.order.claimPending')",
      "t('shop.order.claimNotFound')",
      "t('shop.order.claimFailed')"
    ]) {
      expect(orders).toContain(token);
    }
    expect(orders).not.toContain('@click="claim(claim)"');
  });

  it('三语补齐手机号注册、登录、绑定与待认领文案', () => {
    const keys = [
      'auth.accountPlaceholder',
      'auth.phoneNumber',
      'auth.phoneInvalid',
      'account.phone',
      'account.phoneUnbound',
      'account.bindPhone',
      'account.changePhone',
      'account.savePhone',
      'account.phoneBoundSuccess',
      'order.orderNo',
      'order.pendingClaimTitle',
      'order.pendingClaimHint',
      'order.pendingClaimLoadFailed',
      'order.retry',
      'order.claimPending',
      'order.claimNotFound',
      'order.claimFailed'
    ];
    for (const messages of [zh, en, es]) {
      for (const key of keys) {
        const value = lookup(messages as Record<string, unknown>, key);
        expect(typeof value, key).toBe('string');
        expect(String(value).length, key).toBeGreaterThan(0);
      }
    }
  });
});
