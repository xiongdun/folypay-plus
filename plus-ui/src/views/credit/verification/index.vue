<template>
  <div class="p-2 page-shell credit-verification-page">
    <div class="search-wrap">
      <el-card shadow="hover" class="search-panel" :class="{ 'is-collapsed': !showSearch }">
        <template #header>
          <div class="panel-heading search-panel-toggle" @click.stop="showSearch = !showSearch">
            <div><h3>筛选条件</h3></div>
          </div>
        </template>
        <el-form inline class="query-form">
          <el-form-item label="客户ID">
            <el-input v-model="query.customerId" placeholder="客户ID" clearable @keyup.enter="handleQuery" />
          </el-form-item>
          <el-form-item label="状态">
            <el-select v-model="query.status" placeholder="全部状态" clearable style="width: 160px">
              <el-option label="待发起" value="PENDING" />
              <el-option label="已发送" value="SENT" />
              <el-option label="已通过" value="PASSED" />
              <el-option label="未通过" value="FAILED" />
              <el-option label="已过期" value="EXPIRED" />
              <el-option label="待人工" value="MANUAL_REVIEW" />
            </el-select>
          </el-form-item>
          <el-form-item>
            <el-button v-hasPermi="['credit:verification:list']" type="primary" icon="Search" @click="handleQuery">搜索</el-button>
            <el-button icon="Refresh" @click="resetQuery">重置</el-button>
          </el-form-item>
        </el-form>
      </el-card>
    </div>
    <el-card shadow="hover" class="table-panel">
      <template #header>
        <div class="toolbar-shell">
          <div class="table-heading"><h3>风险加验状态与结果</h3></div>
          <div class="toolbar-actions">
            <right-toolbar v-model:show-search="showSearch" :search="false" @query-table="load" />
          </div>
        </div>
      </template>
      <el-alert
        title="加验结果未知或供应商失败时保持真实状态，不默认通过；人工复核仅适用于 PENDING_REVIEW，且追加历史记录。"
        type="info"
        :closable="false"
        class="mb-3"
      />
      <el-table v-loading="loading" :data="stepUps" border class="data-table">
        <el-table-column label="加验编号" prop="stepUpNo" min-width="160" />
        <el-table-column label="申请ID" prop="applyId" width="100" />
        <el-table-column label="客户ID" prop="customerId" width="100" />
        <el-table-column label="决策ID" prop="decisionId" width="160" />
        <el-table-column label="处置码" prop="riskDispositionCode" width="140" />
        <el-table-column label="验证类型" prop="verificationType" width="120" />
        <el-table-column label="尝试次数" width="100">
          <template #default="{ row }">{{ row.attemptCount ?? 0 }} / {{ row.attemptLimit ?? '-' }}</template>
        </el-table-column>
        <el-table-column label="状态" prop="stepUpStatus" width="120" />
        <el-table-column label="最早放款/过期" width="190">
          <template #default="{ row }">{{ row.earliestDisburseTime || '-' }} / {{ row.expireTime || '-' }}</template>
        </el-table-column>
        <el-table-column label="操作" width="140" fixed="right" align="center">
          <template #default="{ row }">
            <el-tooltip content="详情" placement="top">
              <el-button v-hasPermi="['credit:verification:query']" link type="primary" icon="View" @click="openDetail(row as CreditRiskStepUpVO)"></el-button>
            </el-tooltip>
            <el-tooltip v-if="row.stepUpStatus === 'MANUAL_REVIEW' || row.stepUpStatus === 'SENT'" content="人工复核" placement="top">
              <el-button v-hasPermi="['credit:verification:review']" link type="warning" icon="Checked" @click="openReview(row as CreditRiskStepUpVO)"></el-button>
            </el-tooltip>
            <el-tooltip v-if="!['PASSED','FAILED','EXPIRED','CANCELLED'].includes(String(row.stepUpStatus))" content="取消" placement="top">
              <el-button v-hasPermi="['credit:verification:cancel']" link type="danger" icon="CircleClose" @click="cancel(row as CreditRiskStepUpVO)"></el-button>
            </el-tooltip>
          </template>
        </el-table-column>
      </el-table>
    </el-card>

    <el-drawer v-model="detailVisible" title="申请加验与验证历史" size="65%">
      <template v-if="detail">
        <el-alert
          title="展示风险加验与身份验证订单关联；敏感影像与证件原文需独立授权。"
          type="info"
          :closable="false"
          class="mb-3"
        />
        <el-table :data="detail.stepUps" border class="mb-3">
          <el-table-column label="加验编号" prop="stepUpNo" />
          <el-table-column label="类型" prop="verificationType" />
          <el-table-column label="状态" prop="stepUpStatus" />
          <el-table-column label="订单ID" prop="verificationOrderId" />
        </el-table>
        <el-table :data="detail.verifications" border>
          <el-table-column label="验证请求号" prop="verificationRequestId" />
          <el-table-column label="类型" prop="verificationType" />
          <el-table-column label="尝试" prop="attemptNo" />
          <el-table-column label="状态" prop="status" />
        </el-table>
      </template>
    </el-drawer>

    <el-dialog v-model="reviewVisible" title="人工复核加验" width="520px" append-to-body>
      <el-form label-width="110px">
        <el-form-item label="复核结论">
          <el-select v-model="reviewForm.approved">
            <el-option label="通过" :value="true" />
            <el-option label="拒绝" :value="false" />
          </el-select>
        </el-form-item>
        <el-form-item label="复核人"><el-input v-model="reviewForm.reviewer" /></el-form-item>
        <el-form-item label="原因"><el-input v-model="reviewForm.reason" type="textarea" :rows="3" /></el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="reviewVisible = false">取消</el-button>
        <el-button type="primary" :loading="acting" @click="submitReview">提交复核</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue';
import modal from '@/plugins/modal';
import { useSearchToggle } from '@/hooks/form/useSearchToggle';
import {
  cancelCreditStepUp,
  getCreditApplyVerifications,
  listCreditStepUps,
  reviewCreditStepUp
} from '@/api/credit/verification';
import type {
  CreditRiskStepUpVO,
  CreditVerificationApplyVO,
  CreditVerificationReviewForm
} from '@/api/credit/verification/types';

const { showSearch } = useSearchToggle();
const loading = ref(false);
const acting = ref(false);
const query = ref<{ customerId?: string; status?: string }>({ customerId: '', status: '' });
const stepUps = ref<CreditRiskStepUpVO[]>([]);
const detailVisible = ref(false);
const detail = ref<CreditVerificationApplyVO>();
const reviewVisible = ref(false);
const reviewTarget = ref<CreditRiskStepUpVO>();
const reviewForm = reactive<CreditVerificationReviewForm>({ approved: true, reviewer: 'risk-reviewer', reason: '' });

async function load() {
  loading.value = true;
  try {
    stepUps.value = (await listCreditStepUps(query.value.customerId ? { customerId: query.value.customerId, status: query.value.status } : { status: query.value.status })).data || [];
  } finally {
    loading.value = false;
  }
}

function handleQuery() {
  void load();
}

function resetQuery() {
  query.value.customerId = '';
  query.value.status = '';
  void load();
}

async function openDetail(row: CreditRiskStepUpVO) {
  if (!row.applyId) {
    modal.msgWarning('该加验指令缺少申请ID，无法展开验证明细');
    return;
  }
  detail.value = (await getCreditApplyVerifications(row.applyId, { customerId: row.customerId })).data;
  detailVisible.value = true;
}

function openReview(row: CreditRiskStepUpVO) {
  reviewTarget.value = row;
  reviewForm.approved = true;
  reviewForm.reviewer = 'risk-reviewer';
  reviewForm.reason = '';
  reviewVisible.value = true;
}

async function submitReview() {
  if (!reviewTarget.value) return;
  if (!reviewForm.reviewer?.trim() || !reviewForm.reason?.trim()) {
    modal.msgError('复核人和原因不能为空');
    return;
  }
  acting.value = true;
  try {
    await reviewCreditStepUp(reviewTarget.value.stepUpId, reviewForm);
    modal.msgSuccess('人工复核已提交，结果以最新验证记录为准');
    reviewVisible.value = false;
    await load();
  } finally {
    acting.value = false;
  }
}

async function cancel(row: CreditRiskStepUpVO) {
  const reason = window.prompt('取消原因', '风险条件变化，无需继续加验') || '';
  if (!reason.trim()) return;
  await cancelCreditStepUp(row.stepUpId, { reason });
  modal.msgSuccess('加验指令已取消');
  await load();
}

onMounted(load);
</script>
