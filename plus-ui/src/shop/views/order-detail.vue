<template>
  <div class="shop-page order-detail">
    <div class="shop-container">
      <el-button class="order-detail__back shop-tap" link @click="goBack">
        <el-icon><ArrowLeft /></el-icon>
        {{ t('shop.common.back') }}
      </el-button>

      <template v-if="order">
        <!-- 取货码 -->
        <section class="order-detail__pickup shop-card">
          <span class="order-detail__pickup-label">{{ t('shop.order.pickupCode') }}</span>
          <span class="order-detail__pickup-code">{{ order.pickupCode }}</span>
          <span class="order-detail__status" :class="`is-${orderDisplayStatus.toLowerCase()}`">{{ orderStatusLabel(orderDisplayStatus) }}</span>
          <p v-if="orderDisplayStatus === 'UNPAID'" class="order-detail__hint">{{ t('shop.order.payAtStore') }}</p>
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
          v-if="orderDisplayStatus === 'UNPAID'"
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
import { ArrowLeft } from '@element-plus/icons-vue';
import { ElMessage, ElMessageBox } from 'element-plus/es';
import { cancelOrder, getMyOrder } from '@/shop/api';
import { decideDelivery, getCollections, getDeliveries, purchaseRequestId } from '@/shop/purchase/api';
import type { AppOrder } from '@/shop/api/types';
import type { Collection, Delivery } from '@/shop/purchase/types';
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
const { t } = useI18n();
const { orderStatusLabel } = useShopLabels();
const route = useRoute();
const router = useRouter();

const order = ref<AppOrder | null>(null);
const collections = ref<Collection[]>([]);
const deliveries = ref<Delivery[]>([]);
const confirmingDelivery = ref(false);
const pendingDelivery = computed(() =>
  deliveries.value.find(item => item.status === 'WAIT_CUSTOMER_CONFIRM') || null);
const orderDisplayStatus = computed(() => order.value
  ? customerOrderStatus(order.value, collections.value)
  : '');

const loadOrder = async (orderId: string) => {
  const res = await getMyOrder(orderId);
  order.value = res.data;
  collections.value = [];
  deliveries.value = [];
  if (order.value.payType === 'FULL' && order.value.status === 'UNPAID') {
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

  &__installment,
  &__cancel {
    width: 100%;
    margin-top: 12px;
  }
}
</style>
