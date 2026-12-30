<template>
  <div class="p-2 page-shell credit-intake-page">
    <div class="search-wrap">
      <el-card shadow="hover" class="search-panel" :class="{ 'is-collapsed': !showSearch }">
        <template #header>
          <div class="panel-heading search-panel-toggle" @click.stop="showSearch = !showSearch">
            <div><h3>筛选条件</h3></div>
          </div>
        </template>
        <el-form ref="queryFormRef" :model="queryParams" :inline="true" class="query-form">
          <el-form-item label="申请号"><el-input v-model="queryParams.applyNo" clearable @keyup.enter="handleQuery" /></el-form-item>
          <el-form-item label="商城订单号"><el-input v-model="queryParams.mallOrderNo" clearable @keyup.enter="handleQuery" /></el-form-item>
          <el-form-item label="合作方流水"><el-input v-model="queryParams.partnerReqNo" clearable @keyup.enter="handleQuery" /></el-form-item>
          <el-form-item label="流程状态">
            <el-select v-model="queryParams.processStatus" clearable placeholder="全部"><el-option v-for="item in credit_process_status" :key="item.value" :label="item.label" :value="item.value" /></el-select>
          </el-form-item>
          <el-form-item label="业务状态">
            <el-select v-model="queryParams.bizStatus" clearable placeholder="全部"><el-option v-for="item in bizStatusOptions" :key="item.value" :label="item.label" :value="item.value" /></el-select>
          </el-form-item>
          <el-form-item label="风险结果">
            <el-select v-model="queryParams.riskResult" clearable placeholder="全部"><el-option v-for="item in risk_result" :key="item.value" :label="item.label" :value="item.value" /></el-select>
          </el-form-item>
          <el-form-item label="最终结论">
            <el-select v-model="queryParams.riskFinalFlag" clearable placeholder="全部"><el-option label="最终" value="Y" /><el-option label="未决" value="N" /></el-select>
          </el-form-item>
          <el-form-item label="申请时间"><el-date-picker v-model="dateRange" type="daterange" value-format="YYYY-MM-DD" start-placeholder="开始" end-placeholder="结束" /></el-form-item>
          <el-form-item><el-button type="primary" icon="Search" @click="handleQuery">搜索</el-button><el-button icon="Refresh" @click="resetQuery">重置</el-button></el-form-item>
        </el-form>
      </el-card>
    </div>
    <el-card shadow="hover" class="table-panel">
      <template #header>
        <div class="toolbar-shell">
          <div class="table-heading"><h3>进件受理</h3></div>
          <div class="toolbar-actions">
            <right-toolbar v-model:show-search="showSearch" :search="false" @query-table="getList" />
          </div>
        </div>
      </template>
      <el-table v-loading="loading" :data="list" border class="data-table" empty-text="暂无进件">
        <el-table-column label="申请号" prop="applyNo" min-width="190" />
        <el-table-column label="客户ID" prop="customerId" width="95" />
        <el-table-column label="姓名" prop="customerName" min-width="120" show-overflow-tooltip />
        <el-table-column label="产品ID" prop="productId" width="95" />
        <el-table-column label="申请额度" min-width="140"><template #default="{ row }">{{ creditAmount(row.applyAmount, row.currency) }}</template></el-table-column>
        <el-table-column label="流程状态" width="120"><template #default="{ row }"><credit-status-tag :value="row.processStatus" /></template></el-table-column>
        <el-table-column label="业务状态" width="140"><template #default="{ row }"><credit-status-tag :value="row.bizStatus" /></template></el-table-column>
        <el-table-column label="风险结果" width="130"><template #default="{ row }"><dict-tag :options="risk_result" :value="row.riskResult" /><span v-if="row.riskFinalFlag === 'Y'">（最终）</span></template></el-table-column>
        <el-table-column label="商城订单号" prop="mallOrderNo" min-width="150" show-overflow-tooltip />
        <el-table-column label="申请时间" width="170"><template #default="{ row }">{{ parseTime(row.createTime) }}</template></el-table-column>
        <el-table-column label="操作" width="80" fixed="right" align="center">
          <template #default="{ row }">
            <el-tooltip content="详情" placement="top">
              <el-button v-hasPermi="['credit:intake:query']" link type="primary" icon="View" @click="openDetail(row as CreditApplyVO)"></el-button>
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
import { useSearchToggle } from '@/hooks/form/useSearchToggle';
import { useDict } from '@/utils/dict';
import { parseTime } from '@/utils/ruoyi';
import { listCreditIntake } from '@/api/credit/intake';
import type { CreditIntakeQuery } from '@/api/credit/intake/types';
import type { CreditApplyVO } from '@/api/credit/common/types';
import { creditAmount, creditGrantBizStatusOptions } from '@/views/credit/shared/creditBusiness';
import { useCreditList } from '@/views/credit/shared/useCreditList';
import CreditStatusTag from '@/views/credit/shared/components/CreditStatusTag.vue';

const router = useRouter();
const { showSearch } = useSearchToggle();
const { credit_process_status, credit_grant_biz_status, risk_result } = toRefs<any>(
  useDict('credit_process_status', 'credit_grant_biz_status', 'risk_result')
);
const bizStatusOptions = computed(() => creditGrantBizStatusOptions(credit_grant_biz_status.value));
const { queryParams, queryFormRef, list, total, loading, dateRange, getList, handleQuery, resetQuery } =
  useCreditList<CreditIntakeQuery & Record<string, any>, CreditApplyVO>({
    initialQuery: { pageNum: 1, pageSize: 10, applyNo: '', mallOrderNo: '', partnerReqNo: '', processStatus: '', bizStatus: '', riskResult: '', riskFinalFlag: '', params: {} },
    fetchList: query => listCreditIntake(query)
  });

function openDetail(row: CreditApplyVO) {
  void router.push({ name: 'CreditIntakeDetail', params: { applyId: String(row.applyId) } });
}
onMounted(getList);
</script>
