<template>
  <section class="plan-panel shop-card">
    <h2>{{ t('shop.installment.plan.title') }}</h2>
    <el-alert v-if="store.planExpired || expiredSelected" type="warning" :title="t('shop.installment.plan.expired')" :closable="false" show-icon />
    <el-alert v-else-if="selected && !amountConsistent" type="error" :title="t('shop.installment.plan.amountMismatch')" :closable="false" show-icon />
    <el-empty v-if="!plans.length" :description="t('shop.installment.plan.noPlans')" />

    <div class="plan-panel__layout">
      <div class="plan-panel__options" role="radiogroup" :aria-label="t('shop.installment.plan.title')">
        <button
          v-for="plan in plans"
          :key="`${plan.planId}-${plan.planVersion}`"
          type="button"
          role="radio"
          class="plan-panel__option shop-tap"
          :aria-checked="selectedId === plan.planId"
          :class="{ 'is-selected': selectedId === plan.planId }"
          @click="selectedId = plan.planId"
        >
          <span>{{ t('shop.installment.plan.months', { n: plan.term }) }}</span>
          <strong>{{ formatPrice(plan.repaymentPreview[0]?.remainAmount) }}</strong>
          <small>{{ selectedId === plan.planId ? t('shop.installment.plan.selected') : t('shop.installment.plan.select') }}</small>
        </button>
      </div>
      <PlanDetails v-if="selected" :plan="selected" show-schedule />
    </div>

    <div class="plan-panel__actions">
      <el-button class="shop-tap" plain :loading="store.loading" @click="refresh">{{ t('shop.installment.refresh') }}</el-button>
      <el-button class="shop-btn-buy shop-tap" type="primary" :loading="store.acting" :disabled="!canConfirm" @click="confirm">
        {{ t('shop.installment.plan.confirm') }}
      </el-button>
    </div>
  </section>
</template>

<script setup lang="ts">
import { useI18n } from 'vue-i18n';
import PlanDetails from './PlanDetails.vue';
import { useInstallmentStore } from '@/shop/store/installment';
import { formatPrice } from '@/shop/utils/format';
import { isPlanAmountConsistent } from '@/shop/installment/presentation';

const { t } = useI18n();
const store = useInstallmentStore();
const selectedId = ref('');
const plans = computed(() => store.journey?.availablePlans || []);
const selected = computed(() => plans.value.find(plan => plan.planId === selectedId.value));
const amountConsistent = computed(() => !!selected.value && isPlanAmountConsistent(selected.value));
const expiredSelected = computed(() => {
  if (!selected.value) return false;
  const time = new Date(selected.value.expireTime).getTime();
  return selected.value.status === 'EXPIRED' || !Number.isFinite(time) || time <= Date.now();
});
const canConfirm = computed(() => !!selected.value && amountConsistent.value && !expiredSelected.value && !store.planExpired
  && !!store.journey?.allowedActions.includes('CONFIRM_PLAN'));

async function refresh() {
  await store.refresh({ drafts: false });
  if (!plans.value.some(plan => plan.planId === selectedId.value)) selectedId.value = store.journey?.planId || plans.value[0]?.planId || '';
}

async function confirm() {
  if (selected.value && canConfirm.value) await store.confirmPlan(selected.value.planId, selected.value.planVersion);
}

watch(plans, () => {
  if (!plans.value.some(plan => plan.planId === selectedId.value)) selectedId.value = store.journey?.planId || plans.value[0]?.planId || '';
}, { immediate: true });
</script>

<style lang="scss" scoped>
.plan-panel {
  box-sizing: border-box;
  width: 100%;
  padding: 16px;
  h2 { margin: 0 0 16px; font-size: 20px; }
  &__layout { display: grid; gap: 16px; margin-top: 16px; }
  &__options { display: grid; grid-template-columns: repeat(2, minmax(0, 1fr)); gap: 8px; align-content: start; }
  &__option { box-sizing: border-box; min-width: 0; padding: 10px; border: 1px solid var(--shop-color-border); border-radius: 10px; background: white; color: var(--shop-color-text); cursor: pointer; }
  &__option span,
  &__option strong,
  &__option small { display: block; overflow-wrap: anywhere; }
  &__option strong { margin: 5px 0; color: var(--shop-color-brand); }
  &__option.is-selected { border: 2px solid var(--shop-color-brand); background: var(--el-color-primary-light-9); }
  &__actions { display: flex; justify-content: flex-end; gap: 8px; margin-top: 16px; }
  @media (min-width: 900px) {
    &__layout { grid-template-columns: minmax(180px, 0.35fr) minmax(0, 1fr); }
    &__options { grid-template-columns: minmax(0, 1fr); }
  }
  @media (max-width: 480px) { &__actions .el-button { flex: 1; margin: 0; } }
}
</style>
