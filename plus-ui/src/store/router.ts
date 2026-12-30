import type { RouteRecordRaw } from 'vue-router';
import { STORE_BASE_PATH, STORE_LOGIN_PATH, STORE_SELECT_PATH, STORE_UPLOAD_PATH } from '@/store/constants';

export const storeRoutes: RouteRecordRaw[] = [
  {
    path: STORE_UPLOAD_PATH,
    name: 'StorePublicUpload',
    hidden: true,
    component: () => import('@/store/views/upload.vue'),
    meta: { storePublic: true }
  },
  {
    path: STORE_LOGIN_PATH,
    name: 'StoreLogin',
    hidden: true,
    component: () => import('@/store/views/login.vue'),
    meta: { storePublic: true }
  },
  {
    path: STORE_SELECT_PATH,
    name: 'StoreSelect',
    hidden: true,
    component: () => import('@/store/views/select-store.vue'),
    meta: { storePublic: true }
  },
  {
    path: STORE_BASE_PATH,
    hidden: true,
    component: () => import('@/store/layout/StoreLayout.vue'),
    meta: { requiresStoreAuth: true },
    children: [
      { path: '', name: 'StoreOverview', component: () => import('@/store/views/overview.vue'), meta: { requiresStoreAuth: true } },
      { path: 'orders', name: 'StoreOrders', component: () => import('@/store/views/orders.vue'), meta: { requiresStoreAuth: true } },
      { path: 'orders/new', name: 'StoreOrderCreate', component: () => import('@/store/views/order-create.vue'), meta: { requiresStoreAuth: true } },
      {
        path: 'orders/:orderNo/created',
        name: 'StoreOrderCreated',
        component: () => import('@/store/views/order-created.vue'),
        meta: { requiresStoreAuth: true },
        props: true
      },
      {
        path: 'orders/:orderNo/done',
        name: 'StoreOrderDone',
        component: () => import('@/store/views/order-done.vue'),
        meta: { requiresStoreAuth: true },
        props: true
      },
      { path: 'purchase', name: 'StorePurchase', component: () => import('@/store/views/purchase.vue'), meta: { requiresStoreAuth: true } },
      { path: 'pickups', name: 'StorePickups', component: () => import('@/store/views/pickups.vue'), meta: { requiresStoreAuth: true } },
      {
        path: 'orders/:orderNo',
        name: 'StoreOrderDetail',
        component: () => import('@/store/views/order-detail.vue'),
        meta: { requiresStoreAuth: true },
        props: true
      }
    ]
  },
  { path: `${STORE_BASE_PATH}/:pathMatch(.*)*`, hidden: true, redirect: STORE_BASE_PATH }
];

export const isStorePath = (path: string): boolean => path === STORE_BASE_PATH || path.startsWith(`${STORE_BASE_PATH}/`);
