<template>
  <section class="credit-offer shop-card">
    <header class="credit-offer__header">
      <div class="credit-offer__status">
        <el-icon :size="30"><CircleCheck /></el-icon>
        <div>
          <p class="credit-offer__eyebrow">
            {{ t('shop.purchase.credit.offer.approvalResult') }}:
            {{ codeLabel('purchaseRiskResult', state?.riskResult || 'PASS') }}
          </p>
          <h2>{{ t('shop.purchase.credit.offer.title') }}</h2>
          <p>{{ t('shop.purchase.credit.offer.description') }}</p>
        </div>
      </div>
    </header>

    <el-alert v-if="!plan" type="warning" :title="t('shop.purchase.credit.offer.unavailable')" :closable="false" show-icon />
    <el-alert v-else-if="expired" type="warning" :title="t('shop.purchase.credit.offer.expired')" :closable="false" show-icon />
    <el-alert v-else-if="!amountConsistent" type="error" :title="t('shop.installment.plan.amountMismatch')" :closable="false" show-icon />

    <template v-if="plan">
      <div class="credit-offer__summary">
        <div>
          <span>{{ t('shop.purchase.credit.offer.approvedAmount') }}</span>
          <strong>{{ formatPrice(plan.amount) }}</strong>
        </div>
        <div>
          <span>{{ t('shop.purchase.credit.offer.term') }}</span>
          <strong>{{ t('shop.installment.plan.months', { n: plan.term }) }}</strong>
        </div>
        <div>
          <span>{{ t('shop.purchase.credit.offer.annualRate') }}</span>
          <strong>{{ formatAnnualInterestRate(plan.interestRate) }}%</strong>
        </div>
      </div>

      <dl class="credit-offer__meta">
        <div>
          <dt>{{ t('shop.purchase.credit.offer.applicationNo') }}</dt>
          <dd>{{ state?.applyNo || '-' }}</dd>
        </div>
        <div>
          <dt>{{ t('shop.purchase.credit.offer.planVersion') }}</dt>
          <dd>v{{ plan.planVersion || '-' }}</dd>
        </div>
      </dl>

      <PlanDetails :plan="plan" show-schedule />
    </template>

    <div class="credit-offer__actions">
      <el-button class="shop-tap" plain @click="$emit('back')">{{ t('shop.purchase.credit.back') }}</el-button>
      <el-button class="shop-tap" plain :loading="loading" @click="$emit('refresh')">
        {{ t('shop.installment.refresh') }}
      </el-button>
      <el-button
        v-if="state?.canRenew"
        class="shop-tap"
        plain
        :loading="renewing"
        :disabled="renewing"
        @click="$emit('renew')"
      >
        {{ t('shop.purchase.credit.offer.renew') }}
      </el-button>
      <el-button
        class="shop-tap"
        type="primary"
        :loading="confirming"
        :disabled="!canConfirm || confirming"
        @click="$emit('confirm')"
      >
        {{ t('shop.purchase.credit.confirmVersion') }}
      </el-button>
    </div>
  </section>
</template>

<script setup lang="ts">
import { useI18n } from 'vue-i18n';
import { CircleCheck } from '@element-plus/icons-vue';
import PlanDetails from '@/shop/installment/components/PlanDetails.vue';
import { formatAnnualInterestRate, isPlanAmountConsistent } from '@/shop/installment/presentation';
import { formatPrice } from '@/shop/utils/format';
import { useShopLabels } from '@/shop/composables/useShopLabels';
import type { InstallmentPlan } from '@/shop/installment/types';
import { canConfirmCreditOffer, isCreditOfferExpired } from '../credit-presentation';
import type { CreditGrantState } from '../types';

const props = defineProps<{
  state: CreditGrantState | null;
  plan: InstallmentPlan | null;
  confirming?: boolean;
  renewing?: boolean;
  loading?: boolean;
}>();

const { t } = useI18n();
const { codeLabel } = useShopLabels();
const expired = computed(() => isCreditOfferExpired(props.plan));
const amountConsistent = computed(() => !!props.plan && isPlanAmountConsistent(props.plan));
const canConfirm = computed(() => canConfirmCreditOffer(props.state, props.plan));
</script>

<style lang="scss" scoped>
.credit-offer {
  box-sizing: border-box;
  width: 100%;
  padding: 16px;

  &__header { margin-bottom: 14px; }
  &__status { display: flex; align-items: flex-start; gap: 12px; }
  &__status > .el-icon { flex: 0 0 auto; margin-top: 2px; color: var(--shop-color-success); }
  &__eyebrow { margin: 0 0 4px; color: var(--shop-color-success); font-size: 13px; font-weight: 600; }
  h2 { margin: 0 0 6px; font-size: 20px; }
  &__status p:last-child { margin: 0; color: var(--shop-color-text-sub); line-height: 1.5; }
  .el-alert { margin-bottom: 12px; }
  &__summary {
    display: grid;
    grid-template-columns: repeat(3, minmax(0, 1fr));
    gap: 8px;
    margin: 14px 0;
  }
  &__summary > div {
    display: grid;
    gap: 4px;
    min-width: 0;
    padding: 10px;
    border: 1px solid var(--shop-color-border);
    border-radius: 10px;
    background: #fafbfc;
  }
  &__summary span { color: var(--shop-color-text-sub); font-size: 12px; }
  &__summary strong { color: var(--shop-color-brand); font-size: 16px; overflow-wrap: anywhere; }
  &__meta {
    display: grid;
    grid-template-columns: repeat(2, minmax(0, 1fr));
    gap: 8px 16px;
    margin: 0 0 14px;
  }
  &__meta div { display: flex; justify-content: space-between; gap: 8px; min-width: 0; }
  &__meta dt { color: var(--shop-color-text-sub); }
  &__meta dd { margin: 0; text-align: right; overflow-wrap: anywhere; }
  &__actions { display: flex; justify-content: flex-end; gap: 8px; flex-wrap: wrap; margin-top: 16px; }

  @media (max-width: 480px) {
    &__summary { grid-template-columns: minmax(0, 1fr); }
    &__meta { grid-template-columns: minmax(0, 1fr); }
    &__actions > * { flex: 1 1 100%; margin: 0; }
  }
}
</style>
