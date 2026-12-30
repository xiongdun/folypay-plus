<template>
  <div class="store-app store-auth">
    <section class="store-card store-auth__card">
      <div class="store-auth__top">
        <span class="store-auth__brand">{{ t('storeWorkbench.brand') }}</span>
        <StoreLanguageSwitch />
      </div>
      <h1>{{ t('storeWorkbench.auth.selectTitle') }}</h1>
      <p class="store-muted">{{ t('storeWorkbench.auth.selectHint') }}</p>
      <p v-if="session.employee || session.loginContext">{{ session.employee?.employeeName || session.loginContext?.employee.employeeName }}</p>
      <el-radio-group v-model="selectedStoreId" class="store-options">
        <el-radio v-for="store in availableStores" :key="store.storeId" :value="String(store.storeId)" class="store-option store-tap" border>
          <span class="store-option__name">{{ store.storeName }}</span>
          <span v-if="store.address" class="store-option__address">{{ store.address }}</span>
        </el-radio>
      </el-radio-group>
      <p v-if="!availableStores.length" class="store-danger">{{ t('storeWorkbench.auth.noStores') }}</p>
      <div class="store-actions">
        <el-button type="primary" class="store-tap" :disabled="!selectedStoreId" :loading="session.busy" @click="submit">{{ t('storeWorkbench.action.choose') }}</el-button>
        <el-button class="store-tap" plain @click="backToLogin">{{ t('storeWorkbench.action.back') }}</el-button>
      </div>
    </section>
  </div>
</template>

<script setup lang="ts">
import { useI18n } from 'vue-i18n';
import StoreLanguageSwitch from '@/store/components/StoreLanguageSwitch.vue';
import { STORE_BASE_PATH, STORE_LOGIN_PATH } from '@/store/constants';
import { applyStoreLanguage } from '@/store/locale';
import { useStoreSession } from '@/store/stores/session';
import { safeStoreRedirect } from '@/store/utils/routing';
import { getLastStoreId } from '@/store/utils/storage';
import '@/store/styles/theme.scss';

const { t } = useI18n();
const route = useRoute();
const router = useRouter();
const session = useStoreSession();
const selectedStoreId = ref('');
const availableStores = computed(() => session.loginContext?.stores.filter(store => store.status !== 'DISABLED') || []);

function preselect(): void {
  const context = session.loginContext;
  const stores = availableStores.value;
  if (!stores.length) {
    selectedStoreId.value = '';
    return;
  }
  const lastStoreId = context ? getLastStoreId(context.employee.employeeId) : '';
  selectedStoreId.value = stores.some(store => String(store.storeId) === lastStoreId)
    ? lastStoreId
    : stores.length === 1 ? String(stores[0].storeId) : '';
}

async function submit(): Promise<void> {
  if (!selectedStoreId.value || session.busy) return;
  try {
    if (await session.chooseStore(selectedStoreId.value)) {
      await router.replace(safeStoreRedirect(route.query.redirect));
    } else if (!session.loginContext) {
      await router.replace({ path: STORE_LOGIN_PATH, query: { reason: 'expired' } });
    }
  } catch {
    // 选择失败时保留其他有效门店供重新选择。
  }
}

async function backToLogin(): Promise<void> {
  session.clear();
  await router.replace(STORE_LOGIN_PATH);
}

onMounted(() => { applyStoreLanguage(); preselect(); });
</script>

<style scoped>
.store-options { display: grid; gap: 10px; width: 100%; margin: 16px 0; }
.store-option { width: 100%; height: auto; min-height: 44px; margin: 0 !important; padding: 10px; white-space: normal; align-items: flex-start; }
.store-option :deep(.el-radio__label) { display: grid; gap: 2px; white-space: normal; }
.store-option__name { font-weight: 600; }
.store-option__address { color: var(--store-muted); font-size: 13px; line-height: 1.4; overflow-wrap: anywhere; }
</style>
