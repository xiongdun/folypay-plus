import { defineStore } from 'pinia';
import { ref } from 'vue';
import {
  confirmStoreDelivery,
  createStoreOrder,
  getDeliveryPrecheck,
  getStoreDelivery,
  getStoreEvidence,
  getStoreOrder,
  getStoreOrders,
  getStoreOverview,
  getStoreTimeline,
  recoverStoreDelivery
} from '@/store/api';
import type {
  DeliveryCheck,
  StoreDelivery,
  StoreOrder,
  StoreOrderCommand,
  StoreOrderQuery,
  StoreOrderSummary,
  StoreOverview
} from '@/store/api/types';
import { STORE_CACHE_PREFIX } from '@/store/constants';
import { canOrdinaryCancel, canRequestDelivery, mergeDelivery, shouldRecoverDelivery, type DeliveryConfirmation } from '@/store/utils/delivery';
import { normalizeEvidenceDraft } from '@/store/utils/evidence';
import { createStoreRequestId, StableRequest } from '@/store/utils/idempotency';
import { mergeServerProgress, projectStoreOrder } from '@/store/utils/progress';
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

export const useStoreWorkbench = defineStore('store-workbench-data', () => {
  const session = useStoreSession();
  const orders = ref<StoreOrderSummary[]>([]);
  const total = ref(0);
  const overview = ref<StoreOverview | null>(null);
  const order = ref<StoreOrder | null>(null);
  const precheck = ref<DeliveryCheck | null>(null);
  const confirmation = ref<DeliveryConfirmation>('IDLE');
  const confirmationOpen = ref(false);
  const busy = ref(false);
  const recovering = ref(false);
  const errorCode = ref('');
  const lastOrderReceipt = ref<StoreOrderSummary | null>(null);
  let createRequest: StableRequest<StoreOrderCommand, StoreOrderSummary> | undefined;
  let deliveryRequest: StableRequest<{ deliveryRequestId: string; evidenceVersion: number; confirmationToken: string }, StoreDelivery> | undefined;

  function contextMatches(storeId: string | number): boolean {
    return String(session.currentStore?.storeId) === String(storeId);
  }

  async function loadOverview(): Promise<boolean> {
    const storeId = session.currentStore?.storeId;
    if (storeId === undefined || busy.value) return false;
    busy.value = true;
    try {
      const response = await getStoreOverview();
      if (contextMatches(storeId)) overview.value = response.data;
      return true;
    } finally {
      busy.value = false;
    }
  }

  async function loadOrders(query: StoreOrderQuery): Promise<boolean> {
    const storeId = session.currentStore?.storeId;
    if (storeId === undefined || busy.value) return false;
    busy.value = true;
    try {
      const response = await getStoreOrders(query);
      if (contextMatches(storeId)) {
        orders.value = response.data;
        total.value = response.data.length;
      }
      return true;
    } finally {
      busy.value = false;
    }
  }

  async function loadOrder(orderNo: string): Promise<boolean> {
    const storeId = session.currentStore?.storeId;
    if (storeId === undefined || busy.value) return false;
    busy.value = true;
    errorCode.value = '';
    try {
      const [orderResponse, timelineResponse, evidenceResponse, precheckResponse] = await Promise.all([
        getStoreOrder(orderNo),
        getStoreTimeline(orderNo),
        getStoreEvidence(orderNo),
        getDeliveryPrecheck(orderNo)
      ]);
      if (!contextMatches(storeId) || String(orderResponse.data.storeId) !== String(storeId) || timelineResponse.data.orderNo !== orderNo) {
        errorCode.value = 'FORBIDDEN';
        return false;
      }
      let delivery: StoreDelivery | undefined;
      if (orderResponse.data.loanRequestId) {
        cacheDeliveryRequest(storeId, orderNo, orderResponse.data.loanRequestId);
        try {
          delivery = (await getStoreDelivery(orderNo, orderResponse.data.loanRequestId)).data;
        } catch (error) {
          if ((error as { status?: number })?.status === 401) throw error;
        }
      }
      const incoming = {
        ...projectStoreOrder(orderResponse.data, timelineResponse.data),
        evidence: normalizeEvidenceDraft(evidenceResponse.data),
        deliveryCheck: precheckResponse.data,
        delivery
      };
      order.value = mergeServerProgress(order.value, incoming);
      precheck.value = precheckResponse.data;
      return true;
    } finally {
      busy.value = false;
    }
  }

  function createAssistedOrder(command: Omit<StoreOrderCommand, 'requestId'>): Promise<StoreOrderSummary> {
    if (!createRequest) {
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
    lastOrderReceipt.value = null;
  }

  async function prepareDelivery(): Promise<boolean> {
    const current = order.value;
    if (!current || current.delivery?.status === 'SUCCESS' || !canOrdinaryCancel(current.delivery) && !shouldRecoverDelivery(current.delivery)) return false;
    const response = await getDeliveryPrecheck(current.orderNo);
    precheck.value = response.data;
    confirmation.value = 'IDLE';
    confirmationOpen.value = false;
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
    const deliveryRequestId = cachedDeliveryRequest(storeId, current.orderNo) || createStoreRequestId('delivery');
    cacheDeliveryRequest(storeId, current.orderNo, deliveryRequestId);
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
    // 后端仅在订单已进入 REPAYING 时返回 SUCCESS；据此同步最终投影，不把处理中当成功。
    const finalProjection = delivery.status === 'SUCCESS' ? { status: 'REPAYING', currentStep: 'REPAYMENT' as const, version: Math.max(40, order.value.version) } : {};
    order.value = { ...order.value, ...finalProjection, delivery };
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
      applyDelivery(response.data);
      return response.data;
    } finally {
      recovering.value = false;
    }
  }

  function clearData(): void {
    orders.value = [];
    total.value = 0;
    overview.value = null;
    order.value = null;
    precheck.value = null;
    createRequest = undefined;
    deliveryRequest = undefined;
    lastOrderReceipt.value = null;
    confirmation.value = 'IDLE';
    confirmationOpen.value = false;
  }

  return {
    orders,
    total,
    overview,
    order,
    precheck,
    confirmation,
    confirmationOpen,
    busy,
    recovering,
    errorCode,
    lastOrderReceipt,
    loadOverview,
    loadOrders,
    loadOrder,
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
