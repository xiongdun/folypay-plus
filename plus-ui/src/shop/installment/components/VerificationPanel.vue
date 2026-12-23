<template>
  <section class="verification-panel shop-card">
    <h2>{{ t('shop.installment.verification.title') }}</h2>
    <p class="verification-panel__notice">{{ t('shop.installment.consent.required') }}</p>
    <el-button v-if="store.journey?.allowedActions.includes('REVOKE_CONSENT')" class="shop-tap" plain type="danger" :loading="store.acting" @click="revokeConsent">
      {{ t('shop.installment.consent.revoke') }}
    </el-button>
    <p v-if="revoked" class="verification-panel__notice" role="status">{{ t('shop.installment.consent.revoked') }}</p>
    <p v-if="hasExternalReturn" class="verification-panel__notice" role="status">{{ t('shop.installment.verification.externalPending') }}</p>
    <p v-if="nativeError" class="verification-panel__error" role="alert">{{ nativeError }}</p>
    <p v-if="store.errorCode" class="verification-panel__error" role="alert">{{ errorText(store.errorCode) }}</p>
    <p v-if="store.pollingExhausted" class="verification-panel__notice" role="status">{{ t('shop.installment.risk.pollStopped') }}</p>

    <div class="verification-panel__list">
      <article v-for="type in verificationTypes" :key="type" class="verification-panel__item">
        <div class="verification-panel__item-head">
          <div>
            <h3>{{ t(`shop.installment.verification.${type === 'FACE_MATCH' ? 'faceMatch' : type.toLowerCase()}`) }}</h3>
            <span v-if="requiredTypes.includes(type)" class="verification-panel__required">{{ t('shop.installment.verification.required') }}</span>
          </div>
          <span class="verification-panel__status" :class="{ 'is-success': isVerificationSuccess(item(type)), 'is-failure': isFailure(item(type)?.status) }">
            {{ t(`shop.installment.verification.${verificationMessageKey(item(type)?.status)}`) }}
          </span>
        </div>

        <div v-if="type === 'OCR' && item(type)?.ocrFields?.length" class="verification-panel__ocr">
          <h4>{{ t('shop.installment.verification.reviewFields') }}</h4>
          <dl v-for="field in item(type)?.ocrFields" :key="field.fieldName">
            <dt>{{ field.fieldName }}</dt>
            <dd>{{ field.fieldValue }} <small v-if="field.confidence !== undefined">{{ t('shop.installment.verification.confidence') }}: {{ field.confidence }}</small></dd>
          </dl>
        </div>

        <el-button v-if="canStartVerification(item(type)?.status)" class="shop-tap" plain :loading="store.acting" :disabled="!canStart" @click="start(type)">
          {{ item(type)?.status ? t('shop.installment.verification.retry') : t('shop.installment.verification.start') }}
        </el-button>
        <template v-else-if="item(type)?.status === 'PROCESSING' || item(type)?.status === 'PENDING_REVIEW'">
          <el-button class="shop-tap" plain :loading="store.loading || store.acting" @click="refresh">{{ t('shop.installment.refresh') }}</el-button>
        </template>
      </article>
    </div>
  </section>
</template>

<script setup lang="ts">
import { useI18n } from 'vue-i18n';
import { useRoute } from 'vue-router';
import { useInstallmentStore } from '@/shop/store/installment';
import { getTrustedNativeBridge, NativeCapabilityError, requestBrowserCameraPermission, startNativeLiveness } from '@/shop/installment/native';
import { canStartVerification, isVerificationSuccess, safeIdentityActionUrl, verificationMessageKey } from '@/shop/installment/presentation';
import type { VerificationStatus, VerificationType } from '@/shop/installment/types';

const { t, te } = useI18n();
const route = useRoute();
const store = useInstallmentStore();
const nativeError = ref('');
const revoked = ref(false);
const verificationTypes: VerificationType[] = ['OCR', 'LIVENESS', 'FACE_MATCH'];
const requiredTypes = computed(() => store.journey?.requiredVerificationTypes || []);
const canStart = computed(() => !!store.journey?.allowedActions.includes('START_IDENTITY') && !revoked.value);
const canRecover = computed(() => !!store.journey?.allowedActions.includes('RECOVER_IDENTITY') && !revoked.value);
const hasExternalReturn = computed(() => ['verification', 'verificationResult', 'code', 'externalReturn'].some(key => route.query[key] !== undefined));
const item = (type: VerificationType) => store.journey?.verifications.find(entry => entry.verificationType === type);
const isFailure = (status?: VerificationStatus) => ['REJECT', 'TECHNICAL_FAILURE', 'EXPIRED'].includes(status || '');

function errorText(code: string): string {
  const key = `shop.installment.errors.${code}`;
  return te(key) ? t(key) : t('shop.installment.errors.REQUEST_FAILED');
}

async function revokeConsent() {
  revoked.value = await store.revokeConsent('BIOMETRIC');
}

async function start(type: VerificationType) {
  nativeError.value = '';
  if (item(type)?.status === 'TECHNICAL_FAILURE' && canRecover.value) {
    await recover(type);
    return;
  }
  // OCR 的 oss:// 引用、SHA-256 与 documentHash 必须来自受控上传；当前接口未提供时 store 会拒绝发起。
  if (!(await store.startVerification(type))) return;
  if (type === 'LIVENESS') {
    const bridge = getTrustedNativeBridge();
    const pendingUrl = store.takeVerificationActionUrl(type);
    const actionUrl = safeIdentityActionUrl(pendingUrl);
    if (bridge?.startLiveness) {
      const id = item(type)?.verificationRequestId;
      if (!id) return;
      try {
        await startNativeLiveness(id);
        await store.refresh({ drafts: false, background: true });
      } catch (error) {
        nativeError.value = error instanceof NativeCapabilityError && error.code === 'UNTRUSTED_ORIGIN'
          ? t('shop.installment.verification.untrustedOrigin')
          : t('shop.installment.verification.nativeUnavailable');
      }
      return;
    }
    if (pendingUrl && actionUrl) {
      window.location.assign(actionUrl);
      return;
    }
    if (pendingUrl) {
      nativeError.value = t('shop.installment.verification.untrustedOrigin');
      return;
    }
    const permission = await requestBrowserCameraPermission(navigator.mediaDevices);
    nativeError.value = permission === 'DENIED' ? t('shop.installment.verification.permissionDenied') : t('shop.installment.verification.nativeUnavailable');
    return;
  }
}

async function recover(type: VerificationType) {
  const id = item(type)?.verificationRequestId;
  if (id) await store.recoverVerification(id);
}

async function refresh() {
  store.stopPolling();
  await store.refresh({ drafts: false });
  if (store.journey?.verifications.some(entry => entry.status === 'PROCESSING')) store.startPolling();
}
</script>

<style lang="scss" scoped>
.verification-panel {
  box-sizing: border-box;
  width: 100%;
  padding: 16px;
  h2 { margin: 0 0 16px; font-size: 20px; }
  h3 { margin: 0; font-size: 17px; }
  &__notice,
  &__error { padding: 10px; border-radius: 8px; background: var(--el-color-warning-light-9); }
  &__error { color: var(--shop-color-promo); }
  &__list { display: grid; gap: 12px; margin-top: 16px; }
  &__item { box-sizing: border-box; min-width: 0; padding: 14px; border: 1px solid var(--shop-color-border); border-radius: 10px; }
  &__item-head { display: flex; align-items: flex-start; justify-content: space-between; gap: 12px; margin-bottom: 12px; }
  &__required { color: var(--shop-color-text-sub); font-size: 12px; }
  &__status { max-width: 55%; color: var(--shop-color-text-sub); text-align: right; font-size: 14px; }
  &__status.is-success { color: var(--shop-color-success); }
  &__status.is-failure { color: var(--shop-color-promo); }
  &__ocr { margin-bottom: 12px; }
  &__ocr h4 { margin: 0 0 8px; font-size: 14px; }
  &__ocr dl { display: grid; grid-template-columns: minmax(80px, 0.4fr) minmax(0, 1fr); gap: 8px; margin: 6px 0; overflow-wrap: anywhere; }
  &__ocr dt { color: var(--shop-color-text-sub); }
  &__ocr dd { margin: 0; }
  &__ocr small { display: block; color: var(--shop-color-text-sub); }
  @media (min-width: 900px) { &__list { grid-template-columns: repeat(3, minmax(0, 1fr)); } }
}
</style>
