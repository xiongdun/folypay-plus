<template>
  <div class="p-2 page-shell credit-repayment-page">
    <el-tabs v-model="activeTab" @tab-change="handleTabChange">
      <el-tab-pane v-if="can('credit:repay:apply:list')" label="还款申请" name="applies">
        <div class="search-wrap">
          <el-card shadow="hover" class="search-panel" :class="{ 'is-collapsed': !showSearchApply }">
            <template #header>
              <div class="panel-heading search-panel-toggle" @click.stop="showSearchApply = !showSearchApply">
                <div><h3>筛选条件</h3></div>
              </div>
            </template>
            <el-form ref="applyFormRef" :inline="true" :model="applyQuery" class="query-form">
              <el-form-item label="申请号"><el-input v-model="applyQuery.applyNo" clearable @keyup.enter="queryApplies" /></el-form-item>
              <el-form-item label="客户ID"><el-input v-model="applyQuery.customerId" clearable @keyup.enter="queryApplies" /></el-form-item>
              <el-form-item label="渠道"><el-select v-model="applyQuery.payChannel" clearable><el-option v-for="item in repay_channel" :key="item.value" :label="item.label" :value="item.value" /></el-select></el-form-item>
              <el-form-item label="扣款流程"><el-select v-model="applyQuery.processStatus" clearable><el-option v-for="item in credit_process_status" :key="item.value" :label="item.label" :value="item.value" /></el-select></el-form-item>
              <el-form-item label="核销状态"><el-input v-model="applyQuery.bizStatus" clearable placeholder="TO_VERIFY / VERIFIED" /></el-form-item>
              <el-form-item label="申请时间"><el-date-picker v-model="applyDateRange" type="daterange" value-format="YYYY-MM-DD" start-placeholder="开始" end-placeholder="结束" /></el-form-item>
              <el-form-item><el-button type="primary" icon="Search" @click="queryApplies">搜索</el-button><el-button icon="Refresh" @click="resetApplies">重置</el-button></el-form-item>
            </el-form>
          </el-card>
        </div>
        <el-card shadow="hover" class="table-panel">
          <template #header>
            <div class="toolbar-shell">
              <div class="table-heading"><h3>还款申请</h3></div>
              <div class="toolbar-actions">
                <right-toolbar v-model:show-search="showSearchApply" :search="false" @query-table="getApplyList" />
              </div>
            </div>
          </template>
          <el-table v-loading="applyLoading" :data="applyRows" border class="data-table" empty-text="暂无还款申请">
            <el-table-column label="申请号" prop="applyNo" min-width="180" />
            <el-table-column label="还款金额" min-width="140"><template #default="{ row }">{{ creditAmount(row.repayAmount, row.currency) }}</template></el-table-column>
            <el-table-column label="渠道" width="90"><template #default="{ row }"><dict-tag :options="repay_channel" :value="row.payChannel" /></template></el-table-column>
            <el-table-column label="扣款流程" width="115"><template #default="{ row }"><credit-status-tag :value="row.processStatus" /></template></el-table-column>
            <el-table-column label="核销状态" width="115"><template #default="{ row }"><credit-status-tag :value="row.bizStatus" /></template></el-table-column>
            <el-table-column label="还款时间" prop="repayTime" width="170" />
            <el-table-column label="核销时间" prop="verifyTime" width="170" />
            <el-table-column label="操作" width="80" fixed="right" align="center">
              <template #default="{ row }">
                <el-tooltip content="详情/核销" placement="top">
                  <el-button v-hasPermi="['credit:repay:apply:query']" link type="primary" icon="View" @click="openApply(row as RepayApplyVO)"></el-button>
                </el-tooltip>
              </template>
            </el-table-column>
          </el-table>
          <pagination v-show="applyTotal > 0" v-model:page="applyQuery.pageNum" v-model:limit="applyQuery.pageSize" :total="applyTotal" @pagination="getApplyList" />
        </el-card>
      </el-tab-pane>

      <el-tab-pane v-if="can('credit:repay:apply:list')" label="扣款成功待核销" name="pending">
        <el-card shadow="hover" class="table-panel">
          <template #header>
            <div class="toolbar-shell">
              <div class="table-heading"><h3>扣款成功待核销</h3></div>
              <div class="toolbar-actions">
                <right-toolbar :search="false" @query-table="getPendingList" />
              </div>
            </div>
          </template>
          <el-alert type="warning" :closable="false" title="渠道已成功但本地尚未核销：不代表期次已还或额度已恢复，应使用核销恢复入口。" />
          <el-table v-loading="pendingLoading" :data="pendingRows" border class="data-table" empty-text="暂无待核销申请">
            <el-table-column label="申请号" prop="applyNo" min-width="180" />
            <el-table-column label="还款金额" min-width="140"><template #default="{ row }">{{ creditAmount(row.repayAmount, row.currency) }}</template></el-table-column>
            <el-table-column label="支付流水" prop="paymentTransNo" min-width="160" />
            <el-table-column label="扣款流程" width="110"><template #default="{ row }"><credit-status-tag :value="row.processStatus" /></template></el-table-column>
            <el-table-column label="核销状态" width="110"><template #default="{ row }"><credit-status-tag :value="row.bizStatus" /></template></el-table-column>
            <el-table-column label="操作" width="80" fixed="right" align="center">
              <template #default="{ row }">
                <el-tooltip content="查看/恢复" placement="top">
                  <el-button v-hasPermi="['credit:repay:apply:query']" link type="primary" icon="View" @click="openApply(row as RepayApplyVO)"></el-button>
                </el-tooltip>
              </template>
            </el-table-column>
          </el-table>
          <pagination v-show="pendingTotal > 0" v-model:page="pendingQuery.pageNum" v-model:limit="pendingQuery.pageSize" :total="pendingTotal" @pagination="getPendingList" />
        </el-card>
      </el-tab-pane>

      <el-tab-pane v-if="can('credit:repay:schedule:list')" label="还款计划" name="schedules">
        <div class="search-wrap">
          <el-card shadow="hover" class="search-panel" :class="{ 'is-collapsed': !showSearchSchedule }">
            <template #header>
              <div class="panel-heading search-panel-toggle" @click.stop="showSearchSchedule = !showSearchSchedule">
                <div><h3>筛选条件</h3></div>
              </div>
            </template>
            <el-form ref="scheduleFormRef" :inline="true" :model="scheduleQuery" class="query-form">
              <el-form-item label="借据ID"><el-input v-model="scheduleQuery.loanContractId" clearable @keyup.enter="querySchedules" /></el-form-item>
              <el-form-item label="计划状态"><el-select v-model="scheduleQuery.bizStatus" clearable><el-option v-for="item in repay_schedule_status" :key="item.value" :label="item.label" :value="item.value" /></el-select></el-form-item>
              <el-form-item><el-button type="primary" icon="Search" @click="querySchedules">搜索</el-button><el-button icon="Refresh" @click="resetSchedules">重置</el-button></el-form-item>
            </el-form>
          </el-card>
        </div>
        <el-card shadow="hover" class="table-panel">
          <template #header>
            <div class="toolbar-shell">
              <div class="table-heading"><h3>还款计划</h3></div>
              <div class="toolbar-actions">
                <right-toolbar v-model:show-search="showSearchSchedule" :search="false" @query-table="getScheduleList" />
              </div>
            </div>
          </template>
          <el-table v-loading="scheduleLoading" :data="scheduleRows" border empty-text="暂无还款计划">
            <el-table-column label="借据ID" prop="loanContractId" width="90" /><el-table-column label="期次" prop="period" width="65" />
            <el-table-column label="到期日" prop="dueDate" width="170" />
            <el-table-column label="本金" prop="principal" width="95" /><el-table-column label="利息" prop="interest" width="90" /><el-table-column label="费用" prop="fee" width="85" /><el-table-column label="税费" prop="tax" width="85" /><el-table-column label="罚息" prop="overdueFee" width="95" />
            <el-table-column label="已还本金" prop="paidPrincipal" width="100" /><el-table-column label="已还利息" prop="paidInterest" width="100" /><el-table-column label="剩余" prop="remainAmount" width="100" />
            <el-table-column label="状态" width="105"><template #default="{ row }"><credit-status-tag :value="row.bizStatus" /></template></el-table-column>
            <el-table-column label="逾期天数" prop="overdueDays" width="90" />
          </el-table>
          <pagination v-show="scheduleTotal > 0" v-model:page="scheduleQuery.pageNum" v-model:limit="scheduleQuery.pageSize" :total="scheduleTotal" @pagination="getScheduleList" />
        </el-card>
      </el-tab-pane>

      <el-tab-pane v-if="can('credit:repay:schedule:list')" label="逾期计划" name="overdue">
        <el-card shadow="hover" class="table-panel">
          <template #header>
            <div class="toolbar-shell">
              <div class="table-heading"><h3>逾期计划</h3></div>
              <div class="toolbar-actions">
                <right-toolbar :search="false" @query-table="getOverdueList" />
              </div>
            </div>
          </template>
          <el-table v-loading="overdueLoading" :data="overdueRows" border class="data-table" empty-text="暂无逾期计划">
            <el-table-column label="借据ID" prop="loanContractId" width="90" /><el-table-column label="期次" prop="period" width="65" /><el-table-column label="到期日" prop="dueDate" width="170" />
            <el-table-column label="本金" prop="principal" width="100" /><el-table-column label="罚息" prop="overdueFee" width="100" /><el-table-column label="剩余应还" prop="remainAmount" width="110" />
            <el-table-column label="逾期天数" prop="overdueDays" width="100" /><el-table-column label="状态" width="100"><template #default="{ row }"><credit-status-tag :value="row.bizStatus" /></template></el-table-column>
            <el-table-column label="催收入口" width="100" fixed="right" align="center">
              <template #default="{ row }">
                <el-tooltip content="催收工作台" placement="top">
                  <el-button v-hasPermi="['credit:collection:query']" link type="primary" icon="Service" @click="openCollection(row.loanContractId)"></el-button>
                </el-tooltip>
              </template>
            </el-table-column>
          </el-table>
          <pagination v-show="overdueTotal > 0" v-model:page="overdueQuery.pageNum" v-model:limit="overdueQuery.pageSize" :total="overdueTotal" @pagination="getOverdueList" />
        </el-card>
      </el-tab-pane>

      <el-tab-pane v-if="can('credit:repay:record:list')" label="核销流水" name="records">
        <div class="search-wrap">
          <el-card shadow="hover" class="search-panel" :class="{ 'is-collapsed': !showSearchRecord }">
            <template #header>
              <div class="panel-heading search-panel-toggle" @click.stop="showSearchRecord = !showSearchRecord">
                <div><h3>筛选条件</h3></div>
              </div>
            </template>
            <el-form ref="recordFormRef" :inline="true" :model="recordQuery" class="query-form">
              <el-form-item label="借据ID"><el-input v-model="recordQuery.loanContractId" clearable @keyup.enter="queryRecords" /></el-form-item>
              <el-form-item label="支付渠道"><el-select v-model="recordQuery.payChannel" clearable><el-option v-for="item in repay_channel" :key="item.value" :label="item.label" :value="item.value" /></el-select></el-form-item>
              <el-form-item label="流水号"><el-input v-model="recordQuery.transNo" clearable @keyup.enter="queryRecords" /></el-form-item>
              <el-form-item><el-button type="primary" icon="Search" @click="queryRecords">搜索</el-button><el-button icon="Refresh" @click="resetRecords">重置</el-button></el-form-item>
            </el-form>
          </el-card>
        </div>
        <el-card shadow="hover" class="table-panel">
          <template #header>
            <div class="toolbar-shell">
              <div class="table-heading"><h3>核销流水</h3></div>
              <div class="toolbar-actions">
                <right-toolbar v-model:show-search="showSearchRecord" :search="false" @query-table="getRecordList" />
              </div>
            </div>
          </template>
          <el-table v-loading="recordLoading" :data="recordRows" border empty-text="暂无核销流水">
            <el-table-column label="流水ID" prop="recordId" width="90" /><el-table-column label="还款申请ID" prop="repayApplyId" width="110" /><el-table-column label="借据ID" prop="loanContractId" width="90" />
            <el-table-column label="还款总额" width="120"><template #default="{ row }">{{ creditAmount(row.amount, row.currency) }}</template></el-table-column>
            <el-table-column label="本金" prop="principalAmount" width="95" /><el-table-column label="利息" prop="interestAmount" width="95" /><el-table-column label="费用" prop="feeAmount" width="95" /><el-table-column label="税费" prop="taxAmount" width="95" /><el-table-column label="罚息" prop="overdueAmount" width="95" />
            <el-table-column label="渠道/流水" min-width="170"><template #default="{ row }">{{ row.payChannel || '-' }} / {{ row.transNo || '-' }}</template></el-table-column>
            <el-table-column label="还款时间" prop="repayTime" width="170" />
          </el-table>
          <pagination v-show="recordTotal > 0" v-model:page="recordQuery.pageNum" v-model:limit="recordQuery.pageSize" :total="recordTotal" @pagination="getRecordList" />
        </el-card>
      </el-tab-pane>
    </el-tabs>

  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref, toRefs } from 'vue';
import { useRouter } from 'vue-router';
import auth from '@/plugins/auth';
import { useSearchToggle } from '@/hooks/form/useSearchToggle';
import { useDict } from '@/utils/dict';
import {
  listCreditOverdueSchedule, listCreditPendingPosting, listCreditRepayApply,
  listCreditRepayRecord, listCreditRepaySchedule
} from '@/api/credit/repayment';
import type {
  CreditRepayApplyQuery, CreditRepayRecordQuery, CreditRepayScheduleQuery
} from '@/api/credit/repayment/types';
import type { RepayApplyVO } from '@/api/credit/common/types';
import { creditAmount } from '@/views/credit/shared/creditBusiness';
import { useCreditList } from '@/views/credit/shared/useCreditList';
import CreditStatusTag from '@/views/credit/shared/components/CreditStatusTag.vue';

const router = useRouter();
const { repay_channel, repay_schedule_status, credit_process_status } = toRefs<any>(
  useDict('repay_channel', 'repay_schedule_status', 'credit_process_status')
);
const activeTab = ref('applies');
const { showSearch: showSearchApply } = useSearchToggle();
const { showSearch: showSearchSchedule } = useSearchToggle();
const { showSearch: showSearchRecord } = useSearchToggle();
const can = (permission: string) => auth.hasPermiOr([permission]);

const {
  queryParams: applyQuery, queryFormRef: applyFormRef, list: applyRows, total: applyTotal,
  loading: applyLoading, dateRange: applyDateRange, getList: getApplyList, handleQuery: queryApplies,
  resetQuery: resetApplies
} = useCreditList<CreditRepayApplyQuery & Record<string, any>, RepayApplyVO>({
  initialQuery: { pageNum: 1, pageSize: 10, applyNo: '', customerId: '', payChannel: '', processStatus: '', bizStatus: '', params: {} },
  fetchList: query => listCreditRepayApply(query)
}) as any;

const pendingQuery = reactive<CreditRepayApplyQuery>({ pageNum: 1, pageSize: 10 });
const pendingRows = ref<RepayApplyVO[]>([]);
const pendingTotal = ref(0);
const pendingLoading = ref(false);
async function getPendingList() {
  if (!can('credit:repay:apply:list')) return;
  pendingLoading.value = true;
  try {
    const res = await listCreditPendingPosting(pendingQuery);
    pendingRows.value = res.data?.rows || [];
    pendingTotal.value = res.data?.total || 0;
  } finally {
    pendingLoading.value = false;
  }
}

const {
  queryParams: scheduleQuery, queryFormRef: scheduleFormRef, list: scheduleRows, total: scheduleTotal, loading: scheduleLoading,
  getList: getScheduleList, handleQuery: querySchedules, resetQuery: resetSchedules
} = useCreditList<CreditRepayScheduleQuery & Record<string, any>, Record<string, any>>({
  initialQuery: { pageNum: 1, pageSize: 10, loanContractId: '', bizStatus: '' },
  fetchList: query => listCreditRepaySchedule(query)
}) as any;

const overdueQuery = reactive<CreditRepayScheduleQuery>({ pageNum: 1, pageSize: 10 });
const overdueRows = ref<Record<string, any>[]>([]);
const overdueTotal = ref(0);
const overdueLoading = ref(false);
async function getOverdueList() {
  if (!can('credit:repay:schedule:list')) return;
  overdueLoading.value = true;
  try {
    const res = await listCreditOverdueSchedule(overdueQuery);
    overdueRows.value = res.data?.rows || [];
    overdueTotal.value = res.data?.total || 0;
  } finally {
    overdueLoading.value = false;
  }
}

const {
  queryParams: recordQuery, queryFormRef: recordFormRef, list: recordRows, total: recordTotal, loading: recordLoading,
  getList: getRecordList, handleQuery: queryRecords, resetQuery: resetRecords
} = useCreditList<CreditRepayRecordQuery & Record<string, any>, Record<string, any>>({
  initialQuery: { pageNum: 1, pageSize: 10, loanContractId: '', payChannel: '', transNo: '' },
  fetchList: query => listCreditRepayRecord(query)
}) as any;

function openApply(row: RepayApplyVO) {
  void router.push({ name: 'CreditRepayDetail', params: { repayApplyId: String(row.repayApplyId) } });
}

function openCollection(loanContractId: string | number) {
  void router.push({ name: 'CreditCollectionDetail', params: { loanContractId: String(loanContractId) } });
}
function handleTabChange(name: string | number) {
  if (name === 'pending') void getPendingList();
  if (name === 'schedules') void getScheduleList();
  if (name === 'overdue') void getOverdueList();
  if (name === 'records') void getRecordList();
}

onMounted(() => {
  if (can('credit:repay:apply:list')) void getApplyList();
});
</script>

<style scoped>
.search-wrap { margin-bottom: 12px !important; }
</style>
