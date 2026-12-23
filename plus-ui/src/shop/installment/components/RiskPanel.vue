<template>
  <section class="risk-panel shop-card" aria-live="polite">
    <h2>{{ t('shop.installment.risk.title') }}</h2>
    <div class="risk-panel__result" :class="`is-${decision.toLowerCase()}`">
      <el-icon v-if="decision === 'PASS'"><CircleCheck /></el-icon>
      <el-icon v-else-if="decision === 'REJECT'"><CircleClose /></el-icon>
      <el-icon v-else-if="decision === 'PROCESSING'"><Loading /></el-icon>
      <strong>{{ t(`shop.installment.risk.${riskKey}`) }}</strong>
    </div>

    <p v-if="store.pollingExhausted" role="status">{{ t('shop.installment.risk.pollStopped') }}</p>
    <el-button v-if="['PROCESSING', 'TECHNICAL_FAILURE', 'MANUAL'].includes(decision)" class="shop-tap" plain :loading="store.loading" @click="refresh">
      {{ t('shop.installment.refresh') }}
    </el-button>

    <div v-if="decision === 'SUPPLEMENT' || supplements.length" class="risk-panel__supplements">
      <article v-for="requirement in supplements" :key="requirement.itemCode" class="risk-panel__supplement">
        <h3>{{ requirement.itemCode }}</h3>
        <p v-if="requirement.dueTime">{{ t('shop.installment.risk.due') }}: {{ formatDateTime(requirement.dueTime) }}</p>
        <p v-if="requirement.status">{{ codeLabel('installmentSupplementStatus', requirement.status) }}</p>
        <p v-if="requirement.expired || requirement.status === 'TIMEOUT'" class="risk-panel__error" role="alert">{{ t('shop.installment.status.EXPIRED') }}</p>
        <template v-else-if="pendingId(requirement.itemCode)">
          <p role="status">{{ receiptStatus(requirement.itemCode) }}</p>
          <el-button class="shop-tap" plain :loading="store.acting" @click="recover(requirement.itemCode)">{{ t('shop.installment.retry') }}</el-button>
        </template>
        <template v-else-if="store.journey?.allowedActions.includes('SUBMIT_SUPPLEMENT')">
          <el-input
            v-model="jsonContent[requirement.itemCode]"
            type="textarea"
            :rows="2"
            :placeholder="t('shop.installment.risk.structuredContent')"
            :disabled="store.uploading || store.acting"
          />
          <input
            :id="`supplement-${requirement.itemCode}`"
            class="risk-panel__file"
            type="file"
            accept="image/jpeg,image/png,image/webp,.jpg,.jpeg,.png,.webp"
            :disabled="store.uploading || store.acting"
            @change="event => selectFile(requirement, event)"
          />
          <p v-if="files[requirement.itemCode]">{{ files[requirement.itemCode]?.name }}</p>
          <div class="risk-panel__supplement-actions">
            <el-button class="shop-tap" plain :disabled="store.uploading || store.acting" @click="chooseFile(requirement.itemCode)">
              {{ t('shop.installment.upload.choose') }}
            </el-button>
            <el-button class="shop-tap" plain :loading="store.uploading || store.acting" :disabled="!canSubmit(requirement.itemCode)" @click="submit(requirement)">
              {{ t('shop.installment.risk.submitSupplement') }}
            </el-button>
          </div>
        </template>
      </article>
      <p v-if="uploadError" class="risk-panel__error" role="alert">{{ uploadError }}</p>
    </div>
  </section>
</template>

<script setup lang="ts">
import { useI18n } from 'vue-i18n';
import { CircleCheck, CircleClose, Loading } from '@element-plus/icons-vue';
import { useInstallmentStore } from '@/shop/store/installment';
import { riskDecisionOf } from '@/shop/installment/routing';
import { formatDateTime } from '@/shop/utils/format';
import { InstallmentImageError, prepareInstallmentImage } from '@/shop/installment/media';
import type { InstallmentSupplement } from '@/shop/installment/types';
import { useShopLabels } from '@/shop/composables/useShopLabels';

const { t, te } = useI18n();
const { codeLabel } = useShopLabels();
const store = useInstallmentStore();
const uploadError = ref('');
const files = ref<Record<string, File>>({});
const jsonContent = ref<Record<string, string>>({});
const decision = computed(() => riskDecisionOf(store.journey));
const supplements = computed<InstallmentSupplement[]>(() => {
  const items = [...(store.journey?.requiredSupplements || [])];
  for (const itemCode of Object.keys(store.supplementRequestIds)) {
    if (!items.some(item => item.itemCode === itemCode)) items.push({ itemCode, status: '', expired: false });
  }
  return items;
});
const riskKey = computed(() => ({ PASS: 'pass', REJECT: 'reject', MANUAL: 'manual', SUPPLEMENT: 'supplement', PROCESSING: 'processing', TECHNICAL_FAILURE: 'technicalFailure' })[decision.value]);
const pendingId = (itemCode: string) => store.supplementRequestIds[itemCode] || '';
const canSubmit = (itemCode: string) => !store.uploading && !store.acting && (!!files.value[itemCode] || !!jsonContent.value[itemCode]?.trim());

function receiptStatus(itemCode: string): string {
  const id = pendingId(itemCode);
  if (store.lastActionReceipt?.actionRequestId === id) {
    const status = codeLabel('installmentActionStatus', store.lastActionReceipt.status);
    const reviewStatus = store.lastActionReceipt.reviewStatus;
    return reviewStatus ? `${status} · ${codeLabel('installmentStatus', reviewStatus)}` : status;
  }
  return t('shop.installment.risk.processing');
}

function errorText(code: string): string {
  const key = `shop.installment.errors.${code}`;
  return te(key) ? t(key) : t('shop.installment.errors.REQUEST_FAILED');
}

function chooseFile(itemCode: string) {
  document.getElementById(`supplement-${itemCode}`)?.click();
}

async function selectFile(requirement: InstallmentSupplement, event: Event) {
  const input = event.target as HTMLInputElement;
  const file = input.files?.[0];
  uploadError.value = '';
  if (!file) return;
  try {
    const prepared = await prepareInstallmentImage(file);
    files.value = { ...files.value, [requirement.itemCode]: prepared.file };
  } catch (error) {
    uploadError.value = errorText(error instanceof InstallmentImageError ? error.code : 'IMAGE_DECODE');
  } finally {
    input.value = '';
  }
}

async function submit(requirement: InstallmentSupplement) {
  uploadError.value = '';
  let content: Record<string, unknown> = {};
  const raw = jsonContent.value[requirement.itemCode]?.trim();
  if (raw) {
    try {
      const parsed = JSON.parse(raw) as unknown;
      if (!parsed || typeof parsed !== 'object' || Array.isArray(parsed)) throw new Error('object required');
      content = parsed as Record<string, unknown>;
    } catch {
      uploadError.value = errorText('SUPPLEMENT_CONTENT_INVALID');
      return;
    }
  }
  const succeeded = await store.uploadSupplement(requirement, files.value[requirement.itemCode], content);
  if (store.errorCode) uploadError.value = errorText(store.errorCode);
  if (succeeded) {
    const nextFiles = { ...files.value };
    const nextContent = { ...jsonContent.value };
    delete nextFiles[requirement.itemCode];
    delete nextContent[requirement.itemCode];
    files.value = nextFiles;
    jsonContent.value = nextContent;
  }
}

async function recover(itemCode: string) {
  uploadError.value = '';
  await store.recoverSupplement(pendingId(itemCode));
  if (store.errorCode) uploadError.value = errorText(store.errorCode);
}

async function refresh() {
  store.stopPolling();
  await store.refresh({ drafts: false });
  if (decision.value === 'PROCESSING') store.startPolling();
}
</script>

<style lang="scss" scoped>
.risk-panel {
  box-sizing: border-box;
  width: 100%;
  padding: 20px 16px;
  h2 { margin: 0 0 18px; font-size: 20px; }
  &__result { display: flex; align-items: center; gap: 10px; margin-bottom: 16px; font-size: 18px; }
  &__result .el-icon { font-size: 28px; }
  &__result.is-pass { color: var(--shop-color-success); }
  &__result.is-reject,
  &__result.is-technical_failure { color: var(--shop-color-promo); }
  &__result.is-processing .el-icon { animation: risk-spin 1.2s linear infinite; }
  &__supplements { display: grid; gap: 12px; margin-top: 16px; }
  &__supplement { box-sizing: border-box; min-width: 0; padding: 14px; border: 1px solid var(--shop-color-border); border-radius: 10px; }
  &__supplement h3 { margin: 0 0 8px; font-size: 16px; overflow-wrap: anywhere; }
  &__file { position: absolute; width: 1px; height: 1px; clip-path: inset(50%); }
  &__supplement-actions { display: flex; gap: 8px; flex-wrap: wrap; }
  &__error { color: var(--shop-color-promo); }
  @media (min-width: 768px) { &__supplements { grid-template-columns: repeat(2, minmax(0, 1fr)); } }
}
@keyframes risk-spin { to { transform: rotate(360deg); } }
</style>
