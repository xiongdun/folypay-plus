<template>
  <div class="p-2 page-shell credit-intake-detail">
    <el-page-header title="返回进件列表" @back="goBack"><template #content>进件详情 {{ detail?.apply?.applyNo || route.params.applyId }}</template></el-page-header>
    <div v-loading="loading">
      <template v-if="detail">
        <el-card shadow="hover" class="summary-card">
          <div class="summary-head">
            <div>
              <h3>{{ detail.apply.applyNo }} <credit-status-tag :value="detail.apply.bizStatus" /></h3>
              <p>流程状态：{{ creditStatusLabel(detail.apply.processStatus) }} · 业务状态：{{ creditStatusLabel(detail.apply.bizStatus) }} · 读取版本：{{ detail.applyVersion }}</p>
            </div>
            <div>
              <el-button v-hasPermi="['credit:intake:raw']" :disabled="!detail.rawPayloadAvailable" @click="loadRaw">查看原始报文</el-button>
              <el-button v-hasPermi="['credit:intake:recover']" type="warning" :loading="recovering" :disabled="detail.recovery?.recoveryStatus === 'NONE'" @click="recover">按原请求恢复</el-button>
            </div>
          </div>
          <el-alert v-if="detail.apply.processStatus === 'FAIL'" type="warning" :closable="false" title="技术处理失败不是业务拒绝；业务状态仍为申请中，可按原请求恢复。" />
          <el-descriptions :column="3" border class="section-gap">
            <el-descriptions-item label="客户ID">{{ detail.apply.customerId }}</el-descriptions-item>
            <el-descriptions-item label="产品ID">{{ detail.apply.productId }}</el-descriptions-item>
            <el-descriptions-item label="申请额度">{{ creditAmount(detail.apply.applyAmount, detail.apply.currency) }}</el-descriptions-item>
            <el-descriptions-item label="申请期限">{{ detail.apply.applyTerm ?? '-' }} 期</el-descriptions-item>
            <el-descriptions-item label="进件渠道">{{ detail.apply.applyChannel || '-' }}</el-descriptions-item>
            <el-descriptions-item label="商城订单号">{{ detail.apply.mallOrderNo || '-' }}</el-descriptions-item>
            <el-descriptions-item label="风险决策ID">{{ detail.apply.riskDecisionId || '-' }}</el-descriptions-item>
            <el-descriptions-item label="风险处理状态">{{ creditStatusLabel(detail.apply.riskProcessStatus) }}</el-descriptions-item>
            <el-descriptions-item label="风险结果">{{ creditStatusLabel(detail.apply.riskResult) }} / 最终 {{ detail.apply.riskFinalFlag || '-' }}</el-descriptions-item>
            <el-descriptions-item label="风险摘要" :span="3">{{ detail.apply.riskReasonSummary || '-' }}</el-descriptions-item>
          </el-descriptions>
        </el-card>

        <credit-detail-section title="恢复信息与原始请求关联" :empty="!detail.recovery?.requestId" empty-text="暂无风险恢复信息">
          <el-descriptions :column="3" border>
            <el-descriptions-item label="恢复状态"><credit-status-tag :value="detail.recovery?.recoveryStatus" /></el-descriptions-item>
            <el-descriptions-item label="Outbox请求号">{{ detail.recovery?.requestId || '-' }}</el-descriptions-item>
            <el-descriptions-item label="发布状态">{{ detail.recovery?.publishStatus || '-' }}</el-descriptions-item>
            <el-descriptions-item label="重试次数">{{ detail.recovery?.retryCount ?? 0 }} / {{ detail.recovery?.maxRetryCount ?? '-' }}</el-descriptions-item>
            <el-descriptions-item label="下次重试">{{ parseTime(detail.recovery?.nextRetryTime) || '-' }}</el-descriptions-item>
            <el-descriptions-item label="决策ID">{{ detail.recovery?.decisionId || '-' }}</el-descriptions-item>
            <el-descriptions-item label="最后错误" :span="3">{{ detail.recovery?.lastError || '-' }}</el-descriptions-item>
          </el-descriptions>
        </credit-detail-section>

        <credit-detail-section title="报文结构摘要" :empty="!detail.payloadSummary?.sections?.length" empty-text="无原始报文或无法生成摘要">
          <p class="muted">SHA-256：{{ detail.payloadSummary?.sha256 || '-' }} · 大小：{{ detail.payloadSummary?.sizeBytes ?? '-' }} bytes · {{ detail.payloadSummary?.parsed ? '结构可解析' : detail.payloadSummary?.message }}</p>
          <el-table :data="detail.payloadSummary?.sections || []" border size="small">
            <el-table-column label="分区" prop="name" min-width="140" />
            <el-table-column label="类型" prop="kind" width="90" />
            <el-table-column label="字段数" prop="fieldCount" width="90" />
            <el-table-column label="数组条数" prop="itemCount" width="100" />
            <el-table-column label="字段名（不含值）" min-width="260"><template #default="{ row }">{{ row.fieldNames?.join(', ') || '-' }}</template></el-table-column>
          </el-table>
        </credit-detail-section>

        <credit-detail-section title="授权摘要" :empty="!detail.consents.length" empty-text="本次进件无授权记录">
          <el-table :data="detail.consents" border size="small">
            <el-table-column label="授权类型" prop="consentType" min-width="140" /><el-table-column label="授权方式" prop="consentMethod" width="120" />
            <el-table-column label="告知版本" prop="noticeVersion" width="100" /><el-table-column label="授权时间" prop="consentTime" width="170" />
            <el-table-column label="撤回时间" prop="revokedTime" width="170" />
          </el-table>
        </credit-detail-section>

        <credit-detail-section title="流程节点" :empty="!detail.flowNodes.length" empty-text="无节点记录（未经过可配置节点编排）；不补造虚假节点。已有业务审计仍可查询。">
          <el-table :data="detail.flowNodes" border size="small">
            <el-table-column label="顺序" prop="nodeSeq" width="70" /><el-table-column label="节点" prop="nodeName" min-width="150" />
            <el-table-column label="状态" width="110"><template #default="{ row }"><credit-status-tag :value="row.nodeStatus" /></template></el-table-column>
            <el-table-column label="开始时间" prop="startTime" width="170" /><el-table-column label="耗时ms" prop="costTime" width="90" />
            <el-table-column label="失败原因" prop="errorMsg" min-width="180" />
          </el-table>
        </credit-detail-section>
      </template>
    </div>

    <el-dialog v-model="rawVisible" title="进件原始报文（敏感访问）" width="900px">
      <el-alert type="warning" :closable="false" title="原始报文可能包含完整客户敏感信息，本次访问已记录审计。" />
      <pre class="raw-payload">{{ prettyRaw }}</pre>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, ref } from 'vue';
import { useRoute, useRouter } from 'vue-router';
import { ElMessageBox } from 'element-plus';
import modal from '@/plugins/modal';
import { parseTime } from '@/utils/ruoyi';
import { getCreditIntake, getCreditIntakeRaw, recoverCreditIntake } from '@/api/credit/intake';
import type { CreditIntakeDetailVO, CreditIntakeRawPayloadVO } from '@/api/credit/intake/types';
import { creditAmount, creditStatusLabel } from '@/views/credit/shared/creditBusiness';
import CreditDetailSection from '@/views/credit/shared/components/CreditDetailSection.vue';
import CreditStatusTag from '@/views/credit/shared/components/CreditStatusTag.vue';
import { IdempotentRequestIds } from '@/views/credit/payment/paymentBusiness';

const route = useRoute();
const router = useRouter();
const loading = ref(true);
const recovering = ref(false);
const detail = ref<CreditIntakeDetailVO>();
const rawVisible = ref(false);
const raw = ref<CreditIntakeRawPayloadVO>();
const requestIds = new IdempotentRequestIds();
const prettyRaw = computed(() => {
  try {
    return JSON.stringify(JSON.parse(raw.value?.payload || '{}'), null, 2);
  } catch {
    return raw.value?.payload || '';
  }
});

async function load() {
  loading.value = true;
  try {
    detail.value = (await getCreditIntake(String(route.params.applyId))).data;
  } catch {
    modal.msgError('进件详情加载失败');
  } finally {
    loading.value = false;
  }
}

async function loadRaw() {
  try {
    raw.value = (await getCreditIntakeRaw(String(route.params.applyId))).data;
    rawVisible.value = true;
  } catch {
    modal.msgError('原始报文读取失败或无权访问');
  }
}

async function recover() {
  if (!detail.value || recovering.value) return;
  try {
    const result = await ElMessageBox.prompt('请输入恢复原因（必填）', '按原进件请求恢复', {
      inputValidator: value => (value && value.trim() ? true : '原因不能为空')
    });
    const applyId = String(route.params.applyId);
    const scope = `intake-recover:${applyId}`;
    recovering.value = true;
    await recoverCreditIntake(applyId, {
      requestId: requestIds.get(scope, 'credit-intake'),
      expectedVersion: detail.value.applyVersion || '',
      reason: result.value.trim()
    });
    requestIds.clear(scope);
    modal.msgSuccess('已按原请求触发恢复，正在回查最新状态');
    await load();
  } catch (error: any) {
    if (error !== 'cancel' && error !== 'close') modal.msgError('恢复失败；可使用同一请求号重试或刷新详情');
  } finally {
    recovering.value = false;
  }
}

function goBack() {
  void router.push('/credit/intake');
}
onMounted(load);
</script>

<style scoped>
.summary-card { margin: 12px 0; }
.summary-head { display: flex; align-items: flex-start; justify-content: space-between; gap: 16px; }
.summary-head h3 { margin: 0 0 6px; }
.summary-head p { margin: 0 0 12px; color: var(--el-text-color-secondary); }
.section-gap { margin-top: 12px; }
.muted { color: var(--el-text-color-secondary); }
.raw-payload { max-height: 60vh; overflow: auto; white-space: pre-wrap; word-break: break-all; }
</style>
