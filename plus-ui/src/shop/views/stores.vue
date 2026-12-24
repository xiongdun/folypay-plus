<template>
  <div class="shop-page stores">
    <div class="shop-container">
      <h1 class="stores__title">{{ t('shop.store.nearestTitle') }}</h1>

      <!-- 定位中 -->
      <p v-if="locating" class="stores__hint">{{ t('shop.store.locating') }}</p>

      <template v-else>
        <!-- 最近门店:定位成功后置顶 -->
        <div v-if="nearest" class="stores__nearest shop-card">
          <div class="stores__nearest-head">
            <el-icon class="stores__icon"><Location /></el-icon>
            <span class="stores__name">{{ nearest.name }}</span>
            <span v-if="nearest.distanceKm !== undefined" class="stores__distance">
              {{ nearest.distanceKm }} {{ t('shop.common.km') }}
            </span>
          </div>
          <p class="stores__address">{{ nearest.fullAddress }}</p>
          <p class="stores__hours">{{ t('shop.store.hours') }}: {{ nearest.businessHours }}</p>
          <div class="stores__actions">
            <button
              type="button"
              class="stores__action stores__select shop-tap"
              :class="{ 'is-selected': isSelected(nearest) }"
              @click="selectStore(nearest)"
            >
              {{ isSelected(nearest) ? t('shop.store.selected') : t('shop.store.select') }}
            </button>
            <a v-if="nearest.phone" class="stores__action shop-tap" :href="`tel:${nearest.phone}`">{{ t('shop.store.call') }}</a>
            <a class="stores__action shop-tap" :href="mapsLink(nearest)" target="_blank" rel="noopener">{{ t('shop.store.navigate') }}</a>
          </div>
        </div>

        <!-- 定位失败:手动选择城市或邮编 -->
        <div v-else class="stores__manual shop-card">
          <h2 class="stores__manual-title">{{ t('shop.store.manualTitle') }}</h2>
          <p class="stores__hint">{{ t('shop.store.locationDenied') }}</p>
          <div class="stores__filters">
            <el-select v-model="municipality" clearable filterable :placeholder="t('shop.store.cityPlaceholder')" class="stores__filter" popper-class="shop-select-popper">
              <el-option v-for="city in cityOptions" :key="city" :label="city" :value="city" />
            </el-select>
            <el-input v-model="postalCode" clearable :placeholder="t('shop.store.postalPlaceholder')" class="stores__filter" />
            <el-button class="stores__filter shop-tap" type="primary" plain @click="applyFilter">{{ t('shop.store.filter') }}</el-button>
          </div>
        </div>

        <!-- 门店列表:提供位置时按距离从近到远 -->
        <h2 class="stores__subtitle">{{ t('shop.store.allTitle') }}</h2>
        <div v-loading="loading" class="stores__list">
          <div v-for="store in stores" :key="store.storeId" class="stores__item shop-card">
            <div class="stores__nearest-head">
              <span class="stores__name">{{ store.name }}</span>
              <span v-if="store.distanceKm !== undefined" class="stores__distance">
                {{ store.distanceKm }} {{ t('shop.common.km') }}
              </span>
            </div>
            <p class="stores__address">{{ store.fullAddress }}</p>
            <p class="stores__hours">{{ t('shop.store.hours') }}: {{ store.businessHours }}</p>
            <div class="stores__actions">
              <button
                type="button"
                class="stores__action stores__select shop-tap"
                :class="{ 'is-selected': isSelected(store) }"
                @click="selectStore(store)"
              >
                {{ isSelected(store) ? t('shop.store.selected') : t('shop.store.select') }}
              </button>
              <a v-if="store.phone" class="stores__action shop-tap" :href="`tel:${store.phone}`">{{ t('shop.store.call') }}</a>
              <a class="stores__action shop-tap" :href="mapsLink(store)" target="_blank" rel="noopener">{{ t('shop.store.navigate') }}</a>
            </div>
          </div>
          <el-empty v-if="!loading && !stores.length" :description="t('shop.store.noStores')" />
        </div>
      </template>
    </div>
  </div>
</template>

<script setup lang="ts">
import { useI18n } from 'vue-i18n';
import { Location } from '@element-plus/icons-vue';
import { ElMessage } from 'element-plus';
import { getStores, saveMyPreference } from '@/shop/api';
import type { AppStore } from '@/shop/api/types';
import { useShopStore } from '@/shop/store/shop';
import { useNearestStore } from '@/shop/composables/useNearestStore';
import { getShopToken } from '@/shop/utils/auth';
import { safeShopRedirect } from '@/shop/installment/routing';
import { parsePurchaseEntry } from '@/shop/purchase/entry';

/**
 * 门店页:进入时请求浏览器定位,授权后置顶最近门店并按距离列出全部门店;
 * 拒绝授权或定位失败时显示城市和邮编筛选入口,浏览不受影响。
 * 客户可在任意门店卡片上设为目标门店,从商品页跳转而来时选完返回原商品页。
 */
const { t } = useI18n();
const route = useRoute();
const router = useRouter();
const shop = useShopStore();
const { ensureLocated } = useNearestStore();

const locating = ref(true);
const loading = ref(false);
const stores = ref<AppStore[]>([]);
const nearest = ref<AppStore | null>(null);
const municipality = ref('');
const postalCode = ref('');
const cityOptions = ref<string[]>([]);

const mapsLink = (store: AppStore) => `https://www.google.com/maps?q=${store.latitude},${store.longitude}`;

/** 已选门店只认客户明确选择或账号常用门店，不把定位最近门店当作已选 */
const selectedStoreId = computed<string | number | null>(() => shop.selectedStore?.storeId ?? shop.defaultStoreId ?? null);
const isSelected = (store: AppStore) => selectedStoreId.value !== null && String(selectedStoreId.value) === String(store.storeId);

const selectStore = async (store: AppStore) => {
  shop.setSelectedStore(store);
  if (getShopToken()) {
    shop.defaultStoreId = store.storeId;
    try {
      await saveMyPreference({ defaultStoreId: store.storeId });
    } catch {
      // 偏好保存失败不阻断本次选择和回跳
    }
  }
  ElMessage.success(t('shop.store.selectedMsg', { name: store.name }));
  const redirect = safeShopRedirect(route.query.redirect, '');
  if (redirect) {
    const entry = parsePurchaseEntry(route.query.entry);
    await router.replace(entry ? { path: redirect, query: { entry } } : redirect);
  }
};

const fetchStores = async (params: { latitude?: number; longitude?: number; municipality?: string; postalCode?: string }) => {
  loading.value = true;
  try {
    const res = await getStores({ ...params, lang: shop.apiLang() });
    stores.value = res.data || [];
    const cities = new Set(stores.value.map(item => item.municipality).filter(Boolean));
    cityOptions.value = Array.from(cities).toSorted();
  } finally {
    loading.value = false;
  }
};

const applyFilter = () => {
  fetchStores({
    municipality: municipality.value || undefined,
    postalCode: postalCode.value.trim() || undefined
  });
};

onMounted(async () => {
  try {
    const location = await ensureLocated();
    if (location) {
      await fetchStores({ latitude: location.latitude, longitude: location.longitude });
      nearest.value = stores.value[0] || null;
      shop.setNearestStore(nearest.value);
    } else {
      // 定位失败:先列出全部门店,并提供城市、邮编筛选
      shop.setNearestStore(null);
      await fetchStores({});
    }
  } finally {
    locating.value = false;
  }
});
</script>

<style lang="scss" scoped>
.stores {
  padding-top: 12px;

  &__title {
    margin: 0 0 12px;
    font-size: 22px;
  }

  &__subtitle {
    margin: 20px 0 12px;
    font-size: 18px;
  }

  &__hint {
    margin: 8px 0;
    color: var(--shop-color-text-sub);
    font-size: 14px;
  }

  &__nearest {
    padding: 16px;
    border: 2px solid var(--shop-color-brand);

    &-head {
      display: flex;
      align-items: center;
      gap: 8px;
      flex-wrap: wrap;
    }
  }

  &__icon {
    color: var(--shop-color-brand);
    font-size: 20px;
  }

  &__name {
    font-size: 18px;
    font-weight: 700;
  }

  &__distance {
    margin-left: auto;
    color: var(--shop-color-brand);
    font-weight: 600;
  }

  &__address {
    margin: 8px 0 4px;
    color: var(--shop-color-text-sub);
  }

  &__hours {
    margin: 0 0 10px;
    font-size: 14px;
  }

  &__actions {
    display: flex;
    gap: 10px;
    flex-wrap: wrap;
  }

  &__action {
    display: inline-flex;
    align-items: center;
    padding: 0 16px;
    border-radius: 22px;
    border: 1px solid var(--shop-color-brand);
    background: transparent;
    color: var(--shop-color-brand);
    font: inherit;
    font-weight: 600;
    text-decoration: none;
    cursor: pointer;
  }

  &__select {
    background: var(--shop-color-brand);
    color: #fff;

    &.is-selected {
      background: transparent;
      color: var(--shop-color-brand);
    }
  }

  &__manual {
    padding: 16px;

    &-title {
      margin: 0 0 4px;
      font-size: 18px;
    }
  }

  &__filters {
    display: flex;
    gap: 8px;
    flex-wrap: wrap;
    margin-top: 8px;
  }

  &__filter {
    flex: 1 1 140px;

    :deep(.el-select__wrapper),
    :deep(.el-input__wrapper) {
      min-height: var(--shop-touch-min-height);
    }
  }

  &__list {
    min-height: 160px;
    display: grid;
    gap: 12px;
  }

  &__item {
    padding: 14px 16px;
  }

  @media (min-width: 768px) {
    &__list {
      grid-template-columns: 1fr 1fr;
    }
  }
}
</style>
