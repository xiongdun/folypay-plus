import type { AxiosPromise } from '@/utils/api-types';
import type { PageResult } from '@/api/types';
import type { LoginResult, VerifyCodeResult } from '@/api/types';
import { shopRequest } from '@/shop/utils/shopRequest';
import { SHOP_CLIENT_ID } from '@/shop/constants';
import type {
  AppCategory,
  AppGoods,
  AppHome,
  AppOrder,
  AppStore,
  MemberPreference,
  OrderCreateData
} from './types';

interface GoodsPageQuery {
  categoryId?: string | number;
  keyword?: string;
  orderBy?: 'priceAsc' | 'priceDesc';
  lang: string;
  pageNum: number;
  pageSize: number;
}

/** 首页内容:轮播图、一级分类、热门商品、进行中的促销活动 */
export function getHome(lang: string): AxiosPromise<AppHome> {
  return shopRequest<AppHome>({ url: '/mall/app/home', method: 'get', params: { lang } });
}

/** 启用的分类(含二级分类) */
export function getCategories(lang: string): AxiosPromise<AppCategory[]> {
  return shopRequest<AppCategory[]>({ url: '/mall/app/category/list', method: 'get', params: { lang } });
}

/** 分页浏览上架商品 */
export function getGoodsPage(query: GoodsPageQuery): AxiosPromise<PageResult<AppGoods>> {
  return shopRequest<PageResult<AppGoods>>({ url: '/mall/app/goods/list', method: 'get', params: query });
}

/** 上架商品详情 */
export function getGoods(goodsId: string | number, lang: string): AxiosPromise<AppGoods> {
  return shopRequest<AppGoods>({ url: '/mall/app/goods/' + goodsId, method: 'get', params: { lang } });
}

/** 距离客户最近的启用门店 */
export function getNearestStore(latitude: number, longitude: number, lang: string): AxiosPromise<AppStore | null> {
  return shopRequest<AppStore | null>({
    url: '/mall/app/store/nearest',
    method: 'get',
    params: { latitude, longitude, lang }
  });
}

/** 启用的门店列表:提供坐标时按距离排序,否则按城市或邮编筛选 */
export function getStores(params: {
  latitude?: number;
  longitude?: number;
  municipality?: string;
  postalCode?: string;
  lang: string;
}): AxiosPromise<AppStore[]> {
  return shopRequest<AppStore[]>({ url: '/mall/app/store/list', method: 'get', params });
}

/** 启用门店的详情 */
export function getStore(storeId: string | number, lang: string): AxiosPromise<AppStore> {
  return shopRequest<AppStore>({ url: '/mall/app/store/' + storeId, method: 'get', params: { lang } });
}

/** 我的订单(需登录) */
export function getMyOrders(status: string | undefined, pageNum: number, pageSize: number): AxiosPromise<PageResult<AppOrder>> {
  return shopRequest<PageResult<AppOrder>>({
    url: '/mall/app/order/list',
    method: 'get',
    params: { status, pageNum, pageSize }
  });
}

/** 我的订单详情(需登录) */
export function getMyOrder(orderId: string | number): AxiosPromise<AppOrder> {
  return shopRequest<AppOrder>({ url: '/mall/app/order/' + orderId, method: 'get' });
}

/** 提交到店付款的订单(需登录) */
export function createOrder(data: OrderCreateData): AxiosPromise<{ orderId: string | number }> {
  return shopRequest<{ orderId: string | number }>({
    url: '/mall/app/order',
    method: 'post',
    data,
    headers: { isEncrypt: 'true', repeatSubmit: false }
  });
}

/** 取消我的待付款订单(需登录) */
export function cancelOrder(orderId: string | number): AxiosPromise<void> {
  return shopRequest<void>({ url: '/mall/app/order/cancel/' + orderId, method: 'post' });
}

/** 我的商城偏好(需登录) */
export function getMyPreference(): AxiosPromise<MemberPreference> {
  return shopRequest<MemberPreference>({ url: '/mall/app/member/preference', method: 'get' });
}

/** 保存我的商城偏好(需登录),只更新提交的字段 */
export function saveMyPreference(data: MemberPreference): AxiosPromise<void> {
  return shopRequest<void>({ url: '/mall/app/member/preference', method: 'put', data });
}

/** 图形验证码 */
export function getShopCodeImg(): AxiosPromise<VerifyCodeResult> {
  return shopRequest<VerifyCodeResult>({ url: '/auth/code', method: 'get', headers: { isToken: false } });
}

/** 商城登录:密码或短信验证码 */
export function shopLogin(data: {
  username?: string;
  password?: string;
  phoneNumber?: string;
  smsCode?: string;
  grantType: 'password' | 'sms';
  code?: string;
  uuid?: string;
}): AxiosPromise<LoginResult> {
  return shopRequest<LoginResult>({
    url: '/auth/login',
    method: 'post',
    data: { ...data, clientId: SHOP_CLIENT_ID },
    headers: { isToken: false, isEncrypt: 'true', repeatSubmit: false }
  });
}

/** 商城退出登录(通知认证服务注销) */
export function shopLogout(): AxiosPromise<void> {
  return shopRequest<void>({ url: '/auth/logout', method: 'post' });
}

/** 发送短信验证码 */
export function sendSmsCode(phoneNumber: string): AxiosPromise<void> {
  return shopRequest<void>({ url: '/resource/sms/code', method: 'get', params: { phoneNumber }, headers: { isToken: false } });
}

/** 商城客户注册(客户用户类型，手机号需通过短信验证码验证) */
export function shopRegister(data: {
  username?: string;
  phoneNumber: string;
  smsCode: string;
  password: string;
  userType: string;
  code?: string;
  uuid?: string;
}) {
  return shopRequest({
    url: '/auth/register',
    method: 'post',
    data: { ...data, clientId: SHOP_CLIENT_ID, grantType: 'password' },
    headers: { isToken: false, isEncrypt: 'true', repeatSubmit: false }
  });
}

/** 当前登录客户账号的手机号绑定状态（脱敏） */
export function getMyPhoneBinding(): AxiosPromise<{ bound: boolean; maskedPhone: string }> {
  return shopRequest<{ bound: boolean; maskedPhone: string }>({ url: '/auth/phone', method: 'get' });
}

/** 绑定或换绑当前登录客户账号手机号 */
export function bindMyPhone(data: { phoneNumber: string; smsCode: string }): AxiosPromise<void> {
  return shopRequest<void>({
    url: '/auth/phone/bind',
    method: 'post',
    data,
    headers: { isEncrypt: 'true', repeatSubmit: false }
  });
}
