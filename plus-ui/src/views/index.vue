<template>
  <div class="dashboard-page">
    <DashboardHero class="dashboard-page__hero" />
    <QuickMenuCard class="dashboard-page__quick" />
    <BusinessStatusPanel v-if="visibleBlocks.has('status')" class="dashboard-page__status" />
    <TodoTileGrid v-if="visibleBlocks.has('todo')" class="dashboard-page__todo" />
    <MonthlyCompositionCard v-if="visibleBlocks.has('monthly')" class="dashboard-page__monthly" />
    <DailyTrendCard v-if="visibleBlocks.has('daily')" class="dashboard-page__daily" />
  </div>
</template>

<script setup name="Index" lang="ts">
import { useUserStore } from '@/store/modules/user';
import { DASHBOARD_BLOCKS, type DashboardBlockKey } from './dashboard/config';
import { hasAnyPermission } from './dashboard/permissions';
import BusinessStatusPanel from './dashboard/components/BusinessStatusPanel.vue';
import DailyTrendCard from './dashboard/components/DailyTrendCard.vue';
import DashboardHero from './dashboard/components/DashboardHero.vue';
import MonthlyCompositionCard from './dashboard/components/MonthlyCompositionCard.vue';
import QuickMenuCard from './dashboard/components/QuickMenuCard.vue';
import TodoTileGrid from './dashboard/components/TodoTileGrid.vue';

const userStore = useUserStore();
const permissionCtx = computed(() => ({ permissions: userStore.permissions, roles: userStore.roles }));

const visibleBlocks = computed<Set<DashboardBlockKey>>(() => {
  return new Set(
    DASHBOARD_BLOCKS.filter(block => hasAnyPermission(permissionCtx.value, block.permissions)).map(
      block => block.key
    )
  );
});
</script>

<style lang="scss" scoped>
.dashboard-page {
  display: grid;
  grid-template-columns: minmax(0, 1.05fr) minmax(0, 0.95fr);
  gap: 16px;
  align-items: stretch;
  min-width: 0;
}

.dashboard-page > * {
  min-width: 0;
}

@media (max-width: 1100px) {
  .dashboard-page {
    grid-template-columns: 1fr;
  }
}
</style>
