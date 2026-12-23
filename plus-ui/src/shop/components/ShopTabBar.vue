<template>
  <!-- 底部标签导航:只在手机布局显示 -->
  <nav class="shop-tabbar">
    <router-link :to="SHOP_BASE_PATH" class="shop-tabbar__item" exact-active-class="is-active">
      <el-icon><HomeFilled /></el-icon>
      <span>{{ t('shop.nav.home') }}</span>
    </router-link>
    <router-link :to="`${SHOP_BASE_PATH}/category`" class="shop-tabbar__item" active-class="is-active">
      <el-icon><Menu /></el-icon>
      <span>{{ t('shop.nav.categories') }}</span>
    </router-link>
    <router-link :to="`${SHOP_BASE_PATH}/stores`" class="shop-tabbar__item" active-class="is-active">
      <el-icon><Location /></el-icon>
      <span>{{ t('shop.nav.stores') }}</span>
    </router-link>
    <router-link :to="accountPath" class="shop-tabbar__item" active-class="is-active">
      <el-icon><User /></el-icon>
      <span>{{ t('shop.nav.account') }}</span>
    </router-link>
  </nav>
</template>

<script setup lang="ts">
import { useI18n } from 'vue-i18n';
import { HomeFilled, Location, Menu, User } from '@element-plus/icons-vue';
import { SHOP_BASE_PATH } from '@/shop/constants';
import { SHOP_LOGIN_PATH } from '@/shop/router';
import { getShopToken } from '@/shop/utils/auth';

/**
 * 手机布局的底部标签导航:首页、分类、门店、我的
 */
const { t } = useI18n();
const accountPath = computed(() => (getShopToken() ? `${SHOP_BASE_PATH}/account` : SHOP_LOGIN_PATH));
</script>

<style lang="scss" scoped>
.shop-tabbar {
  display: flex;
  position: fixed;
  left: 0;
  right: 0;
  bottom: 0;
  z-index: 100;
  background-color: var(--shop-color-card);
  border-top: 1px solid var(--shop-color-border);

  &__item {
    flex: 1;
    min-height: 56px;
    display: flex;
    flex-direction: column;
    align-items: center;
    justify-content: center;
    gap: 2px;
    text-decoration: none;
    color: var(--shop-color-text-sub);
    font-size: 12px;

    .el-icon {
      font-size: 22px;
    }

    &.is-active {
      color: var(--shop-color-brand);
    }
  }

  // PC 布局不显示底部标签导航
  @media (min-width: 768px) {
    display: none;
  }
}
</style>
