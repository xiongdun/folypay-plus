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

export function mergeDelivery(current: StoreDelivery | undefined, incoming: StoreDelivery): StoreDelivery {
  if (!current || current.orderNo !== incoming.orderNo || current.deliveryRequestId !== incoming.deliveryRequestId) return incoming;
  if (current.status === 'SUCCESS') return current;
  if (current.status === 'FAILED' && incoming.status !== 'SUCCESS') return current;
  return incoming;
}
