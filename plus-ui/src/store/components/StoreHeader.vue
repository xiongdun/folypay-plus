<template>
  <header class="store-header">
    <div class="store-header__inner">
      <router-link :to="STORE_BASE_PATH" class="store-header__brand store-tap">{{ t('storeWorkbench.brand') }}</router-link>
      <nav class="store-header__nav" :aria-label="t('storeWorkbench.nav.label')">
        <router-link v-for="item in navigation" :key="item.path" :to="item.path" class="store-tap">{{ t(item.label) }}</router-link>
      </nav>
      <div class="store-header__session">
        <span>{{ session.currentStore?.storeName }}</span>
        <span class="store-header__employee">{{ session.employee?.employeeName }}</span>
        <StoreLanguageSwitch />
        <el-button class="store-tap" plain :disabled="session.busy" @click="confirmSwitch">{{ t('storeWorkbench.action.switchStore') }}</el-button>
        <el-button class="store-tap" plain :disabled="session.busy" @click="confirmLogout">{{ t('storeWorkbench.action.logout') }}</el-button>
      </div>
    </div>
  </header>
</template>

<script setup lang="ts">
import { useI18n } from 'vue-i18n';
import { ElMessage, ElMessageBox } from 'element-plus/es';
import StoreLanguageSwitch from './StoreLanguageSwitch.vue';
import { STORE_BASE_PATH, STORE_LOGIN_PATH, STORE_SELECT_PATH } from '@/store/constants';
import { useStoreSession } from '@/store/stores/session';
import { useStoreWorkbench } from '@/store/stores/workbench';

const { t } = useI18n();
const router = useRouter();
const session = useStoreSession();
const workbench = useStoreWorkbench();
const navigation = [
  { path: STORE_BASE_PATH, label: 'storeWorkbench.nav.overview' },
  { path: `${STORE_BASE_PATH}/orders`, label: 'storeWorkbench.nav.orders' },
  { path: `${STORE_BASE_PATH}/orders/new`, label: 'storeWorkbench.nav.create' },
  { path: `${STORE_BASE_PATH}/purchase`, label: 'storeWorkbench.nav.purchase' },
  { path: `${STORE_BASE_PATH}/pickups`, label: 'storeWorkbench.nav.pickups' }
];

async function confirmLogout(): Promise<void> {
  try {
    await ElMessageBox.confirm(t('storeWorkbench.action.logout'), t('storeWorkbench.action.confirm'), { type: 'warning' });
  } catch {
    return;
  }
  try { await session.logout(); } catch { /* 本地退出仍必须完成 */ } finally {
    workbench.clearData();
    await router.replace(STORE_LOGIN_PATH);
  }
}

async function confirmSwitch(): Promise<void> {
  try {
    await ElMessageBox.confirm(t('storeWorkbench.auth.selectTitle'), t('storeWorkbench.action.switchStore'), { type: 'warning' });
  } catch {
    return;
  }
  let destination: 'SELECT_STORE' | 'LOGIN' = 'LOGIN';
  try { destination = await session.switchStore(); } catch { destination = 'LOGIN'; } finally {
    workbench.clearData();
    await router.replace(destination === 'SELECT_STORE' ? STORE_SELECT_PATH : STORE_LOGIN_PATH);
    ElMessage.info(t('storeWorkbench.auth.switched'));
  }
}
</script>

<style lang="scss" scoped>
.store-header { background: #fff; border-bottom: 1px solid var(--store-border); }
.store-header__inner { width: min(1180px, 100%); margin: 0 auto; padding: 12px 16px; display: flex; align-items: center; gap: 16px; flex-wrap: wrap; }
.store-header__brand { color: var(--store-brand); font-size: 20px; font-weight: 800; text-decoration: none; display: inline-flex; align-items: center; }
.store-header__nav { display: flex; gap: 4px; flex-wrap: wrap; }
.store-header__nav a { display: inline-flex; align-items: center; padding: 0 12px; color: var(--store-text); text-decoration: none; border-radius: 8px; }
.store-header__nav a.router-link-active { color: var(--store-brand); background: #eff4ff; }
.store-header__session { display: flex; align-items: center; justify-content: flex-end; gap: 8px; flex: 1 1 360px; flex-wrap: wrap; min-width: 0; }
.store-header__employee { color: var(--store-muted); }
@media (hover: hover) and (pointer: fine) { .store-header__nav a:hover { color: var(--store-brand); } }
@media (max-width: 480px) {
  .store-header__inner { padding: 10px 12px; gap: 8px; }
  .store-header__nav { width: 100%; display: grid; grid-template-columns: repeat(2, minmax(0, 1fr)); }
  .store-header__nav a { justify-content: center; }
  .store-header__session { flex-basis: 100%; justify-content: flex-start; }
  .store-header__session .el-button { flex: 1 1 120px; margin: 0; }
}
.store-header__brand, .store-header__nav a { min-height: var(--store-touch-min-height); }
</style>
