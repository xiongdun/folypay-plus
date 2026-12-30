<template>
  <div class="store-app store-auth">
    <section class="store-card store-auth__card">
      <div class="store-auth__top">
        <span class="store-auth__brand">{{ t('storeWorkbench.brand') }}</span>
        <StoreLanguageSwitch />
      </div>
      <h1>{{ t('storeWorkbench.auth.title') }}</h1>
      <p v-if="route.query.reason === 'expired' || route.query.reason === 'revoked'" class="store-danger" role="alert">
        {{ route.query.reason === 'revoked' ? t('storeWorkbench.auth.revoked') : t('storeWorkbench.auth.expired') }}
      </p>
      <p v-if="localError" class="store-danger" role="alert">{{ localError }}</p>
      <el-form ref="formRef" :model="form" :rules="rules" label-position="top" @submit.prevent="submit">
        <el-form-item :label="t('storeWorkbench.auth.username')" prop="username">
          <el-input v-model="form.username" size="large" autocomplete="username" />
        </el-form-item>
        <el-form-item :label="t('storeWorkbench.auth.password')" prop="password">
          <el-input v-model="form.password" size="large" type="password" show-password autocomplete="current-password" @keyup.enter="submit" />
        </el-form-item>
        <el-button type="primary" size="large" class="store-full store-tap" native-type="submit" :loading="session.busy">{{ t('storeWorkbench.action.login') }}</el-button>
      </el-form>
    </section>

    <el-dialog v-model="storeDialog" :title="t('storeWorkbench.auth.selectTitle')" width="min(520px, 94vw)" :close-on-click-modal="false" @closed="onDialogClosed">
      <p class="store-muted">{{ t('storeWorkbench.auth.selectHint') }}</p>
      <el-radio-group v-model="selectedStoreId" class="store-options">
        <el-radio v-for="store in availableStores" :key="store.storeId" :value="String(store.storeId)" class="store-option store-tap" border>
          <span class="store-option__name">{{ store.storeName }}</span>
          <span v-if="store.address" class="store-option__address">{{ store.address }}</span>
        </el-radio>
      </el-radio-group>
      <p v-if="!availableStores.length" class="store-danger">{{ t('storeWorkbench.auth.noStores') }}</p>
      <template #footer>
        <el-button class="store-tap" plain :disabled="session.busy" @click="backToLogin">{{ t('storeWorkbench.action.back') }}</el-button>
        <el-button type="primary" class="store-tap" :disabled="!selectedStoreId" :loading="session.busy" @click="chooseStore">{{ t('storeWorkbench.action.choose') }}</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { useI18n } from 'vue-i18n';
import { ElMessage } from 'element-plus/es';
import StoreLanguageSwitch from '@/store/components/StoreLanguageSwitch.vue';
import { STORE_BASE_PATH } from '@/store/constants';
import { applyStoreLanguage } from '@/store/locale';
import { useStoreSession } from '@/store/stores/session';
import { safeStoreRedirect } from '@/store/utils/routing';
import { getLastStoreId } from '@/store/utils/storage';
import '@/store/styles/theme.scss';

const { t } = useI18n();
const route = useRoute();
const router = useRouter();
const session = useStoreSession();
const formRef = ref<ElFormInstance>();
const localError = ref('');
const storeDialog = ref(false);
const selectedStoreId = ref('');
const form = reactive({ username: '', password: '' });
const rules = computed(() => ({
  username: [{ required: true, message: t('storeWorkbench.auth.username'), trigger: 'blur' }],
  password: [{ required: true, message: t('storeWorkbench.auth.password'), trigger: 'blur' }]
}));
const availableStores = computed(() => session.loginContext?.stores.filter(store => store.status !== 'DISABLED') || []);

function openStoreDialog(): void {
  const context = session.loginContext;
  const stores = availableStores.value;
  const lastStoreId = context ? getLastStoreId(context.employee.employeeId) : '';
  selectedStoreId.value = stores.some(store => String(store.storeId) === lastStoreId)
    ? lastStoreId
    : stores.length === 1 ? String(stores[0].storeId) : '';
  storeDialog.value = true;
}

async function chooseStore(): Promise<void> {
  if (!selectedStoreId.value || session.busy) return;
  try {
    if (await session.chooseStore(selectedStoreId.value)) {
      storeDialog.value = false;
      ElMessage.success(t('storeWorkbench.auth.loginSuccess'));
      await router.replace(safeStoreRedirect(route.query.redirect));
    } else if (!session.loginContext) {
      storeDialog.value = false;
      openStoreDialogFallback();
    }
  } catch {
    // 选择失败时保留其他有效门店供重新选择。
  }
}

function openStoreDialogFallback(): void {
  storeDialog.value = false;
  localError.value = t('storeWorkbench.auth.contextExpired');
}

function backToLogin(): void {
  session.clear();
  storeDialog.value = false;
}

function onDialogClosed(): void {
  if (!session.authenticated && !storeDialog.value) form.password = '';
}

async function submit(): Promise<void> {
  if (!formRef.value || session.busy) return;
  if (!(await formRef.value.validate().catch(() => false))) return;
  localError.value = '';
  try {
    const result = await session.login(form.username, form.password);
    form.password = '';
    if (result === 'AUTHENTICATED') {
      ElMessage.success(t('storeWorkbench.auth.loginSuccess'));
      await router.replace(safeStoreRedirect(route.query.redirect));
    } else {
      openStoreDialog();
    }
  } catch (error) {
    // 请求层提供脱敏错误；此处不记录凭证，统一展示账号或密码不正确。
    if (error instanceof Error && error.message === 'STORE_UNAVAILABLE') {
      localError.value = t('storeWorkbench.auth.noStores');
    } else {
      localError.value = t('storeWorkbench.auth.badCredentials');
    }
  }
}

onMounted(applyStoreLanguage);
</script>

<style scoped>
.store-options { display: grid; gap: 10px; width: 100%; margin: 16px 0; }
.store-option { width: 100%; height: auto; min-height: 44px; margin: 0 !important; padding: 10px; white-space: normal; align-items: flex-start; }
.store-option :deep(.el-radio__label) { display: grid; gap: 2px; white-space: normal; }
.store-option__name { font-weight: 600; }
.store-option__address { color: var(--store-muted); font-size: 13px; line-height: 1.4; overflow-wrap: anywhere; }
</style>
