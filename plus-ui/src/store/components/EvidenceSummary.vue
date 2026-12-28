<template>
  <section class="store-card">
    <h2>{{ t('storeWorkbench.evidence.title') }}</h2>
    <p v-if="locked" class="store-muted">{{ t('storeWorkbench.evidence.locked') }}</p>
    <template v-if="evidence">
      <dl class="evidence-details">
        <dt>{{ t('storeWorkbench.evidence.vin') }}</dt><dd>{{ evidence.vin || '-' }}</dd>
        <dt>{{ t('storeWorkbench.evidence.contactName') }}</dt><dd>{{ evidence.emergencyContactName || '-' }}</dd>
        <dt>{{ t('storeWorkbench.evidence.contactPhone') }}</dt><dd>{{ evidence.emergencyContactPhone || '-' }}</dd>
        <dt>{{ t('storeWorkbench.evidence.contactRelationship') }}</dt><dd>{{ evidence.emergencyContactRelationship || '-' }}</dd>
        <dt>{{ t('storeWorkbench.evidence.version') }}</dt><dd>{{ evidence.version }}</dd>
      </dl>
      <div class="store-photo-grid">
        <figure v-for="code in imageCodes" :key="code" class="evidence-image">
          <figcaption>{{ t(`storeWorkbench.evidence.${code}`) }}</figcaption>
          <img v-if="imageUrls[code]" :src="imageUrls[code]" :alt="t(`storeWorkbench.evidence.${code}`)" loading="lazy" />
          <span v-else :class="evidence.images[code] ? 'store-success' : 'store-danger'">{{ evidence.images[code] ? t('storeWorkbench.evidence.uploaded') : (code === 'VIN' ? t('storeWorkbench.evidence.notCaptured') : '-') }}</span>
        </figure>
      </div>
    </template>
    <el-empty v-else :description="t('storeWorkbench.evidence.incomplete')" />
  </section>
</template>

<script setup lang="ts">
import { useI18n } from 'vue-i18n';
import type { EvidenceDraft, EvidenceImageCode } from '@/store/api/types';
import { getStoreEvidenceFileUrl } from '@/store/api';

const props = defineProps<{ evidence?: EvidenceDraft; locked?: boolean }>();
const { t } = useI18n();
const imageCodes: EvidenceImageCode[] = ['VIN', 'STAMP', 'FRONT', 'REAR', 'LEFT', 'RIGHT'];
const imageUrls = ref<Partial<Record<EvidenceImageCode, string>>>({});

watch(() => `${props.evidence?.orderNo}:${props.evidence?.version}:${JSON.stringify(props.evidence?.images || {})}`, async () => {
  const current = props.evidence;
  imageUrls.value = {};
  if (!current) return;
  const entries = Object.entries(current.images).filter((entry): entry is [EvidenceImageCode, string] => Boolean(entry[1]));
  const urls = await Promise.all(entries.map(async ([code, resourceRef]) => {
    try {
      return [code, (await getStoreEvidenceFileUrl(current.orderNo, resourceRef)).data] as const;
    } catch {
      return [code, ''] as const;
    }
  }));
  if (props.evidence?.orderNo === current.orderNo && props.evidence.version === current.version) {
    imageUrls.value = Object.fromEntries(urls.filter(([, url]) => Boolean(url)));
  }
}, { immediate: true });
</script>

<style scoped>
.evidence-details { display: grid; grid-template-columns: minmax(100px, auto) minmax(0, 1fr); gap: 8px 16px; }
.evidence-details dd { margin: 0; overflow-wrap: anywhere; }
.evidence-image { min-width: 0; margin: 0; }
.evidence-image img { width: 100%; height: 160px; object-fit: cover; border-radius: 8px; }
@media (max-width: 480px) { .evidence-details { grid-template-columns: minmax(0, 1fr); } }
</style>
