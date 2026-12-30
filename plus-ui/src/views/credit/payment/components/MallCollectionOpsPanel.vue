<template>
  <div class="mall-collection-ops">
    <el-alert
      type="info"
      :closable="false"
      show-icon
      title="商城全款收款独立于信贷首付、放款和还款交易。本页只提供收款与退款事实查询，不修改资金状态。"
    />
    <el-card shadow="hover" class="search-panel mall-collection-ops__search">
      <template #header><h3>筛选条件</h3></template>
      <el-form :inline="true" :model="filters" class="query-form">
        <el-form-item label="业务单号">
          <el-input v-model="filters.businessNo" clearable placeholder="订单号 / 收款单号 / 渠道流水 / 请求号" style="width: 280px" @keyup.enter="search" />
        </el-form-item>
        <el-form-item label="来源">
          <el-select v-model="filters.sourceType" clearable placeholder="全部" style="width: 120px">
            <el-option label="线上" value="ONLINE" />
            <el-option label="线下" value="OFFLINE" />
          </el-select>
        </el-form-item>
        <el-form-item label="状态">
          <el-select v-model="filters.status" clearable placeholder="全部" style="width: 140px">
            <el-option v-for="item in STATUS_OPTIONS" :key="item.value" :label="item.label" :value="item.value" />
          </el-select>
        </el-form-item>
        <el-form-item label="渠道">
          <el-input v-model="filters.channel" clearable placeholder="CARD / CASH 等" style="width: 150px" @keyup.enter="search" />
        </el-form-item>
        <el-form-item label="供应商">
          <el-input v-model="filters.provider" clearable placeholder="MALL_MOCK 等" style="width: 150px" @keyup.enter="search" />
        </el-form-item>
        <el-form-item label="创建时间">
          <el-date-picker v-model="dateRange" type="datetimerange" value-format="YYYY-MM-DD HH:mm:ss" start-placeholder="开始时间" end-placeholder="结束时间" />
        </el-form-item>
        <el-form-item>
          <el-button type="primary" icon="Search" @click="search">搜索</el-button>
          <el-button icon="Refresh" @click="reset">重置</el-button>
        </el-form-item>
      </el-form>
    </el-card>
    <el-alert v-if="errorMessage" type="error" :title="errorMessage" :closable="false" class="mall-collection-ops__error" />
    <el-card shadow="hover" class="table-panel">
      <template #header><div class="panel-heading"><h3>商城全款收款</h3><el-button icon="Refresh" circle :loading="loading" @click="load" /></div></template>
      <el-table v-loading="loading" :data="rows" border class="data-table">
        <el-table-column label="收款单号" prop="collectionNo" min-width="190" />
        <el-table-column label="商城订单号" prop="orderNo" min-width="190" />
        <el-table-column label="来源" width="80"><template #default="{ row }">{{ sourceLabel(row.sourceType) }}</template></el-table-column>
        <el-table-column label="渠道 / 供应商" min-width="150"><template #default="{ row }"><div>{{ row.channel || '-' }}</div><div class="cell-note">{{ row.provider || '-' }}</div></template></el-table-column>
        <el-table-column label="金额 / 币种" width="150"><template #default="{ row }">{{ formatAmount(row.amount, row.currency) }}</template></el-table-column>
        <el-table-column label="收款状态" width="110"><template #default="{ row }"><el-tag :type="statusTag(row.status)">{{ statusLabel(row.status) }}</el-tag></template></el-table-column>
        <el-table-column label="渠道流水 / 异常" min-width="220"><template #default="{ row }"><div>{{ row.channelTradeNo || '-' }}</div><div v-if="row.failureMessage" class="cell-note is-danger">{{ row.failureCode }} {{ row.failureMessage }}</div></template></el-table-column>
        <el-table-column label="支付 / 创建时间" width="180"><template #default="{ row }"><div>{{ formatDateTime(row.paidAt) || '-' }}</div><div class="cell-note">创建 {{ formatDateTime(row.createTime) || '-' }}</div></template></el-table-column>
        <el-table-column label="操作" width="90" fixed="right" align="center">
          <template #default="{ row }"><el-button v-hasPermi="['mall:collection:order:query']" link type="primary" icon="View" @click="openDetail(row as MallCollectionOrderOpsVO)">详情</el-button></template>
        </el-table-column>
      </el-table>
      <el-pagination v-model:current-page="page.pageNum" v-model:page-size="page.pageSize" :total="total" :page-sizes="[10, 20, 50, 100]" layout="total, sizes, prev, pager, next" class="payment-pagination" @size-change="load" @current-change="load" />
    </el-card>

    <el-drawer v-model="detailVisible" title="商城收款详情" size="680px">
      <div v-loading="detailLoading">
        <template v-if="detail">
          <h4 class="detail-heading">收款与渠道信息</h4>
          <el-descriptions :column="2" border>
            <el-descriptions-item label="收款单号">{{ detail.collectionNo || '-' }}</el-descriptions-item>
            <el-descriptions-item label="商城订单号">{{ detail.orderNo || '-' }}</el-descriptions-item>
            <el-descriptions-item label="来源">{{ sourceLabel(detail.sourceType) }}</el-descriptions-item>
            <el-descriptions-item label="状态">{{ statusLabel(detail.status) }}</el-descriptions-item>
            <el-descriptions-item label="金额币种">{{ formatAmount(detail.amount, detail.currency) }}</el-descriptions-item>
            <el-descriptions-item label="渠道 / 供应商">{{ detail.channel || '-' }} / {{ detail.provider || '-' }}</el-descriptions-item>
            <el-descriptions-item label="请求号">{{ detail.requestId || '-' }}</el-descriptions-item>
            <el-descriptions-item label="渠道流水号">{{ detail.channelTradeNo || '-' }}</el-descriptions-item>
            <el-descriptions-item label="登记员工">{{ detail.registeredByEmployeeId || '-' }}</el-descriptions-item>
            <el-descriptions-item label="登记时间">{{ formatDateTime(detail.registeredAt) || '-' }}</el-descriptions-item>
            <el-descriptions-item label="确认客户">{{ detail.confirmedByCustomerId || '-' }}</el-descriptions-item>
            <el-descriptions-item label="确认时间">{{ formatDateTime(detail.confirmedAt) || '-' }}</el-descriptions-item>
            <el-descriptions-item label="支付成功时间">{{ formatDateTime(detail.paidAt) || '-' }}</el-descriptions-item>
            <el-descriptions-item label="创建时间">{{ formatDateTime(detail.createTime) || '-' }}</el-descriptions-item>
            <el-descriptions-item v-if="detail.failureMessage" label="失败信息" :span="2">{{ detail.failureCode }} {{ detail.failureMessage }}</el-descriptions-item>
            <el-descriptions-item v-if="detail.rejectReason" label="拒绝说明" :span="2">{{ detail.rejectReason }}</el-descriptions-item>
          </el-descriptions>

          <h4 class="detail-heading">订单与客户摘要</h4>
          <el-descriptions :column="2" border>
            <el-descriptions-item label="联系人">{{ detail.contactName || '-' }}</el-descriptions-item>
            <el-descriptions-item label="手机号">{{ detail.contactPhone || '-' }}</el-descriptions-item>
            <el-descriptions-item label="门店">{{ localizedStore(detail) }}</el-descriptions-item>
            <el-descriptions-item label="订单状态">{{ detail.orderStatus || '-' }}</el-descriptions-item>
          </el-descriptions>
          <el-table :data="detail.goods" border size="small" class="detail-table">
            <el-table-column label="商品" min-width="180"><template #default="{ row }">{{ localizedGoods(row) }}</template></el-table-column>
            <el-table-column label="数量" prop="quantity" width="70" />
            <el-table-column label="小计" width="130"><template #default="{ row }">{{ formatAmount(row.subtotalAmount, detail.currency) }}</template></el-table-column>
          </el-table>

          <h4 class="detail-heading">关联退款</h4>
          <el-table v-if="detail.refunds.length" :data="detail.refunds" border size="small">
            <el-table-column label="退款单号" prop="refundNo" min-width="150" />
            <el-table-column label="金额" width="110"><template #default="{ row }">{{ formatAmount(row.amount, row.currency) }}</template></el-table-column>
            <el-table-column label="状态" prop="status" width="100" />
            <el-table-column label="渠道退款流水" prop="channelRefundNo" min-width="150" />
            <el-table-column label="成功时间" width="160"><template #default="{ row }">{{ formatDateTime(row.paidAt) || '-' }}</template></el-table-column>
          </el-table>
          <el-empty v-else description="暂无关联退款" :image-size="60" />
        </template>
      </div>
    </el-drawer>
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue';
import { getMallCollectionOrder, listMallCollectionOrder } from '@/api/mall/collectionOrder';
import type {
  MallCollectionGoodsOpsVO,
  MallCollectionOrderOpsDetailVO,
  MallCollectionOrderOpsVO,
  MallCollectionOrderQuery
} from '@/api/mall/collectionOrder/types';
import { formatDateTime, formatPrice } from '@/shop/utils/format';

const STATUS_OPTIONS = [
  { value: 'WAIT_CONFIRM', label: '待确认' }, { value: 'CREATED', label: '已创建' }, { value: 'WAIT_PAY', label: '待支付' },
  { value: 'PROCESSING', label: '处理中' }, { value: 'UNKNOWN', label: '结果未知' }, { value: 'RECOVERING', label: '恢复中' },
  { value: 'SUCCESS', label: '成功' }, { value: 'FAILED', label: '失败' }, { value: 'EXPIRED', label: '已过期' }, { value: 'VOID', label: '已作废' }
];
const filters = reactive({ businessNo: '', sourceType: '', status: '', channel: '', provider: '' });
const dateRange = ref<[string, string] | []>([]);
const page = reactive({ pageNum: 1, pageSize: 10 });
const rows = ref<MallCollectionOrderOpsVO[]>([]);
const total = ref(0);
const loading = ref(false);
const errorMessage = ref('');
const detailVisible = ref(false);
const detailLoading = ref(false);
const detail = ref<MallCollectionOrderOpsDetailVO>();

function query(): MallCollectionOrderQuery {
  return { ...page, businessNo: filters.businessNo.trim() || undefined, sourceType: filters.sourceType || undefined,
    status: filters.status || undefined, channel: filters.channel.trim() || undefined, provider: filters.provider.trim() || undefined,
    beginTime: dateRange.value[0] || undefined, endTime: dateRange.value[1] || undefined };
}
async function load() {
  loading.value = true;
  errorMessage.value = '';
  try {
    const response = await listMallCollectionOrder(query());
    rows.value = response.data.rows || [];
    total.value = response.data.total || 0;
  } catch {
    rows.value = [];
    total.value = 0;
    errorMessage.value = '商城收款记录加载失败；信贷支付订单功能不受影响，可稍后重试。';
  } finally { loading.value = false; }
}
function search() { page.pageNum = 1; void load(); }
function reset() {
  Object.assign(filters, { businessNo: '', sourceType: '', status: '', channel: '', provider: '' });
  dateRange.value = [];
  page.pageNum = 1;
  void load();
}
async function openDetail(row: MallCollectionOrderOpsVO) {
  detailVisible.value = true;
  detail.value = undefined;
  detailLoading.value = true;
  try { detail.value = (await getMallCollectionOrder(row.collectionId)).data; }
  catch { errorMessage.value = '商城收款详情加载失败，请稍后重试。'; detailVisible.value = false; }
  finally { detailLoading.value = false; }
}
function formatAmount(amount?: number | string, currency?: string) { return `${formatPrice(amount)} ${currency || 'MXN'}`; }
function sourceLabel(value?: string) { return value === 'ONLINE' ? '线上' : value === 'OFFLINE' ? '线下' : value || '-'; }
function statusLabel(value?: string) { return STATUS_OPTIONS.find(item => item.value === value)?.label || value || '-'; }
function statusTag(value?: string): 'success' | 'danger' | 'warning' | 'info' {
  if (value === 'SUCCESS') return 'success';
  if (['FAILED', 'VOID'].includes(value || '')) return 'danger';
  if (['PROCESSING', 'UNKNOWN', 'RECOVERING', 'WAIT_CONFIRM'].includes(value || '')) return 'warning';
  return 'info';
}
function localizedGoods(item: MallCollectionGoodsOpsVO) { return item.goodsNameZh || item.goodsNameEs || item.goodsNameEn || '-'; }
function localizedStore(item: MallCollectionOrderOpsDetailVO) { return item.storeNameZh || item.storeNameEs || item.storeNameEn || item.storeId || '-'; }
onMounted(load);
</script>

<style scoped>
.mall-collection-ops { display: grid; gap: 12px; }
.mall-collection-ops__search { margin-top: 12px; }
.mall-collection-ops__error { margin-top: 12px; }
.detail-heading { margin: 18px 0 8px; }
.detail-table { margin-top: 12px; }
.cell-note { color: var(--el-text-color-secondary); font-size: 12px; }
.cell-note.is-danger { color: var(--el-color-danger); }
.payment-pagination { margin-top: 12px; justify-content: flex-end; }
</style>
