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

          <section v-if="step === 0" aria-labelledby="vehicle-step">
            <h2 id="vehicle-step">{{ t('storeWorkbench.upload.stepVehicle') }}</h2>
            <el-form label-position="top" @submit.prevent="saveVehicle">
              <el-form-item :label="t('storeWorkbench.evidence.vin')" required :error="vinError">
                <el-input v-model="store.draft.vin" maxlength="17" show-word-limit autocomplete="off" @input="store.draft.vin = normalizeVin(store.draft.vin); vinError = ''" />
              </el-form-item>
              <el-button type="primary" native-type="submit" class="store-tap" :loading="store.busy">{{ t('storeWorkbench.action.save') }}</el-button>
            </el-form>
          </section>

          <section v-else-if="step === 1" aria-labelledby="photos-step">
            <h2 id="photos-step">{{ t('storeWorkbench.upload.stepPhotos') }}</h2>
            <div class="store-photo-grid">
              <div v-for="code in imageCodes" :key="code" class="store-upload-photo">
                <label :for="`evidence-${code}`">{{ t(`storeWorkbench.evidence.${code}`) }}</label>
                <input :id="`evidence-${code}`" type="file" accept="image/jpeg,image/png,image/webp,.jpg,.jpeg,.png,.webp" capture="environment" :disabled="store.busy" @change="event => handleImage(event, code)" />
                <el-button class="store-tap" plain :loading="uploadingCode === code" :disabled="store.busy" @click="chooseImage(code)">{{ t('storeWorkbench.action.upload') }}</el-button>
                <img v-if="store.imageUrls[code]" :src="store.imageUrls[code]" :alt="t(`storeWorkbench.evidence.${code}`)" />
                <span v-else-if="store.draft.images[code]" class="store-success">{{ t('storeWorkbench.evidence.uploaded') }}</span>
              </div>
            </div>
            <div class="store-actions upload-actions"><el-button class="store-tap" @click="step = 0">{{ t('storeWorkbench.action.previous') }}</el-button><el-button type="primary" class="store-tap" :loading="store.busy" @click="savePhotos">{{ t('storeWorkbench.action.save') }}</el-button></div>
          </section>

          <section v-else-if="step === 2" aria-labelledby="contact-step">
            <h2 id="contact-step">{{ t('storeWorkbench.upload.stepContact') }}</h2>
            <el-form label-position="top" @submit.prevent="saveContact">
              <el-form-item :label="t('storeWorkbench.evidence.contactName')" required><el-input v-model="store.draft.emergencyContactName" autocomplete="off" /></el-form-item>
              <el-form-item :label="t('storeWorkbench.evidence.contactPhone')" required><el-input v-model="store.draft.emergencyContactPhone" autocomplete="off" /></el-form-item>
              <el-form-item><el-checkbox v-model="store.draft.authorizationConfirmed" class="upload-consent">{{ t('storeWorkbench.evidence.authorization') }}</el-checkbox></el-form-item>
              <div class="store-actions"><el-button class="store-tap" @click="step = 1">{{ t('storeWorkbench.action.previous') }}</el-button><el-button type="primary" native-type="submit" class="store-tap" :loading="store.busy">{{ t('storeWorkbench.action.save') }}</el-button></div>
            </el-form>
          </section>

          <section v-else aria-labelledby="review-step">
            <h2 id="review-step">{{ t('storeWorkbench.upload.stepReview') }}</h2>
            <p><strong>VIN:</strong> {{ store.draft.vin }}</p>
            <p><strong>{{ t('storeWorkbench.evidence.contactName') }}:</strong> {{ store.draft.emergencyContactName }}</p>
            <div v-if="missingItems.length" class="store-error"><strong>{{ t('storeWorkbench.delivery.missing') }}</strong><ul><li v-for="item in missingItems" :key="item">{{ codeLabel('missing', item) }}</li></ul></div>
            <p v-else class="store-success">{{ t('storeWorkbench.upload.completed') }}</p>
            <div class="store-actions"><el-button class="store-tap" @click="step = 2">{{ t('storeWorkbench.action.previous') }}</el-button><el-button class="store-tap" :loading="store.busy" @click="restore">{{ t('storeWorkbench.action.refresh') }}</el-button></div>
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
import { evidenceMissingItems, isValidVin, normalizeVin } from '@/store/utils/evidence';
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
const stepLabels = ['storeWorkbench.upload.stepVehicle', 'storeWorkbench.upload.stepPhotos', 'storeWorkbench.upload.stepContact', 'storeWorkbench.upload.stepReview'];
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

async function saveVehicle(): Promise<void> {
  store.draft.vin = normalizeVin(store.draft.vin);
  if (!isValidVin(store.draft.vin)) {
    vinError.value = t('storeWorkbench.evidence.invalidVin');
    return;
  }
  if (await store.save()) step.value = 1;
}

async function savePhotos(): Promise<void> {
  if (await store.save()) step.value = 2;
}

async function saveContact(): Promise<void> {
  if (!store.draft.emergencyContactName.trim() || !store.draft.emergencyContactPhone.trim() || !store.draft.authorizationConfirmed) {
    localError.value = t('storeWorkbench.evidence.incomplete');
    return;
  }
  localError.value = '';
  if (await store.save()) step.value = 3;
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
.upload-consent { align-items: flex-start; height: auto; min-height: 44px; white-space: normal; }
.upload-consent :deep(.el-checkbox__label) { white-space: normal; line-height: 1.5; }
@media (max-width: 480px) { .upload-container { padding-inline: 10px; } }
</style>
