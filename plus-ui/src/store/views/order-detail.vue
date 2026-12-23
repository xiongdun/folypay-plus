<template>
  <div v-loading="workbench.busy">
    <section class="store-card">
      <div class="store-actions detail-heading">
        <div><h1>{{ t('storeWorkbench.order.detail') }}</h1><p>{{ orderNo }}</p></div>
        <el-button class="store-tap" @click="load()">{{ t('storeWorkbench.action.refresh') }}</el-button>
      </div>
      <template v-if="workbench.order">
        <dl class="detail-fields">
          <dt>{{ t('storeWorkbench.order.goods') }}</dt><dd>{{ workbench.order.vin }}</dd>
          <dt>{{ t('storeWorkbench.order.customer') }}</dt><dd>{{ workbench.order.customerName }}</dd>
          <dt>{{ t('storeWorkbench.order.phone') }}</dt><dd>{{ workbench.order.customerPhone }}</dd>
          <dt>{{ t('storeWorkbench.order.status') }}</dt><dd><el-tag>{{ codeLabel('status', workbench.order.status) }}</el-tag></dd>
          <dt>{{ t('storeWorkbench.order.progress') }}</dt><dd>{{ codeLabel('step', workbench.order.currentStep) }}</dd>
          <dt>{{ t('storeWorkbench.order.createdAt') }}</dt><dd>{{ workbench.order.createTime }}</dd>
        </dl>
      </template>
      <p v-if="workbench.errorCode === 'FORBIDDEN'" class="store-error" role="alert">{{ t('storeWorkbench.upload.forbidden') }}</p>
    </section>

    <template v-if="workbench.order">
      <section class="store-card">
        <h2>{{ t('storeWorkbench.order.timeline') }}</h2>
        <ol class="store-timeline">
          <li v-for="event in workbench.order.timeline" :key="event.eventId"><strong>{{ codeLabel('step', event.step) }} · {{ codeLabel('status', event.status) }}</strong><time>{{ event.occurredAt }}</time></li>
        </ol>
      </section>
      <UploadTicketPanel :order-no="orderNo" :disabled="ticketDisabled" @refresh="load(true)" />
      <EvidenceSummary :evidence="workbench.order.evidence" :locked="evidenceLocked" />
      <DeliveryPanel :order="workbench.order" />
    </template>
  </div>
</template>

<script setup lang="ts">
import { useI18n } from 'vue-i18n';
import DeliveryPanel from '@/store/components/DeliveryPanel.vue';
import EvidenceSummary from '@/store/components/EvidenceSummary.vue';
import UploadTicketPanel from '@/store/components/UploadTicketPanel.vue';
import { useStoreErrors } from '@/store/composables/useStoreErrors';
import { useStoreLabels } from '@/store/composables/useStoreLabels';
import { useStoreWorkbench } from '@/store/stores/workbench';

const props = defineProps<{ orderNo: string }>();
const { t } = useI18n();
const { codeLabel } = useStoreLabels();
const workbench = useStoreWorkbench();
const { handleStoreError } = useStoreErrors();
const orderNo = computed(() => props.orderNo);
const ticketDisabled = computed(() =>
  ['SUCCESS', 'CONFIRMED', 'PROCESSING', 'ACCEPTED'].includes(workbench.order?.delivery?.status || '') ||
  ['CANCELLED', 'COMPLETED', 'CREDIT_REJECTED', 'LOAN_REJECTED'].includes(workbench.order?.status || '')
);
const evidenceLocked = computed(() => Boolean(workbench.order?.delivery && !['PENDING', 'FAILED'].includes(workbench.order.delivery.status)));

async function load(silent = false): Promise<void> {
  try { await workbench.loadOrder(orderNo.value, silent); } catch (error) { await handleStoreError(error); }
}
watch(orderNo, () => load());
onMounted(() => load());
</script>

<style scoped>
.detail-heading { justify-content: space-between; }
.detail-fields { display: grid; grid-template-columns: minmax(100px, auto) minmax(0, 1fr); gap: 8px 16px; }
.detail-fields dd { margin: 0; overflow-wrap: anywhere; }
@media (max-width: 480px) { .detail-fields { grid-template-columns: minmax(0, 1fr); } }
</style>
