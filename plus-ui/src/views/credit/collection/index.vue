<template>
  <div class="p-2 page-shell credit-collection-page">
    <div class="search-wrap">
      <el-card shadow="hover" class="search-panel" :class="{ 'is-collapsed': !showSearch }">
        <template #header>
          <div class="panel-heading search-panel-toggle" @click.stop="showSearch = !showSearch">
            <div><h3>筛选条件</h3></div>
          </div>
        </template>
        <el-form ref="queryFormRef" :model="queryParams" :inline="true" class="query-form">
          <el-form-item label="借据号"><el-input v-model="queryParams.billNo" clearable @keyup.enter="handleQuery" /></el-form-item>
          <el-form-item label="负责人"><el-input v-model="queryParams.ownerId" clearable @keyup.enter="handleQuery" /></el-form-item>
          <el-form-item label="案件状态"><el-select v-model="queryParams.caseStatus" clearable placeholder="全部"><el-option label="未领取" value="UNASSIGNED" /><el-option v-for="item in credit_collection_case_status" :key="item.value" :label="item.label" :value="item.value" /></el-select></el-form-item>
          <el-form-item label="排序"><el-select v-model="queryParams.sortField" clearable placeholder="逾期日最早"><el-option label="逾期金额" value="overdueAmount" /><el-option label="下次跟进" value="nextFollowTime" /><el-option label="承诺还款" value="promiseDate" /></el-select></el-form-item>
          <el-form-item><el-button type="primary" icon="Search" @click="handleQuery">搜索</el-button><el-button icon="Refresh" @click="resetQuery">重置</el-button></el-form-item>
        </el-form>
      </el-card>
    </div>
    <el-card shadow="hover" class="table-panel">
      <template #header>
        <div class="toolbar-shell">
          <div class="table-heading"><h3>逾期催收工作队列</h3></div>
          <div class="toolbar-actions">
            <el-button v-hasPermi="['credit:collection:strategy']" type="warning" @click="openStrategies">分案策略</el-button>
            <el-button v-hasPermi="['credit:collection:list']" type="primary" @click="openPerformance">催收绩效</el-button>
            <right-toolbar v-model:show-search="showSearch" :search="false" @query-table="getList" />
          </div>
        </div>
      </template>
      <el-alert type="info" :closable="false" title="队列按逾期计划聚合；人工登记不代表短信/WhatsApp 已发送。系统不展示供应商发送成功回执。" />
      <el-table v-loading="loading" :data="list" border class="data-table" empty-text="暂无逾期借据">
        <el-table-column label="借据号" prop="billNo" min-width="170" /><el-table-column label="借据ID" prop="loanContractId" width="85" /><el-table-column label="客户ID" prop="customerId" width="85" />
        <el-table-column label="逾期期数" prop="overdueScheduleCount" width="90" />
        <el-table-column label="逾期金额" min-width="135"><template #default="{ row }">{{ creditAmount(row.overdueAmount, row.currency) }}</template></el-table-column>
        <el-table-column label="最长逾期天数" prop="maxOverdueDays" width="115" /><el-table-column label="最早应还" prop="earliestDueDate" width="170" />
        <el-table-column label="承诺还款" prop="latestPromiseDate" width="170" /><el-table-column label="下次跟进" prop="nextFollowTime" width="170" />
        <el-table-column label="负责人 / 状态" min-width="170"><template #default="{ row }"><credit-status-tag :value="row.caseStatus || 'OPEN'" /> {{ row.ownerName || row.ownerId || '未领取' }}</template></el-table-column>
        <el-table-column label="操作" width="140" fixed="right" align="center">
          <template #default="{ row }">
            <el-tooltip content="详情/跟进" placement="top">
              <el-button v-hasPermi="['credit:collection:query']" link type="primary" icon="View" @click="openDetail(row as CreditCollectionQueueItemVO)"></el-button>
            </el-tooltip>
            <el-tooltip v-if="!row.ownerId" content="领取" placement="top">
              <el-button v-hasPermi="['credit:collection:claim']" link type="success" icon="Pointer" :loading="actingId === row.loanContractId" @click="claim(row as CreditCollectionQueueItemVO)"></el-button>
            </el-tooltip>
            <el-tooltip content="分派" placement="top">
              <el-button v-hasPermi="['credit:collection:assign']" link type="warning" icon="Share" @click="assign(row as CreditCollectionQueueItemVO)"></el-button>
            </el-tooltip>
          </template>
        </el-table-column>
      </el-table>
      <pagination v-show="total > 0" v-model:page="queryParams.pageNum" v-model:limit="queryParams.pageSize" :total="total" @pagination="getList" />
    </el-card>

    <el-dialog v-model="strategyVisible" title="催收分案策略版本" width="760px" append-to-body>
      <el-alert
        title="分案策略按版本与条件路由，容量满时转派或转队列；重复事件不会重复建案。"
        type="info"
        :closable="false"
        class="mb-3"
      />
      <el-form :model="strategyForm" label-width="120px">
        <el-row :gutter="16">
          <el-col :span="12"><el-form-item label="策略编码" required><el-input v-model="strategyForm.strategyCode" /></el-form-item></el-col>
          <el-col :span="12"><el-form-item label="版本" required><el-input v-model="strategyForm.versionNo" /></el-form-item></el-col>
          <el-col :span="12"><el-form-item label="目标类型"><el-select v-model="strategyForm.targetOwnerType"><el-option label="内部" value="INTERNAL" /><el-option label="委外" value="AGENCY" /></el-select></el-form-item></el-col>
          <el-col :span="12"><el-form-item label="目标队列"><el-input v-model="strategyForm.targetQueueCode" /></el-form-item></el-col>
          <el-col :span="12"><el-form-item label="目标负责人"><el-input v-model="strategyForm.targetOwnerId" /></el-form-item></el-col>
          <el-col :span="12"><el-form-item label="最大容量"><el-input-number v-model="strategyForm.maxCapacity" :min="0" /></el-form-item></el-col>
          <el-col :span="12"><el-form-item label="优先级"><el-input-number v-model="strategyForm.priority" :min="0" /></el-form-item></el-col>
          <el-col :span="12"><el-form-item label="条件 JSON" required><el-input v-model="strategyForm.conditionJson" /></el-form-item></el-col>
        </el-row>
        <el-button v-hasPermi="['credit:collection:strategy']" type="primary" :loading="acting" @click="saveStrategy">保存策略版本</el-button>
      </el-form>
      <el-table :data="strategies" border class="mt-3 data-table">
        <el-table-column label="编码" prop="strategyCode" />
        <el-table-column label="版本" prop="versionNo" width="80" />
        <el-table-column label="目标" width="190"><template #default="{ row }">{{ row.targetOwnerType }} / {{ row.targetOwnerId || row.targetQueueCode }}</template></el-table-column>
        <el-table-column label="容量" prop="maxCapacity" width="80" />
        <el-table-column label="优先级" prop="priority" width="80" />
        <el-table-column label="状态" prop="strategyStatus" width="100" />
        <el-table-column label="操作" width="80" fixed="right" align="center">
          <template #default="{ row }">
            <el-tooltip v-if="row.strategyStatus !== 'ACTIVE'" content="启用" placement="top">
              <el-button v-hasPermi="['credit:collection:strategy']" link type="success" icon="CircleCheck" @click="activateStrategy(row as CreditCollectionAssignStrategyVO)"></el-button>
            </el-tooltip>
          </template>
        </el-table-column>
      </el-table>
    </el-dialog>

    <el-dialog v-model="performanceVisible" title="催收绩效与下钻" width="920px" append-to-body>
      <el-form inline>
        <el-form-item label="维度">
          <el-select v-model="performanceQuery.dimension" style="width: 150px">
            <el-option label="催收员" value="COLLECTOR" />
            <el-option label="团队" value="TEAM" />
            <el-option label="委外机构" value="AGENCY" />
          </el-select>
        </el-form-item>
        <el-form-item label="开始"><el-date-picker v-model="performanceQuery.fromTime" type="datetime" value-format="YYYY-MM-DD HH:mm:ss" /></el-form-item>
        <el-form-item label="结束"><el-date-picker v-model="performanceQuery.toTime" type="datetime" value-format="YYYY-MM-DD HH:mm:ss" /></el-form-item>
        <el-form-item><el-button type="primary" @click="loadPerformance">查询绩效</el-button></el-form-item>
      </el-form>
      <el-table :data="performanceRows" border class="data-table">
        <el-table-column label="分组" prop="groupKey" />
        <el-table-column label="案件数" prop="caseCount" />
        <el-table-column label="联系率" prop="contactRate" />
        <el-table-column label="承诺率" prop="promiseRate" />
        <el-table-column label="兑现率" prop="keptRate" />
        <el-table-column label="回收率" prop="recoveryRate" />
        <el-table-column label="投诉率" prop="complaintRate" />
        <el-table-column label="平均处理(小时)" prop="averageHandleHours" />
        <el-table-column label="操作" width="80" fixed="right" align="center">
          <template #default="{ row }">
            <el-tooltip content="下钻明细" placement="top">
              <el-button link type="primary" icon="View" @click="drillDown(row as CollectionPerformanceVO)"></el-button>
            </el-tooltip>
          </template>
        </el-table-column>
      </el-table>
      <el-table v-if="drilldown.length" :data="drilldown" border class="mt-3">
        <el-table-column label="案件ID" prop="caseId" width="100" />
        <el-table-column label="借据脱敏" prop="loanContractRef" />
        <el-table-column label="客户脱敏" prop="customerRef" />
        <el-table-column label="负责人" prop="ownerId" />
        <el-table-column label="状态" prop="caseStatus" />
        <el-table-column label="联系脱敏" prop="contactMasked" />
        <el-table-column label="逾期金额" prop="overdueAmount" />
        <el-table-column label="回收金额" prop="recoveredAmount" />
      </el-table>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { onMounted, ref, toRefs } from 'vue';
import { useRouter } from 'vue-router';
import { ElMessageBox } from 'element-plus';
import modal from '@/plugins/modal';
import { useSearchToggle } from '@/hooks/form/useSearchToggle';
import { useDict } from '@/utils/dict';
import {
  activateCreditCollectionStrategy,
  assignCreditCollection,
  claimCreditCollection,
  drillDownCollectionPerformance,
  listCollectionPerformance,
  listCreditCollectionQueue,
  listCreditCollectionStrategies,
  saveCreditCollectionStrategy
} from '@/api/credit/collection';
import type {
  CollectionPerformanceDetailVO,
  CollectionPerformanceQuery,
  CollectionPerformanceVO,
  CreditCollectionAssignStrategyForm,
  CreditCollectionAssignStrategyVO,
  CreditCollectionQueueItemVO,
  CreditCollectionQueueQuery
} from '@/api/credit/collection/types';
import { creditAmount } from '@/views/credit/shared/creditBusiness';
import { useCreditList } from '@/views/credit/shared/useCreditList';
import CreditStatusTag from '@/views/credit/shared/components/CreditStatusTag.vue';
import { IdempotentRequestIds } from '@/views/credit/payment/paymentBusiness';

const router = useRouter();
const { showSearch } = useSearchToggle();
const { credit_collection_case_status } = toRefs<any>(useDict('credit_collection_case_status'));
const requestIds = new IdempotentRequestIds();
const actingId = ref<string | number>();
const acting = ref(false);
const strategyVisible = ref(false);
const strategies = ref<CreditCollectionAssignStrategyVO[]>([]);
const strategyForm = ref<CreditCollectionAssignStrategyForm>({
  strategyCode: '',
  strategyName: '',
  versionNo: 'V1',
  conditionJson: '{"overdueDays":{"gte":7}}',
  targetOwnerType: 'INTERNAL',
  targetQueueCode: '',
  targetOwnerId: '',
  maxCapacity: 100,
  priority: 10
});
const performanceVisible = ref(false);
const performanceQuery = ref<CollectionPerformanceQuery>({ dimension: 'COLLECTOR' });
const performanceRows = ref<CollectionPerformanceVO[]>([]);
const drilldown = ref<CollectionPerformanceDetailVO[]>([]);
const { queryParams, queryFormRef, list, total, loading, getList, handleQuery, resetQuery } =
  useCreditList<CreditCollectionQueueQuery & Record<string, any>, CreditCollectionQueueItemVO>({
    initialQuery: { pageNum: 1, pageSize: 10, billNo: '', ownerId: '', caseStatus: '', sortField: '' },
    fetchList: query => listCreditCollectionQueue(query)
  });

function openDetail(row: CreditCollectionQueueItemVO) {
  void router.push({ name: 'CreditCollectionDetail', params: { loanContractId: String(row.loanContractId) } });
}

async function claim(row: CreditCollectionQueueItemVO) {
  if (actingId.value) return;
  actingId.value = row.loanContractId;
  const scope = `claim:${row.loanContractId}`;
  try {
    await claimCreditCollection(row.loanContractId, { requestId: requestIds.get(scope, 'credit-collection') });
    requestIds.clear(scope);
    modal.msgSuccess('领取结果以最新负责人为准');
    await getList();
  } catch {
    modal.msgError('领取失败：案件可能已被其他催收人员领取，请刷新查看最新归属');
  } finally {
    actingId.value = undefined;
  }
}

async function assign(row: CreditCollectionQueueItemVO) {
  try {
    const owner = await ElMessageBox.prompt(`请输入 ${row.billNo || row.loanContractId} 的负责人账号（必填）`, '催收案件分派', {
      inputValidator: value => (value && value.trim() ? true : '负责人不能为空')
    });
    const scope = `assign:${row.loanContractId}`;
    await assignCreditCollection(row.loanContractId, {
      requestId: requestIds.get(scope, 'credit-collection'),
      ownerId: owner.value.trim()
    });
    requestIds.clear(scope);
    modal.msgSuccess('已按版本条件分派');
    await getList();
  } catch (error: any) {
    if (error !== 'cancel' && error !== 'close') modal.msgError('分派失败，请刷新后重试');
  }
}
async function openStrategies() {
  strategyVisible.value = true;
  strategies.value = (await listCreditCollectionStrategies()).data || [];
}
async function saveStrategy() {
  if (!strategyForm.value.strategyCode.trim() || !strategyForm.value.versionNo.trim()) {
    modal.msgError('策略编码与版本不能为空');
    return;
  }
  try {
    JSON.parse(strategyForm.value.conditionJson);
  } catch {
    modal.msgError('分案条件必须是合法 JSON');
    return;
  }
  acting.value = true;
  try {
    await saveCreditCollectionStrategy(strategyForm.value);
    modal.msgSuccess('分案策略版本已保存');
    strategies.value = (await listCreditCollectionStrategies()).data || [];
  } finally {
    acting.value = false;
  }
}
async function activateStrategy(row: CreditCollectionAssignStrategyVO) {
  await modal.confirm(`确认启用分案策略 ${row.strategyCode} ${row.versionNo}？`);
  await activateCreditCollectionStrategy(row.strategyId);
  modal.msgSuccess('分案策略已启用');
  strategies.value = (await listCreditCollectionStrategies()).data || [];
}
async function openPerformance() {
  performanceVisible.value = true;
  await loadPerformance();
}
async function loadPerformance() {
  performanceRows.value = (await listCollectionPerformance(performanceQuery.value)).data || [];
  drilldown.value = [];
}
async function drillDown(row: CollectionPerformanceVO) {
  try {
    drilldown.value = (await drillDownCollectionPerformance({ ...performanceQuery.value, groupKey: row.groupKey })).data || [];
  } catch {
    modal.msgError('无权查看该分组下钻明细');
  }
}
onMounted(getList);
</script>
