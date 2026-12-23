<template>
  <el-card shadow="never" class="credit-detail-section">
    <template #header>
      <div class="credit-detail-section__heading">
        <h4>{{ title }}</h4>
        <slot name="actions" />
      </div>
    </template>
    <div v-loading="loading">
      <credit-empty-state v-if="empty" :title="title" :description="emptyText" />
      <slot v-else />
    </div>
  </el-card>
</template>

<script setup lang="ts">
import CreditEmptyState from './CreditEmptyState.vue';

defineProps<{
  title: string;
  loading?: boolean;
  empty?: boolean;
  emptyText?: string;
}>();
</script>

<style scoped>
.credit-detail-section { margin-bottom: 12px; }
.credit-detail-section__heading { display: flex; align-items: center; justify-content: space-between; gap: 8px; }
.credit-detail-section__heading h4 { margin: 0; }
</style>
