import * as purchaseApi from './api';
import type { Collection } from './types';
import {
  activeOnlineCollection,
  findBlockingCollection,
  hasSuccessfulCollection,
  pendingOfflineCollection
} from './full-pay-state';

export {
  ACTIVE_ONLINE_STATUSES,
  BLOCKING_COLLECTION_STATUSES,
  FULL_PAY_STEPS,
  activeOnlineCollection,
  findBlockingCollection,
  hasSuccessfulCollection,
  pendingOfflineCollection
} from './full-pay-state';

export async function startOnlineCollection(
  orderNo: string,
  collections: Collection[],
  options?: { requestId?: string }
): Promise<{ collection: Collection; mockCompleted: boolean }> {
  let collection = activeOnlineCollection(collections);
  if (!collection) {
    collection = (await purchaseApi.createOnlineCollection(orderNo, {
      requestId: options?.requestId || purchaseApi.purchaseRequestId('online'),
      channel: 'CARD'
    })).data;
  }
  if (collection.provider === 'MALL_MOCK' && collection.status !== 'SUCCESS') {
    await purchaseApi.mockOnlineCollectionSuccess(orderNo, collection.collectionId);
    return { collection: { ...collection, status: 'SUCCESS' }, mockCompleted: true };
  }
  return { collection, mockCompleted: false };
}

export async function recoverOnlineCollection(
  orderNo: string,
  collection: Collection
): Promise<{ collection: Collection; mockCompleted: boolean }> {
  if (collection.provider === 'MALL_MOCK' && collection.status !== 'SUCCESS') {
    await purchaseApi.mockOnlineCollectionSuccess(orderNo, collection.collectionId);
    return { collection: { ...collection, status: 'SUCCESS' }, mockCompleted: true };
  }
  const updated = (await purchaseApi.recoverOnlineCollection(orderNo, collection.collectionId)).data;
  return { collection: updated, mockCompleted: false };
}
