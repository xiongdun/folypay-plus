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
        <ProgressPanel v-else />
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
import JourneyStatePanel from '../components/JourneyStatePanel.vue';
import { useInstallmentStore } from '@/shop/store/installment';
import { canonicalInstallmentPath } from '@/shop/installment/routing';

const { t } = useI18n();
const route = useRoute();
const router = useRouter();
const store = useInstallmentStore();
const ready = ref(false);

function currentOrder(): string {
  return typeof route.params.orderNo === 'string' ? route.params.orderNo : '';
}

async function synchronizeRoute() {
  const journey = store.journey;
  if (!journey || currentOrder() !== journey.mallOrderNo) return;
  const step = journey.currentStep.toLowerCase();
  if (route.name === 'ShopInstallmentJourney' && route.params.step === step && !hasRawExternalQuery()) return;
  const externalReturn = hasRawExternalQuery() || route.query.externalReturn === '1';
  await router.replace({ path: canonicalInstallmentPath(journey.mallOrderNo, journey.currentStep), query: externalReturn ? { externalReturn: '1' } : {} });
}

function hasRawExternalQuery(): boolean {
  return ['code', 'sign', 'signResult', 'verification', 'verificationResult', 'payment', 'paymentResult', 'pay'].some(key => route.query[key] !== undefined);
}

async function load() {
  const order = currentOrder();
  if (!order) return;
  ready.value = false;
  store.activate(order);
  ready.value = await store.load();
  await synchronizeRoute();
}

async function refresh() {
  store.stopPolling();
  ready.value = await store.refresh({ drafts: store.journey?.currentStep === 'DRAFT' });
  await synchronizeRoute();
  if (store.journey) store.startPolling();
}

watch(() => route.params.orderNo, load, { immediate: true });
watch(() => store.journey?.currentStep, synchronizeRoute);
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
