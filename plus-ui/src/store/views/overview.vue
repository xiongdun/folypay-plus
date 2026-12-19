<template>
  <section class="store-card">
    <div class="store-actions overview-heading">
      <div><h1>{{ t('storeWorkbench.overview.title') }}</h1><p class="store-muted">{{ session.currentStore?.storeName }}</p></div>
      <el-button class="store-tap" :loading="workbench.busy" @click="load">{{ t('storeWorkbench.action.refresh') }}</el-button>
    </div>
    <div class="store-stat-grid">
      <div v-for="item in stats" :key="item.label" class="store-stat"><span>{{ t(item.label) }}</span><strong>{{ item.value }}</strong></div>
    </div>
    <router-link :to="`${STORE_BASE_PATH}/orders/new`" class="store-tap overview-create"><el-button type="primary" class="store-tap">{{ t('storeWorkbench.nav.create') }}</el-button></router-link>
  </section>
</template>

<script setup lang="ts">
import { useI18n } from 'vue-i18n';
import { STORE_BASE_PATH } from '@/store/constants';
import { useStoreErrors } from '@/store/composables/useStoreErrors';
import { useStoreSession } from '@/store/stores/session';
import { useStoreWorkbench } from '@/store/stores/workbench';

const { t } = useI18n();
const session = useStoreSession();
const workbench = useStoreWorkbench();
const { handleStoreError } = useStoreErrors();
const stats = computed(() => [
  { label: 'storeWorkbench.overview.total', value: workbench.overview?.totalOrders ?? '-' },
  { label: 'storeWorkbench.overview.applications', value: workbench.overview?.pendingCredit ?? '-' },
  { label: 'storeWorkbench.overview.pickups', value: workbench.overview?.readyToDeliver ?? '-' },
  { label: 'storeWorkbench.overview.processing', value: workbench.overview?.disbursing ?? '-' },
  { label: 'storeWorkbench.overview.delivered', value: workbench.overview?.repaying ?? '-' }
]);
async function load(): Promise<void> {
  try { await workbench.loadOverview(); } catch (error) { await handleStoreError(error); }
}
onMounted(load);
</script>

<style scoped>
.overview-heading { justify-content: space-between; margin-bottom: 20px; }
.overview-create { display: inline-flex; margin-top: 16px; text-decoration: none; }
</style>
