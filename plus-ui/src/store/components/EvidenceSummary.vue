<template>
  <section class="store-card">
    <template v-if="evidence">
      <h2>{{ t('storeWorkbench.evidence.title') }}</h2>
      <p v-if="locked" class="store-muted">{{ t('storeWorkbench.evidence.locked') }}</p>
      <dl class="evidence-details">
        <dt>{{ t('storeWorkbench.evidence.vin') }}</dt><dd>{{ evidence.vin || '-' }}</dd>
        <dt>{{ t('storeWorkbench.evidence.contactName') }}</dt><dd>{{ evidence.emergencyContactName || '-' }}</dd>
        <dt>{{ t('storeWorkbench.evidence.contactPhone') }}</dt><dd>{{ evidence.emergencyContactPhone || '-' }}</dd>
        <dt>{{ t('storeWorkbench.evidence.contactRelationship') }}</dt><dd>{{ evidence.emergencyContactRelationship || '-' }}</dd>
        <dt>{{ t('storeWorkbench.evidence.version') }}</dt><dd>{{ evidence.version }}</dd>
      </dl>
    </template>
    <OrderEvidenceGallery
      v-if="catalogOrderNo"
      :catalog="catalog"
      :loading="catalogLoading"
      :error="catalogError"
      :fetch-preview="fetchStoreEvidencePreview"
      @retry="loadCatalog"
    />
    <el-empty v-else :description="t('storeWorkbench.evidence.incomplete')" />
  </section>
</template>

<script setup lang="ts">
import { useI18n } from 'vue-i18n';
import OrderEvidenceGallery from '@/components/OrderEvidenceGallery/index.vue';
import type { EvidenceDraft } from '@/store/api/types';
import type { OrderEvidenceCatalog } from '@/types/orderEvidence';
import { fetchStoreEvidencePreview, getStoreEvidenceAssets } from '@/store/api';

const props = defineProps<{ evidence?: EvidenceDraft; locked?: boolean; orderNo?: string }>();
const { t } = useI18n();
const catalogOrderNo = computed(() => props.orderNo || props.evidence?.orderNo || '');
const catalog = ref<OrderEvidenceCatalog | null>(null);
const catalogLoading = ref(false);
const catalogError = ref(false);
let requestSeq = 0;

async function loadCatalog() {
  const orderNo = catalogOrderNo.value;
  if (!orderNo) {
    catalog.value = null;
    return;
  }
  const seq = ++requestSeq;
  catalogLoading.value = true;
  catalogError.value = false;
  try {
    const res = await getStoreEvidenceAssets(orderNo);
    if (seq === requestSeq) catalog.value = res.data;
  } catch {
    if (seq === requestSeq) {
      catalog.value = null;
      catalogError.value = true;
    }
  } finally {
    if (seq === requestSeq) catalogLoading.value = false;
  }
}

watch(
  () => `${catalogOrderNo.value}:${props.evidence?.version ?? ''}:${props.locked ? '1' : '0'}`,
  () => {
    loadCatalog();
  },
  { immediate: true }
);
</script>

<style scoped>
.evidence-details { display: grid; grid-template-columns: minmax(100px, auto) minmax(0, 1fr); gap: 8px 16px; margin-bottom: 16px; }
.evidence-details dd { margin: 0; overflow-wrap: anywhere; }
@media (max-width: 480px) { .evidence-details { grid-template-columns: minmax(0, 1fr); } }
</style>
