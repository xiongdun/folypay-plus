<template>
  <div class="shop-app shop-auth">
    <div class="shop-auth__card shop-card">
      <div class="shop-auth__top">
        <router-link :to="SHOP_BASE_PATH" class="shop-auth__brand shop-tap">FolyPay</router-link>
        <ShopLanguageSwitch />
      </div>

      <h1 class="shop-auth__title">{{ t('shop.auth.loginTitle') }}</h1>

      <el-tabs v-model="mode" class="shop-auth__tabs">
        <el-tab-pane :label="t('shop.auth.password')" name="password" />
        <el-tab-pane :label="t('shop.auth.smsCode')" name="sms" />
      </el-tabs>

      <el-form ref="formRef" :model="form" :rules="rules" label-position="top" @submit.prevent>
        <template v-if="mode === 'password'">
          <el-form-item :label="t('shop.auth.account')" prop="username">
            <el-input v-model="form.username" size="large" autocomplete="username" :placeholder="t('shop.auth.accountPlaceholder')" />
          </el-form-item>
          <el-form-item :label="t('shop.auth.password')" prop="password">
            <el-input v-model="form.password" type="password" size="large" show-password autocomplete="current-password" @keyup.enter="handleLogin" />
          </el-form-item>
          <el-form-item v-if="captchaEnabled" :label="t('shop.auth.captcha')" prop="code">
            <div v-loading="captchaLoading" class="shop-auth__captcha">
              <el-input v-model="form.code" size="large" @keyup.enter="handleLogin" />
              <img :src="codeUrl || undefined" class="shop-auth__captcha-img shop-tap" :alt="t('shop.auth.captcha')" @click="loadCaptcha" />
            </div>
          </el-form-item>
        </template>

        <template v-else>
          <el-form-item :label="t('shop.auth.account')" prop="phoneNumber">
            <el-input v-model="form.phoneNumber" size="large" placeholder="+52" />
          </el-form-item>
          <el-form-item :label="t('shop.auth.smsCode')" prop="smsCode">
            <div class="shop-auth__captcha">
              <el-input v-model="form.smsCode" size="large" @keyup.enter="handleLogin" />
              <el-button class="shop-tap" plain :loading="smsSending" :disabled="countdown > 0" @click="handleSendCode">
                {{ countdown > 0 ? `${countdown}s` : t('shop.auth.sendCode') }}
              </el-button>
            </div>
          </el-form-item>
        </template>

        <el-button class="shop-btn-buy shop-auth__submit shop-tap" type="primary" size="large" :loading="loading" :disabled="mode === 'password' && captchaLoading" @click="handleLogin">
          {{ t('shop.auth.login') }}
        </el-button>
      </el-form>

      <div class="shop-auth__links">
        <router-link :to="SHOP_REGISTER_PATH">{{ t('shop.auth.noAccount') }} {{ t('shop.auth.register') }}</router-link>
        <router-link :to="SHOP_BASE_PATH">{{ t('shop.common.back') }}</router-link>
      </div>
    </div>
  </div>
</template>

<script setup lang="ts">
import { useI18n } from 'vue-i18n';
import { ElMessage } from 'element-plus/es';
import ShopLanguageSwitch from '@/shop/components/ShopLanguageSwitch.vue';
import { getMyPreference, getShopCodeImg, sendSmsCode, shopLogin } from '@/shop/api';
import { setShopToken } from '@/shop/utils/auth';
import { useShopStore } from '@/shop/store/shop';
import { applyShopLanguage } from '@/shop/locale';
import { safeShopRedirect } from '@/shop/installment/routing';
import { parsePurchaseEntry } from '@/shop/purchase/entry';
import { SHOP_BASE_PATH } from '@/shop/constants';
import { SHOP_REGISTER_PATH } from '@/shop/router';
import { isValidShopPhone } from '@/shop/utils/phone';
import '@/shop/styles/theme.scss';

/**
 * 商城登录:手机号或账号加密码、短信验证码两种方式。
 * 登录成功后读取账号保存的商城偏好(语言、常用门店),再回到登录前的页面。
 */
const { t } = useI18n();
const route = useRoute();
const router = useRouter();
const shop = useShopStore();

const formRef = ref<ElFormInstance>();
const mode = ref<'password' | 'sms'>('password');
const loading = ref(false);
const captchaEnabled = ref(true);
const captchaLoading = ref(true);
const codeUrl = ref('');
const countdown = ref(0);
const smsSending = ref(false);
let countdownTimer: ReturnType<typeof setInterval> | undefined;
const form = reactive({ username: '', password: '', code: '', uuid: '', phoneNumber: '', smsCode: '' });

const rules = computed(() => ({
  username: [{ required: mode.value === 'password', message: t('shop.auth.account'), trigger: 'blur' }],
  password: [{ required: mode.value === 'password', message: t('shop.auth.password'), trigger: 'blur' }],
  code: [{ required: captchaEnabled.value, message: t('shop.auth.captcha'), trigger: 'blur' }],
  phoneNumber: [
    { required: mode.value === 'sms', message: t('shop.auth.account'), trigger: 'blur' },
    {
      validator: (_rule: any, value: string, callback: (error?: Error) => void) =>
        mode.value !== 'sms' || !value || isValidShopPhone(value)
          ? callback()
          : callback(new Error(t('shop.auth.phoneInvalid'))),
      trigger: 'blur'
    }
  ],
  smsCode: [{ required: mode.value === 'sms', message: t('shop.auth.smsCode'), trigger: 'blur' }]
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

const handleSendCode = async () => {
  if (smsSending.value || countdown.value > 0) {
    return;
  }
  if (!isValidShopPhone(form.phoneNumber)) {
    ElMessage.warning(t('shop.auth.phoneInvalid'));
    return;
  }
  smsSending.value = true;
  try {
    await sendSmsCode(form.phoneNumber.trim());
    ElMessage.success(t('shop.auth.codeSent'));
    countdown.value = 60;
    countdownTimer = setInterval(() => {
      countdown.value -= 1;
      if (countdown.value <= 0 && countdownTimer) {
        clearInterval(countdownTimer);
        countdownTimer = undefined;
      }
    }, 1000);
  } catch {
    // 错误提示由请求封装统一处理
  } finally {
    smsSending.value = false;
  }
};

/** 登录后把账号保存的偏好同步到本机 */
const syncPreference = async () => {
  try {
    const res = await getMyPreference();
    if (res.data?.lang === 'es_MX' || res.data?.lang === 'zh_CN' || res.data?.lang === 'en_US') {
      shop.setLanguage(res.data.lang);
    }
    shop.defaultStoreId = res.data?.defaultStoreId ?? null;
    applyShopLanguage();
  } catch {
    // 偏好读取失败不影响登录
  }
};

const handleLogin = () => {
  if (loading.value || (mode.value === 'password' && captchaLoading.value)) {
    return;
  }
  formRef.value?.validate(async (valid: boolean) => {
    if (!valid) {
      return;
    }
    loading.value = true;
    try {
      const res =
        mode.value === 'password'
          ? await shopLogin({
              grantType: 'password',
              username: form.username.trim(),
              password: form.password,
              code: form.code,
              uuid: form.uuid
            })
          : await shopLogin({ grantType: 'sms', phoneNumber: form.phoneNumber.trim(), smsCode: form.smsCode });
      if (!res.data?.access_token) {
        return;
      }
      setShopToken(res.data.access_token);
      await syncPreference();
      ElMessage.success(t('shop.auth.loginSuccess'));
      const target = safeShopRedirect(route.query.redirect, SHOP_BASE_PATH);
      const entry = parsePurchaseEntry(route.query.entry);
      router.replace(entry ? { path: target, query: { entry } } : target);
    } catch {
      // 错误提示由请求封装统一处理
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
  // 从注册页跳转而来时回显刚注册的手机号到账号栏
  if (typeof route.query.username === 'string') {
    form.username = route.query.username;
  }
  loadCaptcha();
});

onUnmounted(() => {
  if (countdownTimer) {
    clearInterval(countdownTimer);
  }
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

  &__title {
    margin: 12px 0 4px;
    font-size: 24px;
  }

  &__captcha {
    display: flex;
    gap: 10px;
    width: 100%;

    &-img {
      height: var(--shop-touch-min-height);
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
