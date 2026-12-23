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
  </div>
</template>

<script setup lang="ts">
import { useI18n } from 'vue-i18n';
import { ElMessage } from 'element-plus/es';
import StoreLanguageSwitch from '@/store/components/StoreLanguageSwitch.vue';
import { STORE_BASE_PATH, STORE_SELECT_PATH } from '@/store/constants';
import { applyStoreLanguage } from '@/store/locale';
import { useStoreSession } from '@/store/stores/session';
import { safeStoreRedirect } from '@/store/utils/routing';
import '@/store/styles/theme.scss';

const { t } = useI18n();
const route = useRoute();
const router = useRouter();
const session = useStoreSession();
const formRef = ref<ElFormInstance>();
const localError = ref('');
const form = reactive({ username: '', password: '' });
const rules = computed(() => ({
  username: [{ required: true, message: t('storeWorkbench.auth.username'), trigger: 'blur' }],
  password: [{ required: true, message: t('storeWorkbench.auth.password'), trigger: 'blur' }]
}));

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
      await router.replace({ path: STORE_SELECT_PATH, query: { redirect: String(route.query.redirect || STORE_BASE_PATH) } });
    }
  } catch (error) {
    // 请求层提供脱敏错误；此处不记录凭证。
    if (error instanceof Error && error.message === 'STORE_UNAVAILABLE') localError.value = t('storeWorkbench.auth.noStores');
  }
}

onMounted(applyStoreLanguage);
</script>
