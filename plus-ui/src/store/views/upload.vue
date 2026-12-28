<template>
  <div class="store-app">
    <main class="store-container upload-container">
      <section class="store-card">
        <div class="store-auth__top">
          <div><h1>{{ t('storeWorkbench.upload.title') }}</h1><p class="store-muted">{{ t('storeWorkbench.upload.subtitle') }}</p></div>
          <StoreLanguageSwitch />
        </div>
        <template v-if="store.ready">
          <p><strong>{{ t('storeWorkbench.upload.order') }}:</strong> {{ store.orderNo }}</p>
          <p class="store-muted">{{ t('storeWorkbench.upload.sessionExpires') }}: {{ store.expiresAt }}</p>
          <div class="store-stepper" :aria-label="t('storeWorkbench.upload.steps')">
            <span v-for="(label, index) in stepLabels" :key="label" :aria-current="step === index ? 'step' : undefined">{{ index + 1 }}. {{ t(label) }}</span>
          </div>
          <p v-if="errorMessage" class="store-error" role="alert">{{ errorMessage }}</p>
          <p v-if="localError" class="store-error" role="alert">{{ localError }}</p>
          <p v-if="restored" class="store-success" role="status">{{ t('storeWorkbench.upload.restored') }}</p>

          <section v-if="step === 0" aria-labelledby="vin-step">
            <h2 id="vin-step">{{ t('storeWorkbench.upload.stepVin') }}</h2>
            <p class="store-muted">{{ t('storeWorkbench.upload.vinHint') }}</p>
            <el-form label-position="top" @submit.prevent="saveVin">
              <el-form-item :label="t('storeWorkbench.evidence.vin')" :error="vinError">
                <el-input v-model="store.draft.vin" maxlength="17" show-word-limit autocomplete="off" @input="onVinInput" />
              </el-form-item>
              <div class="store-actions upload-actions">
                <el-button type="primary" native-type="submit" class="store-tap" :loading="store.busy">{{ t('storeWorkbench.action.save') }}</el-button>
                <el-button class="store-tap" plain :disabled="store.busy" @click="skipVin">{{ t('storeWorkbench.upload.skipVin') }}</el-button>
              </div>
            </el-form>
          </section>

          <section v-else-if="step === 1" aria-labelledby="photos-step">
            <h2 id="photos-step">{{ t('storeWorkbench.upload.stepPhotos') }}</h2>
            <p class="store-muted">{{ t('storeWorkbench.upload.photosHint') }}</p>
            <div class="store-photo-grid">
              <div v-for="code in imageCodes" :key="code" class="store-upload-photo" :data-photo="code">
                <label :for="`evidence-${code}`">
                  {{ t(`storeWorkbench.evidence.${code}`) }}
                  <el-tag v-if="isRequiredImage(code)" size="small" type="danger">{{ t('storeWorkbench.upload.required') }}</el-tag>
                  <el-tag v-else size="small" type="info">{{ t('storeWorkbench.upload.optional') }}</el-tag>
                </label>
                <input :id="`evidence-${code}`" type="file" accept="image/jpeg,image/png,image/webp,.jpg,.jpeg,.png,.webp" capture="environment" :disabled="store.busy" @change="event => handleImage(event, code)" />
                <el-button class="store-tap" plain :loading="uploadingCode === code" :disabled="store.busy" @click="chooseImage(code)">{{ t('storeWorkbench.action.upload') }}</el-button>
                <img v-if="store.imageUrls[code]" :src="store.imageUrls[code]" :alt="t(`storeWorkbench.evidence.${code}`)" />
                <span v-else-if="store.draft.images[code]" class="store-success">{{ t('storeWorkbench.evidence.uploaded') }}</span>
              </div>
            </div>
            <div class="store-actions upload-actions">
              <el-button class="store-tap" @click="step = 0">{{ t('storeWorkbench.action.previous') }}</el-button>
              <el-button type="primary" class="store-tap" :loading="store.busy" @click="savePhotos">{{ t('storeWorkbench.action.next') }}</el-button>
            </div>
          </section>

          <section v-else aria-labelledby="review-step">
            <h2 id="review-step">{{ t('storeWorkbench.upload.stepReview') }}</h2>
            <p class="store-muted">{{ t('storeWorkbench.upload.reviewHint') }}</p>
            <el-form label-position="top" @submit.prevent="saveContact">
              <el-form-item :label="t('storeWorkbench.evidence.vin')" :error="vinError">
                <el-input v-model="store.draft.vin" maxlength="17" show-word-limit autocomplete="off" @input="onVinInput" />
                <p class="store-muted upload-hint">{{ t('storeWorkbench.upload.vinEditHint') }}</p>
              </el-form-item>
              <h3>{{ t('storeWorkbench.upload.emergencyTitle') }}</h3>
              <div class="store-form-grid">
                <el-form-item :label="t('storeWorkbench.evidence.contactName')">
                  <el-input v-model="store.draft.emergencyContactName" autocomplete="off" />
                </el-form-item>
                <el-form-item :label="t('storeWorkbench.evidence.contactPhone')">
                  <el-input v-model="store.draft.emergencyContactPhone" inputmode="tel" autocomplete="off" />
                </el-form-item>
                <el-form-item :label="t('storeWorkbench.evidence.contactRelationship')">
                  <el-input v-model="store.draft.emergencyContactRelationship" autocomplete="off" />
                </el-form-item>
              </div>
              <div v-if="missingItems.length" class="store-error">
                <strong>{{ t('storeWorkbench.delivery.missing') }}</strong>
                <ul><li v-for="item in missingItems" :key="item">{{ codeLabel('missing', item) }}</li></ul>
              </div>
              <p v-else class="store-success">{{ t('storeWorkbench.upload.completed') }}</p>
              <div class="store-actions upload-actions">
                <el-button class="store-tap" @click="step = 1">{{ t('storeWorkbench.action.previous') }}</el-button>
                <el-button type="primary" native-type="submit" class="store-tap" :loading="store.busy">{{ t('storeWorkbench.action.save') }}</el-button>
                <el-button class="store-tap" :loading="store.busy" @click="restore">{{ t('storeWorkbench.action.refresh') }}</el-button>
              </div>
            </el-form>
          </section>
        </template>
        <div v-else v-loading="store.busy" class="upload-unavailable">
          <el-empty :description="unavailableMessage" />
          <el-button v-if="ticket" class="store-tap" :disabled="store.busy" @click="initialize">{{ t('storeWorkbench.action.retry') }}</el-button>
        </div>
      </section>
    </main>
  </div>
</template>

<script setup lang="ts">
import { useI18n } from 'vue-i18n';
import StoreLanguageSwitch from '@/store/components/StoreLanguageSwitch.vue';
import type { EvidenceImageCode } from '@/store/api/types';
import { applyStoreLanguage } from '@/store/locale';
import { useStoreUpload } from '@/store/stores/upload';
import { evidenceMissingItems, isValidVin, normalizeVin, REQUIRED_EVIDENCE_IMAGES } from '@/store/utils/evidence';
import { useStoreLabels } from '@/store/composables/useStoreLabels';
import { prepareInstallmentImage } from '@/shop/installment/media';
import '@/store/styles/theme.scss';

const { t } = useI18n();
const { codeLabel } = useStoreLabels();
const route = useRoute();
const store = useStoreUpload();
const step = ref(0);
const vinError = ref('');
const localError = ref('');
const restored = ref(false);
const uploadingCode = ref<EvidenceImageCode | ''>('');
const ticket = computed(() => typeof route.query.ticket === 'string' ? route.query.ticket.trim() : '');
const imageCodes: EvidenceImageCode[] = ['VIN', 'STAMP', 'FRONT', 'REAR', 'LEFT', 'RIGHT'];
const stepLabels = ['storeWorkbench.upload.stepVin', 'storeWorkbench.upload.stepPhotos', 'storeWorkbench.upload.stepReview'];
const missingItems = computed(() => evidenceMissingItems(store.draft));
const errorMessage = computed(() => {
  const messages: Record<string, string> = {
    EMPTY_DRAFT: t('storeWorkbench.upload.emptyProtected'),
    FORBIDDEN: t('storeWorkbench.upload.forbidden'),
    EXPIRED: t('storeWorkbench.upload.expired'),
    TICKET_REJECTED: t('storeWorkbench.upload.exchangeFailed')
  };
  return store.errorCode ? messages[store.errorCode] || t('storeWorkbench.upload.operationFailed') : '';
});
const unavailableMessage = computed(() => {
  if (store.errorCode === 'EXPIRED') return t('storeWorkbench.upload.expired');
  if (store.errorCode || ticket.value) return t('storeWorkbench.upload.exchangeFailed');
  return t('storeWorkbench.upload.noSession');
});

function isRequiredImage(code: EvidenceImageCode): boolean {
  return REQUIRED_EVIDENCE_IMAGES.includes(code);
}
function onVinInput(): void {
  store.draft.vin = normalizeVin(store.draft.vin);
  vinError.value = '';
  localError.value = '';
}

async function initialize(): Promise<void> {
  localError.value = '';
  if (store.uploadSession && !store.ready) {
    store.expire();
    return;
  }
  if (store.ready && (!ticket.value || store.sourceTicket === ticket.value)) {
    restored.value = await store.restore();
    return;
  }
  if (ticket.value) {
    restored.value = false;
    await store.exchange(ticket.value);
  } else if (store.ready) {
    restored.value = await store.restore();
  } else {
    store.clear();
  }
}

async function restore(): Promise<void> {
  // 显式刷新按钮允许用服务端同版本覆盖本地未保存输入。
  restored.value = await store.restore(true);
}

async function saveVin(): Promise<void> {
  store.draft.vin = normalizeVin(store.draft.vin);
  if (!store.draft.vin.trim()) {
    step.value = 1;
    return;
  }
  if (!isValidVin(store.draft.vin)) {
    vinError.value = t('storeWorkbench.evidence.invalidVin');
    return;
  }
  if (await store.save()) step.value = 1;
}

function skipVin(): void {
  store.draft.vin = '';
  vinError.value = '';
  localError.value = '';
  step.value = 1;
}

async function savePhotos(): Promise<void> {
  const missingPhotos = REQUIRED_EVIDENCE_IMAGES.filter(code => !store.draft.images[code]);
  if (missingPhotos.length) {
    localError.value = `${t('storeWorkbench.upload.photosIncomplete')}: ${missingPhotos.map(code => codeLabel('missing', code)).join('、')}`;
    return;
  }
  if (store.draft.vin.trim() && !isValidVin(store.draft.vin)) {
    step.value = 0;
    vinError.value = t('storeWorkbench.evidence.invalidVin');
    return;
  }
  localError.value = '';
  if (await store.save()) step.value = 2;
}

async function saveContact(): Promise<void> {
  store.draft.vin = normalizeVin(store.draft.vin);
  if (store.draft.vin.trim() && !isValidVin(store.draft.vin)) {
    vinError.value = t('storeWorkbench.evidence.invalidVin');
    return;
  }
  vinError.value = '';
  localError.value = '';
  if (await store.save()) {
    if (!missingItems.value.length) step.value = 2;
  }
}

function chooseImage(code: EvidenceImageCode): void {
  if (!store.busy) document.getElementById(`evidence-${code}`)?.click();
}

async function handleImage(event: Event, code: EvidenceImageCode): Promise<void> {
  const input = event.target as HTMLInputElement;
  const file = input.files?.[0];
  localError.value = '';
  if (!file) return;
  uploadingCode.value = code;
  try {
    const prepared = await prepareInstallmentImage(file);
    if (await store.uploadImage(prepared.file, code)) {
      // 每次图片上传后立即绑定到服务端草稿，刷新不依赖本地 File 或 base64。
      await store.save();
    } else if (store.errorCode) {
      localError.value = errorMessage.value;
    }
  } catch {
    localError.value = t('storeWorkbench.upload.imageError');
  } finally {
    uploadingCode.value = '';
    input.value = '';
  }
}

let expiryTimer: ReturnType<typeof setInterval> | undefined;
function onPageShow(event: PageTransitionEvent): void {
  if (event.persisted) void initialize();
}
function onVisibilityChange(): void {
  if (document.visibilityState === 'visible') void initialize();
}
onMounted(() => {
  applyStoreLanguage();
  void initialize();
  expiryTimer = setInterval(() => {
    if (store.uploadSession && Date.parse(store.expiresAt) <= Date.now()) store.expire();
  }, 1000);
  window.addEventListener('pageshow', onPageShow);
  document.addEventListener('visibilitychange', onVisibilityChange);
});
onBeforeUnmount(() => {
  if (expiryTimer) clearInterval(expiryTimer);
  window.removeEventListener('pageshow', onPageShow);
  document.removeEventListener('visibilitychange', onVisibilityChange);
});
</script>

<style scoped>
.upload-container { max-width: 920px; }
.upload-actions { margin-top: 16px; }
.upload-unavailable { min-height: 220px; }
.upload-hint { margin: 4px 0 0; font-size: 12px; }
.upload-consent { align-items: flex-start; height: auto; min-height: 44px; white-space: normal; }
.upload-consent :deep(.el-checkbox__label) { white-space: normal; line-height: 1.5; }
.store-upload-photo label { display: flex; align-items: center; gap: 6px; flex-wrap: wrap; }
@media (max-width: 480px) { .upload-container { padding-inline: 10px; } }
</style>
