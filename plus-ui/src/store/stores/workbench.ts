import { defineStore } from 'pinia';
import { computed, onScopeDispose, ref } from 'vue';
import {
  confirmStoreDelivery,
  confirmStorePickup,
  createStoreOrder,
  getDeliveryPrecheck,
  getStoreAssistedResult,
  getStoreCatalog,
  getStoreCollections,
  getStoreDelivery,
  getStoreEvidence,
  getStoreOrder,
  getStoreOrders,
  getStoreOverview,
  getStoreTimeline,
  recoverStoreDelivery,
  registerStoreOfflineCollection
} from '@/store/api';
import type {
  DeliveryCheck,
  StoreDelivery,
  StoreOrder,
  StoreOrderCommand,
  StoreOrderQuery,
  StoreOrderSummary,
  StoreOverview,
  StoreCatalogResponse,
  StoreAssistedResult,
  StoreCollection,
  StorePickupCommand
} from '@/store/api/types';
import { STORE_CACHE_PREFIX } from '@/store/constants';
import { canRequestDelivery, mergeDelivery, type DeliveryConfirmation } from '@/store/utils/delivery';
import { normalizeEvidenceDraft } from '@/store/utils/evidence';
import { createStoreRequestId, StableRequest, stableCommandKey } from '@/store/utils/idempotency';
import { mergeServerProgress, projectStoreOrder } from '@/store/utils/progress';
import { isDeliveryNotFound, isStoreAccessRevoked, storeErrorStatus } from '@/store/utils/errors';
import { registerStoreWorkbenchReset } from './workbenchReset';
import { useStoreSession } from './session';

function deliveryCacheKey(storeId: string | number, orderNo: string): string {
  return `${STORE_CACHE_PREFIX}delivery:${storeId}:${orderNo}`;
}

function cachedDeliveryRequest(storeId: string | number, orderNo: string): string {
  if (typeof localStorage === 'undefined') return '';
  return localStorage.getItem(deliveryCacheKey(storeId, orderNo)) || '';
}

function cacheDeliveryRequest(storeId: string | number, orderNo: string, requestId: string): void {
  if (typeof localStorage !== 'undefined') localStorage.setItem(deliveryCacheKey(storeId, orderNo), requestId);
}

function forgetCachedDeliveryRequest(storeId: string | number, orderNo: string): void {
  if (typeof localStorage !== 'undefined') localStorage.removeItem(deliveryCacheKey(storeId, orderNo));
}

export const useStoreWorkbench = defineStore('store-workbench-data', () => {
  const session = useStoreSession();
  const orders = ref<StoreOrderSummary[]>([]);
  const total = ref(0);
  const overview = ref<StoreOverview | null>(null);
  const order = ref<StoreOrder | null>(null);
  const catalog = ref<StoreCatalogResponse | null>(null);
  const assistedResult = ref<StoreAssistedResult | null>(null);
  const collections = ref<StoreCollection[]>([]);
  const pickupResult = ref<StoreDelivery | null>(null);
  const precheck = ref<DeliveryCheck | null>(null);
  const confirmation = ref<DeliveryConfirmation>('IDLE');
  const confirmationOpen = ref(false);
  const pending = ref(0);
  const busy = computed(() => pending.value > 0);
  const recovering = ref(false);
  const deliveryMissing = ref(false);
  const errorCode = ref('');
  const lastOrderReceipt = ref<StoreOrderSummary | null>(null);
  let createRequest: StableRequest<StoreOrderCommand, StoreOrderSummary> | undefined;
  let createRequestKey = '';
  let deliveryRequest: StableRequest<{ deliveryRequestId: string; evidenceVersion: number; confirmationToken: string }, StoreDelivery> | undefined;
  let overviewSequence = 0;
  let ordersSequence = 0;
  let orderSequence = 0;

  function contextMatches(storeId: string | number): boolean {
    return String(session.currentStore?.storeId) === String(storeId);
  }

  async function loadOverview(): Promise<boolean> {
    const storeId = session.currentStore?.storeId;
    if (storeId === undefined) return false;
    const sequence = ++overviewSequence;
    pending.value += 1;
    try {
      const response = await getStoreOverview();
      if (contextMatches(storeId) && sequence === overviewSequence) overview.value = response.data;
      return true;
    } finally {
      pending.value -= 1;
    }
  }

  async function loadOrders(query: StoreOrderQuery): Promise<boolean> {
    const storeId = session.currentStore?.storeId;
    if (storeId === undefined) return false;
    const sequence = ++ordersSequence;
    pending.value += 1;
    try {
      const response = await getStoreOrders(query);
      if (contextMatches(storeId) && sequence === ordersSequence) {
        orders.value = response.data;
        total.value = response.data.length;
      }
      return true;
    } finally {
      pending.value -= 1;
    }
  }

  async function loadOrder(orderNo: string, silent = false): Promise<boolean> {
    const storeId = session.currentStore?.storeId;
    if (storeId === undefined) return false;
    if (order.value && order.value.orderNo !== orderNo) {
      order.value = null;
      precheck.value = null;
      collections.value = [];
      deliveryMissing.value = false;
    }
    const sequence = ++orderSequence;
    if (!silent) pending.value += 1;
    errorCode.value = '';
    try {
      const [orderResponse, timelineResponse] = await Promise.all([
        getStoreOrder(orderNo),
        getStoreTimeline(orderNo)
      ]);
      if (sequence !== orderSequence) return false;
      if (!contextMatches(storeId) || String(orderResponse.data.storeId) !== String(storeId) || timelineResponse.data.orderNo !== orderNo) {
        errorCode.value = 'FORBIDDEN';
        return false;
      }
      const assisted = orderResponse.data.source === 'STORE_ASSISTED';
      const legacyInstallment = !assisted && orderResponse.data.purchaseProcessId == null && orderResponse.data.payType === 'INSTALLMENT';
      let evidenceResponse: Awaited<ReturnType<typeof getStoreEvidence>> | undefined;
      let precheckResponse: Awaited<ReturnType<typeof getDeliveryPrecheck>> | undefined;
      let collectionsResponse: Awaited<ReturnType<typeof getStoreCollections>> | undefined;
      const assistedFull = assisted && orderResponse.data.payType === 'FULL';
      if (legacyInstallment || assisted) {
        [evidenceResponse, precheckResponse, collectionsResponse] = await Promise.all([
          getStoreEvidence(orderNo),
          getDeliveryPrecheck(orderNo),
          assistedFull ? getStoreCollections(orderNo) : Promise.resolve(undefined)
        ]);
        if (sequence !== orderSequence) return false;
      }
      let delivery: StoreDelivery | undefined;
      if (legacyInstallment && orderResponse.data.loanRequestId) {
        cacheDeliveryRequest(storeId, orderNo, orderResponse.data.loanRequestId);
        try {
          delivery = (await getStoreDelivery(orderNo, orderResponse.data.loanRequestId)).data;
        } catch (error) {
          if (storeErrorStatus(error) === 401 || isStoreAccessRevoked(error)) throw error;
        }
      }
      if (sequence !== orderSequence) return false;
      const incoming = {
        ...projectStoreOrder(orderResponse.data, timelineResponse.data),
        ...(legacyInstallment || assisted
          ? {
              evidence: evidenceResponse ? normalizeEvidenceDraft(evidenceResponse.data) : undefined,
              deliveryCheck: precheckResponse?.data,
              delivery
            }
          : { evidence: undefined, deliveryCheck: undefined, delivery: undefined })
      };
      order.value = mergeServerProgress(order.value, incoming);
      precheck.value = legacyInstallment || assisted ? precheckResponse?.data ?? null : null;
      collections.value = assistedFull && sequence === orderSequence && Array.isArray(collectionsResponse?.data) ? collectionsResponse.data : [];
      deliveryMissing.value = false;
      if (assisted && orderResponse.data.status !== 'COMPLETED') {
        try {
          const result = await getStoreAssistedResult(orderNo);
          if (sequence === orderSequence && result.data.order?.orderNo === orderNo) {
            assistedResult.value = result.data;
          }
        } catch {
          // 结果页链接读取失败不阻塞详情，复制链接按钮按需重试。
          assistedResult.value = null;
        }
      } else if (!assisted) {
        assistedResult.value = null;
      }
      return true;
    } finally {
      if (!silent) pending.value -= 1;
    }
  }

  async function loadCatalog(): Promise<StoreCatalogResponse | null> {
    const storeId = session.currentStore?.storeId;
    if (storeId === undefined) return null;
    pending.value += 1;
    try {
      const response = await getStoreCatalog();
      if (contextMatches(storeId)) catalog.value = response.data;
      return response.data;
    } finally {
      pending.value -= 1;
    }
  }

  async function loadAssistedResult(orderNo: string): Promise<StoreAssistedResult | null> {
    const storeId = session.currentStore?.storeId;
    if (storeId === undefined) return null;
    pending.value += 1;
    try {
      const response = await getStoreAssistedResult(orderNo);
      if (contextMatches(storeId) && response.data.order?.orderNo === orderNo) {
        assistedResult.value = response.data;
        return response.data;
      }
      return null;
    } finally {
      pending.value -= 1;
    }
  }

  async function registerOfflineCollection(
    orderNo: string,
    command: { amount: number; currency: string; channel: string; evidenceRef: string }
  ): Promise<boolean> {
    const storeId = session.currentStore?.storeId;
    if (storeId === undefined) throw new Error('INVALID_STORE_SESSION');
    const cacheKey = `${STORE_CACHE_PREFIX}collect:${storeId}:${orderNo}`;
    let requestId = typeof localStorage !== 'undefined' ? localStorage.getItem(cacheKey) || '' : '';
    if (!requestId) {
      requestId = createStoreRequestId('collect');
      if (typeof localStorage !== 'undefined') localStorage.setItem(cacheKey, requestId);
    }
    pending.value += 1;
    try {
      const registered = await registerStoreOfflineCollection(orderNo, { ...command, requestId });
      if (registered?.data?.orderNo && registered.data.orderNo !== orderNo) {
        throw new Error('INVALID_COLLECTION_RECEIPT');
      }
      if (typeof localStorage !== 'undefined') localStorage.removeItem(cacheKey);
      const response = await getStoreCollections(orderNo);
      if (contextMatches(storeId) && order.value?.orderNo === orderNo) collections.value = Array.isArray(response.data) ? response.data : [];
      return true;
    } finally {
      pending.value -= 1;
    }
  }

  async function submitPickup(orderNo: string, command: StorePickupCommand): Promise<StoreDelivery> {
    const storeId = session.currentStore?.storeId;
    if (storeId === undefined) throw new Error('INVALID_STORE_SESSION');
    pending.value += 1;
    try {
      const response = await confirmStorePickup(orderNo, command);
      if (!contextMatches(storeId) || response.data.orderNo !== orderNo) throw new Error('INVALID_DELIVERY_RECEIPT');
      pickupResult.value = response.data;
      return response.data;
    } finally {
      pending.value -= 1;
    }
  }

  function createAssistedOrder(command: Omit<StoreOrderCommand, 'requestId'>): Promise<StoreOrderSummary> {
    const commandKey = stableCommandKey(command);
    // 同一业务内容重试复用请求号；表单内容变化后必须使用新请求号，避免提交旧内容或被幂等校验拒绝。
    if (!createRequest || createRequestKey !== commandKey) {
      lastOrderReceipt.value = null;
      createRequestKey = commandKey;
      const completeCommand: StoreOrderCommand = { ...command, requestId: createStoreRequestId('order') };
      createRequest = new StableRequest(completeCommand, async data => {
        const response = await createStoreOrder(data);
        if (!response.data.orderNo || String(response.data.storeId) !== String(session.currentStore?.storeId)) throw new Error('INVALID_ORDER_RECEIPT');
        lastOrderReceipt.value = response.data;
        return response.data;
      });
    }
    return createRequest.execute();
  }

  function resetOrderDraft(): void {
    createRequest = undefined;
    createRequestKey = '';
    lastOrderReceipt.value = null;
  }

  async function prepareDelivery(): Promise<boolean> {
    const current = order.value;
    const status = current?.delivery?.status;
    if (!current || status === 'SUCCESS' || status === 'ACCEPTED' || status === 'CONFIRMED' || status === 'PROCESSING') return false;
    const storeId = session.currentStore?.storeId;
    if (storeId === undefined) return false;
    const response = await getDeliveryPrecheck(current.orderNo);
    if (!contextMatches(storeId) || order.value?.orderNo !== current.orderNo) return false;
    precheck.value = response.data;
    confirmation.value = 'IDLE';
    confirmationOpen.value = false;
    deliveryRequest = undefined;
    deliveryMissing.value = false;
    return response.data.canDeliver;
  }

  function openDeliveryConfirmation(accepted: boolean): boolean {
    if (!accepted || !precheck.value?.canDeliver || order.value?.delivery?.status === 'SUCCESS') return false;
    confirmation.value = 'FIRST_CONFIRMED';
    confirmationOpen.value = true;
    return true;
  }

  function cancelDeliveryConfirmation(): void {
    if (confirmation.value === 'SUBMITTING') return;
    confirmation.value = 'IDLE';
    confirmationOpen.value = false;
  }

  function confirmDelivery(): Promise<StoreDelivery> | undefined {
    const current = order.value;
    const check = precheck.value;
    if (!current || !check || confirmation.value === 'SUBMITTING') return deliveryRequest?.execute();
    if (!canRequestDelivery(check, confirmation.value) || !check.confirmationToken || !check.evidenceVersion) return undefined;
    const storeId = session.currentStore?.storeId;
    if (storeId === undefined) return undefined;
    const existing = current.delivery;
    if (existing && ['ACCEPTED', 'CONFIRMED', 'PROCESSING', 'SUCCESS'].includes(existing.status)) return undefined;
    // 明确 FAILED 后必须换新请求号；UNKNOWN/无交付记录时可继续用原请求号查单或幂等重提。
    const deliveryRequestId = existing?.status === 'FAILED'
      ? createStoreRequestId('delivery')
      : existing?.deliveryRequestId || cachedDeliveryRequest(storeId, current.orderNo) || createStoreRequestId('delivery');
    cacheDeliveryRequest(storeId, current.orderNo, deliveryRequestId);
    deliveryMissing.value = false;
    confirmation.value = 'SUBMITTING';
    deliveryRequest = new StableRequest(
      { deliveryRequestId, evidenceVersion: check.evidenceVersion, confirmationToken: check.confirmationToken },
      async data => {
        try {
          const response = await confirmStoreDelivery(current.orderNo, data);
          if (response.data.orderNo !== current.orderNo || response.data.deliveryRequestId !== data.deliveryRequestId) throw new Error('INVALID_DELIVERY_RECEIPT');
          applyDelivery(response.data);
          return response.data;
        } catch (error) {
          applyDelivery({ orderNo: current.orderNo, deliveryRequestId, status: 'UNKNOWN', evidenceVersion: data.evidenceVersion });
          throw error;
        }
      }
    );
    return deliveryRequest.execute();
  }

  function applyDelivery(incoming: StoreDelivery): void {
    if (!order.value || incoming.orderNo !== order.value.orderNo) return;
    const delivery = mergeDelivery(order.value.delivery, incoming);
    // 后端仅在订单已进入 REPAYING 或已完成时返回 SUCCESS；已结清订单不能被旧交付响应退回还款中。
    const finalProjection = delivery.status === 'SUCCESS' && order.value.status !== 'COMPLETED'
      ? { status: 'REPAYING', currentStep: 'REPAYMENT' as const, version: Math.max(40, order.value.version) }
      : {};
    order.value = { ...order.value, ...finalProjection, delivery };
    const storeId = session.currentStore?.storeId;
    if (storeId !== undefined && (delivery.status === 'FAILED' || delivery.status === 'SUCCESS')) {
      forgetCachedDeliveryRequest(storeId, delivery.orderNo);
    }
    deliveryMissing.value = false;
    confirmation.value = delivery.status === 'PENDING' ? 'FIRST_CONFIRMED' : 'DONE';
    confirmationOpen.value = false;
  }

  async function recoverDelivery(force = false): Promise<StoreDelivery | null> {
    const current = order.value;
    const storeId = session.currentStore?.storeId;
    if (!current || storeId === undefined || recovering.value) return null;
    const requestId = current.delivery?.deliveryRequestId || cachedDeliveryRequest(storeId, current.orderNo);
    if (!requestId) return null;
    recovering.value = true;
    try {
      const response = force ? await recoverStoreDelivery(current.orderNo, requestId) : await getStoreDelivery(current.orderNo, requestId);
      if (response.data.orderNo !== current.orderNo || response.data.deliveryRequestId !== requestId) return null;
      deliveryMissing.value = false;
      applyDelivery(response.data);
      return response.data;
    } catch (error) {
      if (isDeliveryNotFound(error)) {
        deliveryMissing.value = true;
        return null;
      }
      throw error;
    } finally {
      recovering.value = false;
    }
  }

  function clearData(): void {
    overviewSequence += 1;
    ordersSequence += 1;
    orderSequence += 1;
    orders.value = [];
    total.value = 0;
    overview.value = null;
    order.value = null;
    catalog.value = null;
    assistedResult.value = null;
    collections.value = [];
    pickupResult.value = null;
    precheck.value = null;
    createRequest = undefined;
    createRequestKey = '';
    deliveryRequest = undefined;
    lastOrderReceipt.value = null;
    deliveryMissing.value = false;
    confirmation.value = 'IDLE';
    confirmationOpen.value = false;
  }

  const unregisterReset = registerStoreWorkbenchReset(clearData);
  onScopeDispose(unregisterReset);

  return {
    orders,
    total,
    overview,
    order,
    catalog,
    assistedResult,
    collections,
    pickupResult,
    precheck,
    confirmation,
    confirmationOpen,
    busy,
    recovering,
    deliveryMissing,
    errorCode,
    lastOrderReceipt,
    loadOverview,
    loadOrders,
    loadOrder,
    loadCatalog,
    loadAssistedResult,
    registerOfflineCollection,
    submitPickup,
    createAssistedOrder,
    resetOrderDraft,
    prepareDelivery,
    openDeliveryConfirmation,
    cancelDeliveryConfirmation,
    confirmDelivery,
    recoverDelivery,
    applyDelivery,
    clearData
  };
});
