<template>
  <el-select :model-value="shop.lang" class="shop-language" size="small" :aria-label="t('shop.account.language')" popper-class="shop-select-popper" @change="handleChange">
    <el-option v-for="item in options" :key="item.value" :label="item.label" :value="item.value" />
  </el-select>
</template>

<script setup lang="ts">
import { useI18n } from 'vue-i18n';
import { useShopStore } from '@/shop/store/shop';
import { applyShopLanguage } from '@/shop/locale';
import { DEFAULT_SHOP_LANG, type ShopLang } from '@/shop/constants';
import { saveMyPreference } from '@/shop/api';
import { getShopToken } from '@/shop/utils/auth';

/**
 * 商城语言切换:西班牙语、中文、英文。
 * 未登录时只保存在浏览器;登录后随账号保存,换设备登录仍生效。
 */
const { t } = useI18n();
const shop = useShopStore();
const options = [
  { label: 'Español', value: 'es_MX' },
  { label: '中文', value: 'zh_CN' },
  { label: 'English', value: 'en_US' }
];

const handleChange = async (value: ShopLang) => {
  const target = value || DEFAULT_SHOP_LANG;
  shop.setLanguage(target);
  applyShopLanguage();
  if (getShopToken()) {
    try {
      await saveMyPreference({ lang: target });
    } catch {
      // 账号偏好保存失败不影响本次切换
    }
  }
  // 商品、门店等内容按语言返回,切换语言后重新加载当前页面数据
  window.location.reload();
};
</script>

<style lang="scss" scoped>
.shop-language {
  width: 118px;

  :deep(.el-select__wrapper) {
    min-height: var(--shop-touch-min-height);
  }
}
</style>
