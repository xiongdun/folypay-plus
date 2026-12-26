<template>
  <div v-if="loading" class="dashboard-state" aria-busy="true">
    <el-skeleton :rows="rows" animated />
  </div>
  <div v-else-if="error" class="dashboard-state dashboard-state--error">
    <span>{{ errorText }}</span>
    <el-button link type="primary" @click="$emit('retry')">重试</el-button>
  </div>
  <slot v-else />
</template>

<script setup lang="ts">
withDefaults(
  defineProps<{
    loading?: boolean;
    error?: boolean;
    errorText?: string;
    rows?: number;
  }>(),
  {
    loading: false,
    error: false,
    errorText: '加载失败，请稍后重试',
    rows: 2
  }
);

defineEmits<{
  (e: 'retry'): void;
}>();
</script>

<style lang="scss" scoped>
.dashboard-state {
  width: 100%;
  min-height: 96px;
}

.dashboard-state--error {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 8px;
  min-height: 140px;
  color: var(--app-text-muted);
  font-size: 13px;
}
</style>
