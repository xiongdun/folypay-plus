import type { RouteRecordRaw } from 'vue-router';
import ShopLayout from '@/shop/layout/ShopLayout.vue';
import { SHOP_BASE_PATH } from '@/shop/constants';

/** 商城登录页路径 */
export const SHOP_LOGIN_PATH = `${SHOP_BASE_PATH}/login`;
/** 商城注册页路径 */
export const SHOP_REGISTER_PATH = `${SHOP_BASE_PATH}/register`;

/**
 * 商城对客路由:统一挂在 /shop 前缀下,使用独立的商城布局。
 * meta.requiresAuth 为 true 的页面需要登录,其余页面可公开访问。
 */
export const shopRoutes: RouteRecordRaw[] = [
  {
    path: SHOP_BASE_PATH,
    hidden: true,
    component: ShopLayout,
    children: [
      {
        path: '',
        name: 'ShopHome',
        component: () => import('@/shop/views/home.vue')
      },
      {
        path: 'category',
        name: 'ShopCategory',
        component: () => import('@/shop/views/category.vue')
      },
      {
        path: 'category/:categoryId',
        name: 'ShopCategoryById',
        component: () => import('@/shop/views/category.vue')
      },
      {
        path: 'goods/:goodsId',
        name: 'ShopGoods',
        component: () => import('@/shop/views/goods.vue')
      },
      {
        path: 'stores',
        name: 'ShopStores',
        component: () => import('@/shop/views/stores.vue')
      },
      {
        path: 'checkout/:goodsId',
        name: 'ShopCheckout',
        hidden: true,
        redirect: to => ({ name: 'ShopGoods', params: { goodsId: to.params.goodsId } })
      },
      {
        path: 'orders',
        name: 'ShopOrders',
        component: () => import('@/shop/views/orders.vue'),
        meta: { requiresAuth: true }
      },
      {
        path: 'orders/:orderId',
        name: 'ShopOrderDetail',
        component: () => import('@/shop/views/order-detail.vue'),
        meta: { requiresAuth: true }
      },
      {
        path: 'installments',
        name: 'ShopInstallments',
        component: () => import('@/shop/installment/views/list.vue'),
        meta: { requiresAuth: true }
      },
      {
        path: 'installment/:orderNo',
        name: 'ShopInstallmentEntry',
        component: () => import('@/shop/installment/views/journey.vue'),
        meta: { requiresAuth: true }
      },
      {
        path: 'installment/:orderNo/:step(draft|identity|risk|plan|contract|progress|unknown)',
        name: 'ShopInstallmentJourney',
        component: () => import('@/shop/installment/views/journey.vue'),
        meta: { requiresAuth: true }
      },
      {
        path: 'purchase/:processNo',
        name: 'ShopPurchaseProcess',
        component: () => import('@/shop/purchase/views/process.vue'),
        meta: { requiresAuth: true }
      },
      {
        path: 'purchase/:processNo/credit/:orderNo',
        name: 'ShopPurchaseCredit',
        component: () => import('@/shop/purchase/views/credit.vue'),
        meta: { requiresAuth: true }
      },
      {
        path: 'purchase/credit/:orderNo',
        name: 'ShopPurchaseCreditAssisted',
        component: () => import('@/shop/purchase/views/credit.vue'),
        meta: { requiresAuth: true }
      },
      {
        path: 'account',
        name: 'ShopAccount',
        component: () => import('@/shop/views/account.vue'),
        meta: { requiresAuth: true }
      }
    ]
  },
  {
    path: SHOP_LOGIN_PATH,
    name: 'ShopLogin',
    hidden: true,
    component: () => import('@/shop/views/login.vue')
  },
  {
    path: SHOP_REGISTER_PATH,
    name: 'ShopRegister',
    hidden: true,
    component: () => import('@/shop/views/register.vue')
  },
  {
    // 商城内的未知地址回到商城首页,不进入后台的 404 页面
    path: `${SHOP_BASE_PATH}/:pathMatch(.*)*`,
    hidden: true,
    redirect: SHOP_BASE_PATH
  }
];

/**
 * 判断路径是否属于商城页面
 */
export const isShopPath = (path: string): boolean => path === SHOP_BASE_PATH || path.startsWith(`${SHOP_BASE_PATH}/`);
