<template>
  <div class="p-2 page-shell mall-order-page">
    <div class="search-wrap">
      <el-card shadow="hover" class="search-panel" :class="{ 'is-collapsed': !showSearch }">
        <template #header>
          <div class="panel-heading search-panel-toggle" @click.stop="showSearch = !showSearch">
            <div><h3>筛选条件</h3></div>
          </div>
        </template>
        <el-form ref="queryFormRef" :model="queryParams" :inline="true" class="query-form">
          <el-form-item label="订单编号" prop="orderNo">
            <el-input v-model="queryParams.orderNo" placeholder="请输入订单编号" clearable @keyup.enter="handleQuery" />
          </el-form-item>
          <el-form-item label="自提门店" prop="storeId">
            <el-select v-model="queryParams.storeId" placeholder="请选择自提门店" clearable filterable>
              <el-option v-for="item in storeOptions" :key="item.storeId" :label="item.nameZh || item.nameEs" :value="item.storeId" />
            </el-select>
          </el-form-item>
          <el-form-item label="订单状态" prop="status">
            <el-select v-model="queryParams.status" placeholder="请选择订单状态" clearable>
              <el-option v-for="dict in mall_order_status" :key="dict.value" :label="dict.label" :value="dict.value" />
            </el-select>
          </el-form-item>
          <el-form-item>
            <el-button type="primary" icon="Search" @click="handleQuery">搜索</el-button>
            <el-button icon="Refresh" @click="resetQuery">重置</el-button>
          </el-form-item>
        </el-form>
      </el-card>
    </div>

    <el-card shadow="hover" class="table-panel">
      <template #header>
        <div class="toolbar-shell">
          <div class="table-heading">
            <h3>订单列表</h3>
          </div>
          <div class="toolbar-actions">
            <right-toolbar v-model:show-search="showSearch" :search="false" @query-table="getList"></right-toolbar>
          </div>
        </div>
      </template>

      <el-table v-loading="loading" border class="data-table" :data="orderList">
        <el-table-column label="订单编号" prop="orderNo" min-width="190" />
        <el-table-column label="取货码" prop="pickupCode" width="100" align="center" />
        <el-table-column label="自提门店" min-width="140" show-overflow-tooltip>
          <template #default="scope">{{ scope.row.storeNameZh || scope.row.storeNameEs }}</template>
        </el-table-column>
        <el-table-column label="联系人" prop="contactName" width="110" />
        <el-table-column label="商品" min-width="200" show-overflow-tooltip>
          <template #default="scope">
            {{ (scope.row.items || []).map((item: OrderItemVO) => `${item.goodsNameZh || item.goodsNameEs} x${item.quantity}`).join('，') }}
          </template>
        </el-table-column>
        <el-table-column label="税前金额" prop="subtotalAmount" width="110" align="right" />
        <el-table-column label="增值税" width="100" align="right">
          <template #default="scope">{{ scope.row.ivaAmount }} ({{ scope.row.ivaRate }}%)</template>
        </el-table-column>
        <el-table-column label="应付总额" prop="totalAmount" width="110" align="right" />
        <el-table-column label="支付方式" prop="payType" width="110" align="center">
          <template #default="scope">
            <dict-tag :options="mall_pay_type" :value="scope.row.payType" />
          </template>
        </el-table-column>
        <el-table-column label="发票" width="70" align="center">
          <template #default="scope">{{ scope.row.invoiceRequired === '1' ? '是' : '否' }}</template>
        </el-table-column>
        <el-table-column label="订单状态" prop="status" width="100" align="center">
          <template #default="scope">
            <dict-tag :options="mall_order_status" :value="scope.row.status" />
          </template>
        </el-table-column>
        <el-table-column label="下单时间" prop="createTime" width="160" align="center">
          <template #default="scope">
            <span>{{ parseTime(scope.row.createTime) }}</span>
          </template>
        </el-table-column>
        <el-table-column label="操作" align="center" class-name="small-padding fixed-width" width="200">
          <template #default="scope">
            <el-button link type="primary" icon="View" @click="handleView(scope.row as OrderVO)" v-hasPermi="['mall:order:query']">详情</el-button>
            <el-button
              v-if="scope.row.status === 'UNPAID'"
              link
              type="success"
              icon="Check"
              @click="handleComplete(scope.row as OrderVO)"
              v-hasPermi="['mall:order:complete']"
            >完成</el-button>
            <el-button
              v-if="scope.row.status === 'UNPAID'"
              link
              type="danger"
              icon="Close"
              @click="handleCancel(scope.row as OrderVO)"
              v-hasPermi="['mall:order:cancel']"
            >取消</el-button>
          </template>
        </el-table-column>
      </el-table>

      <pagination v-show="total > 0" :total="total" v-model:page="queryParams.pageNum" v-model:limit="queryParams.pageSize" @pagination="getList" />
    </el-card>

    <!-- 订单详情对话框 -->
    <el-dialog title="订单详情" v-model="detailVisible" width="720px" append-to-body>
      <el-descriptions v-if="detail" :column="2" border>
        <el-descriptions-item label="订单编号">{{ detail.orderNo }}</el-descriptions-item>
        <el-descriptions-item label="取货码">
          <span class="pickup-code">{{ detail.pickupCode }}</span>
        </el-descriptions-item>
        <el-descriptions-item label="订单状态">
          <dict-tag :options="mall_order_status" :value="detail.status" />
        </el-descriptions-item>
        <el-descriptions-item label="支付方式">
          <dict-tag :options="mall_pay_type" :value="detail.payType" />
        </el-descriptions-item>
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
      <el-table v-if="detail" :data="detail.items" border class="data-table" style="margin-top: 12px">
        <el-table-column label="商品" min-width="200">
          <template #default="scope">{{ scope.row.goodsNameZh || scope.row.goodsNameEs }}</template>
        </el-table-column>
        <el-table-column label="单价(含税)" prop="price" width="120" align="right" />
        <el-table-column label="数量" prop="quantity" width="80" align="center" />
        <el-table-column label="小计" prop="subtotalAmount" width="120" align="right" />
      </el-table>
    </el-dialog>
  </div>
</template>

<script setup name="MallOrder" lang="ts">
import { cancelOrder, completeOrder, getOrder, listOrder } from '@/api/mall/order';
import { OrderItemVO, OrderQuery, OrderVO } from '@/api/mall/order/types';
import { listStore } from '@/api/mall/store';
import { StoreVO } from '@/api/mall/store/types';
import { useLoading } from '@/hooks/async/useLoading';
import { useSearchReset } from '@/hooks/form/useSearchReset';
import { useSearchToggle } from '@/hooks/form/useSearchToggle';
import { useDict } from '@/utils/dict';
import { parseTime } from '@/utils/ruoyi';
import modal from '@/plugins/modal';

const { mall_order_status, mall_pay_type } = toRefs<any>(useDict('mall_order_status', 'mall_pay_type'));

const orderList = ref<OrderVO[]>([]);
const storeOptions = ref<StoreVO[]>([]);
const detailVisible = ref(false);
const detail = ref<OrderVO>();
const { loading, withLoading } = useLoading(true);
const { showSearch } = useSearchToggle();
const total = ref(0);

const queryFormRef = ref<ElFormInstance>();

const data = reactive<{ queryParams: OrderQuery }>({
  queryParams: {
    pageNum: 1,
    pageSize: 10,
    orderNo: undefined,
    storeId: undefined,
    status: undefined
  }
});
const { queryParams } = toRefs(data);

/** 加载门店供筛选 */
const getStoreOptions = async () => {
  const res = await listStore();
  storeOptions.value = res.data;
};

/** 查询订单列表 */
const getList = async () => {
  await withLoading(async () => {
    const res = await listOrder(queryParams.value);
    orderList.value = res.data?.rows;
    total.value = res.data?.total;
  });
};

/** 搜索按钮操作 */
const handleQuery = () => {
  queryParams.value.pageNum = 1;
  getList();
};

const { resetQuery } = useSearchReset({
  queryFormRef,
  queryParams,
  pageNumKey: 'pageNum',
  pageSizeKey: 'pageSize',
  initialPageSize: 10,
  afterReset: () => {
    handleQuery();
  }
});

/** 查看订单详情 */
const handleView = async (row: OrderVO) => {
  const res = await getOrder(row.orderId);
  detail.value = res.data;
  detailVisible.value = true;
};

/** 订单完成:客户已到店付款取货 */
const handleComplete = async (row: OrderVO) => {
  await modal.confirm('确认客户已在门店付款并取货,将订单"' + row.orderNo + '"标记为已完成？');
  await completeOrder(row.orderId);
  modal.msgSuccess('订单已完成');
  await getList();
};

/** 订单取消 */
const handleCancel = async (row: OrderVO) => {
  await modal.confirm('确认取消订单"' + row.orderNo + '"？取消后占用的库存将加回。');
  await cancelOrder(row.orderId);
  modal.msgSuccess('订单已取消');
  await getList();
};

onMounted(() => {
  getStoreOptions();
  getList();
});
</script>

<style lang="scss" scoped>
.pickup-code {
  font-size: 18px;
  font-weight: 600;
  letter-spacing: 2px;
}
</style>
