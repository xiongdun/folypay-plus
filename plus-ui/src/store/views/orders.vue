<template>
  <section class="store-card">
    <h1>{{ t('storeWorkbench.order.title') }}</h1>
    <p class="store-muted">{{ t('storeWorkbench.order.queryHint') }}</p>
    <el-form :model="query" inline @submit.prevent="search">
      <el-form-item :label="t('storeWorkbench.order.orderNo')"><el-input v-model="query.orderNo" clearable /></el-form-item>
      <el-form-item :label="t('storeWorkbench.order.customer')"><el-input v-model="query.customer" clearable /></el-form-item>
      <el-form-item :label="t('storeWorkbench.order.status')">
        <el-select v-model="query.status" clearable class="status-filter"><el-option v-for="status in statuses" :key="status" :label="codeLabel('status', status)" :value="status" /></el-select>
      </el-form-item>
      <el-form-item :label="t('storeWorkbench.order.createdAt')">
        <el-date-picker v-model="dateRange" class="date-filter" type="datetimerange" value-format="YYYY-MM-DDTHH:mm:ss" :start-placeholder="t('storeWorkbench.order.createdAt')" :end-placeholder="t('storeWorkbench.order.updatedAt')" />
      </el-form-item>
      <el-form-item><el-button native-type="submit" type="primary" class="store-tap">{{ t('storeWorkbench.action.search') }}</el-button></el-form-item>
      <el-form-item><el-button class="store-tap" @click="reset">{{ t('storeWorkbench.action.reset') }}</el-button></el-form-item>
    </el-form>
    <StoreOrderList :orders="workbench.orders" :loading="workbench.busy" @view="view" />
  </section>
</template>

<script setup lang="ts">
import { useI18n } from 'vue-i18n';
import StoreOrderList from '@/store/components/StoreOrderList.vue';
import { STORE_BASE_PATH } from '@/store/constants';
import { useStoreErrors } from '@/store/composables/useStoreErrors';
import { useStoreLabels } from '@/store/composables/useStoreLabels';
import { useStoreWorkbench } from '@/store/stores/workbench';

const { t } = useI18n();
const { codeLabel } = useStoreLabels();
const router = useRouter();
const workbench = useStoreWorkbench();
const { handleStoreError } = useStoreErrors();
const query = reactive({ orderNo: '', customer: '', status: '' });
const dateRange = ref<string[]>([]);
const statuses = ['UNPAID', 'PENDING_CREDIT', 'CREDIT_APPROVED', 'DISBURSING', 'REPAYING', 'COMPLETED', 'LOAN_REJECTED', 'CREDIT_REJECTED', 'CANCELLED'];
async function load(): Promise<void> {
  try {
    await workbench.loadOrders({
      orderNo: query.orderNo.trim() || undefined,
      customer: query.customer.trim() || undefined,
      status: query.status || undefined,
      beginTime: dateRange.value?.[0] || undefined,
      endTime: dateRange.value?.[1] || undefined
    });
  } catch (error) { await handleStoreError(error); }
}
async function search(): Promise<void> { await load(); }
async function reset(): Promise<void> { query.orderNo = ''; query.customer = ''; query.status = ''; dateRange.value = []; await search(); }
async function view(orderNo: string): Promise<void> { await router.push(`${STORE_BASE_PATH}/orders/${encodeURIComponent(orderNo)}`); }
onMounted(load);
</script>

<style scoped>
.status-filter { width: 190px; }
.date-filter { width: min(360px, 100%); }
@media (max-width: 480px) {
  .el-form--inline { display: grid; grid-template-columns: minmax(0, 1fr); }
  .el-form--inline :deep(.el-form-item), .status-filter { width: 100%; margin-inline-end: 0; }
  .date-filter { width: 100%; }
}
</style>
