<template>
  <div v-loading="loading" class="store-order-grid">
    <article v-for="order in orders" :key="order.orderNo" class="store-order-card">
      <div class="store-order-card__top">
        <strong>{{ order.orderNo }}</strong>
        <el-tag>{{ codeLabel('status', order.status) }}</el-tag>
      </div>
      <dl>
        <dt>{{ t('storeWorkbench.order.goods') }}</dt>
        <dd>{{ goodsLabel(order) }}<span v-if="order.goodsQuantity"> × {{ order.goodsQuantity }}</span></dd>
        <dt v-if="order.payType">{{ t('storeWorkbench.order.payType') }}</dt>
        <dd v-if="order.payType">{{ codeLabel('payType', order.payType) }}</dd>
        <dt v-if="order.processNo">{{ t('storeWorkbench.order.processNo') }}</dt>
        <dd v-if="order.processNo">{{ order.processNo }}</dd>
        <dt>{{ t('storeWorkbench.order.customer') }}</dt><dd>{{ order.customerName }}</dd>
        <dt>{{ t('storeWorkbench.order.phone') }}</dt><dd>{{ order.customerPhone }}</dd>
        <dt>{{ t('storeWorkbench.order.createdAt') }}</dt><dd>{{ order.createTime }}</dd>
      </dl>
      <el-button class="store-tap" type="primary" plain @click="emit('view', order.orderNo)">{{ t('storeWorkbench.action.view') }}</el-button>
    </article>
    <el-empty v-if="!loading && !orders.length" :description="t('storeWorkbench.order.empty')" class="store-full" />
  </div>
</template>

<script setup lang="ts">
import { useI18n } from 'vue-i18n';
import type { StoreOrderSummary } from '@/store/api/types';
import { useStoreLabels } from '@/store/composables/useStoreLabels';
import { localizedGoodsName, orderSource } from '@/store/utils/order';

defineProps<{ orders: StoreOrderSummary[]; loading: boolean }>();
const emit = defineEmits<{ view: [orderNo: string] }>();
const { t, locale } = useI18n();
const { codeLabel } = useStoreLabels();

function goodsLabel(order: StoreOrderSummary): string {
  const name = localizedGoodsName(order, locale.value);
  if (name) return name;
  return orderSource(order) === 'LEGACY_INSTALLMENT' && order.vin ? order.vin : '-';
}
</script>
