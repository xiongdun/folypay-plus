import { ref } from 'vue';
import { SHOP_TOKEN_KEY } from '@/shop/constants';

function browserStorage(): Storage | undefined {
  return typeof localStorage === 'undefined' ? undefined : localStorage;
}

let tokenStorage = browserStorage();
const shopToken = ref(tokenStorage?.getItem(SHOP_TOKEN_KEY) || '');

function syncTokenStorage(): Storage | undefined {
  const current = browserStorage();
  if (current !== tokenStorage) {
    tokenStorage = current;
    shopToken.value = current?.getItem(SHOP_TOKEN_KEY) || '';
  }
  return current;
}

/** 读取商城客户会话令牌，不读取后台或门店令牌。 */
export function getShopToken(): string {
  syncTokenStorage();
  return shopToken.value;
}

/** 保存商城客户会话令牌，不触碰其他端的会话。 */
export function setShopToken(accessToken: string): void {
  const storage = syncTokenStorage();
  shopToken.value = accessToken || '';
  if (shopToken.value) {
    storage?.setItem(SHOP_TOKEN_KEY, shopToken.value);
  } else {
    storage?.removeItem(SHOP_TOKEN_KEY);
  }
}

/** 清除商城客户会话令牌。 */
export function removeShopToken(): void {
  setShopToken('');
}
