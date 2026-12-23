<template>
  <div class="purchase-workbench">
    <h1>到店成交流程</h1>
    <el-alert type="info" :closable="false" title="第一版由员工核验客户到店码并发起订单；客户在自己的 H5 确认收款、接受商品和完成授信。" />
    <el-tag class="purchase-workbench__status" role="status" aria-live="polite" :type="statusTagType">{{ statusLabel }}</el-tag>
    <el-button v-if="processNo" class="store-tap" plain :loading="busy" @click="refreshStatus">刷新办理状态</el-button>

    <section class="shop-card">
      <h2>1. 核验客户到店</h2>
      <el-form label-width="100px">
        <el-form-item label="流程编号"><el-input v-model="processNo" /></el-form-item>
        <el-form-item label="客户到店码"><el-input v-model="passCode" /></el-form-item>
        <el-button type="primary" class="store-tap" :loading="busy" @click="verify">核验并开始接待</el-button>
      </el-form>
    </section>

    <section v-if="verified" class="shop-card">
      <h2>2. 发起订单</h2>
      <el-form label-width="100px">
        <el-form-item label="商品ID"><el-input-number v-model="order.goodsId" :min="1" /></el-form-item>
        <el-form-item label="数量"><el-input-number v-model="order.quantity" :min="1" /></el-form-item>
        <el-form-item label="付款方式">
          <el-select v-model="order.payType"><el-option label="全款" value="FULL" /><el-option label="分期" value="INSTALLMENT" /></el-select>
        </el-form-item>
        <template v-if="order.payType === 'INSTALLMENT'">
          <el-form-item label="首付"><el-input v-model="order.downPayment" /></el-form-item>
          <el-form-item label="期数"><el-input-number v-model="order.installmentTerm" :min="1" /></el-form-item>
          <el-form-item label="证件类型"><el-input v-model="order.documentType" /></el-form-item>
          <el-form-item label="证件号"><el-input v-model="order.documentNumber" /></el-form-item>
        </template>
        <el-form-item label="联系人"><el-input v-model="order.contactName" /></el-form-item>
        <el-form-item label="联系电话"><el-input v-model="order.contactPhone" /></el-form-item>
        <el-button type="primary" class="store-tap" :loading="busy" :disabled="Boolean(orderNo)" @click="submitOrder">创建订单</el-button>
      </el-form>
      <el-alert v-if="orderNo" type="success" :title="`订单：${orderNo}`" :closable="false" />
    </section>

    <section v-if="orderNo" class="shop-card">
      <h2>3. 全款线下收款登记</h2>
      <el-form label-width="100px">
        <el-form-item label="实收金额"><el-input v-model="collection.amount" /></el-form-item>
        <el-form-item label="币种"><el-input v-model="collection.currency" /></el-form-item>
        <el-form-item label="渠道"><el-select v-model="collection.channel"><el-option label="现金" value="CASH" /><el-option label="门店POS" value="EXTERNAL_POS" /></el-select></el-form-item>
        <el-form-item label="凭证引用"><el-input v-model="collection.evidenceRef" /></el-form-item>
        <el-button class="store-tap" :loading="busy" @click="registerCollection">登记收款，等待客户确认</el-button>
      </el-form>
    </section>

    <section v-if="orderNo" class="shop-card">
      <h2>4. 线上全款退款登记</h2>
      <el-form label-width="110px">
        <el-form-item label="原线上收款ID"><el-input v-model="onlineRefund.collectionId" /></el-form-item>
        <el-form-item label="退款金额"><el-input v-model="onlineRefund.amount" /></el-form-item>
        <el-form-item label="币种"><el-input v-model="onlineRefund.currency" /></el-form-item>
        <el-form-item label="退款渠道"><el-input v-model="onlineRefund.channel" /></el-form-item>
        <el-form-item label="退款凭证引用"><el-input v-model="onlineRefund.evidenceRef" /></el-form-item>
        <el-button class="store-tap" :loading="busy" @click="registerOnlineRefund">登记线上退款，以渠道最终结果为准</el-button>
      </el-form>
    </section>

    <section v-if="orderNo" class="shop-card">
      <h2>5. 登记交付材料</h2>
      <el-form label-width="100px">
        <el-form-item label="订单取货码"><el-input v-model="delivery.pickupCode" /></el-form-item>
        <el-form-item label="领取人"><el-input v-model="delivery.recipientName" /></el-form-item>
        <el-form-item label="IMEI/序列号"><el-input v-model="delivery.identifiers" placeholder="多个用逗号分隔" /></el-form-item>
        <el-form-item label="证据引用"><el-input v-model="delivery.evidence" placeholder="单个受控引用" /></el-form-item>
        <el-button type="primary" class="store-tap" :loading="busy" @click="registerDelivery">登记交付，等待客户确认</el-button>
      </el-form>
    </section>
    <el-alert v-if="message" :title="message" :closable="false" />
  </div>
</template>

<script setup lang="ts">
import { ElMessage } from 'element-plus';
import { flowRequestId, createFlowOrder, getFlowStatus, registerFlowDelivery, registerFlowOfflineCollection, registerFlowOnlineRefund, verifyPurchaseVisit } from '@/store/api/purchase';

const processNo = ref('');
const passCode = ref('');
const verified = ref(false);
const orderNo = ref('');
const busy = ref(false);
const message = ref('');
const order = reactive({ goodsId: 1, quantity: 1, payType: 'FULL', downPayment: '', installmentTerm: 12, documentType: 'INE', documentNumber: '', contactName: '', contactPhone: '' });
const collection = reactive({ amount: '', currency: 'MXN', channel: 'CASH', evidenceRef: '' });
const delivery = reactive({ pickupCode: '', recipientName: '', identifiers: '', evidence: '' });
const onlineRefund = reactive({ collectionId: '', amount: '', currency: 'MXN', channel: 'CARD', evidenceRef: '' });
const resumeKey = 'store-purchase-resume';
const requestIdKey = 'store-purchase-request-ids';
const statusCode = ref('PENDING');
const statusLabel = computed(() => statusCode.value === 'EXCEPTION' ? '异常待处理' : ({ PENDING: '待办理', PROCESSING: '处理中', WAITING_CUSTOMER: '待客户确认', COMPLETED: '完成' } as Record<string, string>)[statusCode.value] || '待办理');
const statusTagType = computed<'info' | 'warning' | 'danger' | 'success'>(() => ({ PENDING: 'info', PROCESSING: 'warning', WAITING_CUSTOMER: 'warning', COMPLETED: 'success', EXCEPTION: 'danger' } as Record<string, 'info' | 'warning' | 'danger' | 'success'>)[statusCode.value] || 'info');

onMounted(() => {
  try {
    const saved = JSON.parse(sessionStorage.getItem(resumeKey) || '{}');
    if (typeof saved.processNo === 'string') processNo.value = saved.processNo;
    if (typeof saved.orderNo === 'string') orderNo.value = saved.orderNo;
    verified.value = Boolean(saved.verified && processNo.value);
  } catch { sessionStorage.removeItem(resumeKey); }
  if (processNo.value && verified.value) refreshStatus();
});
function saveResume() {
  sessionStorage.setItem(resumeKey, JSON.stringify({ processNo: processNo.value, verified: verified.value, orderNo: orderNo.value }));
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
  if (!processNo.value) return;
  try { statusCode.value = (await getFlowStatus(processNo.value)).data.code; }
  catch { statusCode.value = 'EXCEPTION'; }
}

async function run(action: () => Promise<void>) {
  busy.value = true;
  try { await action(); } catch (error: any) { statusCode.value = 'EXCEPTION'; ElMessage.error(error?.message || '操作失败'); } finally { busy.value = false; }
}
function verify() { return run(async () => {
  await verifyPurchaseVisit(processNo.value, { passCode: passCode.value, requestId: stableRequestId('visit', 'visit') });
  clearRequestId('visit');
  verified.value = true;
  saveResume();
  await refreshStatus();
  message.value = '已核验到店，可以发起订单。';
}); }
function submitOrder() { return run(async () => {
  const item = { goodsId: order.goodsId, quantity: order.quantity };
  const res = await createFlowOrder(processNo.value, { ...order, downPayment: order.payType === 'INSTALLMENT' ? order.downPayment : undefined, requestId: stableRequestId('order', 'order'), items: [item] });
  clearRequestId('order');
  orderNo.value = res.data.orderNo;
  saveResume();
  await refreshStatus();
  message.value = '订单已创建，请客户在自己的 H5 查看和继续。';
}); }
function registerCollection() { return run(async () => {
  await registerFlowOfflineCollection(orderNo.value, { ...collection, requestId: stableRequestId('collect', 'collect') });
  clearRequestId('collect');
  message.value = '已登记实收，等待客户 H5 确认。';
  await refreshStatus();
}); }
function registerDelivery() { return run(async () => {
  await registerFlowDelivery(processNo.value, orderNo.value, {
    requestId: stableRequestId('delivery', 'delivery'), pickupCode: delivery.pickupCode, recipientName: delivery.recipientName,
    itemIdentifiers: delivery.identifiers.split(',').map(v => v.trim()).filter(Boolean),
    evidenceRefs: delivery.evidence ? [delivery.evidence] : []
  });
  clearRequestId('delivery');
  message.value = '交付材料已登记，等待客户 H5 确认收到商品。';
  await refreshStatus();
}); }
function registerOnlineRefund() { return run(async () => {
  if (!onlineRefund.collectionId) { ElMessage.warning('请输入原线上收款ID'); return; }
  await registerFlowOnlineRefund(orderNo.value, onlineRefund.collectionId, {
    amount: onlineRefund.amount, currency: onlineRefund.currency, channel: onlineRefund.channel,
    evidenceRef: onlineRefund.evidenceRef, requestId: stableRequestId('online-refund', 'online-refund')
  });
  clearRequestId('online-refund');
  message.value = '线上退款已登记，最终结果以渠道查询为准。';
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
