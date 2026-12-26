<template>
  <section class="dashboard-card">
    <header class="dashboard-card__head">
      <h2 class="dashboard-card__title">{{ title }}</h2>
      <div class="dashboard-card__extra">
        <slot name="extra" />
      </div>
    </header>
    <div class="dashboard-card__body">
      <slot />
    </div>
  </section>
</template>

<script setup lang="ts">
defineProps<{
  title: string;
}>();
</script>

<style lang="scss" scoped>
.dashboard-card {
  display: flex;
  flex-direction: column;
  gap: 16px;
  padding: 20px;
  min-width: 0;
  border-radius: 20px;
  border: 1px solid var(--app-surface-border);
  background: var(--app-surface-bg);
  box-shadow: var(--app-shadow-sm);
}

.dashboard-card__head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  min-height: 32px;
}

.dashboard-card__title {
  margin: 0;
  font-size: 16px;
  font-weight: 700;
  color: var(--app-text-title);
}

.dashboard-card__extra {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
}

.dashboard-card__body {
  flex: 1;
  min-width: 0;
}
</style>
