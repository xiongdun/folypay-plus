<template>
  <header class="shop-header">
    <div class="shop-container shop-header__inner">
      <router-link :to="SHOP_BASE_PATH" class="shop-header__logo shop-tap">FolyPay</router-link>

      <!-- PC:顶部横向菜单 -->
      <nav class="shop-header__nav">
        <router-link :to="SHOP_BASE_PATH" class="shop-header__link shop-tap" active-class="is-active" exact-active-class="is-active">
          {{ t('shop.nav.home') }}
        </router-link>
        <router-link :to="`${SHOP_BASE_PATH}/category`" class="shop-header__link shop-tap" active-class="is-active">
          {{ t('shop.nav.categories') }}
        </router-link>
        <router-link :to="`${SHOP_BASE_PATH}/stores`" class="shop-header__link shop-tap" active-class="is-active">
          {{ t('shop.nav.stores') }}
        </router-link>
      </nav>

      <!-- 搜索栏:PC 居中加宽,手机单独一行 -->
      <div class="shop-header__search">
        <el-input v-model="keyword" :placeholder="t('shop.common.searchPlaceholder')" clearable @keyup.enter="handleSearch">
          <template #suffix>
            <button type="button" class="shop-header__search-btn shop-tap" :aria-label="t('shop.common.searchPlaceholder')" @click="handleSearch">
              <el-icon><Search /></el-icon>
            </button>
          </template>
        </el-input>
      </div>

      <div class="shop-header__actions">
        <ShopLanguageSwitch />
        <router-link v-if="isLoggedIn" :to="`${SHOP_BASE_PATH}/account`" class="shop-header__account shop-tap">
          {{ t('shop.nav.account') }}
        </router-link>
        <router-link v-else :to="SHOP_LOGIN_PATH" class="shop-header__account shop-header__account--login shop-tap">
          {{ t('shop.auth.login') }}
        </router-link>
      </div>
    </div>
  </header>
</template>

<script setup lang="ts">
import { useI18n } from 'vue-i18n';
import { Search } from '@element-plus/icons-vue';
import { SHOP_BASE_PATH } from '@/shop/constants';
import { SHOP_LOGIN_PATH } from '@/shop/router';
import ShopLanguageSwitch from '@/shop/components/ShopLanguageSwitch.vue';
import { getShopToken } from '@/shop/utils/auth';

/**
 * 商城顶部栏:品牌、PC 横向菜单、搜索栏、语言切换、账号入口
 */
const { t } = useI18n();
const router = useRouter();
const keyword = ref('');
const isLoggedIn = computed(() => !!getShopToken());

/** 搜索商品:跳到分类页并带上关键字 */
const handleSearch = () => {
  const text = keyword.value.trim();
  router.push({ path: `${SHOP_BASE_PATH}/category`, query: text ? { keyword: text } : {} });
};

// 从分类页返回时回显关键字
watch(
  () => router.currentRoute.value.query.keyword,
  value => {
    keyword.value = typeof value === 'string' ? value : '';
  },
  { immediate: true }
);
</script>

<style lang="scss" scoped>
.shop-header {
  position: sticky;
  top: 0;
  z-index: 100;
  background-color: var(--shop-color-card);
  border-bottom: 1px solid var(--shop-color-border);

  &__inner {
    display: flex;
    align-items: center;
    gap: 12px;
    min-height: 56px;
    flex-wrap: wrap;
    padding-top: 6px;
    padding-bottom: 6px;
  }

  &__logo {
    font-size: 22px;
    font-weight: 800;
    color: var(--shop-color-brand);
    text-decoration: none;
    display: inline-flex;
    align-items: center;
  }

  &__nav {
    display: none;
    gap: 4px;
  }

  &__link {
    display: inline-flex;
    align-items: center;
    padding: 0 14px;
    border-radius: 8px;
    color: var(--shop-color-text);
    text-decoration: none;
    font-weight: 500;

    &.is-active {
      color: var(--shop-color-brand);
      background-color: var(--el-color-primary-light-9);
    }
  }

  &__search {
    flex: 1 1 100%;
    order: 5;

    :deep(.el-input__wrapper) {
      min-height: var(--shop-touch-min-height);
      border-radius: 22px;
    }

    :deep(.el-input__inner) {
      font-size: 15px;
    }
  }

  &__search-btn {
    display: inline-flex;
    align-items: center;
    justify-content: center;
    width: var(--shop-touch-min-height);
    padding: 0;
    border: 0;
    background: transparent;
    cursor: pointer;
    color: var(--shop-color-text-sub);
  }

  &__actions {
    margin-left: auto;
    display: flex;
    align-items: center;
    gap: 10px;
  }

  &__account {
    display: inline-flex;
    align-items: center;
    padding: 0 14px;
    border-radius: 22px;
    text-decoration: none;
    font-weight: 600;
    color: var(--shop-color-brand);
    border: 1px solid var(--shop-color-brand);

    &--login {
      background-color: var(--shop-color-buy);
      border-color: var(--shop-color-buy);
      color: var(--shop-color-buy-text);
    }
  }

  // PC 及以上:显示顶部菜单,搜索栏居中加宽
  @media (min-width: 768px) {
    &__nav {
      display: flex;
    }

    &__search {
      flex: 0 1 460px;
      order: 0;
    }
  }
}
</style>
