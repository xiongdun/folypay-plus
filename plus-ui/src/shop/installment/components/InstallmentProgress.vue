<template>
  <ol class="installment-progress" :aria-label="t('shop.installment.title')" :style="{ '--progress-columns': steps.length }">
    <li
      v-for="(item, index) in steps"
      :key="item"
      :class="{ 'is-current': item === currentStage, 'is-before': index < currentIndex }"
      :aria-current="item === currentStage ? 'step' : undefined"
    >
      <component
        :is="item === 'RESULT' && resultTarget ? RouterLink : 'div'"
        class="installment-progress__step"
        :class="{ 'is-link': item === 'RESULT' && resultTarget }"
        :to="item === 'RESULT' ? resultTarget || undefined : undefined"
      >
        <span>{{ index + 1 }}</span>{{ labelKeyPrefix ? t(`${labelKeyPrefix}.${item.toLowerCase()}`) : t(`shop.installment.step.${item.toLowerCase()}`) }}
      </component>
    </li>
  </ol>
</template>

<script setup lang="ts">
import { RouterLink } from 'vue-router';
import { useI18n } from 'vue-i18n';
import { INSTALLMENT_STEPS } from '@/shop/installment/model';
import type { InstallmentProgressStage, InstallmentStep } from '@/shop/installment/types';

const props = withDefaults(defineProps<{
  currentStage?: InstallmentStep | InstallmentProgressStage | string | null;
  resultTarget?: string | null;
  steps?: string[];
  labelKeyPrefix?: string;
}>(), {
  steps: () => INSTALLMENT_STEPS,
  labelKeyPrefix: ''
});
const { t } = useI18n();
const steps = computed(() => props.steps);
const currentIndex = computed(() => props.currentStage
  ? steps.value.indexOf(props.currentStage)
  : -1);
</script>

<style lang="scss" scoped>
.installment-progress {
  display: grid;
  grid-template-columns: repeat(8, minmax(0, 1fr));
  grid-template-columns: repeat(var(--progress-columns, 8), minmax(0, 1fr));
  gap: 4px;
  padding: 0;
  margin: 0;
  list-style: none;

  li {
    min-width: 0;
    color: var(--shop-color-text-sub);
    text-align: center;
    font-size: 12px;

    .installment-progress__step {
      display: block;
      color: inherit;
      text-decoration: none;

      &.is-link {
        border-radius: 6px;
        cursor: pointer;

        &:focus-visible {
          outline: 2px solid var(--shop-color-brand);
          outline-offset: 4px;
        }
      }
    }

    .installment-progress__step > span {
      display: grid;
      place-items: center;
      width: 28px;
      height: 28px;
      margin: 0 auto 4px;
      border-radius: 50%;
      background: var(--shop-color-border);
      color: var(--shop-color-text);
    }

    &.is-before .installment-progress__step > span,
    &.is-current .installment-progress__step > span {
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
