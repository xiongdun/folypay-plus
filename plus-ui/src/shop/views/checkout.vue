<template>
  <div class="shop-page checkout">
    <div class="shop-container">
      <h1 class="checkout__title">{{ t('shop.checkout.title') }}</h1>

      <template v-if="goods">
        <!-- 商品与数量 -->
        <section class="checkout__block shop-card">
          <div class="checkout__goods">
            <img class="checkout__goods-image" :src="goods.coverUrl" :alt="goods.name" />
            <div class="checkout__goods-info">
              <p class="checkout__goods-name">{{ goods.name }}</p>
              <span class="shop-price">{{ formatPrice(goods.price) }}</span>
            </div>
            <div class="checkout__quantity">
              <span>{{ t('shop.checkout.quantity') }}</span>
              <el-input-number v-model="quantity" :min="1" :max="99" />
            </div>
          </div>
        </section>

        <!-- 自提门店 -->
        <section class="checkout__block shop-card">
          <h2 class="checkout__heading">{{ t('shop.checkout.store') }}</h2>
          <el-select v-model="storeId" class="checkout__store" filterable popper-class="shop-select-popper" :placeholder="t('shop.checkout.store')">
            <el-option v-for="store in pickupStores" :key="store.storeId" :label="store.name" :value="store.storeId" />
          </el-select>
        </section>

        <!-- 联系人 -->
        <section class="checkout__block shop-card">
          <h2 class="checkout__heading">{{ t('shop.checkout.contactName') }}</h2>
          <el-form ref="formRef" :model="form" :rules="rules" label-position="top" @submit.prevent>
            <el-form-item :label="t('shop.checkout.contactName')" prop="contactName">
              <el-input v-model="form.contactName" />
            </el-form-item>
            <el-form-item :label="t('shop.checkout.contactPhone')" prop="contactPhone">
              <el-input v-model="form.contactPhone" placeholder="+52" />
            </el-form-item>
            <el-form-item :label="t('shop.checkout.remark')" prop="userRemark">
              <el-input v-model="form.userRemark" type="textarea" :rows="2" />
            </el-form-item>
          </el-form>
        </section>

        <!-- 发票信息(可选) -->
        <section class="checkout__block shop-card">
          <el-checkbox v-model="needInvoice" class="shop-tap">{{ t('shop.checkout.invoice') }}</el-checkbox>
          <el-form v-if="needInvoice" ref="invoiceFormRef" :model="form" :rules="invoiceRules" label-position="top" @submit.prevent>
            <el-form-item :label="t('shop.checkout.invoiceRfc')" prop="invoiceRfc">
              <el-input v-model="form.invoiceRfc" />
            </el-form-item>
            <el-form-item :label="t('shop.checkout.invoiceName')" prop="invoiceName">
              <el-input v-model="form.invoiceName" />
            </el-form-item>
            <el-form-item :label="t('shop.checkout.invoiceTaxRegime')" prop="invoiceTaxRegime">
              <el-input v-model="form.invoiceTaxRegime" />
            </el-form-item>
            <el-form-item :label="t('shop.checkout.invoicePostalCode')" prop="invoicePostalCode">
              <el-input v-model="form.invoicePostalCode" maxlength="5" />
            </el-form-item>
          </el-form>
        </section>

        <!-- 金额:税前金额、增值税额、应付总金额 -->
        <section class="checkout__block checkout__amounts shop-card">
          <div class="checkout__amount-row">
            <span>{{ t('shop.checkout.subtotal') }}</span>
            <span>{{ formatPrice(subtotalAmount) }}</span>
          </div>
          <div class="checkout__amount-row">
            <span>{{ t('shop.checkout.iva', { rate: selectedStore?.ivaRate }) }}</span>
            <span>{{ formatPrice(ivaAmount) }}</span>
          </div>
          <div class="checkout__amount-row checkout__amount-row--total">
            <span>{{ t('shop.checkout.total') }}</span>
            <span class="shop-price">{{ formatPrice(totalAmount) }}</span>
          </div>
        </section>

        <el-button class="shop-btn-buy checkout__submit shop-tap" type="primary" size="large" :loading="submitting" @click="handleSubmit">
          {{ t('shop.checkout.submitOrder') }}
        </el-button>
      </template>
    </div>
  </div>
</template>

<script setup lang="ts">
import { useI18n } from 'vue-i18n';
import { ElMessage } from 'element-plus/es';
import { createOrder, getGoods, getStores } from '@/shop/api';
import type { AppGoods, AppStore } from '@/shop/api/types';
import { useShopStore } from '@/shop/store/shop';
import { formatPrice } from '@/shop/utils/format';
import { SHOP_BASE_PATH } from '@/shop/constants';

/**
 * 下单确认页:选择自提门店、填写数量、联系人和可选的发票信息;
 * 页面显示税前金额、增值税额和应付总金额,提交后生成到店付款的订单。
 */
const { t } = useI18n();
const route = useRoute();
const router = useRouter();
const shop = useShopStore();

const goods = ref<AppGoods | null>(null);
const pickupStores = ref<AppStore[]>([]);
const quantity = ref(1);
const storeId = ref<string | number>();
const needInvoice = ref(false);
const submitting = ref(false);
const formRef = ref<ElFormInstance>();
const invoiceFormRef = ref<ElFormInstance>();
const form = reactive({
  contactName: '',
  contactPhone: '',
  userRemark: '',
  invoiceRfc: '',
  invoiceName: '',
  invoiceTaxRegime: '',
  invoicePostalCode: ''
});

const selectedStore = computed(() => pickupStores.value.find(item => String(item.storeId) === String(storeId.value)));
// 商品价格为含税价,总金额等于单价乘以数量;按门店增值税率拆分税前金额与税额
const totalAmount = computed(() => Number(((goods.value?.price || 0) * quantity.value).toFixed(2)));
const subtotalAmount = computed(() => {
  const rate = Number(selectedStore.value?.ivaRate ?? 16) / 100;
  return Number((totalAmount.value / (1 + rate)).toFixed(2));
});
const ivaAmount = computed(() => Number((totalAmount.value - subtotalAmount.value).toFixed(2)));

const rules = computed(() => ({
  contactName: [{ required: true, message: t('shop.checkout.contactName'), trigger: 'blur' }],
  contactPhone: [{ required: true, message: t('shop.checkout.contactPhone'), trigger: 'blur' }]
}));

const invoiceRules = computed(() => ({
  invoiceRfc: [{ required: true, message: t('shop.checkout.invoiceRfc'), trigger: 'blur' }],
  invoiceName: [{ required: true, message: t('shop.checkout.invoiceName'), trigger: 'blur' }],
  invoiceTaxRegime: [{ required: true, message: t('shop.checkout.invoiceTaxRegime'), trigger: 'blur' }],
  invoicePostalCode: [{ required: true, message: t('shop.checkout.invoicePostalCode'), trigger: 'blur' }]
}));

const handleSubmit = () => {
  const submit = async () => {
    submitting.value = true;
    try {
      const data: Parameters<typeof createOrder>[0] = {
        storeId: storeId.value!,
        contactName: form.contactName.trim(),
        contactPhone: form.contactPhone.trim(),
        userRemark: form.userRemark.trim(),
        items: [{ goodsId: goods.value!.goodsId, quantity: quantity.value }]
      };
      if (needInvoice.value) {
        data.invoiceRequired = '1';
        data.invoiceRfc = form.invoiceRfc.trim();
        data.invoiceName = form.invoiceName.trim();
        data.invoiceTaxRegime = form.invoiceTaxRegime.trim();
        data.invoicePostalCode = form.invoicePostalCode.trim();
      }
      await createOrder(data);
      ElMessage.success(t('shop.order.payAtStore'));
      router.replace({ path: `${SHOP_BASE_PATH}/orders` });
    } catch {
      // 错误提示由请求封装统一处理
    } finally {
      submitting.value = false;
    }
  };

  formRef.value?.validate(async (valid: boolean) => {
    if (!valid) {
      return;
    }
    if (!storeId.value) {
      ElMessage.warning(t('shop.checkout.store'));
      return;
    }
    if (needInvoice.value) {
      const invoiceValid = await invoiceFormRef.value?.validate().catch(() => false);
      if (!invoiceValid) {
        ElMessage.warning(t('shop.checkout.invoiceIncomplete'));
        return;
      }
    }
    await submit();
  });
};

onMounted(async () => {
  const goodsRes = await getGoods(route.params.goodsId as string, shop.apiLang());
  goods.value = goodsRes.data;
  // 只列出启用且支持自提的门店
  const storesRes = await getStores({ lang: shop.apiLang() });
  pickupStores.value = (storesRes.data || []).filter(item => item.supportPickup !== '0');
  // 默认选中最近门店或常用门店
  const preferred = shop.nearestStore?.storeId ?? shop.defaultStoreId;
  storeId.value = pickupStores.value.some(item => String(item.storeId) === String(preferred))
    ? preferred
    : pickupStores.value[0]?.storeId;
});
</script>

<style lang="scss" scoped>
.checkout {
  padding-top: 12px;

  &__title {
    margin: 0 0 12px;
    font-size: 22px;
  }

  &__block {
    padding: 16px;
    margin-bottom: 12px;
  }

  &__heading {
    margin: 0 0 10px;
    font-size: 17px;
  }

  &__goods {
    display: flex;
    gap: 12px;
    align-items: center;

    &-image {
      width: 84px;
      height: 84px;
      border-radius: 10px;
      object-fit: cover;
    }

    &-info {
      flex: 1;
      min-width: 0;
    }

    &-name {
      margin: 0 0 6px;
      font-weight: 600;
    }
  }

  &__quantity {
    display: flex;
    align-items: center;
    gap: 8px;
    font-size: 14px;
    color: var(--shop-color-text-sub);

    :deep(.el-input-number) {
      min-height: var(--shop-touch-min-height);
    }

    :deep(.el-input-number__decrease),
    :deep(.el-input-number__increase) {
      width: var(--shop-touch-min-height);
    }
  }

  &__store {
    width: 100%;

    :deep(.el-select__wrapper) {
      min-height: var(--shop-touch-min-height);
    }
  }

  &__amounts {
    display: grid;
    gap: 8px;
  }

  &__amount-row {
    display: flex;
    justify-content: space-between;
    color: var(--shop-color-text-sub);

    &--total {
      padding-top: 8px;
      border-top: 1px solid var(--shop-color-border);
      color: var(--shop-color-text);
      font-size: 18px;
    }
  }

  &__submit {
    width: 100%;
    font-size: 17px;
  }

  @media (max-width: 480px) {
    &__goods {
      flex-wrap: wrap;
    }

    &__quantity {
      width: 100%;
      justify-content: flex-end;
    }
  }
}
</style>
