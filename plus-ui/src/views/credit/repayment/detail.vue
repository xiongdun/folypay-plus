<template>
  <div class="p-2 page-shell credit-repayment-detail">
    <el-page-header title="返回还款列表" @back="goBack">
      <template #content>还款申请详情 {{ detail?.apply?.applyNo || route.params.repayApplyId }}</template>
    </el-page-header>
    <div v-loading="loading">
      <template v-if="detail">
        <el-card shadow="hover" class="summary-card">
          <div class="summary-head">
            <div>
              <h3>{{ detail.apply.applyNo }} <credit-status-tag :value="detail.apply.bizStatus" /></h3>
              <p>扣款流程：{{ creditStatusLabel(detail.apply.processStatus) }} · 核销状态：{{ creditStatusLabel(detail.apply.bizStatus) }} · 读取版本：{{ detail.applyVersion || '-' }}</p>
            </div>
          </div>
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
        </el-card>

        <el-card shadow="hover" class="section-gap">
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
        </el-card>
      </template>
    </div>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, ref } from 'vue';
import { useRoute, useRouter } from 'vue-router';
import { ElMessageBox } from 'element-plus';
import modal from '@/plugins/modal';
import {
  cancelCreditRepay, deductCreditRepay, getCreditRepay, verifyCreditRepay
} from '@/api/credit/repayment';
import { recoverPaymentOrder, retryPaymentOrderPosting } from '@/api/credit/payment';
import type { CreditPaymentOrderVO } from '@/api/credit/payment/types';
import type { CreditRepayDetailVO } from '@/api/credit/repayment/types';
import { creditAmount, creditStatusLabel } from '@/views/credit/shared/creditBusiness';
import CreditStatusTag from '@/views/credit/shared/components/CreditStatusTag.vue';
import { IdempotentRequestIds, manualReviewStatusLabel } from '@/views/credit/payment/paymentBusiness';

const route = useRoute();
const router = useRouter();
const loading = ref(true);
const acting = ref(false);
const detail = ref<CreditRepayDetailVO>();
const requestIds = new IdempotentRequestIds();
const canCancelApply = computed(() => {
  const apply = detail.value?.apply;
  if (!apply || !['PENDING', 'FAIL'].includes(apply.processStatus || '') || apply.bizStatus !== 'TO_VERIFY') return false;
  return (detail.value?.paymentOrders || []).every(order => ['FAILED', 'EXPIRED'].includes(order.status || ''));
});
const postingFailureMessage = computed(() => {
  const failed = detail.value?.paymentOrders?.find(order => order.localPostingStatus === 'FAILED' && order.postingError);
  return failed ? `本地入账/核销失败：${failed.postingError}。系统不允许强制核销；如原期次已由其他还款结清，请按支付运营对账人工核对处理。` : '';
});

async function load() {
  loading.value = true;
  try {
    detail.value = (await getCreditRepay(String(route.params.repayApplyId))).data;
  } catch {
    modal.msgError('还款详情加载失败');
  } finally {
    loading.value = false;
  }
}

async function reloadAfterAction() {
  if (detail.value?.apply?.repayApplyId) {
    await load();
  }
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

function goPayments() {
  const businessNo = detail.value?.apply?.applyNo;
  void router.push({ path: '/credit/payment', query: businessNo ? { businessNo } : {} });
}

function goBack() {
  void router.push('/credit/repayment');
}

onMounted(load);
</script>

<style scoped>
.summary-card { margin: 12px 0; }
.summary-head { display: flex; align-items: flex-start; justify-content: space-between; gap: 16px; }
.summary-head h3 { margin: 0 0 6px; }
.summary-head p { margin: 0 0 12px; color: var(--el-text-color-secondary); }
.section-gap { margin-top: 12px; }
.dialog-actions { display: flex; gap: 8px; flex-wrap: wrap; margin-top: 12px; }
.sub-title { margin: 16px 0 8px; }
</style>
