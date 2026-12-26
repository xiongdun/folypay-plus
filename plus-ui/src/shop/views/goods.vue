<template>
  <div class="shop-page goods">
    <div v-if="info" class="shop-container goods__layout">
      <!-- 商品图片:手机上在信息上方,PC 上在左侧 -->
      <div class="goods__gallery">
        <el-carousel height="auto" indicator-position="outside" arrow="hover" :autoplay="false" @change="onImageChange">
          <el-carousel-item v-for="(url, index) in imageList" :key="index">
            <img
              class="goods__image"
              :src="requestedImages.has(index) ? url : undefined"
              :alt="info.name"
              :loading="index === 0 ? 'eager' : 'lazy'"
              :fetchpriority="index === 0 ? 'high' : 'low'"
              decoding="async"
              @load="onImageLoad(index)"
            />
          </el-carousel-item>
        </el-carousel>
      </div>

      <!-- 商品信息 -->
      <div class="goods__info">
        <h1 class="goods__name">{{ info.name }}</h1>
        <p v-if="info.categoryName" class="goods__category">{{ info.categoryName }}</p>

        <div class="goods__price">
          <span class="goods__price-current shop-price">{{ formatPrice(info.price) }}</span>
          <span v-if="info.originalPrice" class="shop-price-original">{{ formatPrice(info.originalPrice) }}</span>
        </div>
        <p class="goods__tax">{{ t('shop.common.taxIncluded') }}</p>

        <el-tag v-if="info.inStock" type="success" effect="plain">{{ t('shop.common.inStock') }}</el-tag>
        <el-tag v-else type="danger" effect="plain">{{ t('shop.common.outOfStock') }}</el-tag>

        <ul class="goods__meta">
          <li v-if="info.brand"><span>{{ t('shop.common.brand') }}</span>{{ info.brand }}</li>
          <li v-if="info.model"><span>{{ t('shop.common.model') }}</span>{{ info.model }}</li>
          <li v-if="info.warrantyMonths">{{ t('shop.common.warranty', { n: info.warrantyMonths }) }}</li>
        </ul>

        <div class="goods__actions">
          <el-button class="shop-btn-buy shop-tap" type="primary" size="large" :disabled="!info.inStock || starting" @click="handleBuy">
            {{ t('shop.goods.buyNow') }}
          </el-button>
          <el-button class="shop-tap" size="large" :disabled="!info.inStock || starting" @click="startPurchase('APPOINTMENT_VISIT')">
            {{ t('shop.purchase.appointment') }}
          </el-button>
          <el-button class="shop-tap" size="large" :disabled="!info.inStock || starting" @click="startPurchase('BUY_IN_STORE')">
            {{ t('shop.purchase.buyInStore') }}
          </el-button>
        </div>
      </div>

      <!-- 商品介绍 -->
      <section v-if="info.description" class="goods__description shop-card">
        <h2>{{ t('shop.goods.description') }}</h2>
        <div class="goods__description-text">{{ info.description }}</div>
      </section>
    </div>
    <div v-else class="shop-container">
      <el-empty :description="t('shop.common.noData')" />
    </div>
  </div>
</template>

<script setup lang="ts">
import { useI18n } from 'vue-i18n';
import { getGoods } from '@/shop/api';
import type { AppGoods } from '@/shop/api/types';
import { useShopStore } from '@/shop/store/shop';
import { formatPrice } from '@/shop/utils/format';
import { ElMessage } from 'element-plus';
import { createPurchaseProcess, purchaseRequestId } from '@/shop/purchase/api';
import { parsePurchaseEntry, type PurchaseEntryType } from '@/shop/purchase/entry';
import { getShopToken } from '@/shop/utils/auth';
import { SHOP_LOGIN_PATH } from '@/shop/router';

/**
 * 商品详情:图片轮播、名称、价格、品牌型号、保修、购买按钮
 * 手机上图片与信息上下排列,PC 上左图右文
 */
const { t } = useI18n();
const route = useRoute();
const router = useRouter();
const shop = useShopStore();

const info = ref<AppGoods | null>(null);
const starting = ref(false);
const activeImage = ref(0);
const requestedImages = reactive(new Set<number>());

const imageList = computed(() => {
  const list: string[] = [];
  if (info.value?.coverUrl) {
    list.push(info.value.coverUrl);
  }
  if (info.value?.imageUrls) {
    info.value.imageUrls.split(',').forEach(url => {
      const trimmed = url.trim();
      if (trimmed && !list.includes(trimmed)) {
        list.push(trimmed);
      }
    });
  }
  return list;
});

const requestImage = (index: number) => {
  if (index >= 0 && index < imageList.value.length) {
    requestedImages.add(index);
  }
};

const signedUrlExpiresAt = (url: string): number => {
  try {
    const params = new URL(url).searchParams;
    const date = params.get('X-Amz-Date');
    const expires = Number(params.get('X-Amz-Expires'));
    const match = date?.match(/^(\d{4})(\d{2})(\d{2})T(\d{2})(\d{2})(\d{2})Z$/);
    if (!match || !Number.isFinite(expires)) {
      return Number.POSITIVE_INFINITY;
    }
    const issuedAt = Date.UTC(
      Number(match[1]), Number(match[2]) - 1, Number(match[3]),
      Number(match[4]), Number(match[5]), Number(match[6])
    );
    return issuedAt + expires * 1000;
  } catch {
    return Number.POSITIVE_INFINITY;
  }
};

const refreshExpiringImages = async (indexes: number[]) => {
  const expiring = indexes.some(index => {
    const url = imageList.value[index];
    return url && signedUrlExpiresAt(url) <= Date.now() + 5000;
  });
  if (!expiring || !info.value) {
    return;
  }
  try {
    info.value = (await getGoods(info.value.goodsId, shop.apiLang())).data;
  } catch {
    // 刷新签名失败时保留原地址，由后续点击重试
  }
};

// 大图按需下载：先保证当前图，再预取下一张，避免隐藏轮播项同时抢占带宽
watch(imageList, () => {
  const index = Math.min(activeImage.value, Math.max(0, imageList.value.length - 1));
  requestedImages.clear();
  requestImage(index);
  requestImage(index + 1);
}, { immediate: true });
const onImageChange = async (index: number) => {
  activeImage.value = index;
  await refreshExpiringImages([index, index + 1]);
  requestImage(index);
  requestImage(index + 1);
};
const onImageLoad = (index: number) => {
  if (index === 0 && activeImage.value === 0) {
    void refreshExpiringImages([1]).then(() => requestImage(1));
  }
};

const startPurchase = async (entryType: PurchaseEntryType) => {
  if (!getShopToken()) {
    await router.push({ path: SHOP_LOGIN_PATH, query: { redirect: encodeURIComponent(route.path), entry: entryType } });
    return;
  }
  const storeId = shop.currentStoreId;
  if (!storeId) {
    ElMessage.warning(t('shop.purchase.selectStore'));
    await router.push({ name: 'ShopStores', query: { redirect: route.path, entry: entryType } });
    return;
  }
  starting.value = true;
  try {
    const res = await createPurchaseProcess({
      requestId: purchaseRequestId('purchase'),
      entryType,
      targetStoreId: storeId,
      targetGoodsId: info.value!.goodsId
    });
    await router.push({ name: 'ShopPurchaseProcess', params: { processNo: res.data.processNo } });
  } catch (error: any) {
    if (!error?.isHandled) {
      ElMessage.error(error?.message || t('shop.purchase.startFailed'));
    }
  } finally {
    starting.value = false;
  }
};

/** 立即购买与到店购买统一进入销售流程，不再创建无流程直接订单 */
const handleBuy = () => startPurchase('BUY_IN_STORE');

onMounted(async () => {
  const res = await getGoods(route.params.goodsId as string, shop.apiLang());
  info.value = res.data;
  // 从门店页选择或登录返回后继续原入口;先清除参数，避免刷新重复建单
  const pendingEntry = parsePurchaseEntry(route.query.entry);
  if (pendingEntry) {
    await router.replace({ path: route.path, query: {} });
    if (info.value?.inStock) {
      await startPurchase(pendingEntry);
    }
  }
});
</script>

<style lang="scss" scoped>
.goods {
  padding-top: 12px;

  &__layout {
    display: grid;
    grid-template-columns: 1fr;
    gap: 16px;
  }

  &__gallery {
    min-width: 0;

    // Element Plus 的 height=auto 无法给绝对定位的轮播项提供高度，按容器宽度维持方形画布
    :deep(.el-carousel__container) {
      height: auto !important;
      aspect-ratio: 1 / 1;
    }
  }

  &__image {
    display: block;
    width: 100%;
    height: 100%;
    object-fit: contain;
    background-color: var(--shop-color-card);
    border-radius: 12px;
  }

  &__info {
    align-self: start;
    background-color: var(--shop-color-card);
    border-radius: 12px;
    padding: 16px;
  }

  &__name {
    margin: 0;
    font-size: 22px;
    line-height: 1.3;
  }

  &__category {
    margin: 6px 0 0;
    color: var(--shop-color-text-sub);
    font-size: 14px;
  }

  &__price {
    display: flex;
    align-items: baseline;
    gap: 10px;
    margin: 14px 0 4px;

    &-current {
      font-size: 28px;
    }
  }

  &__tax {
    margin: 0 0 12px;
    color: var(--shop-color-text-sub);
    font-size: 13px;
  }

  &__meta {
    list-style: none;
    margin: 16px 0;
    padding: 0;
    display: grid;
    gap: 8px;
    font-size: 14px;

    span {
      display: inline-block;
      min-width: 72px;
      color: var(--shop-color-text-sub);
    }
  }

  &__actions {
    display: grid;
    grid-template-columns: repeat(2, minmax(0, 1fr));
    gap: 10px;
    margin-top: 16px;

    .el-button {
      width: 100%;
      min-width: 0;
      margin-left: 0;
      font-size: 16px;
    }

    .el-button:first-child {
      grid-column: 1 / -1;
    }
  }

  &__description {
    grid-column: 1 / -1;
    padding: 16px;

    h2 {
      margin: 0 0 12px;
      font-size: 18px;
    }

    &-text {
      white-space: pre-wrap;
      line-height: 1.7;
    }
  }

  @media (min-width: 768px) {
    &__layout {
      grid-template-columns: 1fr 1fr;
    }
  }
}
</style>
