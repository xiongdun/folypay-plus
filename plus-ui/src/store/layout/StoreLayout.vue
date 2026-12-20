<template>
  <el-config-provider :locale="elementLocale">
    <div class="store-app">
      <StoreHeader />
      <main class="store-container">
        <router-view />
      </main>
    </div>
  </el-config-provider>
</template>

<script setup lang="ts">
import { useI18n } from 'vue-i18n';
import zhCn from 'element-plus/es/locale/lang/zh-cn';
import en from 'element-plus/es/locale/lang/en';
import es from 'element-plus/es/locale/lang/es';
import StoreHeader from '@/store/components/StoreHeader.vue';
import { applyStoreLanguage } from '@/store/locale';
import '@/store/styles/theme.scss';

const { locale } = useI18n();
const elementLocale = computed(() => ({ zh_CN: zhCn, en_US: en, es_MX: es })[locale.value] || es);
onMounted(applyStoreLanguage);
</script>
