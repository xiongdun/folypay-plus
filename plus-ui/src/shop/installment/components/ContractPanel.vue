<template>
  <section class="contract-panel shop-card">
    <h2>{{ t('shop.installment.contract.title') }}</h2>
    <el-alert v-if="store.signed" type="success" :title="t('shop.installment.contract.signed')" :description="t('shop.installment.contract.readOnly')" :closable="false" show-icon />
    <el-alert v-else-if="hasExternalReturn" type="info" :title="t('shop.installment.contract.externalPending')" :closable="false" show-icon />
    <el-alert v-else-if="store.journey?.contractStatus === 'REVISION_PENDING'" type="warning" :title="t('shop.installment.contract.revisionPending')" :closable="false" show-icon />
    <el-alert v-else-if="['SIGNING', 'PROCESSING'].includes(store.journey?.contractStatus || '')" type="warning" :title="t('shop.installment.contract.signing')" :closable="false" show-icon />
    <el-alert v-else-if="['TECHNICAL_FAILURE', 'FAILED'].includes(store.journey?.contractStatus || '')" type="error" :title="t('shop.installment.contract.technicalFailure')" :closable="false" show-icon />
    <el-alert v-if="store.errorCode" class="contract-panel__alert" type="error" :title="errorText(store.errorCode)" :closable="false" show-icon />

    <PlanDetails v-if="plan" :plan="plan" show-schedule />
    <dl class="contract-panel__identity">
      <div><dt>{{ t('shop.installment.applicationNo') }}</dt><dd>{{ store.journey?.creditApplyNo || '-' }}</dd></div>
      <div><dt>{{ t('shop.installment.contract.title') }}</dt><dd>{{ store.journey?.contractId || '-' }} · v{{ store.journey?.contractVersion || '-' }}</dd></div>
      <div><dt>{{ t('shop.installment.progress.status') }}</dt><dd>{{ codeLabel('installmentContractStatus', store.journey?.contractStatus) }}</dd></div>
      <div v-if="store.journey?.signedTime"><dt>{{ t('shop.installment.contract.signed') }}</dt><dd>{{ formatDateTime(store.journey.signedTime) }}</dd></div>
    </dl>

    <div class="contract-panel__document">
      <el-button v-if="canView" class="shop-tap" plain :loading="loadingContract" @click="loadContract">{{ t('shop.installment.contract.view') }}</el-button>
      <a v-if="contractUrl" class="contract-panel__link shop-tap" :href="contractUrl" target="_blank" rel="noopener noreferrer">{{ t('shop.installment.contract.view') }}</a>
    </div>

    <div v-if="!store.signed" class="contract-panel__signing">
      <input id="contract-signature" class="contract-panel__file" type="file" accept="image/jpeg,image/png,image/webp,.jpg,.jpeg,.png,.webp" :disabled="store.uploading || store.acting" @change="uploadSignature" />
      <el-button v-if="canUploadSignature" class="shop-tap" plain :loading="store.uploading" @click="chooseSignature">{{ t('shop.installment.contract.selectSignature') }}</el-button>
      <p v-if="signatureReady" role="status">{{ t('shop.installment.contract.signatureReady') }}</p>
    </div>

    <div class="contract-panel__actions">
      <el-button v-if="store.signed && store.journey?.allowedActions.includes('REVISE_CONTRACT')" class="shop-tap" plain type="warning" :loading="store.acting" @click="revise">
        {{ t('shop.installment.contract.revise') }}
      </el-button>
      <el-button class="shop-tap" plain :loading="store.loading" @click="refresh">{{ t('shop.installment.refresh') }}</el-button>
      <el-button v-if="!store.signed" class="shop-btn-buy shop-tap" type="primary" :loading="store.acting" :disabled="!canSign" @click="sign">
        {{ t('shop.installment.contract.sign') }}
      </el-button>
    </div>
  </section>
</template>

<script setup lang="ts">
import { useI18n } from 'vue-i18n';
import { useRoute } from 'vue-router';
import { ElMessageBox } from 'element-plus/es';
import PlanDetails from './PlanDetails.vue';
import { useInstallmentStore } from '@/shop/store/installment';
import { formatDateTime } from '@/shop/utils/format';
import { prepareInstallmentImage, InstallmentImageError } from '@/shop/installment/media';
import type { InstallmentFileReceipt } from '@/shop/installment/types';
import { useShopLabels } from '@/shop/composables/useShopLabels';

const { t, te } = useI18n();
const { codeLabel } = useShopLabels();
const route = useRoute();
const store = useInstallmentStore();
const signature = ref<InstallmentFileReceipt>();
const contractUrl = ref('');
const loadingContract = ref(false);
const hasExternalReturn = computed(() => ['sign', 'signResult', 'contract', 'code', 'externalReturn'].some(key => route.query[key] !== undefined));
const plan = computed(() => store.journey?.availablePlans.find(item => item.planId === store.journey?.planId && item.planVersion === store.journey?.planVersion));
const evidence = computed(() => ({
  ref: signature.value?.evidenceResourceRef || store.journey?.evidenceResourceRef || '',
  hash: signature.value?.evidenceSha256 || store.journey?.evidenceSha256 || ''
}));
const signatureReady = computed(() => !!evidence.value.ref && !!evidence.value.hash);
const canSign = computed(() => !!store.journey?.contractId && !!store.journey.contractVersion && signatureReady.value
  && !!store.journey.allowedActions.includes('SIGN_CONTRACT') && !store.acting);
const canUploadSignature = computed(() => !!store.journey?.allowedActions.includes('SIGN_CONTRACT'));
const canView = computed(() => !!store.journey?.contractId && !!store.journey.contractVersion && !!store.journey.allowedActions.includes('VIEW_CONTRACT'));

function errorText(code: string): string {
  const key = `shop.installment.errors.${code}`;
  return te(key) ? t(key) : t('shop.installment.errors.REQUEST_FAILED');
}

function chooseSignature() {
  document.getElementById('contract-signature')?.click();
}

async function uploadSignature(event: Event) {
  const input = event.target as HTMLInputElement;
  const file = input.files?.[0];
  if (!file) return;
  try {
    const prepared = await prepareInstallmentImage(file);
    signature.value = await store.uploadSignature(prepared.file);
  } catch (error) {
    store.errorCode = error instanceof InstallmentImageError ? error.code : 'IMAGE_DECODE';
  } finally {
    input.value = '';
  }
}

async function revise() {
  try {
    const result = await ElMessageBox.prompt(t('shop.installment.contract.revisionReasonPlaceholder'), {
      confirmButtonText: t('shop.common.confirm'),
      cancelButtonText: t('shop.common.cancel'),
      customClass: 'shop-confirm-box',
      inputPattern: /^[\s\S]{1,500}$/,
      inputValidator: (value: string) => !!value?.trim()
    });
    await store.reviseContract(result.value.trim());
  } catch {
    // 取消修订不改变已签合同。
  }
}

async function sign() {
  if (!canSign.value || !store.journey?.contractId || !store.journey.contractVersion) return;
  await store.signContract(store.journey.contractId, store.journey.contractVersion, evidence.value.ref, evidence.value.hash);
}

async function loadContract() {
  loadingContract.value = true;
  try {
    const content = await store.getContractContent();
    contractUrl.value = content?.downloadUrl || '';
  } finally {
    loadingContract.value = false;
  }
}

async function refresh() {
  store.stopPolling();
  contractUrl.value = '';
  await store.refresh({ drafts: false });
  if (['SIGNING', 'PROCESSING'].includes(store.journey?.contractStatus || '')) store.startPolling();
}

watch(() => store.journey?.contractVersion, () => {
  signature.value = undefined;
  contractUrl.value = '';
});
</script>

<style lang="scss" scoped>
.contract-panel {
  box-sizing: border-box;
  width: 100%;
  padding: 16px;
  h2 { margin: 0 0 16px; font-size: 20px; }
  .el-alert { margin-bottom: 12px; }
  &__alert { margin-top: 12px; }
  &__identity { display: grid; gap: 8px; }
  &__identity div { display: flex; justify-content: space-between; gap: 12px; min-width: 0; }
  &__identity dt { color: var(--shop-color-text-sub); }
  &__identity dd { margin: 0; text-align: right; overflow-wrap: anywhere; }
  &__document,
  &__signing { display: flex; align-items: center; gap: 10px; flex-wrap: wrap; margin-top: 16px; }
  &__file { position: absolute; width: 1px; height: 1px; clip-path: inset(50%); }
  &__link { display: inline-flex; align-items: center; padding: 0 12px; color: var(--shop-color-brand); text-decoration: none; }
  &__actions { display: flex; justify-content: flex-end; gap: 8px; flex-wrap: wrap; margin-top: 16px; }
  @media (max-width: 480px) { &__actions > * { flex: 1 1 100%; margin: 0; } }
}
</style>
