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
    <ol class="journey-header__steps" :aria-label="t('shop.installment.title')">
      <li v-for="(item, index) in steps" :key="item" :class="{ 'is-current': item === journey.currentStep, 'is-before': index < currentIndex }">
        <span>{{ index + 1 }}</span>{{ t(`shop.installment.step.${item.toLowerCase()}`) }}
      </li>
    </ol>
  </header>
</template>

<script setup lang="ts">
import { useI18n } from 'vue-i18n';
import { INSTALLMENT_STEPS } from '@/shop/installment/model';
import type { InstallmentJourney } from '@/shop/installment/types';

const props = defineProps<{ journey: InstallmentJourney; loading?: boolean }>();
defineEmits<{ refresh: [] }>();
const { t } = useI18n();
const steps = INSTALLMENT_STEPS;
const currentIndex = computed(() => steps.indexOf(props.journey.currentStep));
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

  &__steps {
    display: grid;
    grid-template-columns: repeat(7, minmax(0, 1fr));
    gap: 4px;
    padding: 0;
    margin: 18px 0 0;
    list-style: none;

    li {
      min-width: 0;
      color: var(--shop-color-text-sub);
      text-align: center;
      font-size: 12px;

      span {
        display: grid;
        place-items: center;
        width: 28px;
        height: 28px;
        margin: 0 auto 4px;
        border-radius: 50%;
        background: var(--shop-color-border);
        color: var(--shop-color-text);
      }

      &.is-before span,
      &.is-current span {
        background: var(--shop-color-brand);
        color: white;
      }

      &.is-current {
        color: var(--shop-color-brand);
        font-weight: 700;
      }
    }
  }

  @media (max-width: 480px) {
    &__top {
      flex-direction: column;

      .el-button {
        width: 100%;
      }
    }

    &__steps li {
      font-size: 10px;
      overflow-wrap: anywhere;
    }
  }
}
</style>
