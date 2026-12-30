<template>
  <div class="p-2 page-shell credit-customer-page">
    <div class="search-wrap">
      <el-card shadow="hover" class="search-panel" :class="{ 'is-collapsed': !showSearch }">
        <template #header>
          <div class="panel-heading search-panel-toggle" @click.stop="showSearch = !showSearch">
            <div><h3>筛选条件</h3></div>
          </div>
        </template>
        <el-form ref="queryFormRef" :model="queryParams" :inline="true" class="query-form">
          <el-form-item label="客户编号" prop="customerNo">
            <el-input v-model="queryParams.customerNo" clearable placeholder="客户编号" @keyup.enter="handleQuery" />
          </el-form-item>
          <el-form-item label="申请ID" prop="applyId">
            <el-input v-model="queryParams.applyId" clearable @keyup.enter="handleQuery" />
          </el-form-item>
          <el-form-item v-if="canSearchSensitive" label="姓名/证件/手机"><el-input v-model="queryParams.customerName" clearable placeholder="敏感字段精确查询" /></el-form-item>
          <el-form-item label="客户状态" prop="bizStatus">
            <el-select v-model="queryParams.bizStatus" clearable placeholder="全部">
              <el-option v-for="item in customer_biz_status" :key="item.value" :label="item.label" :value="item.value" />
            </el-select>
          </el-form-item>
          <el-form-item label="创建时间"><el-date-picker v-model="dateRange" type="daterange" value-format="YYYY-MM-DD" start-placeholder="开始" end-placeholder="结束" /></el-form-item>
          <el-form-item>
            <el-button type="primary" icon="Search" @click="handleQuery">搜索</el-button>
            <el-button icon="Refresh" @click="resetQuery">重置</el-button>
          </el-form-item>
        </el-form>
        <el-alert v-if="!canSearchSensitive" type="info" :closable="false" title="姓名、证件、手机号等敏感字段需独立敏感详情权限；列表仅展示脱敏摘要。" />
      </el-card>
    </div>

    <el-card shadow="hover" class="table-panel">
      <template #header>
        <div class="toolbar-shell">
          <div class="table-heading"><h3>客户主档与申请快照</h3></div>
          <div class="toolbar-actions">
            <right-toolbar v-model:show-search="showSearch" :search="false" @query-table="getList" />
          </div>
        </div>
      </template>
      <el-table v-loading="loading" :data="list" border class="data-table" empty-text="暂无客户">
        <el-table-column label="快照ID" prop="id" width="100" />
        <el-table-column label="客户ID" prop="customerId" width="100" />
        <el-table-column label="申请ID" prop="applyId" width="100" />
        <el-table-column label="客户编号" prop="customerNo" min-width="150" />
        <el-table-column label="姓名（脱敏）" prop="customerName" min-width="130" />
        <el-table-column label="CURP（脱敏）" prop="curp" min-width="160" show-overflow-tooltip />
        <el-table-column label="手机号（脱敏）" prop="mobile" min-width="140" />
        <el-table-column label="KYC流程" width="110"><template #default="{ row }"><credit-status-tag :value="row.processStatus" /></template></el-table-column>
        <el-table-column label="客户状态" width="110"><template #default="{ row }"><dict-tag :options="customer_biz_status" :value="row.bizStatus" /></template></el-table-column>
        <el-table-column label="进件渠道" prop="registerChannel" width="110" />
        <el-table-column label="创建时间" width="170"><template #default="{ row }">{{ parseTime(row.createTime) }}</template></el-table-column>
        <el-table-column label="操作" width="80" fixed="right" align="center">
          <template #default="{ row }">
            <el-tooltip content="查看全景" placement="top">
              <el-button v-hasPermi="['credit:customer:query']" link type="primary" icon="View" @click="openDetail(row as CreditCustomerListItemVO)"></el-button>
            </el-tooltip>
          </template>
        </el-table-column>
      </el-table>
      <pagination v-show="total > 0" v-model:page="queryParams.pageNum" v-model:limit="queryParams.pageSize" :total="total" @pagination="getList" />
    </el-card>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, toRefs } from 'vue';
import { useRouter } from 'vue-router';
import auth from '@/plugins/auth';
import { useSearchToggle } from '@/hooks/form/useSearchToggle';
import { useDict } from '@/utils/dict';
import { parseTime } from '@/utils/ruoyi';
import { listCreditCustomer } from '@/api/credit/customer';
import type { CreditCustomerListItemVO, CreditCustomerQuery } from '@/api/credit/customer/types';
import CreditStatusTag from '@/views/credit/shared/components/CreditStatusTag.vue';
import { useCreditList } from '@/views/credit/shared/useCreditList';

const router = useRouter();
const { showSearch } = useSearchToggle();
const { customer_biz_status } = toRefs<any>(useDict('customer_biz_status'));
const canSearchSensitive = computed(() => auth.hasPermiOr(['credit:customer:sensitive']));
const { queryParams, queryFormRef, list, total, loading, dateRange, getList, handleQuery, resetQuery } =
  useCreditList<CreditCustomerQuery & Record<string, any>, CreditCustomerListItemVO>({
    initialQuery: { pageNum: 1, pageSize: 10, customerNo: '', customerName: '', applyId: '', bizStatus: '', params: {} },
    fetchList: query => listCreditCustomer(query)
  });

function openDetail(row: CreditCustomerListItemVO) {
  void router.push({ name: 'CreditCustomerDetail', params: { snapshotId: String(row.id) } });
}
onMounted(getList);
</script>
