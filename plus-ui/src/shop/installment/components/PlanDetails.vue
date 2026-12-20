<template>
  <div class="plan-details">
    <dl class="plan-details__amounts">
      <div><dt>{{ t('shop.installment.plan.principal') }}</dt><dd>{{ formatPrice(plan.amount) }}</dd></div>
      <div><dt>{{ t('shop.installment.plan.term') }}</dt><dd>{{ t('shop.installment.plan.months', { n: plan.term }) }}</dd></div>
      <div><dt>{{ t('shop.installment.plan.annualRate') }}</dt><dd>{{ formatAnnualInterestRate(plan.interestRate) }}%</dd></div>
      <div><dt>{{ t('shop.installment.plan.interest') }}</dt><dd>{{ formatPrice(interestAmount) }}</dd></div>
      <div><dt>{{ t('shop.installment.plan.fees') }}</dt><dd>{{ formatPrice(plan.feeAmount) }}</dd></div>
      <div><dt>{{ t('shop.installment.plan.taxes') }}</dt><dd>{{ formatPrice(plan.taxAmount) }}</dd></div>
      <div><dt>{{ t('shop.installment.plan.installment') }}</dt><dd>{{ formatPrice(installmentAmount) }}</dd></div>
      <div class="is-total"><dt>{{ t('shop.installment.plan.total') }}</dt><dd>{{ formatPrice(plan.totalAmount) }}</dd></div>
    </dl>
    <p class="plan-details__expiry">{{ t('shop.installment.plan.expires') }}: {{ formatDateTime(plan.expireTime) }}</p>

    <div v-if="showSchedule && plan.repaymentPreview.length" class="plan-details__schedule">
      <h3>{{ t('shop.installment.plan.schedule') }}</h3>
      <div class="plan-details__schedule-head" aria-hidden="true">
        <span>{{ t('shop.installment.plan.period') }}</span><span>{{ t('shop.installment.plan.dueDate') }}</span><span>{{ t('shop.installment.plan.amount') }}</span>
      </div>
      <div v-for="item in plan.repaymentPreview" :key="item.period" class="plan-details__schedule-row">
        <span>{{ item.period }}</span><span>{{ formatDate(item.dueDate) }}</span><strong>{{ formatPrice(item.remainAmount) }}</strong>
      </div>
    </div>
  </div>
</template>

<script setup lang="ts">
import { useI18n } from 'vue-i18n';
import { formatDate, formatDateTime, formatPrice } from '@/shop/utils/format';
import { formatAnnualInterestRate, planInstallmentAmount, planInterestAmount } from '@/shop/installment/presentation';
import type { InstallmentPlan } from '@/shop/installment/types';

const props = defineProps<{ plan: InstallmentPlan; showSchedule?: boolean }>();
const { t } = useI18n();
const interestAmount = computed(() => planInterestAmount(props.plan));
const installmentAmount = computed(() => planInstallmentAmount(props.plan));
</script>

<style lang="scss" scoped>
.plan-details {
  min-width: 0;
  &__amounts { display: grid; grid-template-columns: repeat(2, minmax(0, 1fr)); gap: 8px 16px; margin: 12px 0; }
  &__amounts div { display: flex; justify-content: space-between; gap: 8px; min-width: 0; }
  &__amounts dt { color: var(--shop-color-text-sub); }
  &__amounts dd { margin: 0; text-align: right; overflow-wrap: anywhere; }
  &__amounts .is-total { grid-column: 1 / -1; padding-top: 8px; border-top: 1px solid var(--shop-color-border); font-size: 18px; font-weight: 700; }
  &__expiry { color: var(--shop-color-text-sub); font-size: 13px; }
  &__schedule { margin-top: 16px; }
  &__schedule h3 { font-size: 16px; }
  &__schedule-head,
  &__schedule-row { display: grid; grid-template-columns: 0.5fr 1fr 1fr; gap: 8px; padding: 8px 0; border-bottom: 1px solid var(--shop-color-border); }
  &__schedule-head > :last-child,
  &__schedule-row > :last-child { text-align: right; }
  &__schedule-head { color: var(--shop-color-text-sub); font-size: 13px; }
  @media (max-width: 480px) {
    &__amounts { grid-template-columns: minmax(0, 1fr); }
    &__amounts .is-total { grid-column: auto; }
  }
}
</style>
