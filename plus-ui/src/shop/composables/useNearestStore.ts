import { useShopStore } from '@/shop/store/shop';
import { getNearestStore } from '@/shop/api';
import { locate } from '@/shop/utils/geo';

/**
 * 首页与门店页共用的定位逻辑:
 * 进入页面时请求浏览器定位(本会话只请求一次),定位成功后查询最近门店;
 * 用户拒绝授权或定位失败时位置为空,由页面显示手动选择入口。
 */
export function useNearestStore() {
  const shop = useShopStore();

  /** 获取当前位置,优先使用本会话已缓存的位置 */
  const ensureLocated = async (): Promise<{ latitude: number; longitude: number } | null> => {
    if (shop.location) {
      return shop.location;
    }
    if (shop.locateAttempted) {
      return null;
    }
    shop.locateAttempted = true;
    const location = await locate();
    shop.setLocation(location);
    return location;
  };

  /** 查询最近门店并保存到商城状态,定位失败时不发起查询 */
  const loadNearest = async () => {
    const location = await ensureLocated();
    if (!location) {
      shop.setNearestStore(null);
      return null;
    }
    try {
      const res = await getNearestStore(location.latitude, location.longitude, shop.apiLang());
      shop.setNearestStore(res.data ?? null);
    } catch {
      shop.setNearestStore(null);
    }
    return shop.nearestStore;
  };

  return { ensureLocated, loadNearest };
}
