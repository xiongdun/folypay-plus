<template>
  <DashboardCard title="待办工单">
    <div class="todo-grid">
      <div
        v-for="tile in visibleTiles"
        :key="tile.key"
        class="todo-tile"
        role="button"
        tabindex="0"
        :aria-label="tile.label"
        @click="open(tile.route)"
        @keydown.enter="open(tile.route)"
      >
        <span
          class="todo-tile__icon"
          :style="{
            background: visualOf(tile).softColor,
            color: visualOf(tile).color
          }"
        >
          <el-icon><component :is="tile.icon" /></el-icon>
        </span>
        <span class="todo-tile__meta">
          <template v-if="stateOf(tile).loading">
            <span class="todo-tile__skeleton" />
          </template>
          <template v-else-if="stateOf(tile).error">
            <span class="todo-tile__error">
              加载失败
              <el-button link type="primary" @click.stop="loadTile(tile)">重试</el-button>
            </span>
          </template>
          <strong v-else class="todo-tile__count">{{ stateOf(tile).count }}</strong>
          <span class="todo-tile__label">{{ tile.label }}</span>
        </span>
      </div>
    </div>
  </DashboardCard>
</template>

<script setup lang="ts">
import {
  getCreditCollectionPending,
  getCreditGrantPending,
  getCreditIntakePending,
  getCreditLoanDashboard,
  getMallOrderDashboard,
  getRiskAlertPending,
  getRiskReviewPending
} from '@/api/dashboard';
import { useUserStore } from '@/store/modules/user';
import { MODULE_VISUALS, TODO_TILES, type ModuleVisual, type TodoTileConfig, type TodoTileKey } from '../config';
import { filterByPermission } from '../permissions';
import DashboardCard from './DashboardCard.vue';

interface TodoTileState {
  loading: boolean;
  error: boolean;
  count: number;
}

const router = useRouter();
const userStore = useUserStore();
const permissionCtx = computed(() => ({ permissions: userStore.permissions, roles: userStore.roles }));

const visibleTiles = computed(() => filterByPermission(TODO_TILES, permissionCtx.value));

const pendingLoaders: Record<TodoTileKey, () => Promise<number>> = {
  creditIntake: async () => (await getCreditIntakePending()).data?.pendingCount ?? 0,
  creditGrant: async () => (await getCreditGrantPending()).data?.pendingCount ?? 0,
  creditLoan: async () => (await getCreditLoanDashboard({})).data?.pendingLoanCount ?? 0,
  creditCollection: async () => (await getCreditCollectionPending()).data?.pendingCount ?? 0,
  riskReview: async () => (await getRiskReviewPending()).data?.pendingCount ?? 0,
  riskAlert: async () => (await getRiskAlertPending()).data?.pendingCount ?? 0,
  mallOrder: async () => (await getMallOrderDashboard({})).data?.pendingCount ?? 0
};

const tileStates = reactive<Record<string, TodoTileState>>({});

const ensureStates = () => {
  visibleTiles.value.forEach(tile => {
    if (!tileStates[tile.key]) {
      tileStates[tile.key] = { loading: true, error: false, count: 0 };
    }
  });
};
ensureStates();

const stateOf = (tile: TodoTileConfig): TodoTileState => tileStates[tile.key];

const loadTile = async (tile: TodoTileConfig) => {
  const state = stateOf(tile);
  state.loading = true;
  state.error = false;
  try {
    state.count = await pendingLoaders[tile.key]();
  } catch {
    state.error = true;
  } finally {
    state.loading = false;
  }
};

const visualOf = (tile: TodoTileConfig): ModuleVisual => {
  return MODULE_VISUALS[tile.moduleKey] || MODULE_VISUALS.system;
};

const open = (route: string) => {
  void router.push(route);
};

onMounted(() => {
  visibleTiles.value.forEach(tile => void loadTile(tile));
});
</script>

<style lang="scss" scoped>
.todo-grid {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 14px;
}

.todo-tile {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 16px;
  min-width: 0;
  border-radius: 16px;
  border: 1px solid var(--app-surface-border);
  background: var(--app-elevated-soft-bg);
  cursor: pointer;
  transition:
    transform 0.2s ease,
    box-shadow 0.2s ease,
    border-color 0.2s ease;

  &:hover,
  &:focus-visible {
    outline: none;
    transform: translateY(-2px);
    box-shadow: var(--app-shadow-sm);
    border-color: rgba(37, 99, 235, 0.28);
  }
}

.todo-tile__icon {
  flex: 0 0 42px;
  width: 42px;
  height: 42px;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  border-radius: 12px;
  font-size: 20px;
}

.todo-tile__meta {
  display: flex;
  flex-direction: column;
  gap: 4px;
  min-width: 0;
  flex: 1;
}

.todo-tile__count {
  font-size: 22px;
  line-height: 1.1;
  color: var(--app-text-title);
}

.todo-tile__label {
  font-size: 12px;
  color: var(--app-text-muted);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.todo-tile__skeleton {
  width: 44px;
  height: 22px;
  border-radius: 6px;
  background: var(--app-surface-border);
  animation: todo-pulse 1.4s ease-in-out infinite;
}

.todo-tile__error {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  font-size: 12px;
  color: var(--app-text-muted);
}

@keyframes todo-pulse {
  0%,
  100% {
    opacity: 0.5;
  }
  50% {
    opacity: 1;
  }
}

@media (max-width: 1100px) {
  .todo-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
}

@media (max-width: 520px) {
  .todo-grid {
    grid-template-columns: 1fr;
  }
}
</style>
