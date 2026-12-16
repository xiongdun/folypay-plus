<template>
  <el-config-provider :locale="elementLocale">
    <div class="shop-app">
      <ShopHeader />
      <main class="shop-main">
        <router-view />
      </main>
      <ShopTabBar />
    </div>
  </el-config-provider>
</template>

<script setup lang="ts">
import zhCn from 'element-plus/es/locale/lang/zh-cn';
import en from 'element-plus/es/locale/lang/en';
import es from 'element-plus/es/locale/lang/es';
import ShopHeader from '@/shop/components/ShopHeader.vue';
import ShopTabBar from '@/shop/components/ShopTabBar.vue';
import { useShopStore } from '@/shop/store/shop';
import '@/shop/styles/theme.scss';

/**
 * 商城布局:顶部栏 + 内容区 + 手机底部标签导航。
 * 组件库文案跟随商城语言,不影响后台页面的语言与主题。
 */
const shop = useShopStore();
const elementLocale = computed(() => {
  const locales: Record<string, any> = { es_MX: es, zh_CN: zhCn, en_US: en };
  return locales[shop.lang] || es;
});
</script>

<style lang="scss" scoped>
.shop-main {
  min-height: calc(100vh - 56px);
  padding-bottom: 72px; // 为手机底部标签导航留出空间

  @media (min-width: 768px) {
    padding-bottom: 32px;
  }
}
</style>
