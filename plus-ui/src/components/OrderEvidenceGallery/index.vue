<template>
  <section class="evidence-gallery" :aria-busy="loading ? 'true' : 'false'">
    <header class="evidence-gallery__head">
      <h2 class="evidence-gallery__title">{{ t('storeWorkbench.evidenceGallery.title') }}</h2>
    </header>
    <div v-if="loading" class="evidence-gallery__state evidence-gallery__state--loading" role="status">
      {{ t('storeWorkbench.evidenceGallery.loading') }}
    </div>
    <div v-else-if="error" class="evidence-gallery__state evidence-gallery__state--error" role="alert">
      <p>{{ t('storeWorkbench.evidenceGallery.error') }}</p>
      <el-button size="small" @click="emit('retry')">{{ t('storeWorkbench.evidenceGallery.retry') }}</el-button>
    </div>
    <p v-else-if="isEmpty" class="evidence-gallery__state evidence-gallery__state--empty">{{ t('storeWorkbench.evidenceGallery.empty') }}</p>
    <template v-else>
      <section
        v-for="category in categories"
        :key="category.category"
        class="evidence-gallery__category"
        :data-category="category.category"
      >
        <h3 class="evidence-gallery__category-title">{{ t(categoryLabelKey(category.category)) }}</h3>
        <p v-if="!category.items.length" class="evidence-gallery__category-empty">{{ t('storeWorkbench.evidenceGallery.noCategoryImages') }}</p>
        <div v-else class="evidence-gallery__grid">
          <figure
            v-for="asset in category.items"
            :key="asset.code"
            class="evidence-tile"
            :data-evidence-code="asset.code"
            :data-state="assetDisplayState(asset, failedCodes)"
          >
            <figcaption class="evidence-tile__label">{{ t(assetLabelKey(asset.code)) }}</figcaption>
            <button
              v-if="assetDisplayState(asset, failedCodes) === 'AVAILABLE'"
              type="button"
              class="evidence-tile__preview"
              :aria-label="`${t(assetLabelKey(asset.code))} ${t('storeWorkbench.evidenceGallery.previewHint')}`"
              @click="openViewer(asset)"
            >
              <img
                class="evidence-tile__image"
                :src="assetPreviewUrl(asset)"
                :alt="t(assetLabelKey(asset.code))"
                loading="lazy"
                @error="markFailed(asset.code)"
              />
            </button>
            <div v-else class="evidence-tile__placeholder" role="status">
              <span>{{ t(reasonLabelKey(assetUnavailableReason(asset, failedCodes))) }}</span>
            </div>
            <time v-if="asset.capturedAt" class="evidence-tile__time">{{ formatCapturedAt(asset.capturedAt) }}</time>
          </figure>
        </div>
      </section>
    </template>
    <el-image-viewer
      v-if="viewerOpen"
      :url-list="viewerList"
      :initial-index="viewerIndex"
      teleported
      hide-on-click-modal
      @close="viewerOpen = false"
    />
  </section>
</template>

<script setup lang="ts">
import { useI18n } from 'vue-i18n';
import type { OrderEvidenceAsset, OrderEvidenceCatalog } from '@/types/orderEvidence';
import {
  assetDisplayState,
  assetLabelKey,
  assetPreviewUrl,
  assetUnavailableReason,
  availableAssets,
  categoryLabelKey,
  isEmptyCatalog,
  orderedCategories,
  reasonLabelKey
} from './model';

const props = withDefaults(defineProps<{
  catalog?: OrderEvidenceCatalog | null;
  loading?: boolean;
  error?: boolean;
}>(), {
  catalog: null,
  loading: false,
  error: false
});
const emit = defineEmits<{ (event: 'retry'): void }>();

const { t } = useI18n();
const failedCodes = ref<Record<string, boolean>>({});
const viewerOpen = ref(false);
const viewerIndex = ref(0);

const categories = computed(() => orderedCategories(props.catalog));
const isEmpty = computed(() => isEmptyCatalog(props.catalog));
const viewableAssets = computed(() => availableAssets(props.catalog).filter(asset => !failedCodes.value[asset.code]));
const viewerList = computed(() => viewableAssets.value.map(assetPreviewUrl));

watch(() => props.catalog, () => {
  failedCodes.value = {};
  viewerOpen.value = false;
});

function markFailed(code: string) {
  failedCodes.value = { ...failedCodes.value, [code]: true };
}

function openViewer(asset: OrderEvidenceAsset) {
  const index = viewableAssets.value.findIndex(item => item.code === asset.code);
  if (index < 0) return;
  viewerIndex.value = index;
  viewerOpen.value = true;
}

function formatCapturedAt(value: string) {
  return String(value).replace('T', ' ').slice(0, 19);
}
</script>

<style scoped>
.evidence-gallery { display: grid; gap: 16px; min-width: 0; }
.evidence-gallery__head { display: flex; align-items: center; justify-content: space-between; gap: 12px; }
.evidence-gallery__title { margin: 0; font-size: 18px; line-height: 1.4; }
.evidence-gallery__state { margin: 0; color: var(--el-text-color-secondary); font-size: 14px; }
.evidence-gallery__state--error { display: flex; flex-wrap: wrap; align-items: center; gap: 8px; color: var(--el-color-danger); }
.evidence-gallery__state--error p { margin: 0; }
.evidence-gallery__category { display: grid; gap: 10px; min-width: 0; }
.evidence-gallery__category-title { margin: 0; font-size: 15px; line-height: 1.4; }
.evidence-gallery__category-empty { margin: 0; color: var(--el-text-color-secondary); font-size: 13px; }
.evidence-gallery__grid { display: grid; grid-template-columns: repeat(auto-fill, minmax(150px, 1fr)); gap: 12px; min-width: 0; }
.evidence-tile { display: grid; gap: 6px; min-width: 0; margin: 0; padding: 10px; border: 1px solid var(--el-border-color-lighter); border-radius: 8px; background: var(--el-fill-color-blank); }
.evidence-tile__label { font-size: 13px; font-weight: 600; overflow-wrap: anywhere; }
.evidence-tile__preview { display: block; width: 100%; min-height: 44px; padding: 0; border: 0; border-radius: 6px; overflow: hidden; background: var(--el-fill-color-light); cursor: zoom-in; }
.evidence-tile__image { display: block; width: 100%; height: 130px; object-fit: cover; }
.evidence-tile__placeholder { display: flex; align-items: center; justify-content: center; min-height: 130px; padding: 10px; border-radius: 6px; background: var(--el-fill-color-light); color: var(--el-text-color-secondary); font-size: 12px; line-height: 1.5; text-align: center; }
.evidence-tile__time { color: var(--el-text-color-secondary); font-size: 12px; }
@media (max-width: 480px) { .evidence-gallery__grid { grid-template-columns: repeat(2, minmax(0, 1fr)); gap: 8px; } .evidence-tile__image, .evidence-tile__placeholder { height: 110px; min-height: 110px; } }
</style>
