import type { OrderQuery, OrderVO } from '@/api/mall/order/types';
import type { PageResult } from '@/api/types';
import type { OrderEvidenceCatalog } from '@/types/orderEvidence';
import type { AxiosPromise } from '@/utils/api-types';
import request from '@/utils/request';

/**
 * 查询订单列表
 */
export const listOrder = (query?: OrderQuery): AxiosPromise<PageResult<OrderVO>> => {
  return request({
    url: '/mall/order/list',
    method: 'get',
    params: query
  });
};

/**
 * 查询订单详细(含明细)
 */
export const getOrder = (orderId: string | number): AxiosPromise<OrderVO> => {
  return request({
    url: '/mall/order/' + orderId,
    method: 'get'
  });
};

/**
 * 查询订单证据影像目录(需 mall:order:evidence:query 权限)
 */
export const getOrderEvidenceAssets = (orderId: string | number): AxiosPromise<OrderEvidenceCatalog> => {
  return request({
    url: '/mall/order/' + orderId + '/evidence-assets',
    method: 'get'
  });
};

/**
 * 携带后台会话读取订单影像内容，避免 img 匿名请求被网关登录校验拦截。
 */
export const fetchOrderEvidencePreview = (url: string): Promise<Blob> => {
  return request({
    url,
    method: 'get',
    responseType: 'blob'
  }) as unknown as Promise<Blob>;
};

/**
 * 订单完成(客户已到店付款取货)
 */
export const completeOrder = (orderId: string | number) => {
  return request({
    url: '/mall/order/complete/' + orderId,
    method: 'post'
  });
};

/**
 * 分期订单交付(触发或恢复同一用信请求)
 */
export const deliverOrder = (orderId: string | number) => {
  return request({
    url: '/mall/order/deliver/' + orderId,
    method: 'post'
  });
};

/**
 * 主动对账放款处理中的分期订单
 */
export const reconcileOrder = (orderId: string | number) => {
  return request({
    url: '/mall/order/reconcile/' + orderId,
    method: 'post'
  });
};

/**
 * 订单取消
 */
export const cancelOrder = (orderId: string | number, reason?: string) => {
  return request({
    url: '/mall/order/cancel/' + orderId,
    method: 'post',
    params: { reason }
  });
};
