/**
 * 商城对客页面的固定配置
 */

/** 商城路由前缀(集中定义,调整时只改此处) */
export const SHOP_BASE_PATH = '/shop';

/** 商城语言在浏览器中的存储键(与后台语言分开保存) */
export const SHOP_LANGUAGE_KEY = 'shopLanguage';

/** 商城定位信息在浏览器中的存储键 */
export const SHOP_LOCATION_KEY = 'shopLocation';

/** 商城客户会话令牌在浏览器中的存储键(与后台、门店会话分开保存) */
export const SHOP_TOKEN_KEY = 'folypay.shop.token';

/** 商城支持的界面语言 */
export type ShopLang = 'es_MX' | 'zh_CN' | 'en_US';

/** 默认语言:西班牙语 */
export const DEFAULT_SHOP_LANG: ShopLang = 'es_MX';

/** 界面语言到接口语言参数的映射 */
export const API_LANG: Record<ShopLang, string> = {
  es_MX: 'es',
  zh_CN: 'zh',
  en_US: 'en'
};

/** 商城专用客户端标识(登录与请求头使用,与后台客户端区分) */
export const SHOP_CLIENT_ID: string = import.meta.env.VITE_APP_SHOP_CLIENT_ID || '';

/** 首页热门商品区数量上限 */
export const HOT_GOODS_LIMIT = 10;

/** 商品列表每页数量 */
export const GOODS_PAGE_SIZE = 12;

/** 手机布局的最大宽度(像素) */
export const MOBILE_MAX_WIDTH = 768;

/** PC 布局的最小宽度(像素) */
export const DESKTOP_MIN_WIDTH = 1200;
