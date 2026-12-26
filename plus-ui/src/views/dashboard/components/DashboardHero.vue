<template>
  <section class="hero">
    <div class="hero__copy">
      <p class="hero__kicker">业务工作台</p>
      <h1 class="hero__title">{{ greeting }}</h1>
      <p class="hero__subtitle">今日待办与业务概览，按你的权限自动展示。</p>
    </div>

    <div class="hero__stats">
      <div
        class="hero-stat"
        role="button"
        tabindex="0"
        aria-label="查看未读消息"
        @click="openMessages"
        @keydown.enter="openMessages"
      >
        <span class="hero-stat__icon hero-stat__icon--message">
          <el-icon><Message /></el-icon>
        </span>
        <span class="hero-stat__meta">
          <span class="hero-stat__label">未读消息</span>
          <template v-if="messageStatus === 'idle' || messageStatus === 'loading'">
            <span class="hero-stat__skeleton" />
          </template>
          <template v-else-if="messageStatus === 'error'">
            <span class="hero-stat__error">
              加载失败
              <button type="button" class="hero-stat__retry" @click.stop="retryMessages">重试</button>
            </span>
          </template>
          <strong v-else class="hero-stat__value">{{ unreadCount }}</strong>
        </span>
        <el-icon class="hero-stat__arrow"><ArrowRight /></el-icon>
      </div>

      <div
        v-if="showTodoCard"
        class="hero-stat"
        role="button"
        tabindex="0"
        aria-label="查看流程待办"
        @click="goTodo"
        @keydown.enter="goTodo"
      >
        <span class="hero-stat__icon hero-stat__icon--todo">
          <el-icon><List /></el-icon>
        </span>
        <span class="hero-stat__meta">
          <span class="hero-stat__label">流程待办</span>
          <template v-if="todoLoading">
            <span class="hero-stat__skeleton" />
          </template>
          <template v-else-if="todoError">
            <span class="hero-stat__error">
              加载失败
              <button type="button" class="hero-stat__retry" @click.stop="loadTodo">重试</button>
            </span>
          </template>
          <strong v-else class="hero-stat__value">{{ todoTotal }}</strong>
        </span>
        <el-icon class="hero-stat__arrow"><ArrowRight /></el-icon>
      </div>
    </div>

    <el-dialog v-model="messageDialogVisible" title="消息盒子" width="420px" append-to-body>
      <div class="hero__message-panel">
        <NoticePanel />
      </div>
    </el-dialog>
  </section>
</template>

<script setup lang="ts">
import NoticePanel from '@/layout/components/notice/index.vue';
import { pageByTaskWait } from '@/api/workflow/task';
import { useNoticeStore } from '@/store/modules/notice';
import { usePermissionStore } from '@/store/modules/permission';
import { useUserStore } from '@/store/modules/user';
import { initMessageBox } from '@/utils/push';
import { buildGreeting } from '../greeting';
import { collectAccessibleRoutes, type RouteLike } from '../quickMenu';

const router = useRouter();
const userStore = useUserStore();
const noticeStore = useNoticeStore();
const permissionStore = usePermissionStore();

const now = ref(new Date());
const greeting = computed(() => buildGreeting(now.value, userStore.nickname || userStore.name));
const unreadCount = computed(() => noticeStore.unreadCount);
const messageStatus = computed(() => noticeStore.state.messageBoxStatus);
const messageDialogVisible = ref(false);

const accessibleRoutes = computed(() => collectAccessibleRoutes(permissionStore.sidebarRouters as RouteLike[]));
const showTodoCard = computed(() => accessibleRoutes.value.some(route => route.path === '/task/taskWaiting'));

const todoLoading = ref(false);
const todoError = ref(false);
const todoTotal = ref(0);

const loadTodo = async () => {
  if (!showTodoCard.value) {
    return;
  }
  todoLoading.value = true;
  todoError.value = false;
  try {
    const response = await pageByTaskWait({ pageNum: 1, pageSize: 1 });
    todoTotal.value = Number(response.data?.total ?? 0);
  } catch {
    todoError.value = true;
  } finally {
    todoLoading.value = false;
  }
};

const retryMessages = () => {
  void initMessageBox().catch(() => undefined);
};

const openMessages = () => {
  messageDialogVisible.value = true;
  if (messageStatus.value === 'error') {
    retryMessages();
  }
};

const goTodo = () => {
  void router.push('/task/taskWaiting');
};

onMounted(() => {
  void loadTodo();
});
</script>

<style lang="scss" scoped>
.hero {
  position: relative;
  overflow: hidden;
  display: flex;
  flex-direction: column;
  justify-content: space-between;
  gap: 20px;
  padding: 24px;
  border-radius: 20px;
  border: 1px solid var(--app-surface-border);
  background:
    radial-gradient(circle at 88% 12%, rgba(37, 99, 235, 0.2), transparent 34%),
    radial-gradient(circle at 76% 92%, rgba(14, 165, 233, 0.14), transparent 36%),
    linear-gradient(135deg, rgba(37, 99, 235, 0.08), transparent 55%),
    var(--app-surface-bg);
  box-shadow: var(--app-shadow-sm);
  min-width: 0;
}

.hero__copy {
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.hero__kicker {
  margin: 0;
  font-size: 12px;
  font-weight: 700;
  letter-spacing: 0.08em;
  color: var(--app-accent-strong);
}

.hero__title {
  margin: 0;
  font-size: clamp(22px, 2.4vw, 30px);
  line-height: 1.2;
  letter-spacing: -0.02em;
  color: var(--app-text-title);
}

.hero__subtitle {
  margin: 0;
  font-size: 13px;
  color: var(--app-text-muted);
}

.hero__stats {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 14px;
}

.hero-stat {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 16px;
  min-width: 0;
  border-radius: 16px;
  border: 1px solid var(--app-surface-border);
  background: color-mix(in srgb, var(--app-surface-bg) 88%, transparent);
  cursor: pointer;
  transition:
    transform 0.2s ease,
    box-shadow 0.2s ease,
    border-color 0.2s ease;

  &:hover,
  &:focus-visible {
    outline: none;
    transform: translateY(-2px);
    box-shadow: var(--app-shadow-md);
    border-color: rgba(37, 99, 235, 0.35);
  }
}

.hero-stat__icon {
  flex: 0 0 42px;
  width: 42px;
  height: 42px;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  border-radius: 12px;
  font-size: 20px;
  color: #ffffff;
}

.hero-stat__icon--message {
  background: linear-gradient(135deg, #3b82f6, #2563eb);
}

.hero-stat__icon--todo {
  background: linear-gradient(135deg, #22d3ee, #0284c7);
}

.hero-stat__meta {
  display: flex;
  flex-direction: column;
  gap: 4px;
  min-width: 0;
  flex: 1;
}

.hero-stat__label {
  font-size: 12px;
  color: var(--app-text-muted);
}

.hero-stat__value {
  font-size: 22px;
  line-height: 1.1;
  color: var(--app-text-title);
}

.hero-stat__skeleton {
  width: 64px;
  height: 22px;
  border-radius: 6px;
  background: var(--app-elevated-soft-bg);
  animation: hero-pulse 1.4s ease-in-out infinite;
}

.hero-stat__error {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  font-size: 12px;
  color: var(--app-text-muted);
}

.hero-stat__retry {
  padding: 0;
  border: none;
  background: transparent;
  color: var(--app-accent-strong);
  font-size: 12px;
  cursor: pointer;
}

.hero-stat__arrow {
  flex: 0 0 auto;
  color: var(--app-text-muted);
  font-size: 14px;
}

.hero__message-panel {
  max-height: 420px;
  overflow: auto;
}

@keyframes hero-pulse {
  0%,
  100% {
    opacity: 0.55;
  }
  50% {
    opacity: 1;
  }
}

@media (max-width: 640px) {
  .hero__stats {
    grid-template-columns: 1fr;
  }
}
</style>
