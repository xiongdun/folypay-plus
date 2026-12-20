<template>
  <el-select :model-value="language" class="store-language store-tap" :aria-label="t('storeWorkbench.action.language')" @change="changeLanguage">
    <el-option label="Español" value="es_MX" />
    <el-option label="English" value="en_US" />
    <el-option label="中文" value="zh_CN" />
  </el-select>
</template>

<script setup lang="ts">
import type { StoreLanguage } from '@/store/constants';
import { useI18n } from 'vue-i18n';
import { getStoreLanguage, setStoreLanguage } from '@/store/locale';

const { t } = useI18n();
const language = ref(getStoreLanguage());
function changeLanguage(value: StoreLanguage): void {
  language.value = value;
  setStoreLanguage(value);
}
</script>

<style scoped>
.store-language { width: 132px; flex: 0 1 132px; }
</style>
