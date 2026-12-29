<template>
  <div class="p-2 page-shell credit-grant-detail">
    <el-page-header title="返回授信列表" @back="goBack"><template #content>授信详情 {{ detail?.apply?.applyNo || route.params.applyId }}</template></el-page-header>
    <div v-loading="loading">
      <template v-if="detail">
        <el-card shadow="hover" class="summary-card">
          <div class="summary-head">
            <div>
              <h3>{{ detail.apply.applyNo }} <credit-status-tag :value="detail.apply.bizStatus" /></h3>
              <p>流程状态：{{ creditStatusLabel(detail.apply.processStatus) }} · 业务状态：{{ creditStatusLabel(detail.apply.bizStatus) }} · 版本：{{ detail.applyVersion }}</p>
            </div>
            <div class="actions">
              <el-button v-hasPermi="['credit:grant:apply:approve']" type="success" :loading="acting" :disabled="detail.apply.bizStatus !== 'APPLYING'" @click="approve">审批通过</el-button>
              <el-button v-hasPermi="['credit:grant:apply:approve']" type="danger" plain :loading="acting" :disabled="detail.apply.bizStatus !== 'APPLYING'" @click="reject">拒绝</el-button>
              <el-button v-hasPermi="['credit:grant:apply:override:request']" type="warning" plain :disabled="detail.apply.bizStatus !== 'APPLYING'" @click="openOverride">人工推翻申请</el-button>
              <el-button v-hasPermi="['credit:audit:evidence']" @click="loadRiskEvidence">风险授权证据</el-button>
            </div>
          </div>
          <el-alert v-if="detail.apply.processStatus === 'FAIL'" type="warning" :closable="false" title="风险/流程技术处理失败，业务仍为申请中；不是已拒绝。" />
          <el-descriptions :column="3" border class="section-gap">
            <el-descriptions-item label="申请额度">{{ creditAmount(detail.apply.applyAmount, detail.apply.currency) }}</el-descriptions-item>
            <el-descriptions-item label="风险建议额度">{{ creditAmount(detail.apply.riskSuggestAmount, detail.apply.currency) }}</el-descriptions-item>
            <el-descriptions-item label="风险建议利率">{{ creditPercent(detail.apply.riskSuggestRate) }}</el-descriptions-item>
            <el-descriptions-item label="风险建议期限">{{ detail.apply.riskSuggestTerm ?? '-' }} 期</el-descriptions-item>
            <el-descriptions-item label="风险结果">{{ creditStatusLabel(detail.apply.riskResult) }} / 最终 {{ detail.apply.riskFinalFlag || '-' }}</el-descriptions-item>
            <el-descriptions-item label="风险决策ID">{{ detail.apply.riskDecisionId || '-' }}</el-descriptions-item>
            <el-descriptions-item label="风险摘要" :span="3">{{ detail.apply.riskReasonSummary || '-' }}</el-descriptions-item>
            <el-descriptions-item label="核准额度">{{ creditAmount(detail.apply.approveAmount, detail.apply.currency) }}</el-descriptions-item>
            <el-descriptions-item label="核准期限/利率">{{ detail.apply.approveTerm ?? '-' }} 期 / {{ creditPercent(detail.apply.approveRate) }}</el-descriptions-item>
            <el-descriptions-item label="审批意见">{{ detail.apply.approveOpinion || '-' }}</el-descriptions-item>
          </el-descriptions>
          <el-descriptions title="当前方案可用性" :column="3" border class="section-gap">
            <el-descriptions-item label="方案状态">{{ detail.currentOfferStatus ? creditStatusLabel(detail.currentOfferStatus) : '-' }}</el-descriptions-item>
            <el-descriptions-item label="方案版本">{{ detail.currentOfferVersion ? `v${detail.currentOfferVersion}` : '-' }}</el-descriptions-item>
            <el-descriptions-item label="截止时间">{{ parseTime(detail.currentOfferDeadline) || '-' }}</el-descriptions-item>
            <el-descriptions-item label="客户可重新获取">{{ detail.currentOfferCanRenew ? '是' : '否' }}</el-descriptions-item>
            <el-descriptions-item label="服务端时间" :span="2">{{ parseTime(detail.serverTime) || '-' }}</el-descriptions-item>
          </el-descriptions>
        </el-card>

        <credit-detail-section title="风险摘要">
          <credit-unavailable :summary="detail.riskSummary" />
          <template v-if="detail.riskSummary?.status === 'AVAILABLE'">
            <el-descriptions :column="3" border>
              <el-descriptions-item label="决策ID">{{ detail.riskSummary.data?.decisionId || '-' }}</el-descriptions-item>
              <el-descriptions-item label="处理状态">{{ detail.riskSummary.data?.processStatus || '-' }}</el-descriptions-item>
              <el-descriptions-item label="风险结果">{{ detail.riskSummary.data?.riskResult || '-' }}</el-descriptions-item>
              <el-descriptions-item label="评分 / 等级">{{ detail.riskSummary.data?.riskScore ?? '-' }} / {{ detail.riskSummary.data?.riskGrade || '-' }}</el-descriptions-item>
              <el-descriptions-item label="原因码">{{ (detail.riskSummary.data?.reasonCodes || []).join(', ') || '-' }}</el-descriptions-item>
              <el-descriptions-item label="版本">{{ JSON.stringify(detail.riskSummary.data?.versions || {}) }}</el-descriptions-item>
            </el-descriptions>
            <el-button v-if="detail.riskSummary.data?.decisionId" v-hasPermi="['risk:decision:query']" link type="primary" @click="openRiskDecision(detail.riskSummary.data.decisionId)">跳转既有风险决策详情</el-button>
          </template>
        </credit-detail-section>

        <credit-detail-section title="商城关联订单摘要">
          <credit-unavailable :summary="detail.mallSummary" />
          <template v-if="detail.mallSummary?.status === 'AVAILABLE'">
            <el-descriptions :column="3" border>
              <el-descriptions-item label="订单号">{{ detail.mallSummary.data?.orderNo || '-' }}</el-descriptions-item>
              <el-descriptions-item label="订单状态">{{ detail.mallSummary.data?.status || '-' }}</el-descriptions-item>
              <el-descriptions-item label="分期金额/期数">{{ creditAmount(detail.mallSummary.data?.installmentAmount, detail.mallSummary.data?.currency) }} / {{ detail.mallSummary.data?.installmentTerm ?? '-' }} 期</el-descriptions-item>
              <el-descriptions-item label="首付">{{ creditAmount(detail.mallSummary.data?.downPayment, detail.mallSummary.data?.currency) }}</el-descriptions-item>
              <el-descriptions-item label="借据号">{{ detail.mallSummary.data?.billNo || '-' }}</el-descriptions-item>
              <el-descriptions-item label="用信请求号">{{ detail.mallSummary.data?.loanRequestId || '-' }}</el-descriptions-item>
            </el-descriptions>
          </template>
        </credit-detail-section>

        <credit-detail-section title="授信合同与额度" :empty="!detail.contract" empty-text="授信尚未生效或未生成合同">
          <el-descriptions v-if="detail.contract" :column="3" border>
            <el-descriptions-item label="合同编号">{{ detail.contract.contractNo }}</el-descriptions-item>
            <el-descriptions-item label="合同额度">{{ creditAmount(detail.contract.contractAmount, detail.contract.currency) }}</el-descriptions-item>
            <el-descriptions-item label="执行利率 / CAT">{{ creditPercent(detail.contract.interestRate) }} / {{ creditPercent(detail.contract.catRate) }}</el-descriptions-item>
            <el-descriptions-item label="合同状态">{{ creditStatusLabel(detail.contract.bizStatus) }}</el-descriptions-item>
            <el-descriptions-item label="生效日">{{ parseTime(detail.contract.effectiveDate) || '-' }}</el-descriptions-item>
            <el-descriptions-item label="到期日">{{ parseTime(detail.contract.expireDate) || '-' }}</el-descriptions-item>
            <el-descriptions-item label="可用/已用/冻结" :span="3">{{ detail.line ? `${creditAmount(detail.line.availableAmount, detail.line.currency)} / ${creditAmount(detail.line.usedAmount)} / ${creditAmount(detail.line.frozenAmount)}` : '-' }}</el-descriptions-item>
          </el-descriptions>
        </credit-detail-section>

        <credit-detail-section title="人工审批记录" :empty="!detail.approvals.length">
          <el-table :data="detail.approvals" border size="small">
            <el-table-column label="节点" prop="node" /><el-table-column label="审批人" prop="approver" /><el-table-column label="动作" prop="action" />
            <el-table-column label="意见" prop="opinion" min-width="200" /><el-table-column label="风险决策" prop="riskDecisionId" /><el-table-column label="时间" prop="createTime" width="170" />
          </el-table>
        </credit-detail-section>

        <credit-detail-section title="高风险双人复核" :empty="!detail.reviews.length" empty-text="暂无人工推翻复核记录">
          <el-table :data="detail.reviews" border size="small" class="data-table">
            <el-table-column label="复核ID" prop="reviewId" width="100" /><el-table-column label="状态" width="100"><template #default="{ row }"><credit-status-tag :value="row.status" /></template></el-table-column>
            <el-table-column label="申请人" prop="requestedBy" /><el-table-column label="申请原因" prop="reason" min-width="180" /><el-table-column label="复核人" prop="reviewedBy" />
            <el-table-column label="申请参数" min-width="220"><template #default="{ row }">{{ JSON.stringify(row.payload || {}) }}</template></el-table-column>
            <el-table-column label="复核/执行" width="110" fixed="right" align="center">
              <template #default="{ row }">
                <template v-if="row.status === 'PENDING'">
                  <el-alert v-if="row.requestedBy === userStore.name" type="warning" :closable="false" title="申请人不能自审" />
                  <template v-else>
                    <el-tooltip content="批准" placement="top">
                      <el-button v-hasPermi="['credit:grant:apply:override:review']" link type="success" icon="CircleCheck" @click="decideOverride(row as CreditAdminReviewVO, true)"></el-button>
                    </el-tooltip>
                    <el-tooltip content="拒绝" placement="top">
                      <el-button v-hasPermi="['credit:grant:apply:override:review']" link type="danger" icon="CircleClose" @click="decideOverride(row as CreditAdminReviewVO, false)"></el-button>
                    </el-tooltip>
                  </template>
                </template>
                <span v-else>{{ row.reviewNote || '-' }}</span>
              </template>
            </el-table-column>
          </el-table>
        </credit-detail-section>
      </template>
    </div>

    <el-dialog v-model="overrideVisible" title="人工推翻风险建议值（双人复核申请）" width="680px">
      <el-form :model="overrideForm" label-width="140px">
        <el-form-item label="核准额度"><el-input-number v-model="overrideForm.approveAmount" :min="0" :precision="2" style="width: 100%" /></el-form-item>
        <el-form-item label="核准期限"><el-input-number v-model="overrideForm.approveTerm" :min="1" style="width: 100%" /></el-form-item>
        <el-form-item label="核准年利率（小数）"><el-input-number v-model="overrideForm.approveRate" :min="0" :precision="6" style="width: 100%" /></el-form-item>
        <el-form-item label="审批意见"><el-input v-model="overrideForm.opinion" /></el-form-item>
        <el-form-item label="调整原因（必填）"><el-input v-model="overrideForm.adjustReason" type="textarea" :rows="2" /></el-form-item>
      </el-form>
      <template #footer><el-button @click="overrideVisible = false">取消</el-button><el-button v-hasPermi="['credit:grant:apply:override:request']" type="primary" :loading="acting" @click="requestOverride">提交复核申请</el-button></template>
    </el-dialog>

    <el-dialog v-model="evidenceVisible" title="风险授权证据摘要" width="760px">
      <template v-if="evidence">
        <credit-unavailable :summary="evidence.summary" />
        <el-descriptions :column="2" border>
          <el-descriptions-item label="业务号">{{ evidence.businessNo }}</el-descriptions-item>
          <el-descriptions-item label="风险决策ID">{{ evidence.riskDecisionId || '-' }}</el-descriptions-item>
          <el-descriptions-item label="风险请求号">{{ evidence.riskRequestId || '-' }}</el-descriptions-item>
          <el-descriptions-item label="可见状态">{{ evidence.summary?.status }}</el-descriptions-item>
        </el-descriptions>
        <el-button v-if="evidence.riskDetailRoute" type="primary" link @click="goRiskEvidence">前往既有风险详情页</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue';
import { useRoute, useRouter } from 'vue-router';
import { ElMessageBox } from 'element-plus';
import modal from '@/plugins/modal';
import { useUserStore } from '@/store/modules/user';
import { parseTime } from '@/utils/ruoyi';
import {
  approveCreditGrant,
  decideCreditGrantOverride,
  getCreditGrant,
  rejectCreditGrant,
  requestCreditGrantOverride
} from '@/api/credit/grant';
import type { CreditGrantCommand, CreditGrantDetailVO } from '@/api/credit/grant/types';
import type { CreditAdminReviewVO } from '@/api/credit/common/types';
import { getCreditRiskEvidence } from '@/api/credit/audit';
import type { CreditAuditRiskEvidenceVO } from '@/api/credit/audit/types';
import {
  creditAmount, creditPercent, creditStatusLabel
} from '@/views/credit/shared/creditBusiness';
import CreditDetailSection from '@/views/credit/shared/components/CreditDetailSection.vue';
import CreditStatusTag from '@/views/credit/shared/components/CreditStatusTag.vue';
import CreditUnavailable from '@/views/credit/shared/components/CreditUnavailable.vue';
import { IdempotentRequestIds } from '@/views/credit/payment/paymentBusiness';

const route = useRoute();
const router = useRouter();
const userStore = useUserStore();
const loading = ref(true);
const acting = ref(false);
const detail = ref<CreditGrantDetailVO>();
const overrideVisible = ref(false);
const requestIds = new IdempotentRequestIds();
const overrideForm = reactive<CreditGrantCommand>({
  requestId: '', expectedVersion: '', approveAmount: undefined, approveTerm: undefined,
  approveRate: undefined, opinion: '', adjustReason: '', reason: ''
});
const evidenceVisible = ref(false);
const evidence = ref<CreditAuditRiskEvidenceVO>();
const applyId = computed(() => String(route.params.applyId));

async function load() {
  loading.value = true;
  try {
    detail.value = (await getCreditGrant(applyId.value)).data;
  } catch {
    modal.msgError('授信详情加载失败');
  } finally {
    loading.value = false;
  }
}

async function approve() {
  if (!detail.value || acting.value) return;
  try {
    const result = await ElMessageBox.prompt('审批意见（可选）', '授信审批通过', { inputValue: '' });
    acting.value = true;
    const scope = `grant-approve:${applyId.value}`;
    await approveCreditGrant(applyId.value, {
      requestId: requestIds.get(scope, 'credit-grant'),
      expectedVersion: detail.value.applyVersion || '',
      opinion: result.value || undefined,
      reason: result.value || undefined
    });
    requestIds.clear(scope);
    modal.msgSuccess('审批已提交，正在回查最新状态');
    await load();
  } catch (error: any) {
    if (error !== 'cancel' && error !== 'close') modal.msgError('审批失败；可使用同一请求号重试或刷新详情');
  } finally {
    acting.value = false;
  }
}

async function reject() {
  if (!detail.value || acting.value) return;
  try {
    const result = await ElMessageBox.prompt('拒绝原因（必填）', '拒绝授信申请', {
      inputValidator: value => (value && value.trim() ? true : '拒绝原因不能为空')
    });
    acting.value = true;
    const scope = `grant-reject:${applyId.value}`;
    await rejectCreditGrant(applyId.value, {
      requestId: requestIds.get(scope, 'credit-grant'),
      expectedVersion: detail.value.applyVersion || '',
      opinion: result.value.trim(),
      reason: result.value.trim()
    });
    requestIds.clear(scope);
    modal.msgSuccess('已拒绝，正在回查最新状态');
    await load();
  } catch (error: any) {
    if (error !== 'cancel' && error !== 'close') modal.msgError('拒绝失败；可使用同一请求号重试');
  } finally {
    acting.value = false;
  }
}

function openOverride() {
  if (!detail.value) return;
  overrideForm.expectedVersion = detail.value.applyVersion || '';
  overrideForm.approveAmount = detail.value.apply.riskSuggestAmount;
  overrideForm.approveTerm = detail.value.apply.riskSuggestTerm;
  overrideForm.approveRate = detail.value.apply.riskSuggestRate;
  overrideForm.adjustReason = '';
  overrideForm.opinion = '';
  overrideVisible.value = true;
}

async function requestOverride() {
  if (!detail.value || acting.value) return;
  if (!overrideForm.adjustReason?.trim()) {
    modal.msgWarning('请填写人工调整风险建议值的原因');
    return;
  }
  try {
    acting.value = true;
    const scope = `grant-override:${applyId.value}`;
    overrideForm.requestId = requestIds.get(scope, 'credit-grant');
    overrideForm.expectedVersion = detail.value.applyVersion || '';
    overrideForm.reason = overrideForm.adjustReason.trim();
    const response = await requestCreditGrantOverride(applyId.value, overrideForm);
    if (response.data?.reviewId) requestIds.clear(scope);
    overrideVisible.value = false;
    modal.msgSuccess('已提交双人复核申请，未复核不会产生授信副作用');
    await load();
  } catch {
    modal.msgError('复核申请提交失败；可使用同一请求号重试');
  } finally {
    acting.value = false;
  }
}

async function decideOverride(review: CreditAdminReviewVO, approved: boolean) {
  if (review.requestedBy === userStore.name) {
    modal.msgWarning('申请人与复核人不能相同');
    return;
  }
  try {
    const note = approved ? '' : await ElMessageBox.prompt('拒绝复核原因（必填）', '拒绝人工推翻', {
      inputValidator: value => (value && value.trim() ? true : '原因不能为空')
    }).then(result => result.value);
    const scope = `grant-review:${review.reviewId}:${approved ? 'yes' : 'no'}`;
    await decideCreditGrantOverride(review.reviewId, {
      requestId: requestIds.get(scope, 'credit-review'),
      approved,
      note: note || undefined
    });
    requestIds.clear(scope);
    modal.msgSuccess(approved ? '已批准并执行，正在回查' : '已拒绝复核');
    await load();
  } catch (error: any) {
    if (error !== 'cancel' && error !== 'close') modal.msgError('复核处理失败，可使用同一请求号重试');
  }
}

async function loadRiskEvidence() {
  try {
    evidence.value = (await getCreditRiskEvidence('CREDIT', applyId.value)).data;
    evidenceVisible.value = true;
  } catch {
    modal.msgError('风险证据摘要暂不可用或无权访问');
  }
}

function goRiskEvidence() {
  const step = evidence.value?.riskDetailRoute;
  if (step) void router.push(step);
}

function openRiskDecision(decisionId: string | number) {
  void router.push({ name: 'RiskDecisionDetail', params: { decisionId: String(decisionId) } });
}

function goBack() {
  void router.push('/credit/grant');
}
onMounted(load);
</script>

<style scoped>
.summary-card { margin: 12px 0; }
.summary-head { display: flex; align-items: flex-start; justify-content: space-between; gap: 16px; }
.summary-head h3 { margin: 0 0 6px; }
.summary-head p { margin: 0 0 12px; color: var(--el-text-color-secondary); }
.actions { display: flex; flex-wrap: wrap; gap: 8px; justify-content: flex-end; }
.section-gap { margin-top: 12px; }
</style>
