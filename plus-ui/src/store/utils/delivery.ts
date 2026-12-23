import type { DeliveryCheck, DeliveryStatus, StoreDelivery } from '@/store/api/types';

export type DeliveryConfirmation = 'IDLE' | 'FIRST_CONFIRMED' | 'SUBMITTING' | 'DONE';

export function canRequestDelivery(check: DeliveryCheck | undefined, confirmation: DeliveryConfirmation): boolean {
  return confirmation === 'FIRST_CONFIRMED' && Boolean(check?.canDeliver && check.evidenceVersion && !check.missingItems.length && !check.blockers.length);
}

export function isFinalDelivery(status?: DeliveryStatus): boolean {
  return status === 'SUCCESS' || status === 'FAILED';
}

export function canOrdinaryCancel(delivery?: StoreDelivery): boolean {
  return !delivery || delivery.status === 'PENDING' || delivery.status === 'FAILED';
}

export function shouldRecoverDelivery(delivery?: StoreDelivery): boolean {
  return Boolean(
    delivery?.deliveryRequestId && ['ACCEPTED', 'CONFIRMED', 'PROCESSING', 'UNKNOWN'].includes(delivery.status)
  );
}

/** 无交付、PENDING、明确 FAILED（终态后可重新 precheck）或查单确认记录不存在时可重新检查交付条件。 */
export function canPrepareDelivery(delivery?: StoreDelivery, missingRecord = false): boolean {
  if (missingRecord) return true;
  return !delivery || delivery.status === 'PENDING' || delivery.status === 'FAILED';
}

/** 查单确认交付记录不存在时停止轮询，由用户重新 precheck/提交同一请求号。 */
export function shouldPollDelivery(delivery?: StoreDelivery, missingRecord = false): boolean {
  return !missingRecord && shouldRecoverDelivery(delivery);
}

export function mergeDelivery(current: StoreDelivery | undefined, incoming: StoreDelivery): StoreDelivery {
  if (!current || current.orderNo !== incoming.orderNo || current.deliveryRequestId !== incoming.deliveryRequestId) return incoming;
  if (current.status === 'SUCCESS') return current;
  if (current.status === 'FAILED' && incoming.status !== 'SUCCESS') return current;
  const rank: Record<DeliveryStatus, number> = {
    PENDING: 0,
    UNKNOWN: 1,
    ACCEPTED: 2,
    CONFIRMED: 3,
    PROCESSING: 4,
    FAILED: 4,
    SUCCESS: 5
  };
  if (rank[incoming.status] < rank[current.status]) return current;
  return incoming;
}
