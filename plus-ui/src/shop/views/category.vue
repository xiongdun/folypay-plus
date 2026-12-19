<template>
  <div class="shop-page category">
    <div class="shop-container">
      <!-- 一级分类切换 -->
      <div v-if="topCategories.length" class="category__tabs">
        <button class="category__tab shop-tap" :class="{ 'is-active': !currentCategoryId }" @click="selectCategory(undefined)">
          {{ t('shop.common.viewAll') }}
        </button>
        <button
          v-for="category in topCategories"
          :key="category.categoryId"
          class="category__tab shop-tap"
          :class="{ 'is-active': String(currentCategoryId) === String(category.categoryId) }"
          @click="selectCategory(category.categoryId)"
        >
          {{ category.name }}
        </button>
      </div>

      <!-- 排序与结果信息 -->
      <div class="category__toolbar">
        <span class="category__keyword" v-if="keyword">
          "{{ keyword }}" · {{ total }}
        </span>
        <span class="category__count" v-else>{{ total }}</span>
        <el-select v-model="orderBy" class="category__sort" size="small" popper-class="shop-select-popper" @change="reload">
          <el-option :label="t('shop.common.defaultSort')" value="" />
          <el-option :label="t('shop.common.priceAsc')" value="priceAsc" />
          <el-option :label="t('shop.common.priceDesc')" value="priceDesc" />
        </el-select>
      </div>

      <div v-loading="loading" class="category__body">
        <div v-if="goodsList.length" class="category__goods">
          <GoodsCard v-for="goods in goodsList" :key="goods.goodsId" :goods="goods" @click="goGoods" />
        </div>
        <el-empty v-else-if="!loading" :description="t('shop.common.noData')" />

        <el-button
          v-if="hasMore"
          class="category__more shop-tap"
          :loading="loading"
          plain
          @click="loadMore"
        >
          {{ t('shop.common.viewAll') }}
        </el-button>
      </div>
    </div>
  </div>
</template>

<script setup lang="ts">
import { useI18n } from 'vue-i18n';
import GoodsCard from '@/shop/components/GoodsCard.vue';
import { getCategories, getGoodsPage } from '@/shop/api';
import type { AppCategory, AppGoods } from '@/shop/api/types';
import { useShopStore } from '@/shop/store/shop';
import { GOODS_PAGE_SIZE } from '@/shop/constants';
import { SHOP_BASE_PATH } from '@/shop/constants';

/**
 * 分类商品列表:按分类浏览(一级分类包含其二级分类的商品)、关键字搜索、排序与分页加载
 */
const { t } = useI18n();
const route = useRoute();
const router = useRouter();
const shop = useShopStore();

const topCategories = ref<AppCategory[]>([]);
const goodsList = ref<AppGoods[]>([]);
const total = ref(0);
const pageNum = ref(1);
const loading = ref(false);
const orderBy = ref<'' | 'priceAsc' | 'priceDesc'>('');

const currentCategoryId = computed<string | number | undefined>(() => {
  const id = route.params.categoryId;
  return typeof id === 'string' && id !== '' ? id : undefined;
});
const keyword = computed(() => (typeof route.query.keyword === 'string' ? route.query.keyword.trim() : ''));
const hasMore = computed(() => goodsList.value.length < total.value);

const goGoods = (goods: AppGoods) => {
  router.push({ name: 'ShopGoods', params: { goodsId: goods.goodsId } });
};

const selectCategory = (categoryId: string | number | undefined) => {
  router.push(categoryId === undefined
    ? { path: `${SHOP_BASE_PATH}/category` }
    : { name: 'ShopCategoryById', params: { categoryId } });
};

const loadTopCategories = async () => {
  const res = await getCategories(shop.apiLang());
  // 一级分类作为切换项,二级分类的商品包含在对应一级分类的浏览范围内
  topCategories.value = (res.data || []).filter(item => String(item.parentId) === '0');
};

const fetchPage = async (page: number) => {
  loading.value = true;
  try {
    const res = await getGoodsPage({
      categoryId: currentCategoryId.value,
      keyword: keyword.value || undefined,
      orderBy: orderBy.value || undefined,
      lang: shop.apiLang(),
      pageNum: page,
      pageSize: GOODS_PAGE_SIZE
    });
    const rows = res.data?.rows || [];
    goodsList.value = page === 1 ? rows : goodsList.value.concat(rows);
    total.value = res.data?.total || 0;
    pageNum.value = page;
  } finally {
    loading.value = false;
  }
};

const reload = () => {
  goodsList.value = [];
  total.value = 0;
  fetchPage(1);
};

const loadMore = () => {
  if (!loading.value && hasMore.value) {
    fetchPage(pageNum.value + 1);
  }
};

// 分类或关键字变化时重新加载
watch([currentCategoryId, keyword], () => reload(), { immediate: true });

onMounted(() => {
  loadTopCategories();
});
</script>

<style lang="scss" scoped>
.category {
  padding-top: 12px;

  &__tabs {
    display: flex;
    gap: 8px;
    overflow-x: auto;
    padding-bottom: 10px;
  }

  &__tab {
    flex: 0 0 auto;
    padding: 0 16px;
    border: 1px solid var(--shop-color-border);
    border-radius: 22px;
    background-color: var(--shop-color-card);
    color: var(--shop-color-text);
    font-size: 14px;
    cursor: pointer;

    &.is-active {
      border-color: var(--shop-color-brand);
      color: var(--shop-color-brand);
      font-weight: 600;
    }
  }

  &__toolbar {
    display: flex;
    align-items: center;
    justify-content: space-between;
    gap: 12px;
    margin-bottom: 12px;
    color: var(--shop-color-text-sub);
    font-size: 14px;
  }

  &__sort {
    width: 180px;

    :deep(.el-select__wrapper) {
      min-height: var(--shop-touch-min-height);
    }
  }

  &__body {
    min-height: 240px;
  }

  &__goods {
    display: grid;
    grid-template-columns: repeat(2, 1fr);
    gap: 10px;
  }

  &__more {
    display: block;
    margin: 16px auto 0;
    padding: 0 32px;
  }

  @media (min-width: 768px) {
    &__goods {
      grid-template-columns: repeat(3, 1fr);
    }
  }

  @media (min-width: 1200px) {
    &__goods {
      grid-template-columns: repeat(4, 1fr);
    }
  }
}
</style>
