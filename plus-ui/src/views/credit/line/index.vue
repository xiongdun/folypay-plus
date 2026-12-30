<template>
  <div class="p-2 page-shell credit-line-page">
    <div class="search-wrap">
      <el-card shadow="hover" class="search-panel" :class="{ 'is-collapsed': !showSearch }">
        <template #header>
          <div class="panel-heading search-panel-toggle" @click.stop="showSearch = !showSearch">
            <div><h3>筛选条件</h3></div>
          </div>
        </template>
        <el-form ref="queryFormRef" :model="queryParams" :inline="true" class="query-form">
          <el-form-item label="额度ID"><el-input v-model="queryParams.lineId" clearable @keyup.enter="handleQuery" /></el-form-item>
          <el-form-item label="客户ID"><el-input v-model="queryParams.customerId" clearable @keyup.enter="handleQuery" /></el-form-item>
          <el-form-item label="授信合同ID"><el-input v-model="queryParams.creditContractId" clearable @keyup.enter="handleQuery" /></el-form-item>
          <el-form-item label="额度状态"><el-select v-model="queryParams.bizStatus" clearable placeholder="全部"><el-option v-for="item in credit_line_status" :key="item.value" :label="item.label" :value="item.value" /></el-select></el-form-item>
          <el-form-item label="创建时间"><el-date-picker v-model="dateRange" type="daterange" value-format="YYYY-MM-DD" start-placeholder="开始" end-placeholder="结束" /></el-form-item>
          <el-form-item><el-button type="primary" icon="Search" @click="handleQuery">搜索</el-button><el-button icon="Refresh" @click="resetQuery">重置</el-button></el-form-item>
        </el-form>
      </el-card>
    </div>
    <el-card shadow="hover" class="table-panel">
      <template #header>
        <div class="toolbar-shell">
          <div class="table-heading"><h3>额度账户</h3></div>
          <div class="toolbar-actions">
            <right-toolbar v-model:show-search="showSearch" :search="false" @query-table="getList" />
          </div>
        </div>
      </template>
      <el-table v-loading="loading" :data="list" border class="data-table" empty-text="暂无额度账户">
        <el-table-column label="额度ID" prop="lineId" width="90" />
        <el-table-column label="授信合同ID" prop="creditContractId" width="115" />
        <el-table-column label="客户ID" prop="customerId" width="90" />
        <el-table-column label="总额度" min-width="140"><template #default="{ row }">{{ creditAmount(row.totalAmount, row.currency) }}</template></el-table-column>
        <el-table-column label="已用额度" min-width="140"><template #default="{ row }">{{ creditAmount(row.usedAmount) }}</template></el-table-column>
        <el-table-column label="可用额度" min-width="140"><template #default="{ row }">{{ creditAmount(row.availableAmount) }}</template></el-table-column>
        <el-table-column label="冻结额度" min-width="140"><template #default="{ row }">{{ creditAmount(row.frozenAmount) }}</template></el-table-column>
        <el-table-column label="状态" width="100"><template #default="{ row }"><credit-status-tag :value="row.bizStatus" /></template></el-table-column>
        <el-table-column label="版本" prop="version" width="80" />
        <el-table-column label="操作" width="80" fixed="right" align="center">
          <template #default="{ row }">
            <el-tooltip content="详情/命令" placement="top">
              <el-button v-hasPermi="['credit:grant:line:query']" link type="primary" icon="View" @click="openDetail(row as CreditLineVO)"></el-button>
            </el-tooltip>
          </template>
        </el-table-column>
      </el-table>
      <pagination v-show="total > 0" v-model:page="queryParams.pageNum" v-model:limit="queryParams.pageSize" :total="total" @pagination="getList" />
    </el-card>
  </div>
</template>

<script setup lang="ts">
import { onMounted, toRefs } from 'vue';
import { useRouter } from 'vue-router';
import { useSearchToggle } from '@/hooks/form/useSearchToggle';
import { useDict } from '@/utils/dict';
import { listCreditLine } from '@/api/credit/line';
import type { CreditLineQuery } from '@/api/credit/line/types';
import type { CreditLineVO } from '@/api/credit/common/types';
import { creditAmount } from '@/views/credit/shared/creditBusiness';
import { useCreditList } from '@/views/credit/shared/useCreditList';
import CreditStatusTag from '@/views/credit/shared/components/CreditStatusTag.vue';

const router = useRouter();
const { showSearch } = useSearchToggle();
const { credit_line_status } = toRefs<any>(useDict('credit_line_status'));
const { queryParams, queryFormRef, list, total, loading, dateRange, getList, handleQuery, resetQuery } =
  useCreditList<CreditLineQuery & Record<string, any>, CreditLineVO>({
    initialQuery: { pageNum: 1, pageSize: 10, customerId: '', creditContractId: '', bizStatus: '', params: {} },
    fetchList: query => listCreditLine(query)
  });

function openDetail(row: CreditLineVO) {
  void router.push({ name: 'CreditLineDetail', params: { lineId: String(row.lineId) } });
}
onMounted(getList);
</script>
