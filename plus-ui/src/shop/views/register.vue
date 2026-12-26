<template>
  <div class="shop-app shop-auth">
    <div class="shop-auth__card shop-card">
      <div class="shop-auth__top">
        <router-link :to="SHOP_BASE_PATH" class="shop-auth__brand shop-tap">FolyPay</router-link>
        <ShopLanguageSwitch />
      </div>

      <h1 class="shop-auth__title">{{ t('shop.auth.registerTitle') }}</h1>

      <el-form ref="formRef" :model="form" :rules="rules" label-position="top" @submit.prevent>
        <el-form-item :label="t('shop.auth.account')" prop="username">
          <el-input v-model="form.username" size="large" placeholder="+52" />
        </el-form-item>
        <el-form-item :label="t('shop.auth.password')" prop="password">
          <el-input v-model="form.password" type="password" size="large" show-password autocomplete="new-password" />
        </el-form-item>
        <el-form-item :label="t('shop.auth.confirmPassword')" prop="confirmPassword">
          <el-input v-model="form.confirmPassword" type="password" size="large" show-password autocomplete="new-password" @keyup.enter="handleRegister" />
        </el-form-item>
        <el-form-item v-if="captchaEnabled" :label="t('shop.auth.captcha')" prop="code">
          <div v-loading="captchaLoading" class="shop-auth__captcha">
            <el-input v-model="form.code" size="large" @keyup.enter="handleRegister" />
            <img :src="codeUrl || undefined" class="shop-auth__captcha-img shop-tap" :alt="t('shop.auth.captcha')" @click="loadCaptcha" />
          </div>
        </el-form-item>

        <el-button class="shop-btn-buy shop-auth__submit shop-tap" type="primary" size="large" :loading="loading" :disabled="captchaLoading" @click="handleRegister">
          {{ t('shop.auth.register') }}
        </el-button>
      </el-form>

      <div class="shop-auth__links">
        <router-link :to="SHOP_LOGIN_PATH">{{ t('shop.auth.haveAccount') }} {{ t('shop.auth.login') }}</router-link>
        <router-link :to="SHOP_BASE_PATH">{{ t('shop.common.back') }}</router-link>
      </div>
    </div>
  </div>
</template>

<script setup lang="ts">
import { useI18n } from 'vue-i18n';
import { ElMessage } from 'element-plus/es';
import ShopLanguageSwitch from '@/shop/components/ShopLanguageSwitch.vue';
import { getShopCodeImg, shopRegister } from '@/shop/api';
import { applyShopLanguage } from '@/shop/locale';
import { SHOP_BASE_PATH } from '@/shop/constants';
import { SHOP_LOGIN_PATH } from '@/shop/router';
import '@/shop/styles/theme.scss';

/**
 * 商城客户注册:账号(手机号)、密码、确认密码;注册为客户用户类型
 */
const { t } = useI18n();
const router = useRouter();

/** 客户用户类型(不带后台角色) */
const CUSTOMER_USER_TYPE = 'app_user';

const formRef = ref<ElFormInstance>();
const loading = ref(false);
const captchaEnabled = ref(true);
const captchaLoading = ref(true);
const codeUrl = ref('');
const form = reactive({ username: '', password: '', confirmPassword: '', code: '', uuid: '' });

const rules = computed(() => ({
  username: [{ required: true, message: t('shop.auth.account'), trigger: 'blur' }],
  password: [
    { required: true, message: t('shop.auth.password'), trigger: 'blur' },
    { min: 6, max: 20, message: '6-20', trigger: 'blur' }
  ],
  confirmPassword: [
    { required: true, message: t('shop.auth.confirmPassword'), trigger: 'blur' },
    {
      validator: (_rule: any, value: string, callback: (error?: Error) => void) =>
        value === form.password ? callback() : callback(new Error(t('shop.auth.passwordMismatch'))),
      trigger: 'blur'
    }
  ],
  code: [{ required: captchaEnabled.value, message: t('shop.auth.captcha'), trigger: 'blur' }]
}));

const loadCaptcha = async () => {
  captchaLoading.value = true;
  try {
    const res = await getShopCodeImg();
    captchaEnabled.value = res.data.captchaEnabled === undefined ? true : res.data.captchaEnabled;
    if (captchaEnabled.value) {
      codeUrl.value = 'data:image/gif;base64,' + res.data.img;
      form.uuid = res.data.uuid;
    } else {
      codeUrl.value = '';
      form.code = '';
      form.uuid = '';
    }
  } catch {
    captchaEnabled.value = true;
    codeUrl.value = '';
    form.uuid = '';
    ElMessage.error(t('shop.auth.captchaLoadFailed'));
  } finally {
    captchaLoading.value = false;
  }
};

const handleRegister = () => {
  if (loading.value || captchaLoading.value) {
    return;
  }
  formRef.value?.validate(async (valid: boolean) => {
    if (!valid) {
      return;
    }
    loading.value = true;
    try {
      await shopRegister({
        username: form.username.trim(),
        password: form.password,
        userType: CUSTOMER_USER_TYPE,
        code: form.code,
        uuid: form.uuid
      });
      ElMessage.success(t('shop.auth.registerSuccess'));
      router.replace({ path: SHOP_LOGIN_PATH, query: { username: form.username.trim() } });
    } catch {
      if (captchaEnabled.value) {
        loadCaptcha();
      }
    } finally {
      loading.value = false;
    }
  });
};

onMounted(() => {
  applyShopLanguage();
  loadCaptcha();
});
</script>

<style lang="scss" scoped>
.shop-auth {
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 16px;

  &__card {
    width: 100%;
    max-width: 440px;
    padding: 24px 20px;
    border-radius: 16px;
  }

  &__top {
    display: flex;
    align-items: center;
    justify-content: space-between;
  }

  &__brand {
    display: inline-flex;
    align-items: center;
    font-size: 24px;
    font-weight: 800;
    color: var(--shop-color-brand);
    text-decoration: none;
  }

  &__captcha-img {
    height: var(--shop-touch-min-height);
    min-width: var(--shop-touch-min-height);
  }

  &__title {
    margin: 12px 0 4px;
    font-size: 24px;
  }

  &__captcha {
    display: flex;
    gap: 10px;
    width: 100%;

    &-img {
      min-height: var(--shop-touch-min-height);
      cursor: pointer;
      border-radius: 6px;
    }
  }

  &__submit {
    width: 100%;
    font-size: 17px;
  }

  &__links {
    margin-top: 16px;
    display: flex;
    justify-content: space-between;
    gap: 12px;
    flex-wrap: wrap;

    a {
      min-height: var(--shop-touch-min-height);
      display: inline-flex;
      align-items: center;
      color: var(--shop-color-brand);
      text-decoration: none;
    }
  }
}
</style>
