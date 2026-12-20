<template>
  <div v-loading="loading" class="store-order-grid">
    <article v-for="order in orders" :key="order.orderNo" class="store-order-card">
      <div class="store-order-card__top">
        <strong>{{ order.orderNo }}</strong>
        <el-tag>{{ codeLabel('status', order.status) }}</el-tag>
      </div>
      <dl>
        <dt>{{ t('storeWorkbench.order.goods') }}</dt><dd>{{ order.vin }}</dd>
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

defineProps<{ orders: StoreOrderSummary[]; loading: boolean }>();
const emit = defineEmits<{ view: [orderNo: string] }>();
const { t } = useI18n();
const { codeLabel } = useStoreLabels();
</script>
