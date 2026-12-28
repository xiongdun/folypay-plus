<template>
  <div class="shop-page installment-list">
    <div class="shop-container installment-list__container">
      <h1>{{ t('shop.installment.listTitle') }}</h1>

      <section v-if="pendingClaims.length || claimError" class="shop-card installment-list__claims" aria-live="polite">
        <h2>{{ t('shop.installment.pendingClaim.title') }}</h2>
        <p class="installment-list__claim-hint">{{ t('shop.installment.pendingClaim.hint') }}</p>
        <p v-if="claimError" class="installment-list__claim-error" role="alert">{{ claimError }}</p>
        <article v-for="claim in pendingClaims" :key="claim.orderNo" class="installment-list__claim">
          <div>
            <strong>{{ localizedGoods(claim) || claim.orderNo }}</strong>
            <span>{{ t('shop.installment.orderNo') }}: {{ claim.orderNo }}</span>
            <span v-if="claim.storeName">{{ claim.storeName }}</span>
            <span class="shop-price">{{ formatPrice(claim.totalAmount) }}</span>
          </div>
          <el-button class="shop-tap" type="primary" :loading="claimingOrderNo === claim.orderNo" :disabled="!!claimingOrderNo" @click="claimOrder(claim)">
            {{ t('shop.installment.pendingClaim.claimAction') }}
          </el-button>
        </article>
      </section>

      <div v-loading="loading" class="installment-list__items">
        <button v-for="item in rows" :key="item.mallOrderNo" type="button" class="installment-list__item shop-card shop-tap" @click="open(item)">
          <span class="installment-list__order">{{ t('shop.installment.orderNo') }}: {{ item.mallOrderNo }}</span>
          <strong>{{ orderStatusLabel(item.orderStatus) }}</strong>
          <span class="shop-price">{{ formatPrice(item.totalAmount) }}</span>
          <span class="installment-list__hint">{{ t(installmentEntryHintKey(item)) }} <span aria-hidden="true">→</span></span>
          <small>{{ formatDateTime(item.createTime) }}</small>
        </button>
        <el-empty v-if="!loading && !rows.length && !loadFailed" :description="t('shop.installment.empty')" />
        <el-result v-if="loadFailed" icon="warning" :title="t('shop.installment.errors.LOAD_FAILED')">
          <template #extra><el-button class="shop-tap" @click="load(1)">{{ t('shop.installment.retry') }}</el-button></template>
        </el-result>
      </div>
      <el-button v-if="rows.length < total" class="shop-tap installment-list__more" plain :loading="loading" @click="load(page + 1)">
        {{ t('shop.common.viewAll') }}
      </el-button>
    </div>
  </div>
</template>

<script setup lang="ts">
import { useI18n } from 'vue-i18n';
import { useRouter } from 'vue-router';
import { getMyInstallments } from '@/shop/installment/api';
import { installmentEntryHintKey, installmentEntryTarget } from '@/shop/installment/routing';
import type { InstallmentListItem } from '@/shop/installment/types';
import * as purchaseApi from '@/shop/purchase/api';
import type { PendingAssistedOrder } from '@/shop/purchase/types';
import { formatDateTime, formatPrice } from '@/shop/utils/format';
import { useShopLabels } from '@/shop/composables/useShopLabels';

const { t, locale } = useI18n();
const { orderStatusLabel } = useShopLabels();
const router = useRouter();
const rows = ref<InstallmentListItem[]>([]);
const pendingClaims = ref<PendingAssistedOrder[]>([]);
const claimError = ref('');
const claimingOrderNo = ref('');
const loading = ref(false);
const loadFailed = ref(false);
const total = ref(0);
const page = ref(1);
const pageSize = 20;

async function load(target: number) {
  if (loading.value) return;
  loading.value = true;
  loadFailed.value = false;
  try {
    const response = await getMyInstallments(target, pageSize);
    const data = response.data;
    const fetched = data.rows || [];
    rows.value = target === 1 ? fetched : rows.value.concat(fetched);
    total.value = data.total || 0;
    page.value = target;
  } catch {
    loadFailed.value = true;
  } finally {
    loading.value = false;
  }
}

function open(item: InstallmentListItem) {
  router.push(installmentEntryTarget(item));
}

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
  try {
    pendingClaims.value = (await purchaseApi.getPendingAssistedOrders()).data || [];
  } catch {
    pendingClaims.value = [];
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
      ? t('shop.installment.pendingClaim.notFound')
      : t('shop.installment.pendingClaim.failed');
    await loadPendingClaims();
  } finally {
    claimingOrderNo.value = '';
  }
}

onMounted(() => {
  void load(1);
  void loadPendingClaims();
});
</script>

<style lang="scss" scoped>
.installment-list {
  box-sizing: border-box;
  padding: 12px 0 24px;
  &__container { max-width: 960px; overflow-x: clip; }
  h1 { margin: 0 0 16px; font-size: 22px; }
  &__items { display: grid; gap: 12px; min-height: 120px; }
  &__item { display: grid; grid-template-columns: minmax(0, 2fr) minmax(100px, 1fr) minmax(80px, 1fr); align-items: center; gap: 8px 16px; box-sizing: border-box; width: 100%; min-width: 0; padding: 16px; border: 0; color: var(--shop-color-text); text-align: left; cursor: pointer; }
  &__item > * { min-width: 0; overflow-wrap: anywhere; }
  &__hint { grid-column: 1 / -1; color: var(--shop-color-brand); font-weight: 600; }
  &__item small { grid-column: 1 / -1; color: var(--shop-color-text-sub); }
  &__order { font-weight: 600; }
  &__claims { display: grid; gap: 10px; margin-bottom: 16px; padding: 16px; border-radius: 12px; }
  &__claims h2 { margin: 0; font-size: 18px; }
  &__claim-hint { margin: 0; color: var(--shop-color-text-sub); }
  &__claim { display: flex; align-items: center; justify-content: space-between; gap: 12px; flex-wrap: wrap; padding: 12px; border: 1px solid var(--shop-color-border); border-radius: 10px; }
  &__claim > div { display: grid; gap: 2px; min-width: 0; }
  &__claim-error { margin: 0; color: var(--shop-color-promo); }
  &__more { display: flex; margin: 16px auto 0; }
  @media (min-width: 768px) { &__items { grid-template-columns: repeat(2, minmax(0, 1fr)); } }
  @media (max-width: 480px) { &__item { grid-template-columns: minmax(0, 1fr); } }
}
</style>
