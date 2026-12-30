<template>
  <div>
    <section class="store-card">
      <div class="store-actions overview-heading">
        <div><h1>{{ t('storeWorkbench.overview.title') }}</h1><p class="store-muted">{{ session.currentStore?.storeName }}</p></div>
        <div class="store-actions">
          <el-button class="store-tap" :loading="workbench.busy" @click="load">{{ t('storeWorkbench.action.refresh') }}</el-button>
          <router-link :to="`${STORE_BASE_PATH}/orders/new`" class="overview-create">
            <el-button type="primary" class="store-tap">{{ t('storeWorkbench.nav.create') }}</el-button>
          </router-link>
        </div>
      </div>
      <div class="store-stat-grid overview-stats">
        <div v-for="item in stats" :key="item.label" class="store-stat" :data-kpi="item.kpi">
          <span>{{ t(item.label) }}</span>
          <strong>{{ item.value }}</strong>
        </div>
      </div>
      <p v-if="loadError" class="store-error" role="alert">{{ loadError }}</p>
    </section>

    <section class="store-card overview-orders">
      <h2>{{ t('storeWorkbench.overview.inProgress') }}</h2>
      <p class="store-muted">{{ t('storeWorkbench.overview.inProgressHint') }}</p>
      <div v-if="inProgress.length" class="overview-table-wrap">
        <table class="overview-table">
          <thead>
            <tr>
              <th>{{ t('storeWorkbench.order.orderNo') }}</th>
              <th>{{ t('storeWorkbench.order.customer') }}</th>
              <th>{{ t('storeWorkbench.order.phone') }}</th>
              <th>{{ t('storeWorkbench.order.goods') }}</th>
              <th>{{ t('storeWorkbench.order.payType') }}</th>
              <th>{{ t('storeWorkbench.order.status') }}</th>
              <th>{{ t('storeWorkbench.order.updatedAt') }}</th>
              <th>{{ t('storeWorkbench.order.actions') }}</th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="order in inProgress" :key="order.orderNo">
              <td><strong>{{ order.orderNo }}</strong></td>
              <td>{{ order.customerName || '-' }}</td>
              <td>{{ order.customerPhone }}</td>
              <td>{{ goodsLabel(order) }}</td>
              <td>{{ codeLabel('payType', order.payType) }}</td>
              <td><el-tag>{{ codeLabel('status', order.status) }}</el-tag></td>
              <td>{{ order.updatedAt || order.createTime }}</td>
              <td class="overview-row-actions">
                <el-button size="small" class="store-tap" type="primary" plain @click="viewDetail(order.orderNo)">{{ t('storeWorkbench.action.view') }}</el-button>
                <el-button v-if="order.source === 'STORE_ASSISTED'" size="small" class="store-tap" plain @click="viewResult(order.orderNo)">{{ t('storeWorkbench.action.result') }}</el-button>
              </td>
            </tr>
          </tbody>
        </table>
      </div>
      <el-empty v-else :description="t('storeWorkbench.overview.noInProgress')" />
    </section>
  </div>
</template>

<script setup lang="ts">
import { useI18n } from 'vue-i18n';
import type { StoreOrderSummary } from '@/store/api/types';
import { STORE_BASE_PATH } from '@/store/constants';
import { useStoreErrors } from '@/store/composables/useStoreErrors';
import { useStoreLabels } from '@/store/composables/useStoreLabels';
import { useStoreSession } from '@/store/stores/session';
import { useStoreWorkbench } from '@/store/stores/workbench';
import { localizedGoodsName } from '@/store/utils/order';

const { t, locale } = useI18n();
const { codeLabel } = useStoreLabels();
const router = useRouter();
const session = useStoreSession();
const workbench = useStoreWorkbench();
const { handleStoreError } = useStoreErrors();
const loadError = ref('');
const stats = computed(() => [
  { kpi: 'today', label: 'storeWorkbench.overview.todayAssisted', value: workbench.overview?.todayAssistedOrders ?? '-' },
  { kpi: 'pending', label: 'storeWorkbench.overview.pendingCustomer', value: workbench.overview?.pendingCustomerAction ?? '-' },
  { kpi: 'pickup', label: 'storeWorkbench.overview.readyPickup', value: workbench.overview?.readyForPickup ?? '-' },
  { kpi: 'delivered', label: 'storeWorkbench.overview.deliveredMonth', value: workbench.overview?.deliveredThisMonth ?? '-' }
]);
const inProgress = computed<StoreOrderSummary[]>(() => workbench.overview?.inProgressOrders || []);

function goodsLabel(order: StoreOrderSummary): string {
  return localizedGoodsName(order, locale.value) || '-';
}
async function viewDetail(orderNo: string): Promise<void> {
  await router.push(`${STORE_BASE_PATH}/orders/${encodeURIComponent(orderNo)}`);
}
async function viewResult(orderNo: string): Promise<void> {
  await router.push(`${STORE_BASE_PATH}/orders/${encodeURIComponent(orderNo)}/created`);
}
async function load(): Promise<void> {
  loadError.value = '';
  try { await workbench.loadOverview(); } catch (error) {
    if (!(await handleStoreError(error))) loadError.value = error instanceof Error ? error.message : String(error);
  }
}
onMounted(load);
</script>

<style scoped>
.overview-heading { justify-content: space-between; margin-bottom: 20px; }
.overview-create { display: inline-flex; text-decoration: none; }
.overview-stats { grid-template-columns: repeat(4, minmax(0, 1fr)); }
.overview-orders { margin-top: 16px; }
.overview-table-wrap { overflow-x: auto; margin-top: 12px; }
.overview-table { width: 100%; min-width: 760px; border-collapse: collapse; }
.overview-table th, .overview-table td { padding: 10px 8px; border-bottom: 1px solid var(--store-border); text-align: left; vertical-align: top; }
.overview-table th { color: var(--store-muted); font-size: 13px; font-weight: 600; white-space: nowrap; }
.overview-row-actions { display: flex; gap: 6px; flex-wrap: wrap; }
.overview-table td { overflow-wrap: anywhere; }
@media (max-width: 960px) { .overview-stats { grid-template-columns: repeat(2, minmax(0, 1fr)); } }
@media (max-width: 480px) { .overview-stats { grid-template-columns: minmax(0, 1fr); } }
</style>
