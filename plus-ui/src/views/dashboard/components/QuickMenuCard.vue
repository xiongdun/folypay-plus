<template>
  <DashboardCard title="快捷菜单">
    <template #extra>
      <el-button link type="primary" :disabled="accessibleRoutes.length === 0" @click="configVisible = true">
        <el-icon class="quick-menu__config-icon"><Setting /></el-icon>
        配置
      </el-button>
    </template>

    <div v-if="items.length" class="quick-menu">
      <button
        v-for="item in items"
        :key="item.path"
        type="button"
        class="quick-menu__item"
        :title="item.title"
        @click="openRoute(item.path)"
      >
        <span class="quick-menu__icon" :style="{ background: visualOf(item).softColor, color: visualOf(item).color }">
          <svg-icon v-if="resolveSvgIcon(item)" :icon-class="resolveSvgIcon(item) as string" />
          <el-icon v-else><component :is="visualOf(item).icon" /></el-icon>
        </span>
        <span class="quick-menu__label">{{ item.title }}</span>
      </button>
    </div>
    <el-empty v-else description="暂无可访问的业务入口" :image-size="64" />

    <QuickMenuConfigDialog
      v-model="configVisible"
      :routes="accessibleRoutes"
      :selected-paths="items.map(item => item.path)"
      @save="handleSave"
    />
  </DashboardCard>
</template>

<script setup lang="ts">
import cache from '@/plugins/cache';
import { usePermissionStore } from '@/store/modules/permission';
import { useUserStore } from '@/store/modules/user';
import { MODULE_VISUALS, type ModuleVisual } from '../config';
import {
  buildQuickMenuItems,
  collectAccessibleRoutes,
  loadQuickMenuPaths,
  saveQuickMenuPaths,
  type QuickMenuRoute,
  type RouteLike
} from '../quickMenu';
import DashboardCard from './DashboardCard.vue';
import QuickMenuConfigDialog from './QuickMenuConfigDialog.vue';

const router = useRouter();
const userStore = useUserStore();
const permissionStore = usePermissionStore();

const svgIconFiles = import.meta.glob('@/assets/icons/svg/*.svg');
const availableSvgIcons = new Set(
  Object.keys(svgIconFiles).map(filePath => filePath.replace(/^.*\//, '').replace(/\.svg$/, ''))
);

const accessibleRoutes = computed(() => collectAccessibleRoutes(permissionStore.sidebarRouters as RouteLike[]));
const configuredPaths = ref<string[] | null>(null);
const configVisible = ref(false);

const items = computed(() => buildQuickMenuItems(accessibleRoutes.value, configuredPaths.value));

const syncConfiguredPaths = () => {
  configuredPaths.value = loadQuickMenuPaths(cache.local, userStore.userId);
};
syncConfiguredPaths();
watch(() => userStore.userId, syncConfiguredPaths);

const resolveSvgIcon = (item: QuickMenuRoute): string | null => {
  return item.icon && availableSvgIcons.has(item.icon) ? item.icon : null;
};

const visualOf = (item: QuickMenuRoute): ModuleVisual => {
  return MODULE_VISUALS[item.moduleKey] || MODULE_VISUALS.system;
};

const openRoute = (path: string) => {
  void router.push(path);
};

const handleSave = (paths: string[]) => {
  configuredPaths.value = saveQuickMenuPaths(cache.local, userStore.userId, paths);
  configVisible.value = false;
};
</script>

<style lang="scss" scoped>
.quick-menu {
  display: grid;
  grid-template-columns: repeat(5, minmax(0, 1fr));
  gap: 18px 12px;
}

.quick-menu__item {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 10px;
  padding: 6px 4px;
  border: none;
  border-radius: 12px;
  background: transparent;
  cursor: pointer;
  transition: transform 0.2s ease;

  &:hover,
  &:focus-visible {
    outline: none;
    transform: translateY(-2px);

    .quick-menu__label {
      color: var(--app-accent-strong);
    }
  }
}

.quick-menu__icon {
  width: 48px;
  height: 48px;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  border-radius: 14px;
  font-size: 22px;
}

.quick-menu__label {
  max-width: 100%;
  font-size: 12px;
  line-height: 1.4;
  color: var(--app-text-title);
  text-align: center;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  transition: color 0.2s ease;
}

.quick-menu__config-icon {
  margin-right: 4px;
}

@media (max-width: 1100px) {
  .quick-menu {
    grid-template-columns: repeat(4, minmax(0, 1fr));
  }
}

@media (max-width: 640px) {
  .quick-menu {
    grid-template-columns: repeat(3, minmax(0, 1fr));
  }
}
</style>
