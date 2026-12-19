<template>
  <div class="document-upload">
    <label class="document-upload__label" :for="inputId">{{ label }}</label>
    <input
      :id="inputId"
      ref="inputRef"
      class="document-upload__input"
      type="file"
      accept="image/jpeg,image/png,image/webp,.jpg,.jpeg,.png,.webp"
      capture="environment"
      :disabled="disabled || busy"
      @change="handleChange"
    />
    <div class="document-upload__actions">
      <el-button class="shop-tap" plain :loading="busy" :disabled="disabled" @click="inputRef?.click()">
        {{ uploaded ? t('shop.installment.upload.replace') : t('shop.installment.upload.choose') }}
      </el-button>
      <span v-if="uploaded" class="document-upload__done" role="status">{{ t('shop.installment.upload.uploaded') }}</span>
    </div>
    <p class="document-upload__hint">{{ t('shop.installment.upload.hint') }}</p>
    <p v-if="localError || serverError" class="document-upload__error" role="alert">{{ errorText(localError || serverError) }}</p>
  </div>
</template>

<script setup lang="ts">
import { useI18n } from 'vue-i18n';
import { prepareInstallmentImage, InstallmentImageError } from '@/shop/installment/media';
import { useInstallmentStore } from '@/shop/store/installment';
import type { InstallmentDocument } from '@/shop/installment/types';

const props = defineProps<{ docType: InstallmentDocument['docType']; label: string; disabled?: boolean; serverError?: string }>();
const emit = defineEmits<{ uploaded: [] }>();
const { t, te } = useI18n();
const store = useInstallmentStore();
const inputRef = ref<HTMLInputElement>();
const localError = ref('');
const busy = ref(false);
const inputId = `documents-${props.docType}`;
const uploaded = computed(() => !!store.application.documents.find(item => item.docType === props.docType)?.fileUrl);

const errorText = (code?: string) => {
  const key = `shop.installment.errors.${code || 'UPLOAD_FAILED'}`;
  return te(key) ? t(key) : t('shop.installment.errors.UPLOAD_FAILED');
};

async function handleChange(event: Event) {
  const input = event.target as HTMLInputElement;
  const file = input.files?.[0];
  localError.value = '';
  if (!file) return;
  busy.value = true;
  try {
    const prepared = await prepareInstallmentImage(file);
    if (await store.uploadDocument(prepared.file, props.docType)) emit('uploaded');
    else localError.value = store.errorCode;
  } catch (error) {
    localError.value = error instanceof InstallmentImageError ? error.code : 'IMAGE_DECODE';
  } finally {
    busy.value = false;
    input.value = '';
  }
}
</script>

<style lang="scss" scoped>
.document-upload {
  box-sizing: border-box;
  min-width: 0;
  padding: 12px;
  border: 1px solid var(--shop-color-border);
  border-radius: 10px;

  &__label {
    display: block;
    margin-bottom: 8px;
    font-weight: 600;
  }

  &__input {
    position: absolute;
    width: 1px;
    height: 1px;
    overflow: hidden;
    clip: rect(0 0 0 0);
    clip-path: inset(50%);
    white-space: nowrap;
  }

  &__actions {
    display: flex;
    align-items: center;
    gap: 10px;
    flex-wrap: wrap;
  }

  &__hint,
  &__error,
  &__done {
    font-size: 13px;
  }

  &__hint {
    margin: 8px 0 0;
    color: var(--shop-color-text-sub);
  }

  &__done {
    color: var(--shop-color-success);
  }

  &__error {
    margin: 8px 0 0;
    color: var(--shop-color-promo);
  }
}
</style>
