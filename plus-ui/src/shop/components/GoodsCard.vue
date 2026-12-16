<template>
  <div class="goods-card shop-card shop-hoverable" @click="emit('click', goods)">
    <div class="goods-card__image">
      <img v-if="goods.coverUrl" :src="goods.coverUrl" :alt="goods.name" loading="lazy" />
      <div v-else class="goods-card__placeholder"></div>
      <span v-if="!goods.inStock" class="goods-card__sold-out">{{ t('shop.common.outOfStock') }}</span>
    </div>
    <div class="goods-card__body">
      <p class="goods-card__name">{{ goods.name }}</p>
      <div class="goods-card__price">
        <span class="shop-price">{{ formatPrice(goods.price) }}</span>
        <span v-if="hasDiscount" class="shop-price-original">{{ formatPrice(goods.originalPrice) }}</span>
      </div>
      <span v-if="hasDiscount" class="shop-tag-promo">-{{ discountPercent }}%</span>
    </div>
  </div>
</template>

<script setup lang="ts">
import { useI18n } from 'vue-i18n';
import type { AppGoods } from '@/shop/api/types';
import { formatPrice } from '@/shop/utils/format';

/**
 * 商品卡片:封面、名称、价格与划线价
 */
const props = defineProps<{ goods: AppGoods }>();
const emit = defineEmits<{ (e: 'click', goods: AppGoods): void }>();
const { t } = useI18n();

const hasDiscount = computed(
  () => props.goods.originalPrice !== undefined && props.goods.originalPrice !== null && Number(props.goods.originalPrice) > Number(props.goods.price)
);
const discountPercent = computed(() => {
  if (!hasDiscount.value) {
    return 0;
  }
  const off = 1 - Number(props.goods.price) / Number(props.goods.originalPrice);
  return Math.round(off * 100);
});
</script>

<style lang="scss" scoped>
.goods-card {
  cursor: pointer;

  &__image {
    position: relative;
    aspect-ratio: 1 / 1;
    background-color: var(--shop-color-bg);

    img {
      width: 100%;
      height: 100%;
      object-fit: cover;
      display: block;
    }
  }

  &__placeholder {
    width: 100%;
    height: 100%;
    background-color: var(--shop-color-border);
  }

  &__sold-out {
    position: absolute;
    left: 8px;
    top: 8px;
    padding: 2px 8px;
    border-radius: 4px;
    background-color: rgba(31, 36, 48, 0.7);
    color: #fff;
    font-size: 12px;
  }

  &__body {
    padding: 10px 12px 12px;
  }

  &__name {
    margin: 0;
    font-size: 15px;
    line-height: 1.4;
    height: 2.8em;
    overflow: hidden;
    display: -webkit-box;
    -webkit-line-clamp: 2;
    -webkit-box-orient: vertical;
  }

  &__price {
    margin-top: 6px;
    display: flex;
    align-items: baseline;
    gap: 8px;
    flex-wrap: wrap;
  }
}
</style>
