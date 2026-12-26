<template>
  <div class="shop-page home">
    <!-- 定位门店 -->
    <div class="shop-container">
      <div class="home__store shop-tap" @click="goStores">
        <el-icon class="home__store-icon"><Location /></el-icon>
        <template v-if="displayStore">
          <span class="home__store-label">{{ t('shop.common.pickupAt') }}:</span>
          <span class="home__store-name">{{ displayStore.name }}</span>
          <span v-if="displayStore.distanceKm !== undefined" class="home__store-distance">
            {{ displayStore.distanceKm }} {{ t('shop.common.km') }}
          </span>
        </template>
        <template v-else-if="locating">
          <span class="home__store-name">{{ t('shop.store.locating') }}</span>
        </template>
        <template v-else>
          <span class="home__store-name">{{ t('shop.home.chooseStore') }}</span>
        </template>
        <el-icon class="home__store-arrow"><ArrowRight /></el-icon>
      </div>
    </div>

    <!-- 轮播图 -->
    <div v-if="visibleBanners.length" class="shop-container">
      <el-carousel class="home__carousel" height="auto" :interval="5000" arrow="hover" indicator-position="none">
        <el-carousel-item v-for="banner in visibleBanners" :key="banner.bannerId">
          <div class="home__banner shop-tap" @click="openBanner(banner)">
            <img :src="banner.imageUrl" :alt="banner.title" />
            <span v-if="banner.title" class="home__banner-title">{{ banner.title }}</span>
          </div>
        </el-carousel-item>
      </el-carousel>
    </div>

    <div v-loading="loading" class="shop-container home__body">
      <!-- 商品分类入口 -->
      <section v-if="home && home.categories.length" class="home__section">
        <h2 class="home__title">{{ t('shop.nav.categories') }}</h2>
        <div class="home__categories">
          <router-link
            v-for="category in home.categories"
            :key="category.categoryId"
            :to="{ name: 'ShopCategoryById', params: { categoryId: category.categoryId } }"
            class="home__category shop-tap"
          >
            <img v-if="category.iconUrl" :src="category.iconUrl" :alt="category.name" />
            <div v-else class="home__category-placeholder"></div>
            <span>{{ category.name }}</span>
          </router-link>
        </div>
      </section>

      <!-- 热门商品 -->
      <section v-if="home && home.hotGoods.length" class="home__section">
        <h2 class="home__title">{{ t('shop.home.hotTitle') }}</h2>
        <div class="home__goods">
          <GoodsCard v-for="goods in home.hotGoods" :key="goods.goodsId" :goods="goods" @click="goGoods" />
        </div>
      </section>

      <!-- 促销活动区 -->
      <section v-if="home && home.promotions.length" id="shop-promotions" class="home__section">
        <h2 class="home__title">{{ t('shop.home.promoTitle') }}</h2>
        <div class="home__promotions">
          <div v-for="promotion in home.promotions" :key="promotion.promotionId" class="home__promotion shop-card shop-hoverable">
            <img class="home__promotion-cover" :src="promotion.coverUrl" :alt="promotion.title" />
            <div class="home__promotion-body">
              <h3 class="home__promotion-title">{{ promotion.title }}</h3>
              <p v-if="promotion.description" class="home__promotion-desc">{{ promotion.description }}</p>
              <div class="home__promotion-goods">
                <div
                  v-for="goods in promotion.goods.slice(0, 3)"
                  :key="goods.goodsId"
                  class="home__promotion-goods-item shop-tap"
                  @click="goGoods(goods)"
                >
                  <img :src="goods.coverUrl" :alt="goods.name" />
                  <span class="home__promotion-goods-price shop-price">{{ formatPrice(goods.price) }}</span>
                </div>
              </div>
            </div>
          </div>
        </div>
      </section>

      <el-empty v-if="!loading && !hasContent" :description="t('shop.common.noData')" />
    </div>
  </div>
</template>

<script setup lang="ts">
import { useI18n } from 'vue-i18n';
import { ArrowRight, Location } from '@element-plus/icons-vue';
import GoodsCard from '@/shop/components/GoodsCard.vue';
import { getHome } from '@/shop/api';
import type { AppBanner, AppGoods, AppHome } from '@/shop/api/types';
import { useShopStore } from '@/shop/store/shop';
import { useNearestStore } from '@/shop/composables/useNearestStore';
import { formatPrice } from '@/shop/utils/format';
import { SHOP_BASE_PATH } from '@/shop/constants';

/**
 * 商城首页:定位门店与搜索栏、轮播图、商品分类入口、热门商品、促销活动区
 */
const { t } = useI18n();
const router = useRouter();
const shop = useShopStore();
const { loadNearest } = useNearestStore();

const home = ref<AppHome | null>(null);
const loading = ref(false);
const locating = ref(false);
/** 顶部门店:优先显示客户在门店页选定的目标门店 */
const displayStore = computed(() => shop.selectedStore ?? shop.nearestStore);

// 测试或未配置资源的Banner没有可展示图片，不能占用首页轮播高度
const visibleBanners = computed(() => (home.value?.banners ?? []).filter(banner => !!banner.imageUrl));

const hasContent = computed(() => !!home.value && (home.value.categories.length > 0 || home.value.hotGoods.length > 0));

const goGoods = (goods: AppGoods) => {
  router.push({ name: 'ShopGoods', params: { goodsId: goods.goodsId } });
};

const goStores = () => {
  router.push({ path: `${SHOP_BASE_PATH}/stores` });
};

/** 轮播图点击:商品详情、促销活动区或外部地址 */
const openBanner = (banner: AppBanner) => {
  if (banner.targetType === 'GOODS' && banner.targetValue) {
    router.push({ name: 'ShopGoods', params: { goodsId: banner.targetValue } });
  } else if (banner.targetType === 'PROMOTION') {
    document.getElementById('shop-promotions')?.scrollIntoView({ behavior: 'smooth' });
  } else if (banner.targetType === 'URL' && banner.targetValue) {
    window.open(banner.targetValue, '_blank');
  }
};

const loadHome = async () => {
  loading.value = true;
  try {
    const res = await getHome(shop.apiLang());
    home.value = res.data;
  } finally {
    loading.value = false;
  }
};

onMounted(async () => {
  // 进入首页时请求定位并显示最近门店,定位失败不影响浏览
  locating.value = true;
  try {
    await loadNearest();
  } finally {
    locating.value = false;
  }
  await loadHome();
});
</script>

<style lang="scss" scoped>
.home {
  &__store {
    display: flex;
    align-items: center;
    gap: 6px;
    margin: 10px 0;
    padding: 6px 12px;
    background-color: var(--shop-color-card);
    border-radius: 10px;
    font-size: 14px;
    cursor: pointer;
  }

  &__store-icon {
    color: var(--shop-color-brand);
  }

  &__store-label,
  &__store-distance {
    color: var(--shop-color-text-sub);
  }

  &__store-name {
    font-weight: 600;
  }

  &__store-arrow {
    margin-left: auto;
    color: var(--shop-color-text-sub);
  }

  &__banner {
    position: relative;
    width: 100%;
    height: 100%;
    border-radius: 12px;
    overflow: hidden;
    background-color: var(--shop-color-border);
    cursor: pointer;

    img {
      width: 100%;
      height: 100%;
      object-fit: cover;
      display: block;
    }
  }

  &__carousel :deep(.el-carousel__container) {
    height: auto !important;
    aspect-ratio: 16 / 9;
  }

  &__banner-title {
    position: absolute;
    left: 16px;
    bottom: 14px;
    padding: 4px 12px;
    border-radius: 8px;
    background-color: rgba(31, 36, 48, 0.7);
    color: #fff;
    font-size: 16px;
    font-weight: 600;
  }

  &__body {
    min-height: 240px;
  }

  &__section {
    margin-top: 20px;
  }

  &__title {
    margin: 0 0 12px;
    font-size: 20px;
  }

  &__categories {
    display: grid;
    grid-template-columns: repeat(4, 1fr);
    gap: 10px;
  }

  &__category {
    display: flex;
    flex-direction: column;
    align-items: center;
    gap: 6px;
    padding: 10px 4px;
    border-radius: 12px;
    background-color: var(--shop-color-card);
    text-decoration: none;
    color: var(--shop-color-text);
    font-size: 13px;
    text-align: center;

    img,
    &-placeholder {
      width: 48px;
      height: 48px;
      border-radius: 50%;
      object-fit: cover;
    }

    &-placeholder {
      background-color: var(--el-color-primary-light-9);
    }
  }

  &__goods {
    display: grid;
    grid-template-columns: repeat(2, 1fr);
    gap: 10px;
  }

  &__promotions {
    display: flex;
    gap: 12px;
    overflow-x: auto;
    padding-bottom: 8px;
    scroll-snap-type: x mandatory;
  }

  &__promotion {
    flex: 0 0 78%;
    scroll-snap-align: start;

    &-cover {
      width: 100%;
      aspect-ratio: 2 / 1;
      object-fit: cover;
      display: block;
    }

    &-body {
      padding: 12px;
    }

    &-title {
      margin: 0;
      font-size: 17px;
    }

    &-desc {
      margin: 6px 0 10px;
      color: var(--shop-color-text-sub);
      font-size: 14px;
    }

    &-goods {
      display: flex;
      gap: 8px;
    }

    &-goods-item {
      flex: 1;
      display: flex;
      flex-direction: column;
      gap: 4px;
      cursor: pointer;
      font-size: 14px;

      img {
        width: 100%;
        aspect-ratio: 1 / 1;
        border-radius: 8px;
        object-fit: cover;
      }
    }
  }

  // 中间档:商品三列
  @media (min-width: 768px) {
    &__banner {
      aspect-ratio: 21 / 9;
    }

    &__categories {
      grid-template-columns: repeat(6, 1fr);
    }

    &__goods {
      grid-template-columns: repeat(3, 1fr);
    }

    &__promotion {
      flex-basis: 46%;
    }
  }

  // PC:分类八列、商品四列、促销活动一行多张、轮播图宽幅
  @media (min-width: 1200px) {
    &__categories {
      grid-template-columns: repeat(8, 1fr);
    }

    &__goods {
      grid-template-columns: repeat(4, 1fr);
    }

    &__promotions {
      overflow-x: visible;
    }

    &__promotion {
      flex: 1 1 0;
    }
  }
}
</style>
