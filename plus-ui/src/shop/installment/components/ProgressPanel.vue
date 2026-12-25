<template>
  <section class="progress-panel shop-card">
    <h2>{{ t('shop.installment.progress.title') }}</h2>
    <el-alert v-if="externalPaymentReturn && !paymentConfirmed" type="warning" :title="t('shop.installment.progress.paymentProcessing')" :closable="false" show-icon />

    <dl class="progress-panel__summary">
      <div><dt>{{ t('shop.installment.orderNo') }}</dt><dd>{{ store.journey?.mallOrderNo }}</dd></div>
      <div><dt>{{ t('shop.installment.applicationNo') }}</dt><dd>{{ store.journey?.creditApplyNo || '-' }}</dd></div>
      <div><dt>{{ t('shop.installment.progress.order') }}</dt><dd>{{ orderStatusLabel(store.journey?.orderStatus) }}</dd></div>
      <div><dt>{{ t('shop.installment.progress.title') }}</dt><dd>{{ disbursementText }}</dd></div>
      <div v-if="store.journey?.loanRequestId"><dt>{{ t('shop.installment.labels.progress.loanRequestId') }}</dt><dd>{{ store.journey.loanRequestId }}</dd></div>
    </dl>

    <p v-if="notDisbursed" class="progress-panel__pending" role="status">{{ t('shop.installment.progress.notRepaying') }}</p>
    <el-button class="shop-tap" plain :loading="store.loading" @click="refresh">{{ t('shop.installment.refresh') }}</el-button>

    <div v-if="billNo" class="progress-panel__receipt">
      <h3>{{ t('shop.installment.progress.loanSummary') }}</h3>
      <dl class="progress-panel__loan">
        <div><dt>{{ t('shop.installment.progress.billNo') }}</dt><dd>{{ billNo }}</dd></div>
        <div><dt>{{ t('shop.installment.progress.loanStatus') }}</dt><dd>{{ codeLabel('installmentLoanStatus', store.repaymentPlan?.loanStatus) }}</dd></div>
        <div><dt>{{ t('shop.installment.progress.loanPrincipal') }}</dt><dd>{{ summaryAmount(store.repaymentPlan?.principal) }}</dd></div>
        <div><dt>{{ t('shop.installment.progress.loanTerm') }}</dt><dd>{{ summaryTerm }}</dd></div>
        <div><dt>{{ t('shop.installment.progress.annualRate') }}</dt><dd>{{ summaryRate(store.repaymentPlan?.interestRate) }}</dd></div>
        <div v-if="catRateText"><dt>{{ t('shop.installment.progress.catRate') }}</dt><dd>{{ catRateText }}</dd></div>
        <div><dt>{{ t('shop.installment.progress.repayMethod') }}</dt><dd>{{ codeLabel('installmentRepayMethod', store.repaymentPlan?.repayMethod) }}</dd></div>
        <div><dt>{{ t('shop.installment.progress.disburseTime') }}</dt><dd>{{ summaryDateTime(store.repaymentPlan?.disburseTime) }}</dd></div>
        <div><dt>{{ t('shop.installment.progress.totalInterest') }}</dt><dd>{{ summaryAmount(store.repaymentPlan?.totalInterest) }}</dd></div>
        <div><dt>{{ t('shop.installment.progress.totalTax') }}</dt><dd>{{ summaryAmount(store.repaymentPlan?.totalTax) }}</dd></div>
        <div class="is-total"><dt>{{ t('shop.installment.progress.totalAmount') }}</dt><dd>{{ summaryAmount(store.repaymentPlan?.totalAmount) }}</dd></div>
      </dl>
    </div>

    <div v-if="repaymentVisible" class="progress-panel__schedule">
      <h3>{{ t('shop.installment.progress.repayment') }}</h3>
      <article v-for="item in store.repaymentPlan?.schedules || []" :key="item.period" class="progress-panel__bill">
        <header><strong>#{{ item.period }}</strong><span>{{ formatDate(item.dueDate) }}</span><b>{{ codeLabel('installmentScheduleStatus', item.bizStatus) }}</b></header>
        <dl>
          <div><dt>{{ t('shop.installment.progress.principal') }}</dt><dd>{{ formatPrice(item.principal) }}</dd></div>
          <div><dt>{{ t('shop.installment.progress.interest') }}</dt><dd>{{ formatPrice(item.interest) }}</dd></div>
          <div><dt>{{ t('shop.installment.progress.fees') }}</dt><dd>{{ formatPrice(item.fee) }}</dd></div>
          <div><dt>{{ t('shop.installment.progress.taxes') }}</dt><dd>{{ formatPrice(item.tax) }}</dd></div>
          <div class="is-total"><dt>{{ t('shop.installment.progress.total') }}</dt><dd>{{ formatPrice(item.remainAmount) }}</dd></div>
        </dl>
      </article>
    </div>

    <ContractPanel v-if="showContract" class="progress-panel__contract" />
  </section>
</template>

<script setup lang="ts">
import { useI18n } from 'vue-i18n';
import { useRoute } from 'vue-router';
import ContractPanel from './ContractPanel.vue';
import { useInstallmentStore } from '@/shop/store/installment';
import { canShowRepayment, formatAnnualInterestRate, isPaymentConfirmed } from '@/shop/installment/presentation';
import { formatDate, formatDateTime, formatPrice } from '@/shop/utils/format';
import { useShopLabels } from '@/shop/composables/useShopLabels';

const { t } = useI18n();
const { orderStatusLabel, codeLabel } = useShopLabels();
const route = useRoute();
const store = useInstallmentStore();
const externalPaymentReturn = computed(() => ['payment', 'paymentResult', 'pay', 'code', 'externalReturn'].some(key => route.query[key] !== undefined));
const paymentConfirmed = computed(() => isPaymentConfirmed(store.journey));
const repaymentVisible = computed(() => canShowRepayment(store.journey, store.repaymentPlan));
const notDisbursed = computed(() => store.journey?.currentStep === 'DISBURSEMENT' || store.journey?.orderStatus === 'DISBURSING'
  || ['NOT_DISBURSED', 'DISBURSING'].includes(store.repaymentPlan?.loanStatus || ''));
const billNo = computed(() => store.repaymentPlan?.billNo || store.journey?.billNo);
const summaryTerm = computed(() => {
  const term = store.repaymentPlan?.loanTerm;
  return term === undefined || term === null || term === '' ? '-' : t('shop.installment.plan.months', { n: term });
});
const catRateText = computed(() => {
  const value = store.repaymentPlan?.catRate;
  if (value === undefined || value === null || value === '') return '';
  const rate = Number(value);
  return Number.isFinite(rate) ? `${formatAnnualInterestRate(rate)}%` : '';
});
const showContract = computed(() => !!store.journey?.contractId && store.journey.allowedActions.includes('REVISE_CONTRACT'));

function summaryAmount(value?: number | string | null): string {
  return formatPrice(value) || '-';
}

function summaryRate(value?: number | string | null): string {
  if (value === undefined || value === null || value === '') return '-';
  const rate = Number(value);
  return Number.isFinite(rate) ? `${formatAnnualInterestRate(rate)}%` : '-';
}

function summaryDateTime(value?: string | null): string {
  return formatDateTime(value) || '-';
}
const disbursementText = computed(() => {
  const step = store.journey?.currentStep;
  const key = step === 'DISBURSEMENT' || store.journey?.orderStatus === 'DISBURSING'
    ? 'disbursing'
    : ['REPAYMENT', 'COMPLETED'].includes(step || '')
      ? 'disbursed'
      : ['REJECTED', 'CANCELLED'].includes(step || '')
        ? 'failed'
        : 'notStarted';
  return t(`shop.installment.progress.${key}`);
});

async function refresh() {
  store.stopPolling();
  await store.refresh({ drafts: false });
  await store.loadRepaymentPlan();
  if (store.journey?.currentStep === 'DISBURSEMENT') store.startPolling();
}

onMounted(() => store.loadRepaymentPlan());
watch(() => store.journey?.currentStep, () => store.loadRepaymentPlan());
</script>

<style lang="scss" scoped>
.progress-panel {
  box-sizing: border-box;
  width: 100%;
  padding: 16px;
  h2 { margin: 0 0 16px; font-size: 20px; }
  h3 { font-size: 17px; }
  .el-alert { margin-bottom: 12px; }
  &__summary { display: grid; gap: 8px; margin: 0 0 16px; }
  &__summary div { display: flex; justify-content: space-between; gap: 12px; min-width: 0; }
  &__summary dt { color: var(--shop-color-text-sub); }
  &__summary dd { margin: 0; text-align: right; overflow-wrap: anywhere; }
  &__pending { padding: 12px; border-radius: 8px; background: var(--el-color-warning-light-9); }
  &__receipt { margin-top: 16px; padding: 12px; border: 1px solid var(--shop-color-border); border-radius: 10px; overflow-wrap: anywhere; }
  &__loan { display: grid; gap: 8px; margin: 0; }
  &__loan div { display: flex; justify-content: space-between; gap: 12px; min-width: 0; }
  &__loan dt { color: var(--shop-color-text-sub); }
  &__loan dd { margin: 0; text-align: right; overflow-wrap: anywhere; }
  &__loan .is-total { font-weight: 700; }
  &__schedule { margin-top: 18px; }
  &__contract { margin-top: 18px; }
  &__bill { margin-bottom: 10px; padding: 12px; border: 1px solid var(--shop-color-border); border-radius: 10px; }
  &__bill header { display: flex; justify-content: space-between; gap: 8px; flex-wrap: wrap; }
  &__bill dl { display: grid; grid-template-columns: repeat(2, minmax(0, 1fr)); gap: 8px 16px; }
  &__bill dl div { display: flex; justify-content: space-between; gap: 8px; min-width: 0; }
  &__bill dt { color: var(--shop-color-text-sub); }
  &__bill dd { margin: 0; text-align: right; overflow-wrap: anywhere; }
  &__bill .is-total { grid-column: 1 / -1; font-weight: 700; }
  @media (min-width: 900px) {
    &__schedule { display: grid; grid-template-columns: repeat(2, minmax(0, 1fr)); gap: 12px; }
    &__schedule > h3 { grid-column: 1 / -1; }
  }
  @media (max-width: 480px) {
    &__bill dl { grid-template-columns: minmax(0, 1fr); }
    &__bill .is-total { grid-column: auto; }
  }
}
</style>
