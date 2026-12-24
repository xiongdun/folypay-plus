<template>
  <div class="shop-page installment-journey">
    <div class="shop-container installment-journey__container">
      <el-button class="shop-tap installment-journey__back" link @click="router.push({ name: 'ShopInstallments' })">
        {{ t('shop.installment.listTitle') }}
      </el-button>
      <JourneyHeader v-if="store.journey" :journey="store.journey" :loading="store.loading" @refresh="refresh" />
      <div v-if="ready && store.journey" class="installment-journey__content">
        <ApplicationForm v-if="store.journey.currentStep === 'DRAFT'" />
        <JourneyStatePanel v-else-if="['SUBMITTING', 'UNKNOWN', 'CANCELLED'].includes(store.journey.currentStep)" :step="store.journey.currentStep" />
        <VerificationPanel v-else-if="store.journey.currentStep === 'IDENTITY'" />
        <RiskPanel v-else-if="['RISK', 'SUPPLEMENT', 'REJECTED'].includes(store.journey.currentStep)" />
        <PlanPanel v-else-if="store.journey.currentStep === 'PLAN'" />
        <ContractPanel v-else-if="store.journey.currentStep === 'CONTRACT'" />
        <PaymentPanel v-else-if="store.journey.currentStep === 'DOWN_PAYMENT'" />
        <template v-else>
          <PaymentPanel />
          <ProgressPanel />
        </template>
      </div>
      <el-skeleton v-else-if="store.loading" class="shop-card installment-journey__skeleton" :rows="8" animated />
      <el-result v-else icon="warning" :title="t('shop.installment.errors.LOAD_FAILED')">
        <template #extra><el-button class="shop-tap" type="primary" @click="load">{{ t('shop.installment.retry') }}</el-button></template>
      </el-result>
    </div>
  </div>
</template>

<script setup lang="ts">
import { useI18n } from 'vue-i18n';
import { onBeforeRouteLeave, useRoute, useRouter } from 'vue-router';
import JourneyHeader from '../components/JourneyHeader.vue';
import ApplicationForm from '../components/ApplicationForm.vue';
import VerificationPanel from '../components/VerificationPanel.vue';
import RiskPanel from '../components/RiskPanel.vue';
import PlanPanel from '../components/PlanPanel.vue';
import ContractPanel from '../components/ContractPanel.vue';
import ProgressPanel from '../components/ProgressPanel.vue';
import PaymentPanel from '../components/PaymentPanel.vue';
import JourneyStatePanel from '../components/JourneyStatePanel.vue';
import { useInstallmentStore } from '@/shop/store/installment';
import { canonicalInstallmentPath, installmentEntryTarget, routeStepOf } from '@/shop/installment/routing';
import { isPaymentRecoverable } from '@/shop/installment/presentation';

const { t } = useI18n();
const route = useRoute();
const router = useRouter();
const store = useInstallmentStore();
const ready = ref(false);
const PAYMENT_STEPS = ['DOWN_PAYMENT', 'DELIVERY', 'DISBURSEMENT', 'REPAYMENT', 'COMPLETED'];
let paymentStep = '';
let paymentLoadingStep = '';
let syncing = false;

function currentOrder(): string {
  return typeof route.params.orderNo === 'string' ? route.params.orderNo : '';
}

/** 旧旅程收到流程订单时，按服务端给出的关联流程信息跳转到版本化授信页或流程详情页 */
function purchaseFlowTarget() {
  const journey = store.journey;
  return journey?.processNo ? installmentEntryTarget(journey) : null;
}

async function synchronizeRoute() {
  const purchaseTarget = purchaseFlowTarget();
  if (purchaseTarget) {
    await router.replace(purchaseTarget);
    return;
  }
  const journey = store.journey;
  if (!journey || currentOrder() !== journey.mallOrderNo) return;
  const step = routeStepOf(journey.currentStep);
  if (route.name === 'ShopInstallmentJourney' && route.params.step === step && !hasRawExternalQuery()) return;
  const externalReturn = hasRawExternalQuery() || route.query.externalReturn === '1';
  await router.replace({ path: canonicalInstallmentPath(journey.mallOrderNo, journey.currentStep), query: externalReturn ? { externalReturn: '1' } : {} });
}

function hasRawExternalQuery(): boolean {
  return ['code', 'sign', 'signResult', 'verification', 'verificationResult', 'payment', 'paymentResult', 'pay'].some(key => route.query[key] !== undefined);
}

function hasPaymentReturnQuery(): boolean {
  return ['payment', 'paymentResult', 'pay'].some(key => route.query[key] !== undefined);
}

function paymentReturnNo(): string | undefined {
  const value = route.query.payment;
  return typeof value === 'string' ? value : undefined;
}

async function loadPaymentsForStep(options: { force?: boolean; recoverExternal?: boolean; paymentNo?: string } = {}) {
  const step = store.journey?.currentStep || '';
  if (!PAYMENT_STEPS.includes(step)) return;
  if (!options.force && (step === paymentStep || step === paymentLoadingStep)) return;
  paymentLoadingStep = step;
  try {
    await store.loadPayments('DOWN_PAYMENT');
    if (['REPAYMENT', 'COMPLETED'].includes(step)) {
      await store.loadPayments('REPAYMENT');
      await store.loadRepaymentPlan();
    }
    if (options.recoverExternal) {
      await store.recoverExternalReturn(options.paymentNo);
    } else if (store.payments.some(item => isPaymentRecoverable(item))) {
      // 页面刷新/手动刷新时也按原支付单向服务端查单恢复，绝不重新创建支付。
      await store.recoverExternalReturn();
    }
    paymentStep = step;
  } finally {
    if (paymentLoadingStep === step) paymentLoadingStep = '';
  }
}

async function load() {
  const order = currentOrder();
  if (!order) return;
  syncing = true;
  paymentStep = '';
  paymentLoadingStep = '';
  ready.value = false;
  try {
    store.activate(order);
    ready.value = await store.load();
    if (purchaseFlowTarget()) {
      await synchronizeRoute();
      return;
    }
    if (ready.value) {
      await loadPaymentsForStep({ force: true, recoverExternal: hasPaymentReturnQuery(), paymentNo: paymentReturnNo() });
    }
    await synchronizeRoute();
  } finally {
    syncing = false;
  }
}

async function refresh() {
  syncing = true;
  try {
    store.stopPolling();
    ready.value = await store.refresh({ drafts: store.journey?.currentStep === 'DRAFT' });
    if (purchaseFlowTarget()) {
      await synchronizeRoute();
      return;
    }
    if (ready.value) {
      await loadPaymentsForStep({ force: true, recoverExternal: hasPaymentReturnQuery(), paymentNo: paymentReturnNo() });
    }
    await synchronizeRoute();
    if (store.journey) store.startPolling();
  } finally {
    syncing = false;
  }
}

watch(() => route.params.orderNo, load, { immediate: true });
watch(() => store.journey?.currentStep, step => {
  synchronizeRoute();
  if (ready.value && !syncing && step) void loadPaymentsForStep();
});
onBeforeRouteLeave(to => {
  if (to.name !== 'ShopInstallmentEntry' && to.name !== 'ShopInstallmentJourney') {
    store.clearSensitiveState();
    store.orderNo = '';
  }
  store.dispose();
});
onBeforeUnmount(() => store.dispose());
</script>

<style lang="scss" scoped>
.installment-journey {
  padding: 12px 0 24px;

  &__container {
    box-sizing: border-box;
    max-width: 1080px;
    overflow-x: clip;
  }

  &__back { margin-bottom: 8px; }
  &__content { min-width: 0; margin-top: 12px; }
  &__skeleton { box-sizing: border-box; padding: 20px; }
}
</style>
