<template>
  <div class="shop-page account">
    <div class="shop-container">
      <!-- 未登录 -->
      <section v-if="!isLoggedIn" class="account__block shop-card account__guest">
        <p>{{ t('shop.account.guest') }}</p>
        <el-button class="shop-btn-buy shop-tap" type="primary" @click="goLogin">{{ t('shop.account.loginNow') }}</el-button>
      </section>

      <template v-else>
        <!-- 手机号绑定：门店代客订单认领的手机号依据 -->
        <section class="account__block account__block--row shop-card">
          <span class="account__phone">
            <span>{{ t('shop.account.phone') }}</span>
            <small>{{ phoneBinding.bound ? phoneBinding.maskedPhone : t('shop.account.phoneUnbound') }}</small>
          </span>
          <el-button class="shop-tap" size="small" plain @click="openPhoneDialog">
            {{ phoneBinding.bound ? t('shop.account.changePhone') : t('shop.account.bindPhone') }}
          </el-button>
        </section>

        <!-- 常用门店 -->
        <section class="account__block shop-card">
          <h2 class="account__heading">{{ t('shop.account.defaultStore') }}</h2>
          <el-select
            v-model="defaultStoreId"
            class="account__store"
            filterable
            clearable
            popper-class="shop-select-popper"
            :placeholder="t('shop.account.notSet')"
            :loading="saving"
            @change="handleSaveStore"
          >
            <el-option v-for="store in stores" :key="store.storeId" :label="store.name" :value="store.storeId" />
          </el-select>
        </section>

        <!-- 我的订单 -->
        <section class="account__block shop-card account__link shop-tap" @click="goOrders">
          <el-icon><Tickets /></el-icon>
          <span>{{ t('shop.account.myOrders') }}</span>
          <el-icon class="account__arrow"><ArrowRight /></el-icon>
        </section>

        <!-- 我的分期:仅展示当前客户的服务端旅程 -->
        <section class="account__block shop-card account__link shop-tap" @click="goInstallments">
          <el-icon><CreditCard /></el-icon>
          <span>{{ t('shop.installment.listTitle') }}</span>
          <el-icon class="account__arrow"><ArrowRight /></el-icon>
        </section>

        <!-- 界面语言:登录后随账号保存 -->
        <section class="account__block account__block--row shop-card">
          <span>{{ t('shop.account.language') }}</span>
          <ShopLanguageSwitch />
        </section>

        <el-button class="account__logout shop-tap" plain type="danger" @click="handleLogout">{{ t('shop.auth.logout') }}</el-button>
      </template>
    </div>

    <el-dialog
      v-model="phoneDialogVisible"
      :title="phoneBinding.bound ? t('shop.account.changePhone') : t('shop.account.bindPhone')"
      width="min(420px, 92vw)"
      append-to-body
      destroy-on-close
    >
      <el-form ref="phoneFormRef" :model="phoneForm" :rules="phoneRules" label-position="top" @submit.prevent>
        <el-form-item :label="t('shop.auth.phoneNumber')" prop="phoneNumber">
          <el-input v-model="phoneForm.phoneNumber" size="large" placeholder="+52" autocomplete="tel" />
        </el-form-item>
        <el-form-item :label="t('shop.auth.smsCode')" prop="smsCode">
          <div class="account__sms">
            <el-input v-model="phoneForm.smsCode" size="large" autocomplete="one-time-code" />
            <el-button class="shop-tap" plain :loading="smsSending" :disabled="countdown > 0" @click="handleSendPhoneCode">
              {{ countdown > 0 ? `${countdown}s` : t('shop.auth.sendCode') }}
            </el-button>
          </div>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button class="shop-tap" @click="phoneDialogVisible = false">{{ t('shop.common.cancel') }}</el-button>
        <el-button class="shop-tap" type="primary" :loading="phoneSaving" @click="submitPhone">
          {{ t('shop.account.savePhone') }}
        </el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { useI18n } from 'vue-i18n';
import { ArrowRight, CreditCard, Tickets } from '@element-plus/icons-vue';
import { ElMessage } from 'element-plus/es';
import ShopLanguageSwitch from '@/shop/components/ShopLanguageSwitch.vue';
import { bindMyPhone, getMyPhoneBinding, getStores, saveMyPreference, sendSmsCode, shopLogout } from '@/shop/api';
import type { AppStore } from '@/shop/api/types';
import { useShopStore } from '@/shop/store/shop';
import { getShopToken, removeShopToken } from '@/shop/utils/auth';
import { isValidShopPhone, SHOP_PHONE_PATTERN } from '@/shop/utils/phone';
import { SHOP_BASE_PATH } from '@/shop/constants';
import { SHOP_LOGIN_PATH } from '@/shop/router';

/**
 * 个人中心:手机号绑定、常用门店、我的订单、界面语言、退出登录。
 * 常用门店与语言在登录后保存到账号,换设备登录仍生效。
 */
const { t } = useI18n();
const router = useRouter();
const shop = useShopStore();

const stores = ref<AppStore[]>([]);
const saving = ref(false);
const phoneBinding = ref({ bound: false, maskedPhone: '' });
const phoneDialogVisible = ref(false);
const phoneFormRef = ref<ElFormInstance>();
const phoneSaving = ref(false);
const smsSending = ref(false);
const countdown = ref(0);
let countdownTimer: ReturnType<typeof setInterval> | undefined;
const phoneForm = reactive({ phoneNumber: '', smsCode: '' });
const phoneRules = computed(() => ({
  phoneNumber: [
    { required: true, message: t('shop.auth.phoneNumber'), trigger: 'blur' },
    { pattern: SHOP_PHONE_PATTERN, message: t('shop.auth.phoneInvalid'), trigger: 'blur' }
  ],
  smsCode: [{ required: true, message: t('shop.auth.smsCode'), trigger: 'blur' }]
}));
const defaultStoreId = computed({
  get: () => shop.defaultStoreId ?? undefined,
  set: (value: string | number | undefined) => {
    shop.defaultStoreId = value ?? null;
    if (shop.selectedStore && String(shop.selectedStore.storeId) !== String(value)) {
      shop.setSelectedStore(null);
    }
  }
});
const isLoggedIn = computed(() => !!getShopToken());

const goLogin = () => router.push(SHOP_LOGIN_PATH);
const goOrders = () => router.push({ path: `${SHOP_BASE_PATH}/orders` });
const goInstallments = () => router.push({ name: 'ShopInstallments' });

const loadPhoneBinding = async () => {
  if (!isLoggedIn.value) {
    return;
  }
  try {
    const res = await getMyPhoneBinding();
    phoneBinding.value = {
      bound: !!res.data?.bound,
      maskedPhone: res.data?.maskedPhone || ''
    };
  } catch {
    // 绑定状态读取失败不阻塞个人中心其他功能
  }
};

const openPhoneDialog = () => {
  phoneForm.phoneNumber = '';
  phoneForm.smsCode = '';
  phoneDialogVisible.value = true;
};

const handleSendPhoneCode = async () => {
  if (smsSending.value || countdown.value > 0) {
    return;
  }
  if (!isValidShopPhone(phoneForm.phoneNumber)) {
    ElMessage.warning(t('shop.auth.phoneInvalid'));
    return;
  }
  smsSending.value = true;
  try {
    await sendSmsCode(phoneForm.phoneNumber.trim());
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

const submitPhone = () => {
  if (phoneSaving.value) {
    return;
  }
  phoneFormRef.value?.validate(async (valid: boolean) => {
    if (!valid) {
      return;
    }
    phoneSaving.value = true;
    try {
      await bindMyPhone({
        phoneNumber: phoneForm.phoneNumber.trim(),
        smsCode: phoneForm.smsCode.trim()
      });
      ElMessage.success(t('shop.account.phoneBoundSuccess'));
      phoneDialogVisible.value = false;
      await loadPhoneBinding();
    } catch {
      // 重复号码、验证码错误等由请求封装统一提示，保留弹窗便于修改
    } finally {
      phoneSaving.value = false;
    }
  });
};

const handleSaveStore = async (value: string | number | undefined) => {
  saving.value = true;
  try {
    await saveMyPreference({ defaultStoreId: value ?? null });
  } finally {
    saving.value = false;
  }
};

const handleLogout = async () => {
  try {
    // 通知认证服务注销,再清除本机登录凭证
    await shopLogout();
  } catch {
    // 服务端注销失败时仍清除本机凭证
  }
  removeShopToken();
  shop.defaultStoreId = null;
  shop.setSelectedStore(null);
  ElMessage.success(t('shop.auth.logout'));
  router.replace(SHOP_BASE_PATH);
};

onMounted(async () => {
  void loadPhoneBinding();
  const res = await getStores({ lang: shop.apiLang() });
  stores.value = res.data || [];
});

onUnmounted(() => {
  if (countdownTimer) {
    clearInterval(countdownTimer);
  }
});
</script>

<style lang="scss" scoped>
.account {
  padding-top: 12px;

  &__block {
    padding: 16px;
    margin-bottom: 12px;

    &--row {
      display: flex;
      align-items: center;
      justify-content: space-between;
      gap: 12px;
    }
  }

  &__heading {
    margin: 0 0 10px;
    font-size: 17px;
  }

  &__phone {
    display: grid;
    gap: 2px;

    small {
      color: var(--shop-color-text-sub);
    }
  }

  &__sms {
    display: flex;
    gap: 10px;
    width: 100%;
  }

  &__guest {
    text-align: center;

    p {
      margin: 0 0 12px;
      color: var(--shop-color-text-sub);
    }
  }

  &__store {
    width: 100%;

    :deep(.el-select__wrapper) {
      min-height: var(--shop-touch-min-height);
    }
  }

  &__link {
    display: flex;
    align-items: center;
    gap: 10px;
    font-size: 16px;
    cursor: pointer;

    .account__arrow {
      margin-left: auto;
      color: var(--shop-color-text-sub);
    }
  }

  &__logout {
    width: 100%;
  }
}
</style>
