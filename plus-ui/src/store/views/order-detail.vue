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
          <dt>{{ t('storeWorkbench.order.payType') }}</dt><dd>{{ codeLabel('payType', workbench.order.payType) }}</dd>
          <template v-if="isFlowOrder">
            <dt>{{ t('storeWorkbench.order.processNo') }}</dt><dd>{{ workbench.order.processNo || '-' }}</dd>
          </template>
          <template v-if="isLegacyInstallment">
            <dt>{{ t('storeWorkbench.order.vin') }}</dt><dd>{{ workbench.order.vin }}</dd>
          </template>
          <dt>{{ t('storeWorkbench.order.customer') }}</dt><dd>{{ workbench.order.customerName || '-' }}</dd>
          <dt>{{ t('storeWorkbench.order.phone') }}</dt><dd>{{ workbench.order.customerPhone }}</dd>
          <dt>{{ t('storeWorkbench.order.status') }}</dt><dd><el-tag>{{ codeLabel('status', workbench.order.status) }}</el-tag></dd>
          <dt>{{ t('storeWorkbench.order.progress') }}</dt><dd>{{ codeLabel('step', workbench.order.currentStep) }}</dd>
          <template v-if="isAssisted">
            <dt>{{ t('storeWorkbench.order.amount') }}</dt><dd>{{ formatStorePrice(workbench.order.totalAmount) }} MXN</dd>
            <template v-if="workbench.order.payType === 'INSTALLMENT'">
              <dt>{{ t('storeWorkbench.order.downPayment') }}</dt><dd>{{ formatStorePrice(workbench.order.downPayment) }} MXN</dd>
              <dt>{{ t('storeWorkbench.order.installmentAmount') }}</dt><dd>{{ formatStorePrice(workbench.order.installmentAmount) }} MXN</dd>
              <dt>{{ t('storeWorkbench.order.installmentTerm') }}</dt><dd>{{ workbench.order.installmentTerm || '-' }}</dd>
            </template>
            <dt>{{ t('storeWorkbench.order.claimStatus') }}</dt><dd>{{ claimStatusLabel }}</dd>
            <dt v-if="workbench.order.vin">{{ t('storeWorkbench.order.vin') }}</dt><dd v-if="workbench.order.vin">{{ workbench.order.vin }}</dd>
            <dt>{{ t('storeWorkbench.pickup.curpLast4') }}</dt><dd>{{ workbench.order.curpLast4 || t('storeWorkbench.pickup.curpMissing') }}</dd>
            <dt>{{ t('storeWorkbench.order.updatedAt') }}</dt><dd>{{ workbench.order.updatedAt || workbench.order.createTime }}</dd>
          </template>
          <template v-if="!isAssisted">
            <dt>{{ t('storeWorkbench.order.createdAt') }}</dt><dd>{{ workbench.order.createTime }}</dd>
          </template>
        </dl>
        <div v-if="isFlowOrder && workbench.order.processNo" class="store-actions detail-actions">
          <el-button type="primary" class="store-tap" @click="continueHandling">{{ t('storeWorkbench.action.continue') }}</el-button>
        </div>
        <div v-if="isAssisted" class="store-actions detail-actions">
          <el-button class="store-tap" plain :disabled="!claimUrl" @click="copyClaimLink">{{ t('storeWorkbench.created.copyLink') }}</el-button>
          <el-button class="store-tap" plain @click="openResult">{{ t('storeWorkbench.action.result') }}</el-button>
          <el-button v-if="canPickup" type="primary" class="store-tap" @click="pickupOpen = true">{{ t('storeWorkbench.pickup.entry') }}</el-button>
          <el-button v-if="delivered" class="store-tap" @click="openDone">{{ t('storeWorkbench.done.title') }}</el-button>
        </div>
        <p v-if="copyMessage" class="store-success" role="status">{{ copyMessage }}</p>
        <p v-if="copyError" class="store-error" role="alert">{{ copyError }}</p>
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
        <ol v-if="isAssisted && assistedEntries.length" class="store-timeline assisted-timeline">
          <li v-for="entry in assistedEntries" :key="entry.code" :class="{ 'is-reached': entry.reached }">
            <strong>{{ entry.label || codeLabel('step', entry.code) }}</strong>
            <time v-if="entry.occurredAt">{{ entry.occurredAt }}</time>
          </li>
        </ol>
        <ol v-else class="store-timeline">
          <li v-for="event in workbench.order.timeline" :key="event.eventId">
            <strong>{{ event.description || codeLabel('step', event.step) }}</strong>
            <time>{{ formatStoreTime(event.occurredAt, event.occurredAtEpochMs) }}</time>
          </li>
        </ol>
      </section>
      <template v-if="isAssisted">
        <UploadTicketPanel v-if="!terminalAssisted" :order-no="orderNo" :disabled="ticketDisabled" :evidence="workbench.order.evidence" @refresh="load(true)" />
        <EvidenceSummary :evidence="workbench.order.evidence" :locked="evidenceLocked" />
        <section v-if="workbench.precheck && canPickup && pickupBlocked" class="store-card">
          <h2>{{ t('storeWorkbench.pickup.precheckTitle') }}</h2>
          <div v-if="workbench.precheck.missingItems.length" class="delivery-reasons">
            <strong>{{ t('storeWorkbench.delivery.missing') }}</strong>
            <ul><li v-for="item in workbench.precheck.missingItems" :key="item">{{ codeLabel('missing', item) }}</li></ul>
          </div>
          <div v-if="workbench.precheck.blockers.length" class="delivery-reasons">
            <strong>{{ t('storeWorkbench.delivery.blockers') }}</strong>
            <ul><li v-for="item in workbench.precheck.blockers" :key="item">{{ codeLabel('blocker', item) }}</li></ul>
          </div>
        </section>
        <PickupModal
          v-if="workbench.order"
          v-model="pickupOpen"
          :order="workbench.order"
          :precheck="workbench.precheck"
          @confirmed="onPickupConfirmed"
        />
      </template>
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
import PickupModal from '@/store/components/PickupModal.vue';
import UploadTicketPanel from '@/store/components/UploadTicketPanel.vue';
import { STORE_BASE_PATH } from '@/store/constants';
import { useStoreErrors } from '@/store/composables/useStoreErrors';
import { useStoreLabels } from '@/store/composables/useStoreLabels';
import { useStoreWorkbench } from '@/store/stores/workbench';
import { formatStorePrice, formatStoreTime } from '@/store/utils/format';
import { localizedGoodsName, orderSource } from '@/store/utils/order';

const props = defineProps<{ orderNo: string }>();
const { t, locale } = useI18n();
const { codeLabel } = useStoreLabels();
const router = useRouter();
const workbench = useStoreWorkbench();
const { handleStoreError } = useStoreErrors();
const pickupOpen = ref(false);
const copyMessage = ref('');
const copyError = ref('');
const orderNo = computed(() => props.orderNo);
const source = computed(() => (workbench.order ? orderSource(workbench.order) : 'LEGACY_CASH'));
const isFlowOrder = computed(() => source.value === 'FLOW');
const isLegacyCash = computed(() => source.value === 'LEGACY_CASH');
const isLegacyInstallment = computed(() => source.value === 'LEGACY_INSTALLMENT');
const isAssisted = computed(() => source.value === 'ASSISTED');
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
const evidenceLocked = computed(() => workbench.order?.evidence?.status === 'LOCKED' || workbench.order?.evidence?.status === 'CORRECTION' || Boolean(workbench.order?.delivery && !['PENDING', 'FAILED'].includes(workbench.order.delivery.status)));
const terminalAssisted = computed(() => ['COMPLETED', 'CANCELLED', 'CREDIT_REJECTED', 'LOAN_REJECTED'].includes(workbench.order?.status || ''));
const canPickup = computed(() => {
  const current = workbench.order;
  if (!current || !isAssisted.value) return false;
  if (current.payType === 'FULL') return current.status === 'UNPAID';
  return current.status === 'CREDIT_APPROVED';
});
const delivered = computed(() => {
  const current = workbench.order;
  if (!current) return false;
  if (isAssisted.value) {
    return Boolean(current.deliverTime) || ['COMPLETED', 'REPAYING', 'DISBURSING', 'LOAN_REJECTED'].includes(current.status);
  }
  return current.status === 'COMPLETED';
});
const pickupBlocked = computed(() => Boolean(workbench.precheck && !workbench.precheck.canDeliver));
const claimUrl = computed(() => {
  const result = workbench.assistedResult;
  if (result && result.order?.orderNo === orderNo.value) return result.claimUrl || '';
  return '';
});
const assistedEntries = computed(() => {
  const current = workbench.order;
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
const claimStatusLabel = computed(() => {
  const status = workbench.order?.claimStatus;
  if (status === 'CLAIMED') return t('storeWorkbench.order.claimClaimed');
  if (status === 'UNCLAIMED') return t('storeWorkbench.order.claimUnclaimed');
  return '-';
});

async function continueHandling(): Promise<void> {
  const processNo = workbench.order?.processNo;
  if (!processNo) return;
  await router.push({ path: `${STORE_BASE_PATH}/purchase`, query: { processNo } });
}

async function copyClaimLink(): Promise<void> {
  copyMessage.value = '';
  copyError.value = '';
  if (!claimUrl.value) return;
  try {
    if (typeof navigator !== 'undefined' && navigator.clipboard?.writeText) {
      await navigator.clipboard.writeText(claimUrl.value);
    } else if (typeof document !== 'undefined') {
      const input = document.createElement('textarea');
      input.value = claimUrl.value;
      input.setAttribute('readonly', '');
      input.style.position = 'absolute';
      input.style.left = '-9999px';
      document.body.appendChild(input);
      input.select();
      document.execCommand('copy');
      document.body.removeChild(input);
    }
    copyMessage.value = t('storeWorkbench.created.copied');
  } catch {
    copyError.value = t('storeWorkbench.created.copyFailed');
  }
}

async function openResult(): Promise<void> {
  await router.push(`${STORE_BASE_PATH}/orders/${encodeURIComponent(orderNo.value)}/created`);
}
async function openDone(): Promise<void> {
  await router.push(`${STORE_BASE_PATH}/orders/${encodeURIComponent(orderNo.value)}/done`);
}

async function onPickupConfirmed(): Promise<void> {
  await load(true);
  if (delivered.value) {
    await openDone();
  }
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
.assisted-timeline li { color: var(--store-muted); }
.assisted-timeline li.is-reached { color: var(--store-text); }
.assisted-timeline li.is-reached strong { font-weight: 700; }
@media (max-width: 480px) { .detail-fields { grid-template-columns: minmax(0, 1fr); } }
</style>
