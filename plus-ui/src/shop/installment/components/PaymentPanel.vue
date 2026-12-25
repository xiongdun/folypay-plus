<template>
  <section class="payment-panel shop-card">
    <div class="payment-panel__header">
      <h2>{{ t('shop.installment.payment.title') }}</h2>
      <el-button class="shop-tap" plain :loading="store.paymentLoading" @click="refreshAll">
        {{ t('shop.installment.payment.refreshAll') }}
      </el-button>
    </div>

    <el-alert v-if="store.errorCode" type="error" :title="errorText(store.errorCode)" :closable="false" show-icon />
    <el-alert v-if="store.paymentsStale" type="warning" :title="t('shop.installment.payment.stale')" :closable="false" show-icon />
    <el-alert v-if="paymentReturn && !anyFinalSuccess" type="warning" :title="t('shop.installment.payment.externalPending')" :closable="false" show-icon />
    <p class="payment-panel__hint" role="note">{{ t('shop.installment.payment.waitServer') }}</p>
    <p v-if="store.paymentPollingExhausted && hasPollingPayment" class="payment-panel__pending" role="status">
      {{ t('shop.installment.payment.pollStopped') }}
    </p>

    <div v-for="section in sections" :key="section.key" class="payment-panel__section">
      <h3>{{ section.title }}</h3>
      <p v-if="store.paymentLoading && !section.payments.length" role="status">{{ t('shop.installment.payment.loading') }}</p>
      <p v-else-if="!section.payments.length" class="payment-panel__empty">{{ t('shop.installment.payment.noPayments') }}</p>

      <article
        v-for="payment in section.payments"
        :key="payment.paymentNo"
        class="payment-panel__card"
        :class="`is-${viewState(payment)}`"
      >
        <header class="payment-panel__card-head">
          <div class="payment-panel__identity">
            <span>{{ t('shop.installment.payment.paymentNo') }}: {{ payment.paymentNo }}</span>
            <span v-if="payment.channel">{{ t('shop.installment.payment.channel') }}: {{ channelText(payment.channel) }}</span>
          </div>
          <el-tag :type="tagType(viewState(payment))" effect="plain">{{ stateLabel(payment) }}</el-tag>
        </header>

        <p v-if="viewState(payment) === 'pending' && payment.status === 'UNKNOWN'" class="payment-panel__warning" role="status">
          {{ t('shop.installment.payment.serverUnconfirmed') }}
        </p>
        <p v-if="viewState(payment) === 'unconfirmed'" class="payment-panel__warning" role="status">
          {{ t('shop.installment.payment.serverUnconfirmed') }}
        </p>
        <p v-if="viewState(payment) === 'stale'" class="payment-panel__warning" role="status">
          {{ t('shop.installment.payment.stale') }}
        </p>
        <p v-if="isExpired(payment)" class="payment-panel__expired" role="status">
          {{ t('shop.installment.payment.expired') }} — {{ t('shop.installment.payment.expiredHint') }}
        </p>

        <dl class="payment-panel__amounts">
          <div>
            <dt>{{ t('shop.installment.payment.amount') }}</dt>
            <dd>{{ formatAmount(payment.amount, payment.currency) }}</dd>
          </div>
          <div>
            <dt>{{ t('shop.installment.payment.fee') }}</dt>
            <dd>{{ formatAmount(payment.feeAmount, payment.currency) }}</dd>
          </div>
          <div>
            <dt>{{ t('shop.installment.payment.tax') }}</dt>
            <dd>{{ formatAmount(payment.taxAmount, payment.currency) }}</dd>
          </div>
          <div>
            <dt>{{ t('shop.installment.payment.received') }}</dt>
            <dd>{{ formatAmount(payment.receivedAmount, payment.currency) }}</dd>
          </div>
          <div v-if="payment.periodNo">
            <dt>{{ t('shop.installment.payment.period') }}</dt>
            <dd>#{{ payment.periodNo }}</dd>
          </div>
          <div v-if="payment.validUntil">
            <dt>{{ t('shop.installment.payment.validUntil') }}</dt>
            <dd>{{ formatDateTime(payment.validUntil) }}</dd>
          </div>
          <div v-if="payment.localPostingStatus">
            <dt>{{ t('shop.installment.payment.localPosting') }}</dt>
            <dd>{{ postingText(payment.localPostingStatus) }}</dd>
          </div>
          <div v-if="payment.manualReviewStatus">
            <dt>{{ t('shop.installment.payment.manualReview') }}</dt>
            <dd>{{ manualReviewText(payment.manualReviewStatus) }}</dd>
          </div>
        </dl>

        <p v-if="postingNotice(payment)" class="payment-panel__warning" role="status">{{ postingNotice(payment) }}</p>
        <p v-if="manualReviewNotice(payment)" class="payment-panel__manual-review" role="status">{{ manualReviewNotice(payment) }}</p>
        <p v-if="payment.manualReviewStatus === 'RESOLVED' && payment.manualReviewReason" class="payment-panel__manual-review-reason">
          {{ t('shop.installment.payment.manualReviewReason', { reason: payment.manualReviewReason }) }}
        </p>
        <p v-if="payment.failureMessage" class="payment-panel__failure" role="alert">{{ payment.failureMessage }}</p>

        <div v-if="payment.referenceNo" class="payment-panel__reference">
          <span>{{ t('shop.installment.payment.referenceNo') }}: <strong>{{ payment.referenceNo }}</strong></span>
          <el-button link type="primary" @click="copyReference(payment)">
            {{ copiedPaymentNo === payment.paymentNo ? t('shop.installment.payment.copied') : t('shop.installment.payment.copy') }}
          </el-button>
        </div>

        <p v-if="payment.paymentInstruction" class="payment-panel__instruction">{{ payment.paymentInstruction }}</p>

        <div class="payment-panel__actions">
          <el-button
            v-if="payUrlOf(payment)"
            class="shop-tap"
            type="primary"
            tag="a"
            :href="payUrlOf(payment)"
            target="_blank"
            rel="noopener noreferrer"
          >
            {{ t('shop.installment.payment.payUrl') }}
          </el-button>
          <el-button class="shop-tap" plain :loading="store.paymentLoading" @click="refreshPayment(payment)">
            {{ t('shop.installment.payment.refresh') }}
          </el-button>
          <el-button
            v-if="isPaymentRecoverable(payment, now) || payment.status === 'SUCCESS' && payment.finalFlag !== 'Y'"
            class="shop-tap"
            plain
            :loading="store.paymentActing"
            @click="recoverPayment(payment)"
          >
            {{ t('shop.installment.payment.query') }}
          </el-button>
          <el-button
            v-if="needsPaymentPostingRetry(payment)"
            class="shop-tap"
            plain
            :loading="store.paymentActing"
            @click="recoverPayment(payment)"
          >
            {{ t('shop.installment.payment.retryPosting') }}
          </el-button>
        </div>
      </article>

      <div v-if="section.key === 'down' && canCreateDownPayment" class="payment-panel__form">
        <label class="payment-panel__field">
          <span>{{ t('shop.installment.payment.channel') }}</span>
          <el-select v-model="downChannel" class="payment-panel__select" :aria-label="t('shop.installment.payment.selectChannel')">
            <el-option v-for="item in channels" :key="item" :label="channelText(item)" :value="item" />
          </el-select>
        </label>
        <el-button class="shop-tap" type="primary" :loading="store.paymentActing" @click="submitDownPayment">
          {{ t('shop.installment.payment.createDownPayment') }}
        </el-button>
      </div>

      <div v-if="section.key === 'repay' && canStartRepayment" class="payment-panel__form payment-panel__form--repay">
        <label class="payment-panel__field">
          <span>{{ t('shop.installment.payment.period') }}</span>
          <el-select
            v-model="selectedPeriod"
            class="payment-panel__select"
            clearable
            :placeholder="t('shop.installment.payment.periodPlaceholder')"
            :aria-label="t('shop.installment.payment.period')"
            @change="onPeriodChange"
          >
            <el-option
              v-for="item in repaymentSchedules"
              :key="item.period"
              :label="periodLabel(item)"
              :value="item.period"
              :disabled="!isPeriodPayable(item)"
            />
          </el-select>
        </label>
        <label class="payment-panel__field">
          <span>{{ t('shop.installment.payment.amount') }}</span>
          <el-input-number
            v-model="repayAmount"
            class="payment-panel__amount-input"
            :min="0"
            :precision="2"
            :step="100"
            :controls="false"
            :aria-label="t('shop.installment.payment.amount')"
          />
        </label>
        <label class="payment-panel__field">
          <span>{{ t('shop.installment.payment.channel') }}</span>
          <el-select v-model="repayChannel" class="payment-panel__select" :aria-label="t('shop.installment.payment.selectChannel')">
            <el-option v-for="item in channels" :key="item" :label="channelText(item)" :value="item" />
          </el-select>
        </label>
        <el-button
          class="shop-tap"
          type="primary"
          :loading="store.paymentActing"
          :disabled="repaymentLoanSettled || repaymentTotalOutstanding <= 0"
          @click="submitRepayment"
        >
          {{ t('shop.installment.payment.createRepayment') }}
        </el-button>
        <el-button
          class="shop-tap"
          type="warning"
          plain
          :disabled="!canEarlyRepayment"
          :loading="store.paymentActing"
          @click="confirmEarlyRepayment"
        >
          {{ t('shop.installment.payment.earlyRepayment') }}
        </el-button>
      </div>
      <p v-if="section.key === 'repay' && earlyRepaymentDisabledHint" class="payment-panel__warning" role="status">
        {{ earlyRepaymentDisabledHint }}
      </p>
      <p v-if="section.key === 'repay' && repaymentSchedules.length" class="payment-panel__hint">
        {{ t('shop.installment.payment.repayHint') }}
      </p>
    </div>
  </section>
</template>

<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref } from 'vue';
import { useRoute } from 'vue-router';
import { useI18n } from 'vue-i18n';
import { ElMessageBox } from 'element-plus/es';
import { useInstallmentStore } from '@/shop/store/installment';
import {
  isPaymentExpired,
  isPaymentFinalSuccess,
  isPaymentPolling,
  isPaymentRecoverable,
  isPeriodPayable,
  isRepaymentPaymentBlocking,
  needsPaymentPostingRetry,
  payableOutstanding,
  paymentViewState,
  safeControlledUrl
} from '@/shop/installment/presentation';
import type { InstallmentPayment, RepaymentScheduleItem } from '@/shop/installment/types';
import { formatDate, formatDateTime, formatPrice } from '@/shop/utils/format';
import { useShopLabels } from '@/shop/composables/useShopLabels';

const { t, te } = useI18n();
const { codeLabel } = useShopLabels();
const route = useRoute();
const store = useInstallmentStore();
const channels = ['SPEI', 'OXXO', 'CARD', 'PAY_PAGE'];
const downChannel = ref('PAY_PAGE');
const repayChannel = ref('SPEI');
const repayAmount = ref(0);
const selectedPeriod = ref<number | undefined>(undefined);
const copiedPaymentNo = ref('');
const now = ref(Date.now());
let clock: ReturnType<typeof setInterval> | undefined;
let copiedTimer: ReturnType<typeof setTimeout> | undefined;

const paymentReturn = computed(() => ['payment', 'paymentResult', 'pay'].some(key => route.query[key] !== undefined));
const step = computed(() => store.journey?.currentStep || '');
const repaymentVisible = computed(() => ['REPAYMENT', 'COMPLETED'].includes(step.value));
const repaymentSchedules = computed<RepaymentScheduleItem[]>(() => store.repaymentPlan?.schedules || []);
const hasPollingPayment = computed(() => store.payments.some(item => isPaymentPolling(item.status)));

function acceptedTime(payment: InstallmentPayment): number {
  const time = new Date(payment.acceptedTime || payment.queriedAt || '').getTime();
  return Number.isFinite(time) ? time : 0;
}

const downPayments = computed(() => store.payments
  .filter(item => item.paymentType === 'DOWN_PAYMENT')
  .toSorted((left, right) => acceptedTime(right) - acceptedTime(left)));
const repaymentPayments = computed(() => store.payments
  .filter(item => item.paymentType === 'REPAYMENT')
  .toSorted((left, right) => acceptedTime(right) - acceptedTime(left)));

const sections = computed(() => [
  { key: 'down', title: t('shop.installment.payment.downPaymentTitle'), payments: downPayments.value },
  ...(repaymentVisible.value
    ? [{ key: 'repay', title: t('shop.installment.payment.repaymentTitle'), payments: repaymentPayments.value }]
    : [])
]);

const anyFinalSuccess = computed(() => store.payments.some(item => isPaymentFinalSuccess(item)));

function isTerminalPayment(payment: InstallmentPayment): boolean {
  return isPaymentFinalSuccess(payment) || payment.status === 'FAILED' || isPaymentExpired(payment, now.value);
}

const canCreateDownPayment = computed(() => step.value === 'DOWN_PAYMENT'
  && !!store.journey?.allowedActions.includes('PAY_DOWN_PAYMENT')
  && !store.paymentLoading
  && !downPayments.value.some(item => !isTerminalPayment(item))
  && !downPayments.value.some(item => isPaymentFinalSuccess(item))
  && downPayments.value.every(item => item.status === 'FAILED' || isPaymentExpired(item, now.value))
  && (!store.journey?.downPaymentPaymentNo || downPayments.value.length > 0));

const canStartRepayment = computed(() => repaymentVisible.value && !!store.journey?.allowedActions.includes('START_REPAYMENT'));
const repaymentCurrency = computed(() => store.repaymentPlan?.currency || 'MXN');
const repaymentTotalOutstanding = computed(() => payableOutstanding(repaymentSchedules.value));
const repaymentLoanSettled = computed(() => ['SETTLED', 'EARLY_SETTLED', 'TERMINATED']
  .includes(store.repaymentPlan?.loanStatus || ''));
const hasUnsettledRepaymentPayment = computed(() => repaymentPayments.value
  .some(item => isRepaymentPaymentBlocking(item, now.value)));
const canEarlyRepayment = computed(() => canStartRepayment.value
  && store.journey?.orderStatus === 'REPAYING'
  && !repaymentLoanSettled.value
  && repaymentTotalOutstanding.value > 0
  && !hasUnsettledRepaymentPayment.value
  && !store.paymentActing);
const earlyRepaymentDisabledHint = computed(() => {
  if (!canStartRepayment.value || canEarlyRepayment.value || store.paymentActing) return '';
  if (repaymentLoanSettled.value) {
    return te('shop.installment.payment.earlyRepaymentSettled')
      ? t('shop.installment.payment.earlyRepaymentSettled') : '';
  }
  if (store.journey?.orderStatus !== 'REPAYING') {
    return te('shop.installment.payment.earlyRepaymentUnavailable')
      ? t('shop.installment.payment.earlyRepaymentUnavailable') : '';
  }
  if (store.repaymentPlan && repaymentTotalOutstanding.value <= 0) {
    return te('shop.installment.payment.earlyRepaymentNoOutstanding')
      ? t('shop.installment.payment.earlyRepaymentNoOutstanding') : '';
  }
  if (hasUnsettledRepaymentPayment.value) {
    return te('shop.installment.payment.earlyRepaymentPendingPayment')
      ? t('shop.installment.payment.earlyRepaymentPendingPayment') : '';
  }
  return '';
});

function errorText(code: string): string {
  const key = `shop.installment.errors.${code}`;
  return te(key) ? t(key) : t('shop.installment.errors.REQUEST_FAILED');
}

function viewState(payment: InstallmentPayment): ReturnType<typeof paymentViewState> {
  return paymentViewState(payment, { stale: store.paymentsStale, now: now.value });
}

function stateLabel(payment: InstallmentPayment): string {
  const state = viewState(payment);
  if (state === 'success') return t('shop.installment.payment.success');
  if (state === 'failed') return t('shop.installment.payment.failed');
  if (state === 'expired') return t('shop.installment.payment.expiredState');
  if (state === 'unconfirmed') return t('shop.installment.payment.unconfirmed');
  if (state === 'stale') return t('shop.installment.payment.stale');
  const key = `shop.installment.payment.statuses.${payment.status}`;
  return te(key) ? t(key) : t('shop.installment.payment.pending');
}

function tagType(state: ReturnType<typeof paymentViewState>): 'success' | 'danger' | 'warning' | 'info' {
  if (state === 'success') return 'success';
  if (state === 'failed') return 'danger';
  if (state === 'expired') return 'info';
  return 'warning';
}

function isExpired(payment: InstallmentPayment): boolean {
  return isPaymentExpired(payment, now.value) && viewState(payment) !== 'success';
}

function channelText(channel?: string): string {
  if (!channel) return '-';
  const key = `shop.installment.payment.channels.${channel}`;
  return te(key) ? t(key) : channel;
}

function postingText(status: string): string {
  const key = `shop.installment.payment.postingStatuses.${status}`;
  return te(key) ? t(key) : status;
}

function manualReviewText(status: string): string {
  const key = `shop.installment.payment.manualReviewStatuses.${status}`;
  return te(key) ? t(key) : status;
}

function manualReviewNotice(payment: InstallmentPayment): string {
  if (!isPaymentFinalSuccess(payment) || payment.manualReviewStatus !== 'RESOLVED') return '';
  return t('shop.installment.payment.manualReviewResolved');
}

function postingNotice(payment: InstallmentPayment): string {
  if (!isPaymentFinalSuccess(payment)) return '';
  if (['POSTED', 'SUCCESS'].includes(payment.localPostingStatus || '')) return t('shop.installment.payment.postingSuccess');
  if (payment.localPostingStatus === 'FAILED') return t('shop.installment.payment.postingFailed');
  if (payment.localPostingStatus) return t('shop.installment.payment.postingPending');
  return t('shop.installment.payment.postingPending');
}

function formatAmount(value?: number, currency?: string): string {
  if (value === undefined || value === null) return '-';
  const price = formatPrice(value);
  return currency ? `${price} ${currency}` : price || '-';
}

function payUrlOf(payment: InstallmentPayment): string {
  if (isPaymentFinalSuccess(payment)) return '';
  if (viewState(payment) === 'success' || viewState(payment) === 'failed' || viewState(payment) === 'expired') return '';
  if (isPaymentExpired(payment, now.value)) return '';
  return safeControlledUrl(payment.payUrl);
}

function periodLabel(item: RepaymentScheduleItem): string {
  return `#${item.period} · ${formatDate(item.dueDate)} · ${formatPrice(item.remainAmount)} · ${codeLabel('installmentScheduleStatus', item.bizStatus)}`;
}

function onPeriodChange(value: number | undefined) {
  selectedPeriod.value = value;
  if (value === undefined) return;
  const item = repaymentSchedules.value.find(entry => entry.period === value);
  if (item) repayAmount.value = Number(item.remainAmount) || 0;
}

async function copyReference(payment: InstallmentPayment) {
  if (!payment.referenceNo) return;
  try {
    if (typeof navigator === 'undefined' || !navigator.clipboard?.writeText) return;
    await navigator.clipboard.writeText(payment.referenceNo);
    copiedPaymentNo.value = payment.paymentNo;
    if (copiedTimer !== undefined) clearTimeout(copiedTimer);
    copiedTimer = setTimeout(() => {
      if (copiedPaymentNo.value === payment.paymentNo) copiedPaymentNo.value = '';
    }, 2000);
  } catch {
    copiedPaymentNo.value = '';
  }
}

async function reloadPayments() {
  await store.loadPayments('DOWN_PAYMENT');
  if (repaymentVisible.value) {
    await store.loadPayments('REPAYMENT');
    await store.loadRepaymentPlan();
  }
}

async function refreshAll() {
  if (!store.journey) return;
  await store.refresh({ drafts: false, background: true });
  await reloadPayments();
  if (paymentReturn.value) {
    const value = route.query.payment;
    await store.recoverExternalReturn(typeof value === 'string' ? value : undefined);
  } else if (store.payments.some(item => isPaymentRecoverable(item, now.value))) {
    await store.recoverExternalReturn();
  }
}

async function refreshPayment(payment: InstallmentPayment) {
  const refreshed = await store.refreshPayment(payment.paymentNo);
  if (refreshed) {
    await store.refresh({ drafts: false, background: true });
    if (repaymentVisible.value) await store.loadRepaymentPlan();
  }
}

async function recoverPayment(payment: InstallmentPayment) {
  await store.recoverPayment(payment.paymentNo);
}

async function submitDownPayment() {
  await store.startDownPayment(downChannel.value);
}

async function submitRepayment() {
  const accepted = await store.startRepayment({
    amount: repayAmount.value,
    channel: repayChannel.value,
    periodNo: selectedPeriod.value,
    billNo: store.repaymentPlan?.billNo || store.journey?.billNo
  });
  if (accepted) {
    selectedPeriod.value = undefined;
    repayAmount.value = 0;
  }
}

function earlyRepaymentConfirmMessage(): string {
  return t('shop.installment.payment.earlyRepaymentConfirm', {
    amount: formatAmount(repaymentTotalOutstanding.value, repaymentCurrency.value),
    channel: channelText(repayChannel.value)
  });
}

async function confirmEarlyRepayment() {
  if (!canEarlyRepayment.value) return;
  try {
    await ElMessageBox.confirm(earlyRepaymentConfirmMessage(), t('shop.installment.payment.earlyRepaymentTitle'), {
      confirmButtonText: t('shop.installment.payment.earlyRepaymentConfirmAction'),
      cancelButtonText: t('shop.common.cancel'),
      customClass: 'shop-confirm-box',
      type: 'warning'
    });
  } catch {
    return;
  }
  if (!canEarlyRepayment.value) return;
  const accepted = await store.startRepayment({
    amount: repaymentTotalOutstanding.value,
    channel: repayChannel.value,
    billNo: store.repaymentPlan?.billNo || store.journey?.billNo,
    earlySettlement: true
  });
  if (accepted) {
    selectedPeriod.value = undefined;
    repayAmount.value = 0;
  }
}

onMounted(() => {
  clock = setInterval(() => { now.value = Date.now(); }, 30000);
});
onBeforeUnmount(() => {
  if (clock !== undefined) clearInterval(clock);
  if (copiedTimer !== undefined) clearTimeout(copiedTimer);
});
</script>

<style lang="scss" scoped>
.payment-panel {
  box-sizing: border-box;
  width: 100%;
  min-width: 0;
  padding: 16px;

  &__header { display: flex; align-items: center; justify-content: space-between; gap: 12px; flex-wrap: wrap; }
  h2 { margin: 0; font-size: 20px; }
  h3 { margin: 0 0 10px; font-size: 17px; }
  .el-alert { margin-top: 12px; }
  &__hint { margin: 10px 0; color: var(--shop-color-text-sub); font-size: 13px; }
  &__pending,
  &__warning { margin: 8px 0; padding: 10px; border-radius: 8px; background: var(--el-color-warning-light-9); overflow-wrap: anywhere; }
  &__manual-review { margin: 8px 0; padding: 10px; border-radius: 8px; background: var(--el-color-info-light-9); overflow-wrap: anywhere; }
  &__manual-review-reason { margin: 8px 0; color: var(--shop-color-text-sub); font-size: 13px; overflow-wrap: anywhere; }
  &__expired { margin: 8px 0; padding: 10px; border-radius: 8px; background: var(--el-color-info-light-9); overflow-wrap: anywhere; }
  &__failure { margin: 8px 0; color: var(--el-color-danger); overflow-wrap: anywhere; }
  &__section { margin-top: 18px; min-width: 0; }
  &__empty { padding: 10px; color: var(--shop-color-text-sub); }
  &__card { margin-bottom: 10px; padding: 12px; border: 1px solid var(--shop-color-border); border-radius: 10px; overflow-wrap: anywhere; }
  &__card-head { display: flex; align-items: flex-start; justify-content: space-between; gap: 8px; flex-wrap: wrap; }
  &__identity { display: grid; gap: 4px; min-width: 0; font-size: 13px; }
  &__amounts { display: grid; grid-template-columns: repeat(2, minmax(0, 1fr)); gap: 8px 16px; margin: 10px 0; }
  &__amounts div { display: flex; justify-content: space-between; gap: 8px; min-width: 0; }
  &__amounts dt { color: var(--shop-color-text-sub); }
  &__amounts dd { margin: 0; text-align: right; overflow-wrap: anywhere; }
  &__reference { display: flex; align-items: center; justify-content: space-between; gap: 8px; flex-wrap: wrap; margin: 8px 0; padding: 8px 10px; border: 1px dashed var(--shop-color-border); border-radius: 8px; }
  &__instruction { margin: 8px 0; padding: 10px; border-radius: 8px; background: var(--el-fill-color-light); white-space: pre-wrap; overflow-wrap: anywhere; }
  &__actions { display: flex; gap: 8px; flex-wrap: wrap; margin-top: 10px; }
  &__form { display: grid; gap: 10px; margin-top: 12px; padding: 12px; border: 1px solid var(--shop-color-border); border-radius: 10px; }
  &__form--repay { grid-template-columns: minmax(0, 1fr); }
  &__field { display: grid; gap: 4px; min-width: 0; font-size: 13px; }
  &__select,
  &__amount-input { width: 100%; min-width: 0; }

  @media (min-width: 720px) {
    &__form--repay { grid-template-columns: repeat(3, minmax(0, 1fr)); align-items: end; }
    &__form--repay .el-button { grid-column: 1 / -1; justify-self: start; }
  }

  @media (max-width: 480px) {
    &__amounts { grid-template-columns: minmax(0, 1fr); }
    &__actions .el-button,
    &__form .el-button { width: 100%; }
  }
}
</style>
