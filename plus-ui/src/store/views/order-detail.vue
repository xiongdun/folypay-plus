<template>
  <div v-loading="workbench.busy">
    <section class="store-card">
      <div class="store-actions detail-heading">
        <div><h1>{{ t('storeWorkbench.order.detail') }}</h1><p>{{ orderNo }}</p></div>
        <el-button class="store-tap" @click="load()">{{ t('storeWorkbench.action.refresh') }}</el-button>
      </div>
      <template v-if="workbench.order">
        <dl class="detail-fields">
          <dt>{{ t('storeWorkbench.order.goods') }}</dt>
          <dd>{{ goodsDisplay }}<span v-if="workbench.order.goodsQuantity"> × {{ workbench.order.goodsQuantity }}</span></dd>
          <dt>{{ t('storeWorkbench.order.payType') }}</dt><dd>{{ payTypeLabel }}</dd>
          <template v-if="isFlowOrder">
            <dt>{{ t('storeWorkbench.order.processNo') }}</dt><dd>{{ workbench.order.processNo || '-' }}</dd>
          </template>
          <template v-if="isLegacyInstallment">
            <dt>{{ t('storeWorkbench.order.vin') }}</dt><dd>{{ workbench.order.vin }}</dd>
          </template>
          <dt>{{ t('storeWorkbench.order.customer') }}</dt><dd>{{ workbench.order.customerName }}</dd>
          <dt>{{ t('storeWorkbench.order.phone') }}</dt><dd>{{ workbench.order.customerPhone }}</dd>
          <dt>{{ t('storeWorkbench.order.status') }}</dt><dd><el-tag>{{ codeLabel('status', workbench.order.status) }}</el-tag></dd>
          <dt>{{ t('storeWorkbench.order.progress') }}</dt><dd>{{ codeLabel('step', workbench.order.currentStep) }}</dd>
          <dt>{{ t('storeWorkbench.order.createdAt') }}</dt><dd>{{ workbench.order.createTime }}</dd>
        </dl>
        <div v-if="isFlowOrder && workbench.order.processNo" class="store-actions detail-actions">
          <el-button type="primary" class="store-tap" @click="continueHandling">{{ t('storeWorkbench.action.continue') }}</el-button>
        </div>
        <el-alert
          v-if="isLegacyCash"
          class="legacy-hint"
          type="warning"
          :closable="false"
          :title="t('storeWorkbench.order.legacyCash')"
          :description="t('storeWorkbench.order.legacyCashHint')"
        />
      </template>
      <p v-if="workbench.errorCode === 'FORBIDDEN'" class="store-error" role="alert">{{ t('storeWorkbench.upload.forbidden') }}</p>
    </section>

    <template v-if="workbench.order">
      <section class="store-card">
        <h2>{{ t('storeWorkbench.order.timeline') }}</h2>
        <ol class="store-timeline">
          <li v-for="event in workbench.order.timeline" :key="event.eventId">
            <strong>{{ event.description || codeLabel('step', event.step) }}</strong>
            <time>{{ event.occurredAt }}</time>
          </li>
        </ol>
      </section>
      <template v-if="isLegacyInstallment">
        <UploadTicketPanel :order-no="orderNo" :disabled="ticketDisabled" @refresh="load(true)" />
        <EvidenceSummary :evidence="workbench.order.evidence" :locked="evidenceLocked" />
        <DeliveryPanel :order="workbench.order" />
      </template>
    </template>
  </div>
</template>

<script setup lang="ts">
import { useI18n } from 'vue-i18n';
import DeliveryPanel from '@/store/components/DeliveryPanel.vue';
import EvidenceSummary from '@/store/components/EvidenceSummary.vue';
import UploadTicketPanel from '@/store/components/UploadTicketPanel.vue';
import { STORE_BASE_PATH } from '@/store/constants';
import { useStoreErrors } from '@/store/composables/useStoreErrors';
import { useStoreLabels } from '@/store/composables/useStoreLabels';
import { useStoreWorkbench } from '@/store/stores/workbench';
import { localizedGoodsName, orderSource } from '@/store/utils/order';

const props = defineProps<{ orderNo: string }>();
const { t, locale } = useI18n();
const { codeLabel } = useStoreLabels();
const router = useRouter();
const workbench = useStoreWorkbench();
const { handleStoreError } = useStoreErrors();
const orderNo = computed(() => props.orderNo);
const source = computed(() => (workbench.order ? orderSource(workbench.order) : 'LEGACY_CASH'));
const isFlowOrder = computed(() => source.value === 'FLOW');
const isLegacyCash = computed(() => source.value === 'LEGACY_CASH');
const isLegacyInstallment = computed(() => source.value === 'LEGACY_INSTALLMENT');
const payTypeLabel = computed(() => (workbench.order?.payType ? codeLabel('payType', workbench.order.payType) : '-'));
const goodsDisplay = computed(() => {
  const current = workbench.order;
  if (!current) return '-';
  const name = localizedGoodsName(current, locale.value);
  if (name) return name;
  return isLegacyInstallment.value && current.vin ? current.vin : '-';
});
const ticketDisabled = computed(() =>
  ['SUCCESS', 'CONFIRMED', 'PROCESSING', 'ACCEPTED'].includes(workbench.order?.delivery?.status || '') ||
  ['CANCELLED', 'COMPLETED', 'CREDIT_REJECTED', 'LOAN_REJECTED'].includes(workbench.order?.status || '')
);
const evidenceLocked = computed(() => Boolean(workbench.order?.delivery && !['PENDING', 'FAILED'].includes(workbench.order.delivery.status)));

async function continueHandling(): Promise<void> {
  const processNo = workbench.order?.processNo;
  if (!processNo) return;
  await router.push({ path: `${STORE_BASE_PATH}/purchase`, query: { processNo } });
}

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
.detail-actions { margin-top: 16px; }
.legacy-hint { margin-top: 16px; }
@media (max-width: 480px) { .detail-fields { grid-template-columns: minmax(0, 1fr); } }
</style>
