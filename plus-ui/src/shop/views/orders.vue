<template>
  <div class="shop-page orders">
    <div class="shop-container">
      <h1 class="orders__title">{{ t('shop.order.listTitle') }}</h1>

      <!-- 状态筛选 -->
      <div class="orders__tabs">
        <button class="orders__tab shop-tap" :class="{ 'is-active': !status }" @click="changeStatus(undefined)">
          {{ t('shop.common.viewAll') }}
        </button>
        <button v-for="item in statusList" :key="item.value" class="orders__tab shop-tap" :class="{ 'is-active': status === item.value }" @click="changeStatus(item.value)">
          {{ t(item.label) }}
        </button>
      </div>

      <section v-if="pendingClaims.length || claimError || pendingClaimsFailed" class="orders__claims shop-card" aria-live="polite">
        <h2>{{ t('shop.order.pendingClaimTitle') }}</h2>
        <p class="orders__claim-hint">{{ t('shop.order.pendingClaimHint') }}</p>
        <p v-if="claimError" class="orders__claim-error" role="alert">{{ claimError }}</p>
        <p v-if="pendingClaimsFailed" class="orders__claim-error" role="alert">
          {{ t('shop.order.pendingClaimLoadFailed') }}
          <el-button class="shop-tap" size="small" link type="primary" @click="loadPendingClaims">
            {{ t('shop.order.retry') }}
          </el-button>
        </p>
        <article v-for="claim in pendingClaims" :key="claim.orderNo" class="orders__claim">
          <div class="orders__claim-info">
            <strong>{{ localizedGoods(claim) || claim.orderNo }}</strong>
            <span>{{ t('shop.order.orderNo') }}: {{ claim.orderNo }}</span>
            <span v-if="claim.storeName">{{ claim.storeName }}</span>
            <span v-if="claim.totalAmount" class="shop-price">{{ formatPrice(claim.totalAmount) }}</span>
          </div>
          <el-button
            class="shop-tap"
            type="primary"
            :loading="claimingOrderNo === claim.orderNo"
            :disabled="!!claimingOrderNo"
            @click="claimOrder(claim)"
          >
            {{ t('shop.order.claimPending') }}
          </el-button>
        </article>
      </section>

      <div v-loading="loading" class="orders__list">
        <div v-for="order in orders" :key="order.orderId" class="orders__item shop-card" @click="goDetail(order)">
          <div class="orders__item-head">
            <span class="orders__no">{{ order.orderNo }}</span>
            <span class="orders__status" :class="`is-${orderDisplayStatus(order).toLowerCase()}`">{{ orderStatusLabel(orderDisplayStatus(order)) }}</span>
          </div>
          <div class="orders__items">
            <img v-for="item in order.items.slice(0, 4)" :key="item.orderItemId" :src="item.imageUrl" :alt="item.goodsNameEs" />
          </div>
          <p class="orders__store">{{ orderName(order.storeNameEs, order.storeNameZh, order.storeNameEn) }}</p>
          <div class="orders__item-foot">
            <span>{{ t('shop.checkout.total') }}: <b class="shop-price">{{ formatPrice(order.totalAmount) }}</b></span>
            <el-button
              v-if="orderDisplayStatus(order) === 'UNPAID'"
              class="shop-tap"
              size="small"
              plain
              @click.stop="handleCancel(order)"
            >
              {{ t('shop.order.cancelOrder') }}
            </el-button>
          </div>
        </div>
        <el-empty v-if="!loading && !orders.length" :description="t('shop.order.empty')" />

        <el-button v-if="hasMore" class="orders__more shop-tap" plain :loading="loading" @click="loadMore">
          {{ t('shop.common.viewAll') }}
        </el-button>
      </div>
    </div>
  </div>
</template>

<script setup lang="ts">
import { useI18n } from 'vue-i18n';
import { ElMessage, ElMessageBox } from 'element-plus/es';
import { cancelOrder, getMyOrders } from '@/shop/api';
import * as purchaseApi from '@/shop/purchase/api';
import type { AppOrder } from '@/shop/api/types';
import type { Collection, PendingAssistedOrder } from '@/shop/purchase/types';
import { customerOrderStatus } from '@/shop/purchase/next-step';
import { formatPrice } from '@/shop/utils/format';
import { orderName } from '@/shop/utils/names';
import { SHOP_BASE_PATH } from '@/shop/constants';
import { useShopLabels } from '@/shop/composables/useShopLabels';

/**
 * 我的订单:按状态筛选、分页加载、取消待付款订单;只显示登录客户本人的订单
 */
const { t, locale } = useI18n();
const { orderStatusLabel } = useShopLabels();
const router = useRouter();

const PAGE_SIZE = 10;
const statusList = [
  { value: 'UNPAID', label: 'shop.order.unpaid' },
  { value: 'COMPLETED', label: 'shop.order.completed' },
  { value: 'CANCELLED', label: 'shop.order.cancelled' }
];

const orders = ref<AppOrder[]>([]);
const collectionsByOrder = reactive<Record<string, Collection[]>>({});
const status = ref<string | undefined>();
const pageNum = ref(1);
const total = ref(0);
const loading = ref(false);
const pendingClaims = ref<PendingAssistedOrder[]>([]);
const claimError = ref('');
const pendingClaimsFailed = ref(false);
const claimingOrderNo = ref('');
const hasMore = computed(() => orders.value.length < total.value);
const orderDisplayStatus = (order: AppOrder) =>
  customerOrderStatus(order, collectionsByOrder[order.orderNo] || []);

const goDetail = (order: AppOrder) => {
  router.push({ name: 'ShopOrderDetail', params: { orderId: order.orderId } });
};

function localizedGoods(claim: PendingAssistedOrder): string {
  const lang = (locale.value || '').toLowerCase();
  if (lang.startsWith('zh')) return claim.goodsNameZh || claim.goodsNameEs || claim.goodsNameEn || '';
  if (lang.startsWith('en')) return claim.goodsNameEn || claim.goodsNameEs || claim.goodsNameZh || '';
  return claim.goodsNameEs || claim.goodsNameZh || claim.goodsNameEn || '';
}

function claimRequestId(orderNo: string): string {
  const key = `assisted-claim:${orderNo}`;
  const existing = typeof localStorage !== 'undefined' ? localStorage.getItem(key) : '';
  if (existing) return existing;
  const requestId = purchaseApi.purchaseRequestId('claim');
  if (typeof localStorage !== 'undefined') localStorage.setItem(key, requestId);
  return requestId;
}

function safeShopPath(path?: string): string | null {
  return path && path.startsWith('/shop/') && !path.startsWith('//') && !path.includes('\\') ? path : null;
}

async function loadPendingClaims(): Promise<void> {
  pendingClaimsFailed.value = false;
  try {
    pendingClaims.value = (await purchaseApi.getPendingAssistedOrders()).data || [];
  } catch {
    // 待认领读取失败不影响普通订单列表
    pendingClaims.value = [];
    pendingClaimsFailed.value = true;
  }
}

async function claimOrder(item: PendingAssistedOrder): Promise<void> {
  if (claimingOrderNo.value) return;
  claimingOrderNo.value = item.orderNo;
  claimError.value = '';
  const key = `assisted-claim:${item.orderNo}`;
  try {
    const result = (await purchaseApi.claimAssistedOrder(item.orderNo, claimRequestId(item.orderNo))).data;
    if (typeof localStorage !== 'undefined') localStorage.removeItem(key);
    const target = safeShopPath(result.nextPath)
      || (result.payType === 'FULL' ? `/shop/orders/${encodeURIComponent(item.orderNo)}` : `/shop/purchase/credit/${encodeURIComponent(item.orderNo)}`);
    await router.push(target);
  } catch (error) {
    const message = error instanceof Error ? error.message : '';
    claimError.value = /不存在|无权访问|not found|access/i.test(message)
      ? t('shop.order.claimNotFound')
      : t('shop.order.claimFailed');
    await loadPendingClaims();
  } finally {
    claimingOrderNo.value = '';
  }
}

const fetchPage = async (page: number) => {
  loading.value = true;
  try {
    const res = await getMyOrders(status.value, page, PAGE_SIZE);
    const rows = res.data?.rows || [];
    await Promise.all(rows
      .filter(order => order.payType === 'FULL' && order.status === 'UNPAID')
      .map(async order => {
        try {
          collectionsByOrder[order.orderNo] = (await purchaseApi.getCollections(order.orderNo)).data || [];
        } catch {
          collectionsByOrder[order.orderNo] = [];
        }
      }));
    orders.value = page === 1 ? rows : orders.value.concat(rows);
    total.value = res.data?.total || 0;
    pageNum.value = page;
  } finally {
    loading.value = false;
  }
};

const changeStatus = (value: string | undefined) => {
  status.value = value;
  fetchPage(1);
};

const loadMore = () => {
  if (!loading.value && hasMore.value) {
    fetchPage(pageNum.value + 1);
  }
};

const handleCancel = async (order: AppOrder) => {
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
  await cancelOrder(order.orderId);
  ElMessage.success(t('shop.order.cancelled'));
  fetchPage(1);
};

onMounted(() => {
  fetchPage(1);
  void loadPendingClaims();
});
</script>

<style lang="scss" scoped>
.orders {
  padding-top: 12px;

  &__title {
    margin: 0 0 12px;
    font-size: 22px;
  }

  &__claims {
    display: grid;
    gap: 10px;
    margin-bottom: 16px;
    padding: 16px;
    border-radius: 12px;

    h2 {
      margin: 0;
      font-size: 18px;
    }
  }

  &__claim-hint {
    margin: 0;
    color: var(--shop-color-text-sub);
  }

  &__claim {
    display: flex;
    align-items: center;
    justify-content: space-between;
    flex-wrap: wrap;
    gap: 12px;
    padding: 12px;
    border: 1px solid var(--shop-color-border);
    border-radius: 10px;

    &-info {
      display: grid;
      gap: 2px;
      min-width: 0;
    }
  }

  &__claim-error {
    margin: 0;
    color: var(--shop-color-promo);
  }

  &__tabs {
    display: flex;
    gap: 8px;
    overflow-x: auto;
    padding-bottom: 10px;
  }

  &__tab {
    flex: 0 0 auto;
    padding: 0 16px;
    border: 1px solid var(--shop-color-border);
    border-radius: 22px;
    background-color: var(--shop-color-card);
    color: var(--shop-color-text);
    font-size: 14px;
    cursor: pointer;

    &.is-active {
      border-color: var(--shop-color-brand);
      color: var(--shop-color-brand);
      font-weight: 600;
    }
  }

  &__list {
    min-height: 160px;
    display: grid;
    gap: 12px;
  }

  &__item {
    padding: 12px 16px;
    cursor: pointer;

    &-head,
    &-foot {
      display: flex;
      align-items: center;
      justify-content: space-between;
      gap: 10px;
    }

    &-foot {
      margin-top: 8px;
    }
  }

  &__no {
    color: var(--shop-color-text-sub);
    font-size: 13px;
  }

  &__status {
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

  &__items {
    display: flex;
    gap: 8px;
    margin: 10px 0;

    img {
      width: 60px;
      height: 60px;
      border-radius: 8px;
      object-fit: cover;
    }
  }

  &__store {
    margin: 0;
    color: var(--shop-color-text-sub);
    font-size: 14px;
  }

  &__more {
    justify-self: center;
    padding: 0 32px;
  }

  @media (min-width: 768px) {
    &__list {
      grid-template-columns: 1fr 1fr;
    }
  }
}
</style>
