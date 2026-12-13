import { SHOP_LOCATION_KEY } from '@/shop/constants';

export interface ShopLocation {
  latitude: number;
  longitude: number;
}

const LOCATE_TIMEOUT_MS = 8000;

/**
 * 读取本会话中缓存的位置
 */
export function getCachedLocation(): ShopLocation | null {
  const raw = sessionStorage.getItem(SHOP_LOCATION_KEY);
  if (!raw) {
    return null;
  }
  try {
    const parsed = JSON.parse(raw);
    if (typeof parsed?.latitude === 'number' && typeof parsed?.longitude === 'number') {
      return parsed as ShopLocation;
    }
  } catch {
    // 缓存内容无效时忽略
  }
  return null;
}

/**
 * 缓存本会话中的位置,避免每次进入页面都请求定位授权
 */
export function cacheLocation(location: ShopLocation): void {
  sessionStorage.setItem(SHOP_LOCATION_KEY, JSON.stringify(location));
}

/**
 * 通过浏览器定位获取当前位置。
 * 浏览器定位只在 HTTPS 或本机地址下可用;用户拒绝、超时或不支持时返回 null。
 */
export function locate(): Promise<ShopLocation | null> {
  if (!navigator.geolocation) {
    return Promise.resolve(null);
  }
  return new Promise(resolve => {
    let settled = false;
    const finish = (location: ShopLocation | null) => {
      if (!settled) {
        settled = true;
        clearTimeout(timer);
        resolve(location);
      }
    };
    const timer = setTimeout(() => finish(null), LOCATE_TIMEOUT_MS);
    navigator.geolocation.getCurrentPosition(
      position => {
        const location = {
          latitude: position.coords.latitude,
          longitude: position.coords.longitude
        };
        cacheLocation(location);
        finish(location);
      },
      () => finish(null),
      { enableHighAccuracy: false, timeout: LOCATE_TIMEOUT_MS, maximumAge: 300000 }
    );
  });
}
