import type { Collection } from './types';

export const ACTIVE_ONLINE_STATUSES = ['CREATED', 'WAIT_PAY', 'PROCESSING', 'UNKNOWN', 'RECOVERING'];
export const BLOCKING_COLLECTION_STATUSES = ['WAIT_CONFIRM', ...ACTIVE_ONLINE_STATUSES, 'SUCCESS'];
export const FULL_PAY_STEPS = ['PENDING_PAYMENT', 'PAYMENT_CONFIRM', 'DELIVERY', 'COMPLETED'];

export function hasSuccessfulCollection(collections: Collection[]): boolean {
  return collections.some(item => item.status === 'SUCCESS');
}

export function findBlockingCollection(collections: Collection[]): Collection | undefined {
  return collections.find(item => BLOCKING_COLLECTION_STATUSES.includes(item.status));
}

export function pendingOfflineCollection(collections: Collection[]): Collection | undefined {
  return collections.find(item => item.sourceType === 'OFFLINE' && item.status === 'WAIT_CONFIRM');
}

export function activeOnlineCollection(collections: Collection[]): Collection | undefined {
  return collections.find(item => item.sourceType === 'ONLINE' && ACTIVE_ONLINE_STATUSES.includes(item.status));
}
