<template>
  <header class="journey-header shop-card">
    <div class="journey-header__top">
      <div>
        <h1>{{ t('shop.installment.title') }}</h1>
        <p>{{ t('shop.installment.orderNo') }}: {{ journey.mallOrderNo }}</p>
        <p v-if="journey.creditApplyNo">{{ t('shop.installment.applicationNo') }}: {{ journey.creditApplyNo }}</p>
      </div>
      <el-button class="shop-tap" plain :loading="loading" @click="$emit('refresh')">{{ t('shop.installment.refresh') }}</el-button>
    </div>
    <InstallmentProgress
      class="journey-header__progress"
      :current-stage="journey.progressStage ?? journey.currentStep"
      :result-target="resultTarget"
    />
  </header>
</template>

<script setup lang="ts">
import { useI18n } from 'vue-i18n';
import { canonicalInstallmentPath } from '@/shop/installment/routing';
import type { InstallmentJourney } from '@/shop/installment/types';
import InstallmentProgress from './InstallmentProgress.vue';

const props = defineProps<{ journey: InstallmentJourney; loading?: boolean }>();
defineEmits<{ refresh: [] }>();
const { t } = useI18n();
const resultTarget = computed(() => props.journey.progressStage === 'RESULT'
  ? canonicalInstallmentPath(props.journey.mallOrderNo, 'COMPLETED')
  : null);
</script>

<style lang="scss" scoped>
.journey-header {
  box-sizing: border-box;
  width: 100%;
  padding: 16px;

  &__top {
    display: flex;
    align-items: flex-start;
    justify-content: space-between;
    gap: 12px;
  }

  h1 {
    margin: 0 0 6px;
    font-size: 22px;
  }

  p {
    margin: 3px 0;
    color: var(--shop-color-text-sub);
    overflow-wrap: anywhere;
    font-size: 13px;
  }

  &__progress {
    margin: 18px 0 0;
  }

  @media (max-width: 480px) {
    &__top {
      flex-direction: column;

      .el-button {
        width: 100%;
      }
    }
  }
}
</style>
