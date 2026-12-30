<template>
  <div class="p-2 page-shell mall-order-detail">
    <el-page-header title="返回订单列表" @back="goBack">
      <template #content>订单详情 {{ detail?.orderNo || orderId }}</template>
    </el-page-header>

    <div v-loading="loading" class="detail-body">
      <template v-if="detail">
        <el-card shadow="hover" class="detail-card">
          <template #header>
            <div class="detail-heading">
              <h3>基本信息</h3>
              <el-button icon="Refresh" :loading="loading" @click="loadDetail">刷新</el-button>
            </div>
          </template>
          <el-descriptions :column="3" border>
            <el-descriptions-item label="订单编号">{{ detail.orderNo }}</el-descriptions-item>
            <el-descriptions-item label="取货码">
              <span class="pickup-code">{{ detail.pickupCode }}</span>
            </el-descriptions-item>
            <el-descriptions-item label="订单状态">
              <dict-tag :options="mall_order_status" :value="detail.status" />
            </el-descriptions-item>
            <el-descriptions-item label="支付方式">
              <dict-tag :options="payTypeOptions" :value="detail.payType" />
            </el-descriptions-item>
            <template v-if="detail.payType === 'INSTALLMENT'">
              <el-descriptions-item label="首付金额">{{ detail.downPayment }} {{ detail.currency }}</el-descriptions-item>
              <el-descriptions-item label="分期金额">{{ detail.installmentAmount }} {{ detail.currency }}</el-descriptions-item>
              <el-descriptions-item label="分期期数">{{ detail.installmentTerm }}</el-descriptions-item>
              <el-descriptions-item label="授信申请号">{{ detail.creditApplyNo || '-' }}</el-descriptions-item>
              <el-descriptions-item label="授信合同号">{{ detail.creditContractNo || '-' }}</el-descriptions-item>
              <el-descriptions-item label="用信请求号">{{ detail.loanRequestId || '-' }}</el-descriptions-item>
              <el-descriptions-item label="借据编号">{{ detail.billNo || '-' }}</el-descriptions-item>
              <el-descriptions-item label="用信结果说明">{{ detail.loanResultMessage || '-' }}</el-descriptions-item>
              <el-descriptions-item label="交付时间">{{ detail.deliverTime ? parseTime(detail.deliverTime) : '-' }}</el-descriptions-item>
              <el-descriptions-item label="还款开始时间">{{ detail.repayStartTime ? parseTime(detail.repayStartTime) : '-' }}</el-descriptions-item>
              <el-descriptions-item label="信贷关闭请求">{{ detail.creditCancelRequestId || '-' }}</el-descriptions-item>
              <el-descriptions-item label="信贷关闭状态">{{ detail.creditCancelStatus || '-' }}</el-descriptions-item>
            </template>
            <el-descriptions-item label="自提门店">{{ detail.storeNameZh || detail.storeNameEs }}</el-descriptions-item>
            <el-descriptions-item label="下单时间">{{ parseTime(detail.createTime) }}</el-descriptions-item>
            <el-descriptions-item label="联系人">{{ detail.contactName }}</el-descriptions-item>
            <el-descriptions-item label="联系电话">{{ detail.contactPhone }}</el-descriptions-item>
            <el-descriptions-item label="税前金额">{{ detail.subtotalAmount }} {{ detail.currency }}</el-descriptions-item>
            <el-descriptions-item label="增值税">{{ detail.ivaAmount }} {{ detail.currency }} ({{ detail.ivaRate }}%)</el-descriptions-item>
            <el-descriptions-item label="应付总额">
              <b>{{ detail.totalAmount }} {{ detail.currency }}</b>
            </el-descriptions-item>
            <el-descriptions-item label="客户留言">{{ detail.userRemark || '-' }}</el-descriptions-item>
            <el-descriptions-item label="是否需要发票">{{ detail.invoiceRequired === '1' ? '是' : '否' }}</el-descriptions-item>
            <el-descriptions-item label="发票税号">{{ detail.invoiceRfc || '-' }}</el-descriptions-item>
            <el-descriptions-item label="发票购方名称">{{ detail.invoiceName || '-' }}</el-descriptions-item>
            <el-descriptions-item label="税务身份">{{ detail.invoiceTaxRegime || '-' }}</el-descriptions-item>
            <el-descriptions-item label="税务地址邮编">{{ detail.invoicePostalCode || '-' }}</el-descriptions-item>
            <el-descriptions-item label="完成时间">{{ detail.finishTime ? parseTime(detail.finishTime) : '-' }}</el-descriptions-item>
            <el-descriptions-item label="取消时间">{{ detail.cancelTime ? parseTime(detail.cancelTime) : '-' }}</el-descriptions-item>
            <el-descriptions-item label="取消方">{{ detail.cancelBy || '-' }}</el-descriptions-item>
            <el-descriptions-item label="取消原因">{{ detail.cancelReason || '-' }}</el-descriptions-item>
          </el-descriptions>
        </el-card>

        <el-card shadow="hover" class="detail-card">
          <template #header>
            <div class="detail-heading"><h3>商品明细</h3></div>
          </template>
          <el-table :data="detail.items" border class="data-table">
            <el-table-column label="商品" min-width="220">
              <template #default="scope">{{ scope.row.goodsNameZh || scope.row.goodsNameEs }}</template>
            </el-table-column>
            <el-table-column label="单价(含税)" prop="price" width="140" align="right" />
            <el-table-column label="数量" prop="quantity" width="100" align="center" />
            <el-table-column label="小计" prop="subtotalAmount" width="140" align="right" />
          </el-table>
        </el-card>

        <el-card v-if="canViewEvidence" shadow="hover" class="detail-card">
          <OrderEvidenceGallery
            :catalog="evidenceCatalog"
            :loading="evidenceLoading"
            :error="evidenceError"
            :fetch-preview="fetchOrderEvidencePreview"
            @retry="loadEvidence()"
          />
        </el-card>
      </template>
      <el-empty v-else-if="!loading" description="未找到订单详情" />
    </div>
  </div>
</template>

<script setup name="MallOrderDetail" lang="ts">
import { fetchOrderEvidencePreview, getOrder, getOrderEvidenceAssets } from '@/api/mall/order';
import type { OrderVO } from '@/api/mall/order/types';
import OrderEvidenceGallery from '@/components/OrderEvidenceGallery/index.vue';
import modal from '@/plugins/modal';
import type { OrderEvidenceCatalog } from '@/types/orderEvidence';
import { useDict } from '@/utils/dict';
import { checkPermi } from '@/utils/permission';
import { parseTime } from '@/utils/ruoyi';
import { mallPayTypeOptions } from './payType';

const { mall_order_status, mall_pay_type } = toRefs<any>(useDict('mall_order_status', 'mall_pay_type'));
const payTypeOptions = computed(() => mallPayTypeOptions(mall_pay_type.value));
const route = useRoute();
const router = useRouter();
const orderId = computed(() => String(route.params.orderId || ''));
const detail = ref<OrderVO>();
const loading = ref(false);
const canViewEvidence = computed(() => checkPermi(['mall:order:evidence:query']));
const evidenceCatalog = ref<OrderEvidenceCatalog | null>(null);
const evidenceLoading = ref(false);
const evidenceError = ref(false);

async function loadEvidence(targetId?: string | number) {
  const resolvedId = targetId ?? detail.value?.orderId;
  if (!canViewEvidence.value || resolvedId === undefined || resolvedId === null) return;
  evidenceLoading.value = true;
  evidenceError.value = false;
  try {
    const res = await getOrderEvidenceAssets(resolvedId);
    if (String(detail.value?.orderId) === String(resolvedId)) evidenceCatalog.value = res.data;
  } catch {
    if (String(detail.value?.orderId) === String(resolvedId)) {
      evidenceCatalog.value = null;
      evidenceError.value = true;
    }
  } finally {
    if (String(detail.value?.orderId) === String(resolvedId)) evidenceLoading.value = false;
  }
}

async function loadDetail() {
  const currentId = orderId.value;
  if (!currentId) return;
  loading.value = true;
  try {
    const res = await getOrder(currentId);
    if (orderId.value !== currentId) return;
    detail.value = res.data;
    if (detail.value && canViewEvidence.value) await loadEvidence(detail.value.orderId);
  } catch {
    if (orderId.value === currentId) {
      detail.value = undefined;
      modal.msgError('订单详情加载失败');
    }
  } finally {
    if (orderId.value === currentId) loading.value = false;
  }
}

function goBack() {
  void router.push('/mall/order');
}

watch(orderId, () => {
  detail.value = undefined;
  evidenceCatalog.value = null;
  evidenceError.value = false;
  evidenceLoading.value = false;
  void loadDetail();
}, { immediate: true });
</script>

<style scoped>
.mall-order-detail .detail-body { margin-top: 16px; }
.detail-card { margin-bottom: 16px; }
.detail-heading { display: flex; align-items: center; justify-content: space-between; gap: 12px; }
.detail-heading h3 { margin: 0; }
.pickup-code {
  font-size: 18px;
  font-weight: 600;
  letter-spacing: 2px;
}
</style>
