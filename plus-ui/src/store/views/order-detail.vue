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
          <template v-if="isAssistedFull">
            <dt>{{ t('storeWorkbench.order.paymentStatus') }}</dt>
            <dd>
              <el-tag v-if="latestCollection" :type="collectionTagType">{{ codeLabel('collectionStatus', latestCollection.status) }}</el-tag>
              <span v-else class="store-muted">{{ t('storeWorkbench.collection.unpaidHint') }}</span>
            </dd>
          </template>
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
      <section v-if="isAssistedFull" class="store-card collection-card">
        <div class="store-actions detail-heading">
          <h2>{{ t('storeWorkbench.collection.title') }}</h2>
          <el-button class="store-tap" :disabled="workbench.busy" @click="load()">{{ t('storeWorkbench.collection.refresh') }}</el-button>
        </div>
        <p class="store-muted" role="status">{{ collectionHint }}</p>
        <p v-if="collectionError" class="store-error" role="alert">{{ collectionError }}</p>
        <div v-if="workbench.collections.length" class="collection-list">
          <div v-for="item in workbench.collections" :key="item.collectionId" class="collection-row">
            <div class="collection-row__head">
              <strong>{{ item.sourceType === 'ONLINE' ? t('storeWorkbench.collection.online') : t('storeWorkbench.collection.offline') }}</strong>
              <el-tag :type="collectionTagTypeOf(item.status)">{{ codeLabel('collectionStatus', item.status) }}</el-tag>
            </div>
            <p>{{ t('storeWorkbench.collection.amount') }}: {{ formatStorePrice(item.amount) }} {{ item.currency }}</p>
            <p>{{ t('storeWorkbench.collection.channel') }}: {{ codeLabel('channel', item.channel) }}</p>
            <p v-if="item.provider">{{ t('storeWorkbench.collection.provider') }}: {{ item.provider }}</p>
            <p v-if="item.evidenceRef">{{ t('storeWorkbench.collection.evidenceRef') }}: {{ item.evidenceRef }}</p>
            <p v-if="item.paidAt">{{ t('storeWorkbench.collection.paidAt') }}: {{ formatStoreTime(item.paidAt) }}</p>
            <p v-if="item.failureMessage" class="store-error">{{ t('storeWorkbench.collection.failure') }}: {{ item.failureMessage }}</p>
          </div>
        </div>
        <p v-else class="store-muted">{{ t('storeWorkbench.collection.empty') }}</p>
        <template v-if="canRegisterOffline">
          <h3 class="collection-register-title">{{ t('storeWorkbench.collection.registerTitle') }}</h3>
          <el-form label-position="top" class="collection-form" @submit.prevent="submitOfflineCollection">
            <el-form-item :label="t('storeWorkbench.collection.amount')" required>
              <el-input v-model="offlineForm.amount" inputmode="decimal" autocomplete="off" />
            </el-form-item>
            <el-form-item :label="t('storeWorkbench.collection.currency')" required>
              <el-input v-model="offlineForm.currency" maxlength="3" autocomplete="off" />
            </el-form-item>
            <el-form-item :label="t('storeWorkbench.collection.channel')" required>
              <el-select v-model="offlineForm.channel">
                <el-option :label="codeLabel('channel', 'CASH')" value="CASH" />
                <el-option :label="codeLabel('channel', 'EXTERNAL_POS')" value="EXTERNAL_POS" />
              </el-select>
            </el-form-item>
            <el-form-item :label="t('storeWorkbench.collection.evidenceRef')" required>
              <el-input v-model="offlineForm.evidenceRef" maxlength="500" autocomplete="off" />
            </el-form-item>
            <el-button type="primary" class="store-tap" :loading="workbench.busy" @click="submitOfflineCollection">
              {{ t('storeWorkbench.collection.register') }}
            </el-button>
          </el-form>
        </template>
      </section>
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
        <UploadTicketPanel v-if="!terminalAssisted" :order-no="orderNo" :disabled="ticketDisabled" @refresh="load(true)" />
        <EvidenceSummary :evidence="workbench.order.evidence" :order-no="orderNo" :locked="evidenceLocked" />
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
        <EvidenceSummary :evidence="workbench.order.evidence" :order-no="orderNo" :locked="evidenceLocked" />
        <DeliveryPanel :order="workbench.order" />
      </template>
    </template>
  </div>
</template>

<script setup lang="ts">
import { useI18n } from 'vue-i18n';
import { ElMessage } from 'element-plus';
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
const collectionError = ref('');
const offlineForm = reactive({ amount: '', currency: 'MXN', channel: 'CASH', evidenceRef: '' });
const orderNo = computed(() => props.orderNo);
const source = computed(() => (workbench.order ? orderSource(workbench.order) : 'LEGACY_CASH'));
const isFlowOrder = computed(() => source.value === 'FLOW');
const isLegacyCash = computed(() => source.value === 'LEGACY_CASH');
const isLegacyInstallment = computed(() => source.value === 'LEGACY_INSTALLMENT');
const isAssisted = computed(() => source.value === 'ASSISTED');
const isAssistedFull = computed(() => isAssisted.value && workbench.order?.payType === 'FULL');
const latestCollection = computed(() => workbench.collections[0] || null);
const hasSuccessCollection = computed(() => workbench.collections.some(item => item.status === 'SUCCESS'));
const hasOpenCollection = computed(() => workbench.collections.some(item =>
  ['WAIT_CONFIRM', 'CREATED', 'WAIT_PAY', 'PROCESSING', 'UNKNOWN', 'RECOVERING'].includes(item.status)));
const canRegisterOffline = computed(() => isAssistedFull.value
  && workbench.order?.status === 'UNPAID'
  && !hasSuccessCollection.value
  && !hasOpenCollection.value);
const collectionHint = computed(() => {
  if (hasSuccessCollection.value) return t('storeWorkbench.collection.successHint');
  if (hasOpenCollection.value) return t('storeWorkbench.collection.pendingHint');
  return t('storeWorkbench.collection.unpaidHint');
});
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
function collectionTagTypeOf(status: string): 'success' | 'danger' | 'warning' {
  if (status === 'SUCCESS') return 'success';
  if (['FAILED', 'EXPIRED', 'VOID'].includes(status)) return 'danger';
  return 'warning';
}
const collectionTagType = computed(() => latestCollection.value ? collectionTagTypeOf(latestCollection.value.status) : 'warning');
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

async function submitOfflineCollection(): Promise<void> {
  if (!orderNo.value || workbench.busy) return;
  collectionError.value = '';
  const amount = Number(offlineForm.amount);
  if (!Number.isFinite(amount) || amount <= 0) {
    collectionError.value = t('storeWorkbench.collection.amountInvalid');
    return;
  }
  const currency = offlineForm.currency.trim().toUpperCase();
  if (!currency) {
    collectionError.value = t('storeWorkbench.collection.amountInvalid');
    return;
  }
  const evidenceRef = offlineForm.evidenceRef.trim();
  if (!evidenceRef) {
    collectionError.value = t('storeWorkbench.collection.evidenceRefRequired');
    return;
  }
  try {
    await workbench.registerOfflineCollection(orderNo.value, {
      amount,
      currency,
      channel: offlineForm.channel,
      evidenceRef
    });
    offlineForm.evidenceRef = '';
    ElMessage.success(t('storeWorkbench.collection.registered'));
    await load(true);
  } catch (error) {
    collectionError.value = t('storeWorkbench.collection.registerFailed');
    await handleStoreError(error);
  }
}

async function load(silent = false): Promise<void> {
  try {
    await workbench.loadOrder(orderNo.value, silent);
    if (!offlineForm.amount && workbench.order?.totalAmount !== undefined && workbench.order?.totalAmount !== null) {
      offlineForm.amount = String(workbench.order.totalAmount);
    }
  } catch (error) { await handleStoreError(error); }
}
watch(orderNo, () => {
  offlineForm.amount = '';
  collectionError.value = '';
  return load();
});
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
.collection-list { display: grid; gap: 10px; margin-top: 10px; }
.collection-row { padding: 10px; border: 1px solid var(--store-border, #e5e7eb); border-radius: 8px; }
.collection-row__head { display: flex; justify-content: space-between; align-items: center; gap: 8px; margin-bottom: 6px; }
.collection-row p { margin: 2px 0; overflow-wrap: anywhere; }
.collection-register-title { margin: 16px 0 8px; font-size: 16px; }
.collection-form { max-width: 420px; }
@media (max-width: 480px) { .detail-fields { grid-template-columns: minmax(0, 1fr); } }
</style>
