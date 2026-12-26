import type { Collection, Delivery, PurchaseOrder, PurchaseProcess } from './types';

export type CustomerNextStep =
  | 'WAIT_STAFF_COLLECTION'
  | 'CONFIRM_COLLECTION'
  | 'WAIT_STAFF_DELIVERY'
  | 'CONFIRM_DELIVERY'
  | 'COMPLETED'
  | 'CANCELLED';

/** 客户侧订单状态：全款已入账但尚未交付时，不把内部持久状态 UNPAID 展示成待付款。 */
export function customerOrderStatus(
  order: { payType: string; status: string },
  collections: Array<{ status: string }>
): string {
  if (order.payType === 'FULL' && order.status === 'UNPAID'
    && collections.some(item => item.status === 'SUCCESS')) {
    return 'PAID_WAIT_DELIVERY';
  }
  return order.status;
}

/** 仅根据服务端返回的订单、收款、交付与流程事实推导客户下一步，不维护本地完成状态。 */
export function customerNextStep(
  order: PurchaseOrder,
  collections: Collection[],
  deliveries: Delivery[],
  process?: Pick<PurchaseProcess, 'lifecycleStatus'> | null
): CustomerNextStep | null {
  if (order.payType !== 'FULL') return null;
  if (order.status === 'CANCELLED') return 'CANCELLED';
  if (order.status === 'COMPLETED' || process?.lifecycleStatus === 'WON') return 'COMPLETED';
  if (deliveries.some(item => item.status === 'WAIT_CUSTOMER_CONFIRM')) return 'CONFIRM_DELIVERY';
  const paid = collections.some(item => item.status === 'SUCCESS');
  if (paid) {
    return deliveries.some(item => item.status === 'CONFIRMED') ? 'COMPLETED' : 'WAIT_STAFF_DELIVERY';
  }
  if (collections.some(item => item.status === 'WAIT_CONFIRM')) return 'CONFIRM_COLLECTION';
  return 'WAIT_STAFF_COLLECTION';
}
