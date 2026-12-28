<template>
  <ol class="installment-progress" :aria-label="t('shop.installment.title')">
    <li
      v-for="(item, index) in steps"
      :key="item"
      :class="{ 'is-current': item === currentStage, 'is-before': index < currentIndex }"
      :aria-current="item === currentStage ? 'step' : undefined"
    >
      <span>{{ index + 1 }}</span>{{ t(`shop.installment.step.${item.toLowerCase()}`) }}
    </li>
  </ol>
</template>

<script setup lang="ts">
import { useI18n } from 'vue-i18n';
import { INSTALLMENT_STEPS } from '@/shop/installment/model';
import type { InstallmentStep } from '@/shop/installment/types';

const props = defineProps<{ currentStage?: InstallmentStep | null }>();
const { t } = useI18n();
const steps = INSTALLMENT_STEPS;
const currentIndex = computed(() => props.currentStage ? steps.indexOf(props.currentStage) : -1);
</script>

<style lang="scss" scoped>
.installment-progress {
  display: grid;
  grid-template-columns: repeat(7, minmax(0, 1fr));
  gap: 4px;
  padding: 0;
  margin: 0;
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

  @media (max-width: 480px) {
    li {
      font-size: 10px;
      overflow-wrap: anywhere;
    }
  }
}
</style>
