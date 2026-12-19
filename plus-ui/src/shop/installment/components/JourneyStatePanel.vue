<template>
  <section class="journey-state shop-card" aria-live="polite">
    <h2>{{ t(`shop.installment.step.${step.toLowerCase()}`) }}</h2>
    <el-alert
      :type="step === 'UNKNOWN' ? 'error' : step === 'CANCELLED' ? 'info' : 'warning'"
      :title="step === 'UNKNOWN' ? t('shop.installment.errors.LOAD_FAILED') : step === 'SUBMITTING' ? t('shop.installment.risk.processing') : t(`shop.installment.step.${step.toLowerCase()}`)"
      :description="step === 'UNKNOWN' ? t('shop.installment.errors.CONTRACT_UNAVAILABLE') : undefined"
      :closable="false"
      show-icon
    />
    <p v-if="store.journey?.submissionRequestId">requestId: {{ store.journey.submissionRequestId }}</p>
    <p v-if="store.journey?.submissionStatus">{{ store.journey.submissionStatus }}</p>
    <el-button class="shop-tap" plain :loading="store.loading" @click="refresh">{{ t('shop.installment.refresh') }}</el-button>
  </section>
</template>

<script setup lang="ts">
import { useI18n } from 'vue-i18n';
import { useInstallmentStore } from '@/shop/store/installment';
import type { InstallmentStep } from '@/shop/installment/types';

defineProps<{ step: InstallmentStep }>();
const { t } = useI18n();
const store = useInstallmentStore();
async function refresh() {
  store.stopPolling();
  await store.refresh({ drafts: false });
  if (store.journey) store.startPolling();
}
</script>

<style lang="scss" scoped>
.journey-state {
  box-sizing: border-box;
  width: 100%;
  padding: 20px 16px;
  h2 { margin: 0 0 16px; font-size: 20px; }
  .el-button { margin-top: 16px; }
}
</style>
