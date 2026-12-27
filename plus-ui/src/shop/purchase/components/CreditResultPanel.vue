<template>
  <section class="credit-result shop-card" aria-live="polite">
    <div class="credit-result__hero" :class="`is-${kind.toLowerCase()}`">
      <el-icon :size="32" :class="{ 'is-loading': kind === 'PROCESSING' }">
        <component :is="icon" />
      </el-icon>
      <div>
        <h2>{{ t(titleKey) }}</h2>
        <p>{{ t(descriptionKey) }}</p>
      </div>
    </div>

    <dl v-if="hasMeta" class="credit-result__meta">
      <div v-if="state?.applyNo">
        <dt>{{ t('shop.purchase.credit.result.applicationNo') }}</dt>
        <dd>{{ state.applyNo }}</dd>
      </div>
      <div v-if="resultRiskCode">
        <dt>{{ t('shop.purchase.credit.offer.approvalResult') }}</dt>
        <dd>{{ codeLabel('purchaseRiskResult', resultRiskCode) }}</dd>
      </div>
      <div v-if="reviewStatus">
        <dt>{{ t('shop.purchase.credit.result.reviewStatus') }}</dt>
        <dd>{{ codeLabel('installmentSupplementStatus', reviewStatus) }}</dd>
      </div>
      <div v-if="deadline">
        <dt>{{ t('shop.purchase.credit.result.supplementDeadline') }}</dt>
        <dd>{{ formatDateTime(deadline) }}</dd>
      </div>
      <div v-if="kind === 'OFFER_UNAVAILABLE' && planVersion">
        <dt>{{ t('shop.purchase.credit.offer.planVersion') }}</dt>
        <dd>v{{ planVersion }}</dd>
      </div>
    </dl>

    <div v-if="kind === 'SUPPLEMENT'" class="credit-result__supplements">
      <h3>{{ t('shop.purchase.credit.result.supplement.requiredDocuments') }}</h3>
      <ul v-if="supplementItems.length">
        <li v-for="item in supplementItems" :key="item">{{ t(creditSupplementItemKey(item)) }}</li>
      </ul>
      <p v-else>{{ t('shop.purchase.credit.result.supplement.supplementEmpty') }}</p>
      <p class="credit-result__note">{{ t('shop.purchase.credit.result.supplement.supplementNote') }}</p>
    </div>

    <div class="credit-result__actions">
      <el-button class="shop-tap" plain @click="$emit('back')">{{ t('shop.purchase.credit.back') }}</el-button>
      <el-button class="shop-tap" type="primary" :loading="loading" @click="$emit('refresh')">
        {{ t('shop.installment.refresh') }}
      </el-button>
      <el-button
        v-if="canRenew"
        class="shop-tap"
        type="primary"
        :loading="renewing"
        :disabled="renewing"
        @click="$emit('renew')"
      >
        {{ t('shop.purchase.credit.offer.renew') }}
      </el-button>
    </div>
  </section>
</template>

<script setup lang="ts">
import { useI18n } from 'vue-i18n';
import { CircleClose, Clock, Document, Loading, WarningFilled } from '@element-plus/icons-vue';
import { formatDateTime } from '@/shop/utils/format';
import { useShopLabels } from '@/shop/composables/useShopLabels';
import {
  creditOfferUnavailableReason,
  creditResultKind,
  creditSupplementItemKey,
  normalizeCreditDateTime,
  normalizeCreditPlan,
  type CreditResultKind
} from '../credit-presentation';
import type { CreditGrantState } from '../types';

const props = defineProps<{
  state: CreditGrantState | null;
  loading?: boolean;
  renewing?: boolean;
}>();

const { t } = useI18n();
const { codeLabel } = useShopLabels();

const RESULT_KEYS: Record<CreditResultKind, string> = {
  PROCESSING: 'processing',
  MANUAL: 'manual',
  SUPPLEMENT: 'supplement',
  REJECTED: 'rejected',
  TECHNICAL_FAILURE: 'technicalFailure',
  BLOCKED: 'blocked',
  OFFER_UNAVAILABLE: 'offerUnavailable',
  UNKNOWN: 'unknown'
};

const kind = computed(() => creditResultKind(props.state));
const canRenew = computed(() => props.state?.canRenew === true);
const kindKey = computed(() => RESULT_KEYS[kind.value]);
const titleKey = computed(() => `shop.purchase.credit.result.${kindKey.value}.title`);
const descriptionKey = computed(() => {
  if (kind.value === 'OFFER_UNAVAILABLE') {
    return `shop.purchase.credit.result.offerUnavailable.${creditOfferUnavailableReason(
      props.state, normalizeCreditPlan(props.state?.plan)
    ).toLowerCase()}`;
  }
  return `shop.purchase.credit.result.${kindKey.value}.description`;
});
const icon = computed(() => {
  switch (kind.value) {
    case 'REJECTED': return CircleClose;
    case 'SUPPLEMENT': return Document;
    case 'TECHNICAL_FAILURE':
    case 'BLOCKED': return WarningFilled;
    case 'MANUAL':
    case 'OFFER_UNAVAILABLE': return Clock;
    default: return Loading;
  }
});
const resultRiskCode = computed(() => {
  switch (kind.value) {
    case 'REJECTED': return 'REJECT';
    case 'MANUAL': return 'MANUAL';
    case 'SUPPLEMENT': return 'SUPPLEMENT';
    case 'TECHNICAL_FAILURE': return 'TECHNICAL_FAILURE';
    case 'PROCESSING': return 'PROCESSING';
    default: return '';
  }
});
const reviewStatus = computed(() => {
  if (!['MANUAL', 'SUPPLEMENT'].includes(kind.value)) return '';
  return props.state?.reviewStatus || '';
});
const deadline = computed(() => {
  if (!['MANUAL', 'SUPPLEMENT'].includes(kind.value)) return '';
  return normalizeCreditDateTime(props.state?.supplementDeadline || props.state?.dueTime);
});
const supplementItems = computed(() => (props.state?.supplementItems || []).filter(Boolean));
const planVersion = computed(() => normalizeCreditPlan(props.state?.plan)?.planVersion || props.state?.plan?.planVersion || '');
const hasMeta = computed(() => !!(props.state?.applyNo || resultRiskCode.value || reviewStatus.value || deadline.value
  || (kind.value === 'OFFER_UNAVAILABLE' && planVersion.value)));
</script>

<style lang="scss" scoped>
.credit-result {
  box-sizing: border-box;
  width: 100%;
  padding: 20px 16px;

  &__hero { display: flex; align-items: flex-start; gap: 12px; }
  &__hero > .el-icon { flex: 0 0 auto; margin-top: 2px; }
  &__hero h2 { margin: 0 0 6px; font-size: 20px; }
  &__hero p { margin: 0; color: var(--shop-color-text-sub); line-height: 1.5; }
  &__hero.is-processing > .el-icon { color: var(--shop-color-brand); }
  &__hero.is-manual > .el-icon,
  &__hero.is-supplement > .el-icon,
  &__hero.is-offer_unavailable > .el-icon { color: var(--el-color-warning); }
  &__hero.is-rejected > .el-icon,
  &__hero.is-technical_failure > .el-icon,
  &__hero.is-blocked > .el-icon { color: var(--shop-color-promo); }
  &__meta {
    display: grid;
    gap: 8px;
    margin: 16px 0 0;
    padding-top: 12px;
    border-top: 1px solid var(--shop-color-border);
  }
  &__meta div { display: flex; justify-content: space-between; gap: 12px; min-width: 0; }
  &__meta dt { color: var(--shop-color-text-sub); }
  &__meta dd { margin: 0; text-align: right; overflow-wrap: anywhere; }
  &__supplements {
    margin-top: 16px;
    padding: 12px;
    border: 1px solid var(--shop-color-border);
    border-radius: 10px;
    background: #fafbfc;
  }
  &__supplements h3 { margin: 0 0 8px; font-size: 16px; }
  &__supplements ul { margin: 0 0 8px; padding-left: 20px; }
  &__supplements li { margin: 4px 0; overflow-wrap: anywhere; }
  &__note { margin: 8px 0 0; color: var(--shop-color-text-sub); font-size: 13px; line-height: 1.5; }
  &__actions { display: flex; justify-content: flex-end; gap: 8px; flex-wrap: wrap; margin-top: 18px; }

  @media (max-width: 480px) {
    &__actions > * { flex: 1 1 100%; margin: 0; }
  }
}
@keyframes credit-result-spin { to { transform: rotate(360deg); } }
.credit-result__hero > .el-icon.is-loading { animation: credit-result-spin 1.2s linear infinite; }
</style>
