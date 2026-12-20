<template>
  <section class="store-card">
    <div class="store-actions pickup-heading"><h1>{{ t('storeWorkbench.order.pickupTitle') }}</h1><el-button class="store-tap" :loading="workbench.busy" @click="load">{{ t('storeWorkbench.action.refresh') }}</el-button></div>
    <StoreOrderList :orders="workbench.orders" :loading="workbench.busy" @view="view" />
  </section>
</template>

<script setup lang="ts">
import { useI18n } from 'vue-i18n';
import StoreOrderList from '@/store/components/StoreOrderList.vue';
import { STORE_BASE_PATH } from '@/store/constants';
import { useStoreErrors } from '@/store/composables/useStoreErrors';
import { useStoreWorkbench } from '@/store/stores/workbench';

const { t } = useI18n();
const router = useRouter();
const workbench = useStoreWorkbench();
const { handleStoreError } = useStoreErrors();
async function load(): Promise<void> {
  try { await workbench.loadOrders({ pickupOnly: true }); }
  catch (error) { await handleStoreError(error); }
}
async function view(orderNo: string): Promise<void> { await router.push(`${STORE_BASE_PATH}/orders/${encodeURIComponent(orderNo)}`); }
onMounted(load);
</script>

<style scoped>.pickup-heading { justify-content: space-between; margin-bottom: 16px; }</style>
