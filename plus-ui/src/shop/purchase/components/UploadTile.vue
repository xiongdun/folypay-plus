<template>
  <label class="upload-tile" :class="{ 'is-uploaded': uploaded, 'is-busy': busy, 'is-disabled': disabled }">
    <input
      class="upload-tile__input"
      type="file"
      :accept="accept"
      :aria-label="label"
      :disabled="busy || disabled"
      @change="onChange"
    />
    <span class="upload-tile__media" aria-hidden="true">
      <img v-if="preview" class="upload-tile__preview" :src="preview" alt="" />
      <span v-else class="upload-tile__icon">
        <el-icon :size="26"><component :is="iconComponent" /></el-icon>
      </span>
      <span v-if="uploaded && !busy" class="upload-tile__badge">
        <el-icon :size="14"><CircleCheckFilled /></el-icon>
      </span>
    </span>
    <span class="upload-tile__title">{{ label }}</span>
    <span class="upload-tile__hint" :title="fileName || hint">{{ hintText }}</span>
    <span class="upload-tile__action" :class="{ 'is-done': uploaded && !busy }">
      <el-icon v-if="busy" class="is-loading"><Loading /></el-icon>
      <el-icon v-else-if="uploaded"><CircleCheckFilled /></el-icon>
      <el-icon v-else><Upload /></el-icon>
      {{ actionText }}
    </span>
  </label>
</template>

<script setup lang="ts">
import { computed, type Component } from 'vue';
import { useI18n } from 'vue-i18n';
import { CircleCheckFilled, Document, Loading, Upload } from '@element-plus/icons-vue';

const props = withDefaults(defineProps<{
  label: string;
  hint?: string;
  accept?: string;
  icon?: Component;
  uploaded?: boolean;
  busy?: boolean;
  preview?: string;
  fileName?: string;
  disabled?: boolean;
}>(), {
  accept: 'image/jpeg,image/png,image/webp,.jpg,.jpeg,.png,.webp',
  uploaded: false,
  busy: false,
  preview: '',
  fileName: '',
  disabled: false
});
const emit = defineEmits<{ select: [file: File] }>();
const { t } = useI18n();
const iconComponent = computed<Component>(() => props.icon || Document);
const hintText = computed(() => {
  if (props.uploaded) return props.fileName || t('shop.installment.upload.uploaded');
  return props.hint || t('shop.installment.upload.hint');
});
const actionText = computed(() => {
  if (props.busy) return t('shop.installment.upload.processing');
  if (props.uploaded) return t('shop.installment.upload.replace');
  return t('shop.installment.upload.choose');
});

function onChange(event: Event) {
  const input = event.target as HTMLInputElement;
  const file = input.files?.[0];
  if (file) emit('select', file);
  input.value = '';
}
</script>

<style lang="scss" scoped>
.upload-tile {
  position: relative;
  display: flex;
  flex-direction: column;
  align-items: center;
  min-width: 0;
  box-sizing: border-box;
  padding: 12px;
  gap: 6px;
  text-align: center;
  cursor: pointer;
  background-color: #fafbfc;
  border: 1px dashed var(--shop-color-border);
  border-radius: 12px;
  transition: border-color 0.2s ease, background-color 0.2s ease, box-shadow 0.2s ease;
  -webkit-tap-highlight-color: transparent;

  &__input {
    position: absolute;
    width: 1px;
    height: 1px;
    padding: 0;
    margin: -1px;
    overflow: hidden;
    clip: rect(0 0 0 0);
    clip-path: inset(50%);
    white-space: nowrap;
    border: 0;
  }

  &:focus-within {
    border-color: var(--shop-color-brand);
    box-shadow: 0 0 0 2px var(--el-color-primary-light-8);
  }

  &__media {
    position: relative;
    display: flex;
    align-items: center;
    justify-content: center;
    width: 100%;
    height: 72px;
    overflow: hidden;
    border-radius: 8px;
    background-color: #eef1f8;
  }

  &__preview {
    display: block;
    width: 100%;
    height: 100%;
    object-fit: cover;
  }

  &__icon {
    display: flex;
    align-items: center;
    justify-content: center;
    width: 44px;
    height: 44px;
    color: var(--shop-color-brand);
    background-color: var(--shop-color-card);
    border-radius: 50%;
    box-shadow: 0 2px 8px rgba(31, 36, 48, 0.08);
  }

  &__badge {
    position: absolute;
    right: 6px;
    bottom: 6px;
    display: flex;
    align-items: center;
    justify-content: center;
    width: 22px;
    height: 22px;
    color: #fff;
    background-color: var(--shop-color-success);
    border-radius: 50%;
    box-shadow: 0 2px 6px rgba(14, 159, 110, 0.32);
  }

  &__title {
    max-width: 100%;
    overflow: hidden;
    color: var(--shop-color-text);
    font-size: 14px;
    font-weight: 600;
    line-height: 1.4;
    text-overflow: ellipsis;
    white-space: nowrap;
  }

  &__hint {
    max-width: 100%;
    overflow: hidden;
    color: var(--shop-color-text-sub);
    font-size: 12px;
    line-height: 1.4;
    text-overflow: ellipsis;
    white-space: nowrap;
  }

  &__action {
    display: inline-flex;
    align-items: center;
    gap: 4px;
    min-height: 28px;
    padding: 0 10px;
    margin-top: 2px;
    color: var(--shop-color-brand);
    font-size: 12px;
    font-weight: 600;
    background-color: var(--el-color-primary-light-9);
    border-radius: 999px;

    &.is-done {
      color: var(--shop-color-success);
      background-color: #e7f6f0;
    }
  }

  &.is-uploaded {
    background-color: #fff;
    border-color: rgba(14, 159, 110, 0.45);
    border-style: solid;
  }

  &.is-busy {
    cursor: progress;
    opacity: 0.75;
  }

  &.is-disabled {
    cursor: not-allowed;
    opacity: 0.55;
  }
}

@media (hover: hover) and (pointer: fine) {
  .upload-tile:not(.is-busy):not(.is-disabled):hover {
    background-color: var(--el-color-primary-light-9);
    border-color: var(--shop-color-brand);
  }

  .upload-tile.is-uploaded:not(.is-busy):hover {
    background-color: #f3fbf8;
    border-color: var(--shop-color-success);
  }
}
</style>
