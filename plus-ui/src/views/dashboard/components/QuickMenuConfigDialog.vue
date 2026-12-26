<template>
  <el-dialog
    :model-value="modelValue"
    title="配置快捷菜单"
    width="680px"
    append-to-body
    @update:model-value="$emit('update:modelValue', $event)"
  >
    <div class="quick-config">
      <section class="quick-config__panel">
        <h3>已选入口（{{ draft.length }}/{{ MAX_QUICK_MENU_ITEMS }}）</h3>
        <p v-if="!draft.length" class="quick-config__empty">尚未选择入口</p>
        <ul v-else class="quick-config__list">
          <li v-for="(path, index) in draft" :key="path" class="quick-config__row">
            <span class="quick-config__title">{{ titleOf(path) }}</span>
            <span class="quick-config__actions">
              <el-button link :disabled="index === 0" @click="move(index, -1)">上移</el-button>
              <el-button link :disabled="index === draft.length - 1" @click="move(index, 1)">下移</el-button>
              <el-button link type="danger" @click="remove(path)">移除</el-button>
            </span>
          </li>
        </ul>
      </section>

      <section class="quick-config__panel">
        <h3>可添加入口</h3>
        <p v-if="!availableRoutes.length" class="quick-config__empty">全部可访问入口均已添加</p>
        <ul v-else class="quick-config__list">
          <li v-for="route in availableRoutes" :key="route.path" class="quick-config__row">
            <span class="quick-config__title">{{ route.title }}</span>
            <el-button
              link
              type="primary"
              :disabled="draft.length >= MAX_QUICK_MENU_ITEMS"
              @click="add(route.path)"
            >
              添加
            </el-button>
          </li>
        </ul>
      </section>
    </div>

    <template #footer>
      <el-button @click="$emit('update:modelValue', false)">取消</el-button>
      <el-button type="primary" @click="save">保存</el-button>
    </template>
  </el-dialog>
</template>

<script setup lang="ts">
import { MAX_QUICK_MENU_ITEMS } from '../config';
import type { QuickMenuRoute } from '../quickMenu';

const props = defineProps<{
  modelValue: boolean;
  routes: QuickMenuRoute[];
  selectedPaths: string[];
}>();

const emit = defineEmits<{
  (e: 'update:modelValue', value: boolean): void;
  (e: 'save', paths: string[]): void;
}>();

const draft = ref<string[]>([]);

watch(
  () => props.modelValue,
  visible => {
    if (visible) {
      draft.value = props.selectedPaths.filter(path => props.routes.some(route => route.path === path));
    }
  },
  { immediate: true }
);

const titleMap = computed(() => new Map(props.routes.map(route => [route.path, route.title])));
const titleOf = (path: string) => titleMap.value.get(path) || path;

const availableRoutes = computed(() => props.routes.filter(route => !draft.value.includes(route.path)));

const add = (path: string) => {
  if (draft.value.length >= MAX_QUICK_MENU_ITEMS || draft.value.includes(path)) {
    return;
  }
  draft.value.push(path);
};

const remove = (path: string) => {
  draft.value = draft.value.filter(item => item !== path);
};

const move = (index: number, offset: number) => {
  const target = index + offset;
  if (target < 0 || target >= draft.value.length) {
    return;
  }
  const next = [...draft.value];
  [next[index], next[target]] = [next[target], next[index]];
  draft.value = next;
};

const save = () => {
  emit('save', [...draft.value]);
};
</script>

<style lang="scss" scoped>
.quick-config {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 16px;
}

.quick-config__panel {
  min-width: 0;
  padding: 14px;
  border-radius: 14px;
  border: 1px solid var(--app-surface-border);
  background: var(--app-elevated-soft-bg);

  h3 {
    margin: 0 0 12px;
    font-size: 14px;
    color: var(--app-text-title);
  }
}

.quick-config__list {
  margin: 0;
  padding: 0;
  list-style: none;
  display: flex;
  flex-direction: column;
  gap: 8px;
  max-height: 300px;
  overflow: auto;
}

.quick-config__row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  padding: 8px 10px;
  border-radius: 10px;
  background: var(--app-surface-bg);
  border: 1px solid var(--app-surface-border);
}

.quick-config__title {
  min-width: 0;
  font-size: 13px;
  color: var(--app-text-title);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.quick-config__actions {
  flex: 0 0 auto;
  display: inline-flex;
  align-items: center;
  gap: 2px;
}

.quick-config__empty {
  margin: 0;
  font-size: 13px;
  color: var(--app-text-muted);
}

@media (max-width: 640px) {
  .quick-config {
    grid-template-columns: 1fr;
  }
}
</style>
