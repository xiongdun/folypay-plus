<template>
  <div class="purchase-workbench">
    <h1>{{ t('storeWorkbench.purchase.title') }}</h1>
    <el-alert type="info" :closable="false" :title="t('storeWorkbench.purchase.intro')" />
    <el-tag class="purchase-workbench__status" role="status" aria-live="polite" :type="statusTagType">{{ statusLabel }}</el-tag>
    <el-button v-if="processNo" class="store-tap" plain :loading="busy" @click="refreshStatus">{{ t('storeWorkbench.purchase.refreshStatus') }}</el-button>

    <section class="shop-card">
      <h2>{{ t('storeWorkbench.purchase.verifySection') }}</h2>
      <el-form label-width="auto">
        <el-form-item :label="t('storeWorkbench.purchase.processNo')"><el-input v-model="processNo" /></el-form-item>
        <el-form-item :label="t('storeWorkbench.purchase.passCode')"><el-input v-model="passCode" /></el-form-item>
        <el-button type="primary" class="store-tap" :loading="busy" @click="verify">{{ t('storeWorkbench.purchase.verify') }}</el-button>
      </el-form>
    </section>

    <section v-if="verified" class="shop-card">
      <h2>{{ t('storeWorkbench.purchase.createSection') }}</h2>
      <el-form label-width="auto">
        <el-form-item :label="t('storeWorkbench.order.goodsId')">
          <el-select v-model="order.goodsId" filterable :placeholder="goodsOptions.length ? '请选择在售商品' : '暂无可售商品'" class="w-full">
            <el-option v-for="item in goodsOptions" :key="item.goodsId" :value="item.goodsId"
                       :label="`${item.nameZh || item.nameEs || item.brand || item.goodsCode || item.goodsId} · ${item.price ?? '-'} MXN · 库存 ${item.stockQuantity ?? 0}`" />
          </el-select>
        </el-form-item>
        <el-form-item :label="t('storeWorkbench.order.quantity')"><el-input-number v-model="order.quantity" :min="1" /></el-form-item>
        <el-form-item :label="t('storeWorkbench.purchase.payType')">
          <el-select v-model="order.payType"><el-option :label="t('storeWorkbench.purchase.fullPayment')" value="FULL" /><el-option :label="t('storeWorkbench.purchase.installment')" value="INSTALLMENT" /></el-select>
        </el-form-item>
        <template v-if="order.payType === 'INSTALLMENT'">
          <el-form-item :label="t('storeWorkbench.order.downPayment')"><el-input v-model="order.downPayment" /></el-form-item>
          <el-form-item :label="t('storeWorkbench.order.installmentTerm')"><el-input-number v-model="order.installmentTerm" :min="1" /></el-form-item>
          <el-form-item :label="t('storeWorkbench.order.documentType')"><el-input v-model="order.documentType" /></el-form-item>
          <el-form-item :label="t('storeWorkbench.order.documentNumber')"><el-input v-model="order.documentNumber" /></el-form-item>
        </template>
        <el-form-item :label="t('storeWorkbench.purchase.contactName')"><el-input v-model="order.contactName" /></el-form-item>
        <el-form-item :label="t('storeWorkbench.purchase.contactPhone')"><el-input v-model="order.contactPhone" /></el-form-item>
        <el-button type="primary" class="store-tap" :loading="busy" :disabled="Boolean(orderNo)" @click="submitOrder">{{ t('storeWorkbench.action.submitOrder') }}</el-button>
      </el-form>
      <el-alert v-if="orderNo" type="success" :title="t('storeWorkbench.purchase.orderCreated', { orderNo })" :closable="false" />
    </section>

    <section v-if="orderNo" class="shop-card">
      <h2>{{ t('storeWorkbench.purchase.collectSection') }}</h2>
      <el-form label-width="auto">
        <el-form-item :label="t('storeWorkbench.purchase.amountReceived')"><el-input v-model="collection.amount" /></el-form-item>
        <el-form-item :label="t('storeWorkbench.purchase.currency')"><el-input v-model="collection.currency" /></el-form-item>
        <el-form-item :label="t('storeWorkbench.purchase.paymentChannel')"><el-select v-model="collection.channel"><el-option :label="t('storeWorkbench.purchase.channel.CASH')" value="CASH" /><el-option :label="t('storeWorkbench.purchase.channel.EXTERNAL_POS')" value="EXTERNAL_POS" /></el-select></el-form-item>
        <el-form-item :label="t('storeWorkbench.purchase.evidenceRef')"><el-input v-model="collection.evidenceRef" /></el-form-item>
        <el-button class="store-tap" :loading="busy" @click="registerCollection">{{ t('storeWorkbench.purchase.registerCollection') }}</el-button>
      </el-form>
    </section>

    <section v-if="orderNo" class="shop-card">
      <h2>{{ t('storeWorkbench.purchase.refundSection') }}</h2>
      <el-form label-width="auto">
        <el-form-item :label="t('storeWorkbench.purchase.originalCollectionId')"><el-input v-model="onlineRefund.collectionId" /></el-form-item>
        <el-form-item :label="t('storeWorkbench.purchase.refundAmount')"><el-input v-model="onlineRefund.amount" /></el-form-item>
        <el-form-item :label="t('storeWorkbench.purchase.currency')"><el-input v-model="onlineRefund.currency" /></el-form-item>
        <el-form-item :label="t('storeWorkbench.purchase.refundChannel')"><el-input v-model="onlineRefund.channel" /></el-form-item>
        <el-form-item :label="t('storeWorkbench.purchase.refundEvidenceRef')"><el-input v-model="onlineRefund.evidenceRef" /></el-form-item>
        <el-button class="store-tap" :loading="busy" @click="registerOnlineRefund">{{ t('storeWorkbench.purchase.registerRefund') }}</el-button>
      </el-form>
    </section>

    <section v-if="orderNo" class="shop-card">
      <h2>{{ t('storeWorkbench.purchase.deliverySection') }}</h2>
      <el-form label-width="auto">
        <el-form-item :label="t('storeWorkbench.purchase.pickupCode')"><el-input v-model="delivery.pickupCode" /></el-form-item>
        <el-form-item :label="t('storeWorkbench.purchase.recipientName')"><el-input v-model="delivery.recipientName" /></el-form-item>
        <el-form-item :label="t('storeWorkbench.purchase.serialNumbers')"><el-input v-model="delivery.identifiers" :placeholder="t('storeWorkbench.purchase.serialNumbersPlaceholder')" /></el-form-item>
        <el-form-item :label="t('storeWorkbench.purchase.evidenceRef')"><el-input v-model="delivery.evidence" :placeholder="t('storeWorkbench.purchase.evidenceRefPlaceholder')" /></el-form-item>
        <el-button type="primary" class="store-tap" :loading="busy" @click="registerDelivery">{{ t('storeWorkbench.purchase.registerDelivery') }}</el-button>
      </el-form>
    </section>
    <el-alert v-if="message" :title="message" :closable="false" />
  </div>
</template>

<script setup lang="ts">
import { ElMessage } from 'element-plus';
import { useI18n } from 'vue-i18n';
import { flowRequestId, createFlowOrder, getFlowStatus, listFlowGoods, registerFlowDelivery, registerFlowOfflineCollection, registerFlowOnlineRefund, verifyPurchaseVisit, type StoreGoodsOption } from '@/store/api/purchase';
import { normalizeProcessNo, parsePurchaseResume, resolvePurchaseResume } from '@/store/utils/purchase-context';

const { t, te } = useI18n();
const route = useRoute();
const router = useRouter();
const processNo = ref('');
const passCode = ref('');
const verified = ref(false);
const orderNo = ref('');
const busy = ref(false);
const message = ref('');
const goodsOptions = ref<StoreGoodsOption[]>([]);
const order = reactive({ goodsId: '' as string | number, quantity: 1, payType: 'FULL', downPayment: '', installmentTerm: 12, documentType: 'INE', documentNumber: '', contactName: '', contactPhone: '' });
const collection = reactive({ amount: '', currency: 'MXN', channel: 'CASH', evidenceRef: '' });
const delivery = reactive({ pickupCode: '', recipientName: '', identifiers: '', evidence: '' });
const onlineRefund = reactive({ collectionId: '', amount: '', currency: 'MXN', channel: 'CARD', evidenceRef: '' });
const resumeKey = 'store-purchase-resume';
const requestIdKey = 'store-purchase-request-ids';
let activeProcessNo = '';
let initialized = false;
let statusSequence = 0;
const statusCode = ref('PENDING');
const statusLabel = computed(() => {
  const key = `storeWorkbench.purchase.status.${statusCode.value}`;
  return te(key) ? t(key) : statusCode.value;
});
const statusTagType = computed<'info' | 'warning' | 'danger' | 'success'>(() => ({ PENDING: 'info', PROCESSING: 'warning', WAITING_CUSTOMER: 'warning', COMPLETED: 'success', EXCEPTION: 'danger' } as Record<string, 'info' | 'warning' | 'danger' | 'success'>)[statusCode.value] || 'info');

onMounted(async () => {
  loadGoods();
  const saved = parsePurchaseResume(sessionStorage.getItem(resumeKey));
  const resolved = resolvePurchaseResume(route.query.processNo, saved);
  initialized = true;
  if (resolved.fromQuery) {
    if (resolved.changed) resetForProcess(resolved.processNo, true);
    else {
      activeProcessNo = resolved.processNo;
      processNo.value = resolved.processNo;
      verified.value = false;
      orderNo.value = '';
      message.value = '';
      statusCode.value = 'PENDING';
      saveResume();
    }
    await refreshStatus();
    return;
  }
  if (resolved.processNo) {
    activeProcessNo = resolved.processNo;
    processNo.value = resolved.processNo;
    verified.value = resolved.verified;
    orderNo.value = resolved.orderNo;
    await refreshStatus();
  } else {
    activeProcessNo = '';
    processNo.value = '';
  }
});
watch(processNo, value => {
  if (!initialized) return;
  const normalized = normalizeProcessNo(value);
  if (normalized === activeProcessNo) return;
  resetForProcess(normalized, true);
  if (normalizeProcessNo(route.query.processNo) !== normalized) syncRouteProcessNo(normalized);
});
watch(() => route.query.processNo, value => {
  if (!initialized) return;
  const queryNo = normalizeProcessNo(value);
  if (!queryNo) {
    if (activeProcessNo) resetForProcess('', true);
    return;
  }
  if (queryNo === activeProcessNo) return;
  resetForProcess(queryNo, true);
  void refreshStatus();
});
function resetForProcess(nextProcessNo: string, clearRequestIds: boolean) {
  statusSequence += 1;
  activeProcessNo = nextProcessNo;
  if (processNo.value.trim() !== nextProcessNo) processNo.value = nextProcessNo;
  verified.value = false;
  orderNo.value = '';
  message.value = '';
  statusCode.value = 'PENDING';
  if (clearRequestIds) sessionStorage.removeItem(requestIdKey);
  saveResume();
}
function syncRouteProcessNo(value: string) {
  if (normalizeProcessNo(route.query.processNo) === value) return;
  const query = { ...route.query };
  if (value) query.processNo = value;
  else delete query.processNo;
  void router.replace({ path: route.path, query });
}
async function loadGoods() {
  try { goodsOptions.value = (await listFlowGoods()).data; }
  catch { ElMessage.error('在售商品加载失败，请刷新重试'); }
}
function saveResume() {
  sessionStorage.setItem(resumeKey, JSON.stringify({ processNo: processNo.value.trim(), verified: verified.value, orderNo: orderNo.value }));
}
function stableRequestId(key: string, prefix: string): string {
  let ids: Record<string, string> = {};
  try { ids = JSON.parse(sessionStorage.getItem(requestIdKey) || '{}'); } catch { ids = {}; }
  if (!ids[key]) { ids[key] = flowRequestId(prefix); sessionStorage.setItem(requestIdKey, JSON.stringify(ids)); }
  return ids[key];
}
function clearRequestId(key: string) {
  try {
    const ids = JSON.parse(sessionStorage.getItem(requestIdKey) || '{}');
    delete ids[key];
    sessionStorage.setItem(requestIdKey, JSON.stringify(ids));
  } catch { sessionStorage.removeItem(requestIdKey); }
}
async function refreshStatus() {
  const current = processNo.value.trim();
  if (!current || current !== activeProcessNo) return;
  const sequence = ++statusSequence;
  try {
    const status = (await getFlowStatus(current)).data;
    if (!status || sequence !== statusSequence || processNo.value.trim() !== current || activeProcessNo !== current) return;
    statusCode.value = status.code || 'PENDING';
    if (status.code) {
      verified.value = status.code !== 'PENDING';
      if (Object.prototype.hasOwnProperty.call(status, 'orderNo')) orderNo.value = status.orderNo || '';
      saveResume();
    }
  } catch {
    if (sequence === statusSequence && activeProcessNo === current) statusCode.value = 'EXCEPTION';
  }
}

async function run(action: () => Promise<void>) {
  busy.value = true;
  try { await action(); } catch (error: any) { statusCode.value = 'EXCEPTION'; ElMessage.error(error?.message || t('storeWorkbench.purchase.operationFailed')); } finally { busy.value = false; }
}
function verify() { return run(async () => {
  const target = processNo.value.trim();
  processNo.value = target;
  await verifyPurchaseVisit(target, { passCode: passCode.value.trim(), requestId: stableRequestId(`visit:${target}`, 'visit') });
  clearRequestId(`visit:${target}`);
  verified.value = true;
  saveResume();
  syncRouteProcessNo(target);
  await refreshStatus();
  message.value = t('storeWorkbench.purchase.verified');
}); }
function submitOrder() { return run(async () => {
  if (!order.goodsId) { ElMessage.warning('请选择在售商品'); return; }
  const currentProcess = processNo.value.trim();
  const item = { goodsId: order.goodsId, quantity: order.quantity };
  const res = await createFlowOrder(currentProcess, { ...order, downPayment: order.payType === 'INSTALLMENT' ? order.downPayment : undefined, requestId: stableRequestId(`order:${currentProcess}`, 'order'), items: [item] });
  clearRequestId(`order:${currentProcess}`);
  orderNo.value = res.data.orderNo;
  saveResume();
  syncRouteProcessNo(currentProcess);
  await refreshStatus();
  message.value = t('storeWorkbench.purchase.orderCreatedHint');
}); }
function registerCollection() { return run(async () => {
  await registerFlowOfflineCollection(orderNo.value, { ...collection, requestId: stableRequestId(`collect:${orderNo.value}`, 'collect') });
  clearRequestId(`collect:${orderNo.value}`);
  message.value = t('storeWorkbench.purchase.collectionRegistered');
  await refreshStatus();
}); }
function registerDelivery() { return run(async () => {
  await registerFlowDelivery(processNo.value.trim(), orderNo.value, {
    requestId: stableRequestId(`delivery:${orderNo.value}`, 'delivery'), pickupCode: delivery.pickupCode, recipientName: delivery.recipientName,
    itemIdentifiers: delivery.identifiers.split(',').map(v => v.trim()).filter(Boolean),
    evidenceRefs: delivery.evidence ? [delivery.evidence] : []
  });
  clearRequestId(`delivery:${orderNo.value}`);
  message.value = t('storeWorkbench.purchase.deliveryRegistered');
  await refreshStatus();
}); }
function registerOnlineRefund() { return run(async () => {
  if (!onlineRefund.collectionId) { ElMessage.warning(t('storeWorkbench.purchase.collectionIdRequired')); return; }
  await registerFlowOnlineRefund(orderNo.value, onlineRefund.collectionId, {
    amount: onlineRefund.amount, currency: onlineRefund.currency, channel: onlineRefund.channel,
    evidenceRef: onlineRefund.evidenceRef, requestId: stableRequestId(`online-refund:${orderNo.value}`, 'online-refund')
  });
  clearRequestId(`online-refund:${orderNo.value}`);
  message.value = t('storeWorkbench.purchase.refundRegistered');
  await refreshStatus();
}); }
</script>

<style scoped>
.purchase-workbench { display: grid; gap: 16px; padding: 16px; --el-color-primary: #2d4ea2; --el-color-primary-dark-2: #243e82; --el-color-primary-light-3: #6c83be; --el-color-primary-light-5: #96a7d1; --el-color-primary-light-7: #c0cae3; --el-color-primary-light-8: #d5dcec; --el-color-primary-light-9: #eaedf6; }
.shop-card { padding: 16px; background: #fff; border-radius: 12px; }
.store-tap { min-height: 44px; }
.purchase-workbench :deep(.el-button--primary) { --el-button-bg-color: #2d4ea2; --el-button-border-color: #2d4ea2; --el-button-hover-bg-color: #243e82; --el-button-hover-border-color: #243e82; }
.purchase-workbench :deep(.el-alert--info .el-alert__title) { color: #4b5563; }
.purchase-workbench :deep(.el-alert--success .el-alert__title) { color: #256b1a; }
.purchase-workbench :deep(.purchase-workbench__status.el-tag--info) { --el-tag-text-color: #4b5563; }
.purchase-workbench :deep(.purchase-workbench__status.el-tag--success) { --el-tag-text-color: #256b1a; }
.purchase-workbench :deep(.purchase-workbench__status.el-tag--warning) { --el-tag-text-color: #7a4b00; }
.purchase-workbench :deep(.purchase-workbench__status.el-tag--danger) { --el-tag-text-color: #a12525; }
section { display: grid; gap: 12px; }
</style>
