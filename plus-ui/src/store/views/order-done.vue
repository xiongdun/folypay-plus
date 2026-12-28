<template>
  <div v-loading="workbench.busy">
    <section class="store-card">
      <div class="store-actions done-heading no-print">
        <div>
          <h1>{{ t('storeWorkbench.done.title') }}</h1>
          <p class="store-muted">{{ t('storeWorkbench.done.subtitle') }}</p>
        </div>
        <div class="store-actions">
          <el-button type="primary" class="store-tap" @click="printPage">{{ t('storeWorkbench.done.print') }}</el-button>
          <el-button class="store-tap" @click="load">{{ t('storeWorkbench.action.refresh') }}</el-button>
        </div>
      </div>
      <template v-if="order">
        <dl class="detail-fields">
          <dt>{{ t('storeWorkbench.order.orderNo') }}</dt><dd><strong>{{ order.orderNo }}</strong></dd>
          <dt>{{ t('storeWorkbench.order.goods') }}</dt><dd>{{ goodsDisplay }}</dd>
          <dt>{{ t('storeWorkbench.order.payType') }}</dt><dd>{{ codeLabel('payType', order.payType) }}</dd>
          <dt>{{ t('storeWorkbench.order.customer') }}</dt><dd>{{ order.customerName || '-' }}</dd>
          <dt>{{ t('storeWorkbench.order.phone') }}</dt><dd>{{ order.customerPhone }}</dd>
          <dt>{{ t('storeWorkbench.order.vin') }}</dt><dd>{{ order.vin || '-' }}</dd>
          <dt>{{ t('storeWorkbench.created.amount') }}</dt><dd>{{ formatStorePrice(order.totalAmount) }} MXN</dd>
          <dt v-if="order.downPayment">{{ t('storeWorkbench.order.downPayment') }}</dt><dd v-if="order.downPayment">{{ formatStorePrice(order.downPayment) }} MXN</dd>
          <dt v-if="order.installmentTerm">{{ t('storeWorkbench.order.installmentTerm') }}</dt><dd v-if="order.installmentTerm">{{ order.installmentTerm }}</dd>
          <dt>{{ t('storeWorkbench.order.status') }}</dt><dd><el-tag :type="doneState.tagType">{{ codeLabel('status', order.status) }}</el-tag></dd>
          <dt>{{ t('storeWorkbench.order.createdAt') }}</dt><dd>{{ order.createTime }}</dd>
        </dl>
        <el-alert v-if="doneState" class="done-status" :type="doneState.alertType" :title="t(doneState.titleKey)" :description="t(doneState.hintKey)" :closable="false" show-icon />
        <section v-if="entries.length" class="done-timeline">
          <h2>{{ t('storeWorkbench.order.timeline') }}</h2>
          <ol class="assisted-timeline">
            <li v-for="entry in entries" :key="entry.code" :class="{ 'is-reached': entry.reached }">
              <strong>{{ entry.label || codeLabel('step', entry.code) }}</strong>
              <time v-if="entry.occurredAt">{{ entry.occurredAt }}</time>
            </li>
          </ol>
        </section>
      </template>
      <p v-else-if="errorMessage" class="store-error no-print" role="alert">{{ errorMessage }}</p>
      <div class="store-actions done-actions no-print">
        <el-button class="store-tap" @click="backDetail">{{ t('storeWorkbench.done.backDetail') }}</el-button>
      </div>
    </section>
  </div>
</template>

<script setup lang="ts">
import { useI18n } from 'vue-i18n';
import { STORE_BASE_PATH } from '@/store/constants';
import { useStoreErrors } from '@/store/composables/useStoreErrors';
import { useStoreLabels } from '@/store/composables/useStoreLabels';
import { useStoreWorkbench } from '@/store/stores/workbench';
import { formatStorePrice, formatStoreTime } from '@/store/utils/format';
import { localizedGoodsName } from '@/store/utils/order';

const props = defineProps<{ orderNo: string }>();
const { t, locale } = useI18n();
const { codeLabel } = useStoreLabels();
const router = useRouter();
const workbench = useStoreWorkbench();
const { handleStoreError } = useStoreErrors();
const errorMessage = ref('');
const order = computed(() => workbench.order?.orderNo === props.orderNo ? workbench.order : null);
const entries = computed(() => {
  const current = order.value;
  if (!current) return [];
  if (current.timelineEntries?.length) {
    return current.timelineEntries.map(entry => ({
      code: entry.code,
      label: entry.label,
      occurredAt: formatStoreTime(entry.occurredAt, entry.occurredAtEpochMs),
      reached: entry.reached
    }));
  }
  return current.timeline.map(entry => ({
    code: entry.eventId,
    label: entry.description || '',
    occurredAt: formatStoreTime(entry.occurredAt, entry.occurredAtEpochMs),
    reached: entry.reached
  }));
});
const doneState = computed(() => {
  const current = order.value;
  if (!current) return null;
  if (current.payType === 'FULL') {
    return { tagType: 'success' as const, alertType: 'success' as const, titleKey: 'storeWorkbench.done.fullSuccess', hintKey: 'storeWorkbench.done.fullSuccessHint' };
  }
  if (current.status === 'LOAN_REJECTED' || current.delivery?.status === 'FAILED') {
    return { tagType: 'danger' as const, alertType: 'error' as const, titleKey: 'storeWorkbench.done.loanFailed', hintKey: 'storeWorkbench.done.loanFailedHint' };
  }
  if (current.status === 'REPAYING' || current.status === 'COMPLETED') {
    return { tagType: 'success' as const, alertType: 'success' as const, titleKey: 'storeWorkbench.done.loanSuccess', hintKey: 'storeWorkbench.done.loanSuccessHint' };
  }
  if (current.status === 'DISBURSING' || current.status === 'CREDIT_APPROVED' || current.status === 'UNPAID') {
    return { tagType: 'warning' as const, alertType: 'warning' as const, titleKey: 'storeWorkbench.done.loanProcessing', hintKey: 'storeWorkbench.done.loanProcessingHint' };
  }
  return { tagType: 'warning' as const, alertType: 'warning' as const, titleKey: 'storeWorkbench.done.loanProcessing', hintKey: 'storeWorkbench.done.loanProcessingHint' };
});
const goodsDisplay = computed(() => {
  const current = order.value;
  if (!current) return '-';
  return localizedGoodsName(current, locale.value) || '-';
});

async function load(): Promise<void> {
  errorMessage.value = '';
  try { await workbench.loadOrder(props.orderNo); } catch (error) {
    if (!(await handleStoreError(error))) errorMessage.value = error instanceof Error ? error.message : String(error);
  }
}
function printPage(): void {
  if (typeof window !== 'undefined') window.print();
}
async function backDetail(): Promise<void> {
  await router.push(`${STORE_BASE_PATH}/orders/${encodeURIComponent(props.orderNo)}`);
}
onMounted(load);
</script>

<style scoped>
.done-heading { justify-content: space-between; margin-bottom: 16px; }
.detail-fields { display: grid; grid-template-columns: minmax(100px, auto) minmax(0, 1fr); gap: 8px 16px; }
.detail-fields dd { margin: 0; overflow-wrap: anywhere; }
.assisted-timeline { margin: 8px 0 0; padding-left: 20px; line-height: 1.8; }
.assisted-timeline li { color: var(--store-muted); }
.assisted-timeline li.is-reached { color: var(--store-text); font-weight: 500; }
.assisted-timeline time { display: block; color: var(--store-muted); font-size: 13px; font-weight: 400; }
.done-status { margin-top: 16px; }
.done-actions { margin-top: 16px; }
@media (max-width: 480px) { .detail-fields { grid-template-columns: minmax(0, 1fr); } }
@media print {
  .no-print { display: none !important; }
  .store-card { box-shadow: none; border: 0; }
}
</style>
