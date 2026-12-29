<template>
  <div class="shop-page order-detail">
    <div class="shop-container">
      <el-button class="order-detail__back shop-tap" link @click="goBack">
        <el-icon><ArrowLeft /></el-icon>
        {{ t('shop.common.back') }}
      </el-button>

      <template v-if="order">
        <!-- 全款订单流程 -->
        <section
          v-if="order.payType === 'FULL' && order.status === 'CANCELLED'"
          class="order-detail__cancelled shop-card"
          role="status"
        >
          {{ t('shop.order.cancelledResult') }}
        </section>
        <section
          v-else-if="order.payType === 'FULL' && order.fullPayStage"
          class="order-detail__progress shop-card"
        >
          <InstallmentProgress
            :steps="FULL_PAY_STEPS"
            :current-stage="order.fullPayStage"
            label-key-prefix="shop.order.fullPayStage"
          />
        </section>

        <!-- 取货码 -->
        <section class="order-detail__pickup shop-card">
          <span class="order-detail__pickup-label">{{ t('shop.order.pickupCode') }}</span>
          <span class="order-detail__pickup-code">{{ order.pickupCode }}</span>
          <span class="order-detail__status" :class="`is-${orderDisplayStatus.toLowerCase()}`">{{ orderStatusLabel(orderDisplayStatus) }}</span>
          <p v-if="orderDisplayStatus === 'UNPAID'" class="order-detail__hint">{{ t('shop.order.payAtStore') }}</p>
        </section>

        <!-- 全款支付方式与收款状态 -->
        <section v-if="showPaymentSection" class="order-detail__block shop-card order-detail__payment">
          <h2 class="order-detail__heading">{{ t('shop.order.payMethodTitle') }}</h2>
          <p v-if="paymentError" class="order-detail__payment-error" role="alert">{{ paymentError }}</p>

          <template v-if="pendingOffline">
            <p class="order-detail__text">{{ t('shop.order.collectionPendingHint') }}</p>
            <p class="order-detail__text">
              {{ t('shop.order.store') }}: {{ orderName(order.storeNameEs, order.storeNameZh, order.storeNameEn) }}
            </p>
            <p class="order-detail__text">
              {{ t('shop.order.paymentAmount') }}:
              <strong class="shop-price">{{ formatPrice(Number(pendingOffline.amount)) }}</strong>
            </p>
            <p class="order-detail__text">
              {{ t('shop.order.paymentChannel') }}: {{ codeLabel('purchaseChannel', pendingOffline.channel) }}
            </p>
            <div class="order-detail__payment-actions">
              <el-button
                class="shop-tap"
                type="primary"
                :loading="decidingCollection"
                :disabled="decidingCollection"
                @click="confirmCollection(pendingOffline, true)"
              >
                {{ t('shop.order.confirmCollection') }}
              </el-button>
              <el-button
                class="shop-tap"
                :disabled="decidingCollection"
                @click="confirmCollection(pendingOffline, false)"
              >
                {{ t('shop.purchase.reject') }}
              </el-button>
            </div>
          </template>

          <template v-else-if="activeOnline">
            <p class="order-detail__text">
              {{ t('shop.order.paymentStatus') }}: {{ codeLabel('purchaseCollectionStatus', activeOnline.status) }}
            </p>
            <p class="order-detail__text">
              {{ t('shop.order.paymentAmount') }}:
              <strong class="shop-price">{{ formatPrice(Number(activeOnline.amount)) }}</strong>
            </p>
            <p class="order-detail__text">{{ t('shop.order.onlinePayHint') }}</p>
            <el-button
              class="shop-tap order-detail__pay-btn"
              type="primary"
              :loading="paymentBusy"
              :disabled="paymentBusy"
              @click="recoverOnlinePayment(activeOnline)"
            >
              {{ t('shop.order.refreshPayment') }}
            </el-button>
          </template>

          <template v-else-if="paidCollection">
            <p class="order-detail__text order-detail__paid">{{ t('shop.order.paidWaitPickup') }}</p>
            <p class="order-detail__text">
              {{ t('shop.order.paymentAmount') }}:
              <strong class="shop-price">{{ formatPrice(Number(paidCollection.amount)) }}</strong>
            </p>
          </template>

          <template v-else-if="orderDisplayStatus === 'UNPAID'">
            <p class="order-detail__text">{{ t('shop.order.payMethodHint') }}</p>
            <div class="order-detail__payment-actions">
              <el-button
                class="shop-tap"
                :type="payMethod === 'OFFLINE' ? 'primary' : 'default'"
                :disabled="paymentBusy"
                @click="chooseOffline"
              >
                {{ t('shop.order.payOffline') }}
              </el-button>
              <el-button
                class="shop-tap"
                type="primary"
                :loading="paymentBusy"
                :disabled="paymentBusy"
                @click="payOnline"
              >
                {{ t('shop.order.payOnline') }}
              </el-button>
            </div>
            <template v-if="payMethod === 'OFFLINE'">
              <p class="order-detail__text order-detail__offline-hint">{{ t('shop.order.offlinePayHint') }}</p>
              <p class="order-detail__pickup-inline">
                {{ t('shop.order.pickupCode') }}: <strong class="order-detail__pickup-code">{{ order.pickupCode }}</strong>
              </p>
              <el-button
                class="shop-tap"
                plain
                :loading="paymentBusy"
                :disabled="paymentBusy"
                @click="refreshPayment"
              >
                {{ t('shop.order.refreshPayment') }}
              </el-button>
            </template>
          </template>
        </section>

        <!-- 已付款全款订单：客户上传提车所需车辆照片 -->
        <section v-if="showVehicleEvidence" class="order-detail__block shop-card order-detail__evidence">
          <h2 class="order-detail__heading">{{ t('shop.purchase.credit.vehicleEvidence.title') }}</h2>
          <p class="order-detail__text">{{ t('shop.purchase.credit.vehicleEvidence.hint') }}</p>
          <div class="order-detail__evidence-grid">
            <UploadTile
              v-for="code in vehicleEvidenceCodes"
              :key="code"
              :label="vehicleEvidenceLabel(code)"
              :hint="t('shop.installment.upload.hint')"
              :icon="Camera"
              :uploaded="!!vehicleEvidence.images[code]"
              :busy="!!uploadingEvidence[code]"
              :disabled="vehicleEvidenceSaving && !uploadingEvidence[code]"
              :preview="vehicleEvidencePreviews[code]"
              :file-name="vehicleEvidenceFileNames[code]"
              @select="uploadVehicleEvidence($event, code)"
            />
          </div>
          <p v-if="vehicleEvidenceError" class="order-detail__evidence-error" role="alert">{{ vehicleEvidenceError }}</p>
          <p v-if="vehicleEvidenceMissingText" class="order-detail__evidence-missing" role="status">{{ vehicleEvidenceMissingText }}</p>
          <p v-else class="order-detail__evidence-complete">{{ t('shop.purchase.credit.vehicleEvidence.complete') }}</p>
        </section>

        <!-- 自提门店 -->
        <section class="order-detail__block shop-card">
          <h2 class="order-detail__heading">{{ t('shop.order.store') }}</h2>
          <p class="order-detail__text">{{ orderName(order.storeNameEs, order.storeNameZh, order.storeNameEn) }}</p>
          <p class="order-detail__text">{{ t('shop.order.orderTime') }}: {{ formatDateTime(order.createTime) }}</p>
          <p class="order-detail__text">{{ order.contactName }} · {{ order.contactPhone }}</p>
        </section>

        <!-- 商品 -->
        <section class="order-detail__block shop-card">
          <h2 class="order-detail__heading">{{ t('shop.order.items') }}</h2>
          <div v-for="item in order.items" :key="item.orderItemId" class="order-detail__item">
            <img :src="item.imageUrl" :alt="item.goodsNameEs" />
            <div class="order-detail__item-info">
              <p class="order-detail__item-name">{{ orderName(item.goodsNameEs, item.goodsNameZh, item.goodsNameEn) }}</p>
              <span class="order-detail__item-meta">{{ formatPrice(item.price) }} × {{ item.quantity }}</span>
            </div>
            <span class="shop-price">{{ formatPrice(item.subtotalAmount) }}</span>
          </div>
        </section>

        <!-- 金额拆分 -->
        <section class="order-detail__block shop-card">
          <div class="order-detail__amount-row">
            <span>{{ t('shop.checkout.subtotal') }}</span>
            <span>{{ formatPrice(order.subtotalAmount) }}</span>
          </div>
          <div class="order-detail__amount-row">
            <span>{{ t('shop.checkout.iva', { rate: order.ivaRate }) }}</span>
            <span>{{ formatPrice(order.ivaAmount) }}</span>
          </div>
          <div class="order-detail__amount-row order-detail__amount-row--total">
            <span>{{ t('shop.checkout.total') }}</span>
            <span class="shop-price">{{ formatPrice(order.totalAmount) }}</span>
          </div>
        </section>

        <!-- 门店已登记交付，等待客户本人确认 -->
        <section v-if="pendingDelivery" class="order-detail__block shop-card order-detail__delivery">
          <h2 class="order-detail__heading">{{ t('shop.purchase.delivery') }}</h2>
          <p class="order-detail__text">{{ t('shop.purchase.confirmDeliveryHint') }}</p>
          <div class="order-detail__delivery-actions">
            <el-button
              class="shop-tap"
              type="primary"
              :loading="confirmingDelivery"
              @click="confirmDelivery(true)"
            >
              {{ t('shop.purchase.confirmDelivery') }}
            </el-button>
            <el-button
              class="shop-tap"
              :disabled="confirmingDelivery"
              @click="confirmDelivery(false)"
            >
              {{ t('shop.purchase.reject') }}
            </el-button>
          </div>
        </section>

        <!-- 联系人与发票信息 -->
        <section class="order-detail__block shop-card">
          <h2 class="order-detail__heading">{{ t('shop.checkout.invoice') }}</h2>
          <template v-if="order.invoiceRequired === '1'">
            <p class="order-detail__text">RFC: {{ order.invoiceRfc }}</p>
            <p class="order-detail__text">{{ order.invoiceName }}</p>
            <p class="order-detail__text">{{ t('shop.checkout.invoiceTaxRegime') }}: {{ order.invoiceTaxRegime }}</p>
            <p class="order-detail__text">C.P.: {{ order.invoicePostalCode }}</p>
          </template>
          <p v-else class="order-detail__text">{{ t('shop.order.invoiceNone') }}</p>
        </section>

        <el-button
          v-if="order.payType === 'INSTALLMENT'"
          class="shop-btn-buy order-detail__installment shop-tap"
          type="primary"
          @click="goInstallment"
        >
          {{ t('shop.installment.viewJourney') }}
        </el-button>

        <el-button
          v-if="orderDisplayStatus === 'UNPAID' && !hasBlockingCollection"
          class="order-detail__cancel shop-tap"
          plain
          type="danger"
          @click="handleCancel"
        >
          {{ t('shop.order.cancelOrder') }}
        </el-button>
      </template>
    </div>
  </div>
</template>

<script setup lang="ts">
import { useI18n } from 'vue-i18n';
import { ArrowLeft, Camera } from '@element-plus/icons-vue';
import { ElMessage, ElMessageBox } from 'element-plus/es';
import { cancelOrder, getMyOrder } from '@/shop/api';
import {
  decideCollection,
  decideDelivery,
  getCollections,
  getDeliveries,
  getVehicleEvidence,
  purchaseRequestId,
  saveVehicleEvidence
} from '@/shop/purchase/api';
import {
  FULL_PAY_STEPS,
  activeOnlineCollection,
  findBlockingCollection,
  pendingOfflineCollection,
  recoverOnlineCollection,
  startOnlineCollection
} from '@/shop/purchase/full-pay';
import InstallmentProgress from '@/shop/installment/components/InstallmentProgress.vue';
import UploadTile from '@/shop/purchase/components/UploadTile.vue';
import { uploadInstallmentFile } from '@/shop/installment/api';
import { InstallmentImageError, prepareInstallmentImage } from '@/shop/installment/media';
import type { AppOrder } from '@/shop/api/types';
import type { Collection, Delivery, VehicleEvidence } from '@/shop/purchase/types';
import { customerOrderStatus } from '@/shop/purchase/next-step';
import { installmentEntryTarget } from '@/shop/installment/routing';
import { formatDateTime, formatPrice } from '@/shop/utils/format';
import { orderName } from '@/shop/utils/names';
import { SHOP_BASE_PATH } from '@/shop/constants';
import { useShopLabels } from '@/shop/composables/useShopLabels';

/**
 * 订单详情:取货码、自提门店、商品、金额拆分、联系人和发票信息;
 * 商品名称与门店名称随界面语言切换。
 */
const { t, te } = useI18n();
const { orderStatusLabel, codeLabel } = useShopLabels();
const route = useRoute();
const router = useRouter();

const order = ref<AppOrder | null>(null);
const collections = ref<Collection[]>([]);
const deliveries = ref<Delivery[]>([]);
const confirmingDelivery = ref(false);
const decidingCollection = ref(false);
const paymentBusy = ref(false);
const paymentError = ref('');
const payMethod = ref<'OFFLINE' | 'ONLINE' | ''>('');
const vehicleEvidenceCodes = ['STAMP', 'FRONT', 'REAR', 'LEFT', 'RIGHT'] as const;
type VehicleEvidenceCode = (typeof vehicleEvidenceCodes)[number];
const vehicleEvidence = reactive<VehicleEvidence>({ version: 0, images: {}, missingItems: [] });
const vehicleEvidenceError = ref('');
const vehicleEvidenceSaving = ref(false);
const uploadingEvidence = reactive<Record<string, boolean>>({});
const vehicleEvidencePreviews = reactive<Record<string, string>>({});
const vehicleEvidenceFileNames = reactive<Record<string, string>>({});
const pendingDelivery = computed(() =>
  deliveries.value.find(item => item.status === 'WAIT_CUSTOMER_CONFIRM') || null);
const orderDisplayStatus = computed(() => order.value
  ? customerOrderStatus(order.value, collections.value)
  : '');
const showPaymentSection = computed(() => order.value?.payType === 'FULL'
  && !['CANCELLED', 'COMPLETED'].includes(order.value.status));
const showVehicleEvidence = computed(() => order.value?.payType === 'FULL'
  && order.value.fullPayStage === 'DELIVERY');
const pendingOffline = computed(() => pendingOfflineCollection(collections.value) || null);
const activeOnline = computed(() => activeOnlineCollection(collections.value) || null);
const paidCollection = computed(() => collections.value.find(item => item.status === 'SUCCESS') || null);
const hasBlockingCollection = computed(() => Boolean(findBlockingCollection(collections.value)));

function vehicleEvidenceLabel(code: string): string {
  const key = `shop.purchase.credit.vehicleEvidence.types.${code}`;
  return te(key) ? t(key) : code;
}
function missingEvidenceItems(current: VehicleEvidence | undefined, fallbackImages?: Record<string, string>): string[] {
  if (Array.isArray(current?.missingItems)) return [...current.missingItems];
  const images = fallbackImages || current?.images || {};
  return vehicleEvidenceCodes.filter(code => !images[code]);
}
const vehicleEvidenceMissingText = computed(() => {
  if (!vehicleEvidence.missingItems.length) return '';
  return t('shop.purchase.credit.vehicleEvidence.missing', {
    items: vehicleEvidence.missingItems.map(code => vehicleEvidenceLabel(code)).join('、')
  });
});

const resetVehicleEvidence = () => {
  vehicleEvidence.version = 0;
  vehicleEvidence.images = {};
  vehicleEvidence.missingItems = [];
  vehicleEvidenceError.value = '';
};

const loadVehicleEvidence = async () => {
  if (!order.value) return;
  vehicleEvidenceError.value = '';
  try {
    const current = (await getVehicleEvidence(order.value.orderNo)).data;
    vehicleEvidence.version = current?.version || 0;
    vehicleEvidence.images = { ...(current?.images || {}) };
    vehicleEvidence.missingItems = missingEvidenceItems(current);
  } catch (e: any) {
    vehicleEvidence.version = 0;
    vehicleEvidence.images = {};
    vehicleEvidence.missingItems = [...vehicleEvidenceCodes];
    vehicleEvidenceError.value = t('shop.purchase.credit.vehicleEvidence.loadFailed', {
      message: e?.message || t('shop.purchase.credit.tryLater')
    });
  }
};

const setVehicleEvidencePreview = (code: string, file: File) => {
  if (vehicleEvidencePreviews[code]) URL.revokeObjectURL(vehicleEvidencePreviews[code]);
  vehicleEvidencePreviews[code] = URL.createObjectURL(file);
  vehicleEvidenceFileNames[code] = file.name;
};

const uploadVehicleEvidence = async (file: File, code: VehicleEvidenceCode) => {
  if (!order.value || vehicleEvidenceSaving.value) return;
  vehicleEvidenceSaving.value = true;
  uploadingEvidence[code] = true;
  vehicleEvidenceError.value = '';
  try {
    const prepared = await prepareInstallmentImage(file);
    const receipt = (await uploadInstallmentFile(prepared.file, order.value.orderNo, code)).data;
    const latest = (await saveVehicleEvidence(order.value.orderNo, {
      expectedVersion: vehicleEvidence.version,
      images: { [code]: receipt.evidenceResourceRef }
    })).data;
    vehicleEvidence.version = latest?.version || vehicleEvidence.version;
    vehicleEvidence.images = { ...(latest?.images || {}), [code]: receipt.evidenceResourceRef };
    vehicleEvidence.missingItems = missingEvidenceItems(latest, vehicleEvidence.images);
    setVehicleEvidencePreview(code, prepared.file);
    ElMessage.success(t('shop.purchase.credit.vehicleEvidence.uploaded'));
  } catch (e: any) {
    const imageKey = e instanceof InstallmentImageError ? `shop.installment.errors.${e.code}` : '';
    const message = imageKey && te(imageKey)
      ? t(imageKey)
      : e?.message || t('shop.purchase.credit.tryLater');
    vehicleEvidenceError.value = t('shop.purchase.credit.vehicleEvidence.uploadFailed', { message });
    ElMessage.error(vehicleEvidenceError.value);
  } finally {
    uploadingEvidence[code] = false;
    vehicleEvidenceSaving.value = false;
  }
};

const loadOrder = async (orderId: string) => {
  const res = await getMyOrder(orderId);
  order.value = res.data;
  collections.value = [];
  deliveries.value = [];
  if (order.value.payType === 'FULL') {
    try {
      collections.value = (await getCollections(order.value.orderNo)).data || [];
    } catch {
      collections.value = [];
    }
  }
  try {
    deliveries.value = (await getDeliveries(order.value.orderNo)).data || [];
  } catch {
    deliveries.value = [];
  }
  if (showVehicleEvidence.value) {
    await loadVehicleEvidence();
  } else {
    resetVehicleEvidence();
  }
};

const persistedRequestId = (key: string, prefix: string) => {
  const existing = typeof localStorage !== 'undefined' ? localStorage.getItem(key) : '';
  if (existing) {
    return existing;
  }
  const requestId = purchaseRequestId(prefix);
  if (typeof localStorage !== 'undefined') {
    localStorage.setItem(key, requestId);
  }
  return requestId;
};

const clearPersistedRequestId = (key: string) => {
  if (typeof localStorage !== 'undefined') {
    localStorage.removeItem(key);
  }
};

const chooseOffline = () => {
  payMethod.value = 'OFFLINE';
  paymentError.value = '';
};

const refreshPayment = async () => {
  if (!order.value || paymentBusy.value) {
    return;
  }
  paymentBusy.value = true;
  paymentError.value = '';
  try {
    await loadOrder(String(order.value.orderId));
  } catch {
    paymentError.value = t('shop.order.paymentFailed');
  } finally {
    paymentBusy.value = false;
  }
};

const payOnline = async () => {
  if (!order.value || paymentBusy.value) {
    return;
  }
  paymentBusy.value = true;
  paymentError.value = '';
  payMethod.value = 'ONLINE';
  const requestKey = `shop-full-pay:online:${order.value.orderNo}`;
  try {
    const result = await startOnlineCollection(order.value.orderNo, collections.value, {
      requestId: persistedRequestId(requestKey, 'online')
    });
    clearPersistedRequestId(requestKey);
    if (result.mockCompleted) {
      ElMessage.success(t('shop.purchase.onlinePaymentSuccess'));
    } else if (result.collection.status === 'WAIT_PAY') {
      ElMessage.info(t('shop.purchase.followProvider'));
    }
    await loadOrder(String(order.value.orderId));
  } catch {
    paymentError.value = t('shop.order.paymentFailed');
  } finally {
    paymentBusy.value = false;
  }
};

const recoverOnlinePayment = async (item: Collection) => {
  if (!order.value || paymentBusy.value) {
    return;
  }
  paymentBusy.value = true;
  paymentError.value = '';
  try {
    const result = await recoverOnlineCollection(order.value.orderNo, item);
    if (result.mockCompleted) {
      ElMessage.success(t('shop.purchase.onlinePaymentSuccess'));
    }
    await loadOrder(String(order.value.orderId));
  } catch {
    paymentError.value = t('shop.order.paymentFailed');
  } finally {
    paymentBusy.value = false;
  }
};

const confirmCollection = async (item: Collection, confirmed: boolean) => {
  if (!order.value || decidingCollection.value) {
    return;
  }
  decidingCollection.value = true;
  paymentError.value = '';
  const requestKey = `shop-full-pay:collect:${order.value.orderNo}:${item.collectionId}:${confirmed ? 'confirm' : 'reject'}`;
  try {
    await decideCollection(order.value.orderNo, item.collectionId, {
      requestId: persistedRequestId(requestKey, 'collect'),
      confirmed,
      reason: confirmed ? undefined : 'customer-disputed'
    });
    clearPersistedRequestId(requestKey);
    if (confirmed) {
      ElMessage.success(t('shop.order.collectionConfirmed'));
    } else {
      ElMessage.info(t('shop.order.collectionRejected'));
    }
    await loadOrder(String(order.value.orderId));
  } catch {
    paymentError.value = t('shop.order.paymentFailed');
  } finally {
    decidingCollection.value = false;
  }
};

const confirmDelivery = async (confirmed: boolean) => {
  if (!order.value || !pendingDelivery.value || confirmingDelivery.value) {
    return;
  }
  confirmingDelivery.value = true;
  try {
    await decideDelivery(order.value.orderNo, pendingDelivery.value.deliveryId, {
      requestId: purchaseRequestId('delivery'),
      confirmed,
      reason: confirmed ? undefined : 'customer-disputed'
    });
    if (confirmed) {
      ElMessage.success(t('shop.purchase.deliveryConfirmed'));
    }
    await loadOrder(String(order.value.orderId));
  } catch {
    ElMessage.error(t('shop.purchase.operationFailed'));
  } finally {
    confirmingDelivery.value = false;
  }
};

const goBack = () => {
  router.push({ path: `${SHOP_BASE_PATH}/orders` });
};
const goInstallment = () => {
  if (order.value) router.push(installmentEntryTarget({
    mallOrderNo: order.value.orderNo,
    source: order.value.source,
    orderStatus: order.value.status
  }));
};

const handleCancel = async () => {
  try {
    await ElMessageBox.confirm(t('shop.order.confirmCancel'), {
      confirmButtonText: t('shop.common.confirm'),
      cancelButtonText: t('shop.common.cancel'),
      customClass: 'shop-confirm-box',
      type: 'warning'
    });
  } catch {
    return;
  }
  await cancelOrder(order.value!.orderId);
  ElMessage.success(t('shop.order.cancelled'));
  await loadOrder(String(order.value!.orderId));
};

onMounted(async () => {
  await loadOrder(route.params.orderId as string);
});
</script>

<style lang="scss" scoped>
.order-detail {
  padding-top: 12px;

  &__back {
    margin-bottom: 8px;
    font-size: 15px;
  }

  &__pickup {
    display: flex;
    align-items: center;
    gap: 12px;
    flex-wrap: wrap;
    padding: 16px;

    &-label {
      color: var(--shop-color-text-sub);
    }

    &-code {
      font-size: 30px;
      font-weight: 800;
      letter-spacing: 6px;
      color: var(--shop-color-brand);
    }

    &-hint {
      width: 100%;
      margin: 0;
      color: var(--shop-color-text-sub);
      font-size: 14px;
    }
  }

  &__status {
    margin-left: auto;
    font-weight: 600;

    &.is-unpaid {
      color: var(--shop-color-promo);
    }

    &.is-paid_wait_delivery {
      color: var(--shop-color-success);
    }

    &.is-completed {
      color: var(--shop-color-success);
    }

    &.is-cancelled {
      color: var(--shop-color-text-sub);
    }
  }

  &__block {
    padding: 16px;
    margin-top: 12px;
  }

  &__heading {
    margin: 0 0 10px;
    font-size: 17px;
  }

  &__text {
    margin: 4px 0;
    color: var(--shop-color-text-sub);
  }

  &__delivery-actions {
    display: flex;
    gap: 10px;
    margin-top: 12px;

    .el-button {
      flex: 1;
      margin-left: 0;
    }
  }

  &__item {
    display: flex;
    align-items: center;
    gap: 12px;
    padding: 8px 0;

    img {
      width: 64px;
      height: 64px;
      border-radius: 8px;
      object-fit: cover;
    }

    &-info {
      flex: 1;
      min-width: 0;
    }

    &-name {
      margin: 0 0 4px;
      font-weight: 600;
    }

    &-meta {
      color: var(--shop-color-text-sub);
      font-size: 14px;
    }
  }

  &__amount-row {
    display: flex;
    justify-content: space-between;
    padding: 4px 0;
    color: var(--shop-color-text-sub);

    &--total {
      margin-top: 6px;
      padding-top: 8px;
      border-top: 1px solid var(--shop-color-border);
      color: var(--shop-color-text);
      font-size: 18px;
    }
  }

  &__progress,
  &__cancelled {
    margin-bottom: 12px;
    padding: 16px;
  }

  &__cancelled {
    color: var(--shop-color-text-sub);
    font-weight: 600;
    text-align: center;
  }

  &__payment-actions {
    display: flex;
    gap: 10px;
    margin-top: 12px;

    .el-button {
      flex: 1;
      margin-left: 0;
    }
  }

  &__payment-error {
    margin: 0 0 8px;
    color: var(--shop-color-promo);
    font-size: 14px;
  }

  &__evidence-grid {
    display: grid;
    grid-template-columns: repeat(auto-fit, minmax(140px, 1fr));
    gap: 12px;
    margin: 12px 0;
  }

  &__evidence-error,
  &__evidence-missing {
    margin: 8px 0 0;
    color: var(--shop-color-promo);
    font-size: 14px;
  }

  &__evidence-complete {
    margin: 8px 0 0;
    color: var(--shop-color-success);
    font-size: 14px;
    font-weight: 600;
  }

  &__pickup-inline {
    margin: 8px 0;
  }

  &__pay-btn {
    margin-top: 12px;
  }

  &__installment,
  &__cancel {
    width: 100%;
    margin-top: 12px;
  }
}
</style>
