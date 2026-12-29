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

    <el-dialog v-model="detailVisible" title="还款申请详情与核销" width="980px" destroy-on-close>
      <div v-loading="detailLoading">
        <template v-if="detail">
          <el-alert v-if="detail.apply.processStatus === 'SUCCESS' && detail.apply.bizStatus === 'TO_VERIFY'" type="warning" :closable="false" title="扣款成功但未核销：期次仍未还，额度仍未恢复；可使用核销恢复。" />
          <el-alert v-if="postingFailureMessage" type="error" :closable="false" :title="postingFailureMessage" />
          <el-alert v-if="canCancelApply" type="info" :closable="false" title="该申请尚未创建支付交易或仅有失败/过期交易，未发生有效扣款；如为重复或无效申请，可作废关闭，不影响还款计划与额度。" />
          <el-alert v-else-if="detail.apply.processStatus !== 'SUCCESS' && detail.apply.bizStatus !== 'VERIFIED'" type="info" :closable="false" title="扣款流程未成功，不能直接核销或标记成功；可经统一支付交易恢复/查单。" />
          <el-descriptions :column="3" border class="section-gap">
            <el-descriptions-item label="申请号">{{ detail.apply.applyNo }}</el-descriptions-item>
            <el-descriptions-item label="还款金额">{{ creditAmount(detail.apply.repayAmount, detail.apply.currency) }}</el-descriptions-item>
            <el-descriptions-item label="期限/期次">{{ detail.apply.periodNo ?? '按顺序' }}</el-descriptions-item>
            <el-descriptions-item label="扣款流程">{{ creditStatusLabel(detail.apply.processStatus) }}</el-descriptions-item>
            <el-descriptions-item label="核销状态">{{ creditStatusLabel(detail.apply.bizStatus) }}</el-descriptions-item>
            <el-descriptions-item label="OXXO参考号">{{ detail.apply.oxxoReference || '-' }}</el-descriptions-item>
            <el-descriptions-item label="借据">{{ detail.loanContract?.billNo || detail.apply.loanContractId }}</el-descriptions-item>
            <el-descriptions-item label="支付流水">{{ detail.apply.paymentTransNo || '-' }}</el-descriptions-item>
            <el-descriptions-item label="读取版本">{{ detail.applyVersion || '-' }}</el-descriptions-item>
          </el-descriptions>
          <div class="dialog-actions">
            <el-button v-hasPermi="['credit:repay:apply:deduct']" type="primary" :loading="acting" @click="deduct">发起/恢复扣款</el-button>
            <el-button v-hasPermi="['credit:repay:apply:verify']" type="warning" :loading="acting" :disabled="detail.apply.processStatus !== 'SUCCESS'" @click="verify">核销恢复</el-button>
            <el-button v-if="canCancelApply" v-hasPermi="['credit:repay:apply:deduct']" type="danger" plain :loading="acting" @click="cancelApply">作废申请</el-button>
            <el-button v-if="detail.paymentOrders.length" v-hasPermi="['credit:payment:order:query']" @click="goPayments">支付运营查单</el-button>
          </div>
          <h4 class="sub-title">关联还款计划</h4>
          <el-table :data="detail.schedules" border size="small">
            <el-table-column label="期次" prop="period" width="65" /><el-table-column label="到期日" prop="dueDate" width="170" /><el-table-column label="本金" prop="principal" width="95" /><el-table-column label="利息" prop="interest" width="90" /><el-table-column label="费用" prop="fee" width="85" /><el-table-column label="税费" prop="tax" width="85" /><el-table-column label="罚息" prop="overdueFee" width="90" /><el-table-column label="剩余" prop="remainAmount" width="95" /><el-table-column label="状态" width="100"><template #default="{ row }"><credit-status-tag :value="row.bizStatus" /></template></el-table-column>
          </el-table>
          <h4 class="sub-title">支付流水 / 核销明细</h4>
          <el-table :data="detail.paymentOrders" border size="small" class="data-table">
            <el-table-column label="支付单号" prop="paymentNo" min-width="165" /><el-table-column label="请求号" prop="businessRequestNo" min-width="155" /><el-table-column label="金额" prop="amount" width="105" /><el-table-column label="渠道状态" width="125"><template #default="{ row }"><credit-status-tag :value="row.status" /></template></el-table-column><el-table-column label="本地核销" prop="localPostingStatus" width="125" /><el-table-column label="入账错误" min-width="180"><template #default="{ row }">{{ row.postingError || '-' }}</template></el-table-column><el-table-column label="人工核对" width="170"><template #default="{ row }">{{ manualReviewStatusLabel(row.manualReviewStatus) }}</template></el-table-column><el-table-column label="人工核对原因" min-width="180"><template #default="{ row }">{{ row.manualReviewReason || '-' }}</template></el-table-column>
            <el-table-column label="操作" width="110" fixed="right" align="center">
              <template #default="{ row }">
                <el-tooltip v-if="canRecoverPayment(row as CreditPaymentOrderVO)" content="查单恢复" placement="top">
                  <el-button
                    v-hasPermi="['credit:payment:order:recover']"
                    link
                    type="warning"
                    icon="Search"
                    :loading="acting"
                    @click="recoverPayment(row as CreditPaymentOrderVO)"
                  ></el-button>
                </el-tooltip>
                <el-tooltip v-if="canRetryPaymentPosting(row as CreditPaymentOrderVO)" content="重试本地联动" placement="top">
                  <el-button
                    v-hasPermi="['credit:payment:order:retry-posting']"
                    link
                    type="primary"
                    icon="RefreshRight"
                    :loading="acting"
                    @click="retryPaymentPosting(row as CreditPaymentOrderVO)"
                  ></el-button>
                </el-tooltip>
              </template>
            </el-table-column>
          </el-table>
          <el-table :data="detail.records" border size="small" class="section-gap">
            <el-table-column label="核销流水ID" prop="recordId" width="110" /><el-table-column label="本金" prop="principalAmount" width="95" /><el-table-column label="利息" prop="interestAmount" width="95" /><el-table-column label="费用" prop="feeAmount" width="95" /><el-table-column label="税费" prop="taxAmount" width="95" /><el-table-column label="罚息" prop="overdueAmount" width="95" /><el-table-column label="核销时间" prop="repayTime" width="170" />
          </el-table>
        </template>
      </div>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref, toRefs } from 'vue';
import { useRouter } from 'vue-router';
import { ElMessageBox } from 'element-plus';
import modal from '@/plugins/modal';
import auth from '@/plugins/auth';
import { useSearchToggle } from '@/hooks/form/useSearchToggle';
import { useDict } from '@/utils/dict';
import {
  cancelCreditRepay, deductCreditRepay, getCreditRepay, listCreditOverdueSchedule, listCreditPendingPosting,
  listCreditRepayApply, listCreditRepayRecord, listCreditRepaySchedule, verifyCreditRepay
} from '@/api/credit/repayment';
import { recoverPaymentOrder, retryPaymentOrderPosting } from '@/api/credit/payment';
import type { CreditPaymentOrderVO } from '@/api/credit/payment/types';
import type {
  CreditRepayApplyQuery, CreditRepayDetailVO, CreditRepayRecordQuery, CreditRepayScheduleQuery
} from '@/api/credit/repayment/types';
import type { RepayApplyVO } from '@/api/credit/common/types';
import { creditAmount, creditStatusLabel } from '@/views/credit/shared/creditBusiness';
import { useCreditList } from '@/views/credit/shared/useCreditList';
import CreditStatusTag from '@/views/credit/shared/components/CreditStatusTag.vue';
import { IdempotentRequestIds, manualReviewStatusLabel } from '@/views/credit/payment/paymentBusiness';

const router = useRouter();
const { repay_channel, repay_schedule_status, credit_process_status } = toRefs<any>(
  useDict('repay_channel', 'repay_schedule_status', 'credit_process_status')
);
const activeTab = ref('applies');
const { showSearch: showSearchApply } = useSearchToggle();
const { showSearch: showSearchSchedule } = useSearchToggle();
const { showSearch: showSearchRecord } = useSearchToggle();
const acting = ref(false);
const detailVisible = ref(false);
const detailLoading = ref(false);
const detail = ref<CreditRepayDetailVO>();
const requestIds = new IdempotentRequestIds();
const can = (permission: string) => auth.hasPermiOr([permission]);
const canCancelApply = computed(() => {
  const apply = detail.value?.apply;
  if (!apply || !['PENDING', 'FAIL'].includes(apply.processStatus || '') || apply.bizStatus !== 'TO_VERIFY') return false;
  return (detail.value?.paymentOrders || []).every(order => ['FAILED', 'EXPIRED'].includes(order.status || ''));
});
const postingFailureMessage = computed(() => {
  const failed = detail.value?.paymentOrders?.find(order => order.localPostingStatus === 'FAILED' && order.postingError);
  return failed ? `本地入账/核销失败：${failed.postingError}。系统不允许强制核销；如原期次已由其他还款结清，请按支付运营对账人工核对处理。` : '';
});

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

async function openApply(row: RepayApplyVO) {
  detailVisible.value = true;
  detailLoading.value = true;
  try {
    detail.value = (await getCreditRepay(row.repayApplyId)).data;
  } catch {
    modal.msgError('还款详情加载失败');
  } finally {
    detailLoading.value = false;
  }
}

async function reloadAfterAction() {
  if (detail.value?.apply?.repayApplyId) {
    detail.value = (await getCreditRepay(detail.value.apply.repayApplyId)).data;
  }
  await Promise.all([getApplyList(), getPendingList(), getScheduleList(), getOverdueList(), getRecordList()]);
}

async function verify() {
  if (!detail.value || acting.value) return;
  try {
    const result = await ElMessageBox.prompt('核销恢复原因（必填）', '还款核销恢复', {
      inputValidator: value => (value && value.trim() ? true : '原因不能为空')
    });
    acting.value = true;
    const id = String(detail.value.apply.repayApplyId);
    const scope = `repay-verify:${id}`;
    await verifyCreditRepay(id, {
      requestId: requestIds.get(scope, 'credit-repay'),
      expectedVersion: detail.value.applyVersion || '',
      reason: result.value.trim()
    });
    requestIds.clear(scope);
    modal.msgSuccess('核销命令已处理，正在回查计划、额度与结清状态');
    await reloadAfterAction();
  } catch (error: any) {
    if (error !== 'cancel' && error !== 'close') modal.msgError('核销恢复失败，可使用同一请求号重试；不会重复生成核销流水');
  } finally {
    acting.value = false;
  }
}

async function deduct() {
  if (!detail.value || acting.value) return;
  try {
    const result = await ElMessageBox.prompt('发起/恢复扣款原因（必填）', '还款扣款', {
      inputValidator: value => (value && value.trim() ? true : '原因不能为空')
    });
    acting.value = true;
    const id = String(detail.value.apply.repayApplyId);
    const scope = `repay-deduct:${id}`;
    await deductCreditRepay(id, {
      requestId: requestIds.get(scope, 'credit-repay'),
      expectedVersion: detail.value.applyVersion || '',
      reason: result.value.trim()
    });
    requestIds.clear(scope);
    modal.msgSuccess('扣款指令已提交，正在回查实际支付/核销状态');
    await reloadAfterAction();
  } catch (error: any) {
    if (error !== 'cancel' && error !== 'close') modal.msgError('扣款指令失败，请到支付运营按原交易查单，不直接标记成功');
  } finally {
    acting.value = false;
  }
}

async function cancelApply() {
  if (!detail.value || acting.value) return;
  try {
    const result = await ElMessageBox.prompt('作废原因（必填）', '作废还款申请', {
      inputValidator: value => (value && value.trim() ? true : '原因不能为空')
    });
    acting.value = true;
    const id = String(detail.value.apply.repayApplyId);
    const scope = `repay-cancel:${id}`;
    await cancelCreditRepay(id, {
      requestId: requestIds.get(scope, 'credit-repay'),
      expectedVersion: detail.value.applyVersion || '',
      reason: result.value.trim()
    });
    requestIds.clear(scope);
    modal.msgSuccess('还款申请已作废，未修改还款计划与额度');
    await reloadAfterAction();
  } catch (error: any) {
    if (error !== 'cancel' && error !== 'close') modal.msgError('作废失败，请刷新后重试');
  } finally {
    acting.value = false;
  }
}

function canRetryPaymentPosting(order: CreditPaymentOrderVO) {
  return order.status === 'SUCCESS' && order.localPostingStatus !== 'POSTED';
}

function canRecoverPayment(order: CreditPaymentOrderVO) {
  return order.status !== 'SUCCESS' && !['FAILED', 'EXPIRED'].includes(order.status || '');
}

async function retryPaymentPosting(order: CreditPaymentOrderVO) {
  if (acting.value) return;
  try {
    await modal.confirm(`仅重试渠道最终成功交易 ${order.paymentNo || order.paymentOrderId} 的本地账务/核销联动？不会更改渠道结果或重复扣款。`);
  } catch {
    return;
  }
  acting.value = true;
  try {
    const response = await retryPaymentOrderPosting(order.paymentOrderId);
    const updated = response.data;
    if (updated?.status === 'SUCCESS' && updated?.localPostingStatus === 'POSTED') {
      modal.msgSuccess('本地联动已重试并完成入账/核销');
    } else {
      modal.msgError(`本地联动仍未完成：${updated?.postingError || '请查看支付流水入账错误'}`);
    }
    await reloadAfterAction();
  } catch (error: any) {
    if (error !== 'cancel' && error !== 'close') modal.msgError('本地联动重试失败，请查看入账错误摘要');
  } finally {
    acting.value = false;
  }
}

async function recoverPayment(order: CreditPaymentOrderVO) {
  if (acting.value) return;
  try {
    await modal.confirm(`按原支付交易 ${order.paymentNo || order.paymentOrderId} 查单恢复？不会重发资金请求，也不会直接修改为成功。`);
  } catch {
    return;
  }
  acting.value = true;
  try {
    const response = await recoverPaymentOrder(order.paymentOrderId);
    const updated = response.data;
    if (updated?.status === 'SUCCESS' && updated?.localPostingStatus === 'FAILED') {
      modal.msgError(`查单确认渠道成功，但本地入账仍未完成：${updated.postingError || '请查看支付流水入账错误'}`);
    } else {
      modal.msgSuccess('已按原交易查单恢复，请以最新状态为准');
    }
    await reloadAfterAction();
  } catch (error: any) {
    if (error !== 'cancel' && error !== 'close') modal.msgError('查单恢复失败，请稍后重试');
  } finally {
    acting.value = false;
  }
}

function openCollection(loanContractId: string | number) {
  void router.push({ name: 'CreditCollectionDetail', params: { loanContractId: String(loanContractId) } });
}
function goPayments() {
  const businessNo = detail.value?.apply?.applyNo;
  void router.push({ path: '/credit/payment', query: businessNo ? { businessNo } : {} });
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
.section-gap { margin-top: 12px; }
.dialog-actions { display: flex; gap: 8px; flex-wrap: wrap; margin-top: 12px; }
.sub-title { margin: 16px 0 8px; }
</style>
