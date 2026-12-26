<template>
  <div class="p-2 page-shell credit-loan-detail">
    <el-page-header title="返回用信列表" @back="goBack"><template #content>用信/借据详情 {{ detail?.apply?.applyNo || route.params.loanApplyId }}</template></el-page-header>
    <div v-loading="loading">
      <template v-if="detail">
        <el-card shadow="hover" class="summary-card">
          <div class="summary-head">
            <div>
              <h3>{{ detail.apply.applyNo }} <credit-status-tag :value="detail.apply.bizStatus" /></h3>
              <p>流程状态：{{ creditStatusLabel(detail.apply.processStatus) }} · 业务状态：{{ creditStatusLabel(detail.apply.bizStatus) }} · 版本：{{ detail.applyVersion }}</p>
            </div>
            <div class="actions">
              <el-button v-hasPermi="['credit:loan:apply:approve']" type="success" :loading="acting" :disabled="detail.apply.bizStatus !== 'APPLYING'" @click="approve">用信审批</el-button>
              <el-button v-hasPermi="['credit:loan:apply:disburse']" type="warning" :loading="acting" :disabled="!['TO_DISBURSE','DISBURSED','REPAYING','SETTLED'].includes(detail.apply.bizStatus || '')" @click="disburse">放款 / 按原交易恢复</el-button>
              <el-button v-hasPermi="['credit:payment:order:query']" @click="goPayments">支付运营查单/恢复</el-button>
              <el-button v-hasPermi="['credit:audit:evidence']" @click="loadRiskEvidence">风险授权证据</el-button>
            </div>
          </div>
          <el-alert v-if="detail.apply.processStatus === 'FAIL'" type="warning" :closable="false" title="处理失败不是业务拒绝；业务仍在申请中，可按原用信请求号恢复。" />
          <el-descriptions :column="3" border class="section-gap">
            <el-descriptions-item label="借款金额">{{ creditAmount(detail.apply.loanAmount, detail.apply.currency) }}</el-descriptions-item>
            <el-descriptions-item label="期限/还款方式">{{ detail.apply.loanTerm ?? '-' }} 期 / {{ creditStatusLabel(detail.apply.repayMethod) }}</el-descriptions-item>
            <el-descriptions-item label="执行年利率">{{ creditPercent(detail.apply.interestRate) }}</el-descriptions-item>
            <el-descriptions-item label="用信请求号">{{ detail.apply.loanRequestId || detail.apply.partnerReqNo || '-' }}</el-descriptions-item>
            <el-descriptions-item label="授信合同ID">{{ detail.apply.creditContractId || '-' }}</el-descriptions-item>
            <el-descriptions-item label="关联商城订单">{{ detail.creditApply?.mallOrderNo || '-' }}</el-descriptions-item>
            <el-descriptions-item label="风险结果">{{ creditStatusLabel(detail.apply.riskResult) }} / 最终 {{ detail.apply.riskFinalFlag || '-' }}</el-descriptions-item>
            <el-descriptions-item label="审批人/意见">{{ detail.apply.approver || '-' }} / {{ detail.apply.approveOpinion || '-' }}</el-descriptions-item>
            <el-descriptions-item label="风险摘要">{{ detail.apply.riskReasonSummary || '-' }}</el-descriptions-item>
          </el-descriptions>
        </el-card>

        <credit-detail-section title="风险摘要">
          <credit-unavailable :summary="detail.riskSummary" />
          <el-descriptions v-if="detail.riskSummary?.status === 'AVAILABLE'" :column="3" border>
            <el-descriptions-item label="决策ID">{{ detail.riskSummary.data?.decisionId || '-' }}</el-descriptions-item>
            <el-descriptions-item label="处理/结果">{{ detail.riskSummary.data?.processStatus }} / {{ detail.riskSummary.data?.riskResult }}</el-descriptions-item>
            <el-descriptions-item label="评分/等级">{{ detail.riskSummary.data?.riskScore ?? '-' }} / {{ detail.riskSummary.data?.riskGrade || '-' }}</el-descriptions-item>
            <el-descriptions-item label="原因码" :span="3">{{ (detail.riskSummary.data?.reasonCodes || []).join(', ') || '-' }}</el-descriptions-item>
          </el-descriptions>
          <el-button v-if="detail.riskSummary?.data?.decisionId" v-hasPermi="['risk:decision:query']" link type="primary" @click="openRiskDecision(detail.riskSummary.data.decisionId)">跳转既有风险决策详情</el-button>
        </credit-detail-section>

        <credit-detail-section title="商城关联订单摘要">
          <credit-unavailable :summary="detail.mallSummary" />
          <el-descriptions v-if="detail.mallSummary?.status === 'AVAILABLE'" :column="3" border>
            <el-descriptions-item label="订单号">{{ detail.mallSummary.data?.orderNo || '-' }}</el-descriptions-item>
            <el-descriptions-item label="订单状态">{{ detail.mallSummary.data?.status || '-' }}</el-descriptions-item>
            <el-descriptions-item label="分期金额/期数">{{ creditAmount(detail.mallSummary.data?.installmentAmount, detail.mallSummary.data?.currency) }} / {{ detail.mallSummary.data?.installmentTerm ?? '-' }} 期</el-descriptions-item>
            <el-descriptions-item label="借据号">{{ detail.mallSummary.data?.billNo || '-' }}</el-descriptions-item>
            <el-descriptions-item label="合同号">{{ detail.mallSummary.data?.creditContractNo || '-' }}</el-descriptions-item>
            <el-descriptions-item label="首付状态">{{ detail.mallSummary.data?.downPaymentStatus || '-' }}</el-descriptions-item>
          </el-descriptions>
        </credit-detail-section>

        <credit-detail-section title="授信合同与额度快照" :empty="!detail.creditContract">
          <el-descriptions v-if="detail.creditContract" :column="3" border>
            <el-descriptions-item label="授信合同">{{ detail.creditContract.contractNo || detail.creditContract.contractId }}</el-descriptions-item>
            <el-descriptions-item label="合同额度">{{ creditAmount(detail.creditContract.contractAmount, detail.creditContract.currency) }}</el-descriptions-item>
            <el-descriptions-item label="执行利率/CAT">{{ creditPercent(detail.creditContract.interestRate) }} / {{ creditPercent(detail.creditContract.catRate) }}</el-descriptions-item>
            <el-descriptions-item label="额度账户">{{ detail.line?.lineId || '-' }}</el-descriptions-item>
            <el-descriptions-item label="可用/已用/冻结">{{ detail.line ? `${creditAmount(detail.line.availableAmount)} / ${creditAmount(detail.line.usedAmount)} / ${creditAmount(detail.line.frozenAmount)}` : '-' }}</el-descriptions-item>
            <el-descriptions-item label="额度状态">{{ creditStatusLabel(detail.line?.bizStatus) }}</el-descriptions-item>
          </el-descriptions>
        </credit-detail-section>

        <credit-detail-section title="借据" :empty="!detail.loanContracts.length" empty-text="尚未生成借据（放款成功后才生成，渠道处理中/失败不生成）">
          <el-table :data="detail.loanContracts" border size="small">
            <el-table-column label="借据号" prop="billNo" min-width="180" /><el-table-column label="借款合同号" prop="contractNo" min-width="150" />
            <el-table-column label="本金" min-width="130"><template #default="{ row }">{{ creditAmount(row.principal, row.currency) }}</template></el-table-column>
            <el-table-column label="利率/CAT" min-width="130"><template #default="{ row }">{{ creditPercent(row.interestRate) }} / {{ creditPercent(row.catRate) }}</template></el-table-column>
            <el-table-column label="状态" width="100"><template #default="{ row }"><credit-status-tag :value="row.bizStatus" /></template></el-table-column>
            <el-table-column label="放款时间" prop="disburseTime" width="170" /><el-table-column label="放款渠道/流水" min-width="150"><template #default="{ row }">{{ row.disburseChannel || '-' }} / {{ row.disburseTransNo || '-' }}</template></el-table-column>
          </el-table>
        </credit-detail-section>

        <credit-detail-section title="放款与支付交易" :empty="!detail.paymentOrders.length" empty-text="暂无支付交易">
          <el-table :data="detail.paymentOrders" border size="small">
            <el-table-column label="支付单号" prop="paymentNo" min-width="170" /><el-table-column label="请求号" prop="businessRequestNo" min-width="160" />
            <el-table-column label="金额" min-width="130"><template #default="{ row }">{{ creditAmount(row.amount, row.currency) }}</template></el-table-column>
            <el-table-column label="渠道/状态" min-width="160"><template #default="{ row }">{{ row.channel || '-' }} / {{ creditStatusLabel(row.status) }}</template></el-table-column>
            <el-table-column label="本地联动" prop="localPostingStatus" width="120" /><el-table-column label="入账错误" min-width="180"><template #default="{ row }">{{ row.postingError || '-' }}</template></el-table-column><el-table-column label="失败信息" min-width="170"><template #default="{ row }">{{ row.failureCode || '' }} {{ row.failureMessage || '' }}</template></el-table-column>
            <el-table-column label="受理时间" prop="acceptedTime" width="170" />
          </el-table>
          <el-alert type="info" :closable="false" title="结果未知仅允许按原支付交易查单恢复，不提供普通强制成功按钮；重复恢复不会重复生成借据或占额。" />
        </credit-detail-section>

        <credit-detail-section title="还款计划（本金/利息/费用/罚息/税费）" :empty="!detail.schedules.length">
          <el-table :data="detail.schedules" border size="small">
            <el-table-column label="期次" prop="period" width="65" />
            <el-table-column label="到期日" prop="dueDate" width="170" />
            <el-table-column label="本金" prop="principal" width="110" /><el-table-column label="利息" prop="interest" width="100" /><el-table-column label="费用" prop="fee" width="90" /><el-table-column label="税费" prop="tax" width="90" /><el-table-column label="罚息" prop="overdueFee" width="100" />
            <el-table-column label="已还本金" prop="paidPrincipal" width="105" /><el-table-column label="已还利息" prop="paidInterest" width="105" />
            <el-table-column label="剩余应还" prop="remainAmount" width="115" /><el-table-column label="状态" width="100"><template #default="{ row }"><credit-status-tag :value="row.bizStatus" /></template></el-table-column>
          </el-table>
        </credit-detail-section>

        <credit-detail-section title="还款申请与核销状态" :empty="!detail.repayApplies.length">
          <el-table :data="detail.repayApplies" border size="small">
            <el-table-column label="还款申请号" prop="applyNo" min-width="180" /><el-table-column label="金额" min-width="130"><template #default="{ row }">{{ creditAmount(row.repayAmount, row.currency) }}</template></el-table-column>
            <el-table-column label="渠道" prop="payChannel" width="90" /><el-table-column label="扣款流程" width="110"><template #default="{ row }"><credit-status-tag :value="row.processStatus" /></template></el-table-column>
            <el-table-column label="核销状态" width="110"><template #default="{ row }"><credit-status-tag :value="row.bizStatus" /></template></el-table-column>
            <el-table-column label="核销时间" prop="verifyTime" width="170" />
          </el-table>
        </credit-detail-section>
      </template>
    </div>

    <el-dialog v-model="evidenceVisible" title="用信风险授权证据摘要" width="720px">
      <template v-if="evidence">
        <credit-unavailable :summary="evidence.summary" />
        <el-descriptions :column="2" border>
          <el-descriptions-item label="用信申请号">{{ evidence.businessNo || '-' }}</el-descriptions-item>
          <el-descriptions-item label="风险决策ID">{{ evidence.riskDecisionId || '-' }}</el-descriptions-item>
          <el-descriptions-item label="风险请求号">{{ evidence.riskRequestId || '-' }}</el-descriptions-item>
          <el-descriptions-item label="摘要状态">{{ evidence.summary?.status }}</el-descriptions-item>
        </el-descriptions>
        <el-button v-if="evidence.riskDetailRoute" v-hasPermi="['risk:decision:query']" type="primary" link @click="goEvidence">跳转既有风险决策详情</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, ref } from 'vue';
import { useRoute, useRouter } from 'vue-router';
import { ElMessageBox } from 'element-plus';
import modal from '@/plugins/modal';
import { approveCreditLoan, disburseCreditLoan, getCreditLoan } from '@/api/credit/loan';
import type { CreditLoanDetailVO } from '@/api/credit/loan/types';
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
const loading = ref(true);
const acting = ref(false);
const detail = ref<CreditLoanDetailVO>();
const requestIds = new IdempotentRequestIds();
const loanApplyId = computed(() => String(route.params.loanApplyId));
const evidenceVisible = ref(false);
const evidence = ref<CreditAuditRiskEvidenceVO>();

async function load() {
  loading.value = true;
  try {
    detail.value = (await getCreditLoan(loanApplyId.value)).data;
  } catch {
    modal.msgError('用信详情加载失败');
  } finally {
    loading.value = false;
  }
}

async function approve() {
  if (!detail.value || acting.value) return;
  try {
    const result = await ElMessageBox.prompt('用信审批意见（可选）', '用信审批', { inputValue: '' });
    acting.value = true;
    const scope = `loan-approve:${loanApplyId.value}`;
    await approveCreditLoan(loanApplyId.value, {
      requestId: requestIds.get(scope, 'credit-loan'),
      expectedVersion: detail.value.applyVersion || '',
      opinion: result.value || undefined,
      reason: result.value || undefined
    });
    requestIds.clear(scope);
    modal.msgSuccess('用信审批已提交，正在回查');
    await load();
  } catch (error: any) {
    if (error !== 'cancel' && error !== 'close') modal.msgError('用信审批失败，可使用同一请求号重试');
  } finally {
    acting.value = false;
  }
}

async function disburse() {
  if (!detail.value || acting.value) return;
  try {
    const result = await ElMessageBox.prompt('放款/原交易恢复指令原因（必填）', '用信放款', {
      inputValidator: value => (value && value.trim() ? true : '原因不能为空')
    });
    acting.value = true;
    const scope = `loan-disburse:${loanApplyId.value}`;
    await disburseCreditLoan(loanApplyId.value, {
      requestId: requestIds.get(scope, 'credit-loan'),
      expectedVersion: detail.value.applyVersion || '',
      reason: result.value.trim()
    });
    requestIds.clear(scope);
    modal.msgSuccess('已提交放款指令，正在回查真实状态（渠道未确认时不会显示已放款）');
    await load();
  } catch (error: any) {
    if (error !== 'cancel' && error !== 'close') modal.msgError('放款指令失败；请到支付运营按原交易查单，不重复点击成功');
  } finally {
    acting.value = false;
  }
}

function goPayments() {
  void router.push('/credit/payment');
}
function openRiskDecision(decisionId: string | number) {
  void router.push({ name: 'RiskDecisionDetail', params: { decisionId: String(decisionId) } });
}
async function loadRiskEvidence() {
  try {
    evidence.value = (await getCreditRiskEvidence('LOAN', loanApplyId.value)).data;
    evidenceVisible.value = true;
  } catch {
    modal.msgError('风险证据摘要暂不可用或无权访问');
  }
}
function goEvidence() {
  const step = evidence.value?.riskDetailRoute;
  if (step) void router.push(step);
}
function goBack() {
  void router.push('/credit/loan');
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
