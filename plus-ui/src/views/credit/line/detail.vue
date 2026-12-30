<template>
  <div class="p-2 page-shell credit-line-detail">
    <el-page-header title="返回额度列表" @back="goBack"><template #content>额度账户 #{{ route.params.lineId }}</template></el-page-header>
    <div v-loading="loading">
      <template v-if="detail">
        <el-card shadow="hover" class="summary-card">
          <div class="summary-head">
            <div>
              <h3>额度账户 {{ detail.line.lineId }} <credit-status-tag :value="detail.line.bizStatus" /></h3>
              <p>读取版本：{{ detail.line.version }}；所有命令必须携带该版本，提交前若已变化将要求刷新。</p>
            </div>
            <div class="actions">
              <el-button v-hasPermi="['credit:grant:line:adjust:request']" type="warning" :disabled="detail.line.bizStatus !== 'NORMAL'" @click="adjustVisible = true">申请额度调整</el-button>
              <el-button v-hasPermi="['credit:grant:line:freeze']" type="danger" plain :disabled="detail.line.bizStatus !== 'NORMAL'" :loading="acting" @click="simpleCommand('freeze')">冻结</el-button>
              <el-button v-hasPermi="['credit:grant:line:unfreeze']" type="success" plain :disabled="detail.line.bizStatus !== 'FROZEN'" :loading="acting" @click="simpleCommand('unfreeze')">解冻</el-button>
            </div>
          </div>
          <el-descriptions :column="3" border class="section-gap">
            <el-descriptions-item label="总额度">{{ creditAmount(detail.line.totalAmount, detail.line.currency) }}</el-descriptions-item>
            <el-descriptions-item label="已用额度">{{ creditAmount(detail.line.usedAmount, detail.line.currency) }}</el-descriptions-item>
            <el-descriptions-item label="可用额度">{{ creditAmount(detail.line.availableAmount, detail.line.currency) }}</el-descriptions-item>
            <el-descriptions-item label="冻结额度">{{ creditAmount(detail.line.frozenAmount, detail.line.currency) }}</el-descriptions-item>
            <el-descriptions-item label="生效/到期">{{ parseTime(detail.line.effectiveDate) || '-' }} / {{ parseTime(detail.line.expireDate) || '-' }}</el-descriptions-item>
            <el-descriptions-item label="授信合同">{{ detail.contract?.contractNo || detail.line.creditContractId }}</el-descriptions-item>
          </el-descriptions>
        </el-card>

        <credit-detail-section title="风险决策额度调整查询" :empty="false">
          <el-form inline>
            <el-form-item label="决策请求号"><el-input v-model="limitAdjustRequestId" clearable placeholder="LMT-..." /></el-form-item>
            <el-form-item>
              <el-button v-hasPermi="['credit:grant:line:query']" type="primary" @click="queryLimitAdjustResult">查询调整结果</el-button>
            </el-form-item>
          </el-form>
          <el-alert
            v-if="limitAdjustResult"
            :title="`请求 ${String(limitAdjustResult.requestId || limitAdjustRequestId)} 状态：${String(limitAdjustResult.adjustStatus || limitAdjustResult.status || '-')}`"
            :type="String(limitAdjustResult.adjustStatus || '').includes('REJECT') ? 'warning' : 'info'"
            :description="`目标额度 ${String(limitAdjustResult.targetAmount ?? '-')}，原因 ${String(limitAdjustResult.reason || '-')}，决策ID ${String(limitAdjustResult.decisionId || '-')}`"
            :closable="false"
          />
        </credit-detail-section>

        <credit-detail-section title="额度调整双人复核" :empty="!detail.reviews.length" empty-text="暂无额度调整复核申请">
          <el-table :data="detail.reviews" border size="small" class="data-table">
            <el-table-column label="复核ID" prop="reviewId" width="100" />
            <el-table-column label="状态" width="110"><template #default="{ row }"><credit-status-tag :value="row.status" /></template></el-table-column>
            <el-table-column label="申请人" prop="requestedBy" width="120" />
            <el-table-column label="申请原因" prop="reason" min-width="180" />
            <el-table-column label="目标总额度" min-width="130"><template #default="{ row }">{{ creditAmount(row.payload?.targetTotal) }}</template></el-table-column>
            <el-table-column label="复核人" prop="reviewedBy" width="120" />
            <el-table-column label="复核/执行" width="110" fixed="right" align="center">
              <template #default="{ row }">
                <template v-if="row.status === 'PENDING'">
                  <el-alert v-if="row.requestedBy === userStore.name" type="warning" :closable="false" title="申请人不能复核自己的申请" />
                  <template v-else>
                    <el-tooltip content="批准并执行" placement="top">
                      <el-button v-hasPermi="['credit:grant:line:adjust:review']" link type="success" icon="CircleCheck" @click="decideReview(row as CreditAdminReviewVO, true)"></el-button>
                    </el-tooltip>
                    <el-tooltip content="拒绝" placement="top">
                      <el-button v-hasPermi="['credit:grant:line:adjust:review']" link type="danger" icon="CircleClose" @click="decideReview(row as CreditAdminReviewVO, false)"></el-button>
                    </el-tooltip>
                  </template>
                </template>
                <span v-else>{{ row.reviewNote || '-' }}</span>
              </template>
            </el-table-column>
          </el-table>
        </credit-detail-section>

        <credit-detail-section title="额度变动流水" :empty="!detail.logs.length" empty-text="暂无额度变动记录">
          <el-table :data="detail.logs" border size="small">
            <el-table-column label="类型" width="100"><template #default="{ row }"><dict-tag :options="credit_line_change_type" :value="row.changeType" /></template></el-table-column>
            <el-table-column label="变动金额" min-width="120"><template #default="{ row }">{{ creditAmount(row.changeAmount) }}</template></el-table-column>
            <el-table-column label="总额（前→后）" min-width="180"><template #default="{ row }">{{ creditAmount(row.beforeTotal) }} → {{ creditAmount(row.afterTotal) }}</template></el-table-column>
            <el-table-column label="已用（前→后）" min-width="180"><template #default="{ row }">{{ creditAmount(row.beforeUsed) }} → {{ creditAmount(row.afterUsed) }}</template></el-table-column>
            <el-table-column label="可用（前→后）" min-width="180"><template #default="{ row }">{{ creditAmount(row.beforeAvailable) }} → {{ creditAmount(row.afterAvailable) }}</template></el-table-column>
            <el-table-column label="冻结（前→后）" min-width="180"><template #default="{ row }">{{ creditAmount(row.beforeFrozen) }} → {{ creditAmount(row.afterFrozen) }}</template></el-table-column>
            <el-table-column label="原因 / 操作人" min-width="200"><template #default="{ row }">{{ row.changeReason || '-' }} / {{ row.operator || '-' }}</template></el-table-column>
            <el-table-column label="关联请求" prop="refNo" min-width="150" /><el-table-column label="时间" prop="createTime" width="170" />
          </el-table>
        </credit-detail-section>
      </template>
    </div>

    <el-dialog v-model="adjustVisible" title="申请额度调整（双人复核）" width="560px">
      <el-alert type="info" :closable="false" title="此处只创建复核申请；批准前不会修改总额度，也不会生成额度流水。" />
      <el-form label-width="120px" class="dialog-form">
        <el-form-item label="目标总额度"><el-input-number v-model="adjustForm.targetTotal" :min="0" :precision="2" style="width: 100%" /></el-form-item>
        <el-form-item label="调整原因"><el-input v-model="adjustForm.reason" type="textarea" :rows="3" maxlength="500" show-word-limit /></el-form-item>
      </el-form>
      <template #footer><el-button @click="adjustVisible = false">取消</el-button><el-button v-hasPermi="['credit:grant:line:adjust:request']" type="primary" :loading="acting" @click="requestAdjust">提交复核申请</el-button></template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref, toRefs } from 'vue';
import { useRoute, useRouter } from 'vue-router';
import { ElMessageBox } from 'element-plus';
import modal from '@/plugins/modal';
import { useDict } from '@/utils/dict';
import { parseTime } from '@/utils/ruoyi';
import { useUserStore } from '@/store/modules/user';
import {
  decideCreditLineAdjust, freezeCreditLine, getCreditLine, getCreditLineLimitAdjust, requestCreditLineAdjust, unfreezeCreditLine
} from '@/api/credit/line';
import type { CreditLineAdminDetailVO, CreditLineAdjustCommand } from '@/api/credit/line/types';
import type { CreditAdminReviewVO } from '@/api/credit/common/types';
import { creditAmount } from '@/views/credit/shared/creditBusiness';
import CreditDetailSection from '@/views/credit/shared/components/CreditDetailSection.vue';
import CreditStatusTag from '@/views/credit/shared/components/CreditStatusTag.vue';
import { IdempotentRequestIds } from '@/views/credit/payment/paymentBusiness';

const route = useRoute();
const router = useRouter();
const userStore = useUserStore();
const { credit_line_change_type } = toRefs<any>(useDict('credit_line_change_type'));
const loading = ref(true);
const acting = ref(false);
const detail = ref<CreditLineAdminDetailVO>();
const adjustVisible = ref(false);
const limitAdjustRequestId = ref('');
const limitAdjustResult = ref<Record<string, unknown>>();
const requestIds = new IdempotentRequestIds();
const adjustForm = reactive<CreditLineAdjustCommand>({ requestId: '', expectedVersion: '', targetTotal: 0, reason: '' });
const lineId = computed(() => String(route.params.lineId));

async function load() {
  loading.value = true;
  try {
    detail.value = (await getCreditLine(lineId.value)).data;
  } catch {
    modal.msgError('额度详情加载失败');
  } finally {
    loading.value = false;
  }
}

async function simpleCommand(action: 'freeze' | 'unfreeze') {
  if (!detail.value || acting.value) return;
  const label = action === 'freeze' ? '冻结' : '解冻';
  try {
    const result = await ElMessageBox.prompt(`请输入额度${label}原因（必填）`, `额度${label}`, {
      inputValidator: value => (value && value.trim() ? true : '原因不能为空')
    });
    acting.value = true;
    const scope = `line-${action}:${lineId.value}`;
    const command = {
      requestId: requestIds.get(scope, 'credit-line'),
      expectedVersion: String(detail.value.line.version),
      reason: result.value.trim()
    };
    if (action === 'freeze') await freezeCreditLine(lineId.value, command);
    else await unfreezeCreditLine(lineId.value, command);
    requestIds.clear(scope);
    modal.msgSuccess(`已${label}，正在回查最新额度`);
    await load();
  } catch (error: any) {
    if (error !== 'cancel' && error !== 'close') modal.msgError(`${label}失败；可使用同一请求号重试或刷新`);
  } finally {
    acting.value = false;
  }
}

async function requestAdjust() {
  if (!detail.value || acting.value) return;
  if (adjustForm.targetTotal === undefined || !adjustForm.reason?.trim()) {
    modal.msgWarning('请填写目标总额度和调整原因');
    return;
  }
  try {
    acting.value = true;
    const scope = `line-adjust:${lineId.value}`;
    await requestCreditLineAdjust(lineId.value, {
      requestId: requestIds.get(scope, 'credit-line'),
      expectedVersion: String(detail.value.line.version),
      targetTotal: adjustForm.targetTotal,
      reason: adjustForm.reason.trim()
    });
    requestIds.clear(scope);
    adjustVisible.value = false;
    modal.msgSuccess('已提交双人复核申请，批准前额度不变');
    await load();
  } catch {
    modal.msgError('额度调整复核申请失败，可使用同一请求号重试');
  } finally {
    acting.value = false;
  }
}

async function decideReview(review: CreditAdminReviewVO, approved: boolean) {
  if (review.requestedBy === userStore.name) {
    modal.msgWarning('申请人与复核人不能相同');
    return;
  }
  try {
    let note = '';
    if (!approved) {
      const result = await ElMessageBox.prompt('拒绝复核原因（必填）', '拒绝额度调整', {
        inputValidator: value => (value && value.trim() ? true : '原因不能为空')
      });
      note = result.value.trim();
    }
    const scope = `line-review:${review.reviewId}:${approved ? 'yes' : 'no'}`;
    await decideCreditLineAdjust(review.reviewId, {
      requestId: requestIds.get(scope, 'credit-review'),
      approved,
      note: note || undefined
    });
    requestIds.clear(scope);
    modal.msgSuccess(approved ? '已批准并执行额度调整，正在回查' : '已拒绝额度调整复核');
    await load();
  } catch (error: any) {
    if (error !== 'cancel' && error !== 'close') modal.msgError('复核失败，可使用同一请求号重试');
  }
}

async function queryLimitAdjustResult() {
  if (!limitAdjustRequestId.value.trim()) {
    modal.msgWarning('请输入风险决策额度调整请求号');
    return;
  }
  limitAdjustResult.value = (await getCreditLineLimitAdjust(limitAdjustRequestId.value.trim())).data;
}

function goBack() {
  void router.push('/credit/line');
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
.dialog-form { margin-top: 12px; }
</style>
