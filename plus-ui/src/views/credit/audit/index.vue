<template>
  <div class="p-2 page-shell credit-audit-page">
    <el-card shadow="hover" class="search-panel">
      <el-form :inline="true" :model="query" class="query-form">
        <el-form-item label="业务类型">
          <el-select v-model="query.businessType" style="width: 160px">
            <el-option label="获客授信（申请ID）" value="CREDIT" />
            <el-option label="贷后借据（借据ID）" value="LOAN" />
          </el-select>
        </el-form-item>
        <el-form-item label="业务ID"><el-input v-model="query.businessId" clearable placeholder="申请ID / 借据ID" @keyup.enter="loadTimeline" /></el-form-item>
        <el-form-item><el-button type="primary" :loading="loading" @click="loadTimeline">查询真实时间线</el-button></el-form-item>
        <el-form-item label="风险处置请求号"><el-input v-model="actionRequestId" clearable placeholder="按原 actionRequestId 查询" /></el-form-item>
        <el-form-item><el-button v-hasPermi="['credit:audit:evidence']" :loading="actionLoading" @click="loadRiskAction">查询风险回执</el-button></el-form-item>
      </el-form>
      <el-alert type="info" :closable="false" title="时间线只组合真实节点、审批、状态、额度、支付、核销、催收和风险记录；无记录的来源不补造节点。" />
    </el-card>

    <el-card v-if="timeline" shadow="hover" class="summary-card">
      <div class="summary-head">
        <div>
          <h3>{{ timeline.businessType }} / {{ timeline.businessNo || timeline.businessId }}</h3>
          <p>查询时间：{{ parseTime(timeline.generatedTime) }} · 合同号：{{ timeline.contractNo || '-' }} · 借据号：{{ timeline.billNo || '-' }} · 商城订单：{{ timeline.mallOrderNo || '-' }}</p>
        </div>
        <div>
          <el-button v-if="timeline.businessType === 'CREDIT'" v-hasPermi="['credit:audit:evidence']" type="warning" @click="loadRiskEvidence">查看风险授权证据</el-button>
          <el-tooltip content="回查刷新" placement="top">
            <el-button circle icon="Refresh" :loading="loading" @click="loadTimeline" />
          </el-tooltip>
        </div>
      </div>
      <div class="source-counts">
        <el-tag v-for="(count, source) in timeline.sourceCounts" :key="source" effect="plain">{{ creditStatusLabel(String(source)) }}：{{ count }}</el-tag>
        <el-tag v-if="!Object.keys(timeline.sourceCounts).length" type="info">无任何真实记录</el-tag>
      </div>
    </el-card>

    <credit-detail-section v-if="timeline" title="真实事件时间线" :empty="!timeline.events.length" empty-text="该业务暂无审计记录；不生成虚假节点补空时间线。">
      <el-timeline>
        <el-timeline-item
          v-for="event in timeline.events"
          :key="event.eventId"
          :timestamp="`业务时间 ${parseTime(event.occurredTime) || '-'} · 记录时间 ${parseTime(event.recordedTime) || '-'}`"
          placement="top"
        >
          <el-card shadow="never" class="event-card">
            <div class="event-head">
              <strong><credit-status-tag :value="event.source" /> {{ event.title || event.eventType }}</strong>
              <span class="muted">{{ event.eventType }}</span>
            </div>
            <div class="event-meta">
              <span>操作者：{{ event.actor || '-' }}</span>
              <span>请求号：{{ event.requestNo || '-' }}</span>
              <span>关联号：{{ event.referenceNo || '-' }}</span>
              <span v-if="event.riskDecisionId">风险决策：{{ event.riskDecisionId }}</span>
              <span v-if="event.amount !== undefined && event.amount !== null">金额：{{ creditAmount(event.amount, event.currency) }}</span>
            </div>
            <div v-if="event.fromStatus || event.toStatus || event.fromProcessStatus || event.toProcessStatus" class="event-meta">
              <span v-if="event.fromStatus || event.toStatus">状态：{{ event.fromStatus || '-' }} → {{ event.toStatus || '-' }}</span>
              <span v-if="event.fromProcessStatus || event.toProcessStatus">流程：{{ event.fromProcessStatus || '-' }} → {{ event.toProcessStatus || '-' }}</span>
            </div>
            <p v-if="event.detail" class="event-detail">{{ event.detail }}</p>
            <details v-if="event.attributes && Object.keys(event.attributes).length">
              <summary>结构化快照</summary>
              <pre class="attribute-json">{{ JSON.stringify(event.attributes, null, 2) }}</pre>
            </details>
          </el-card>
        </el-timeline-item>
      </el-timeline>
    </credit-detail-section>

    <credit-detail-section v-if="evidence" title="风险授权证据摘要">
      <credit-unavailable :summary="evidence.summary" />
      <el-descriptions :column="2" border>
        <el-descriptions-item label="授信申请号">{{ evidence.businessNo || '-' }}</el-descriptions-item>
        <el-descriptions-item label="风险决策ID">{{ evidence.riskDecisionId || '-' }}</el-descriptions-item>
        <el-descriptions-item label="风险请求号">{{ evidence.riskRequestId || '-' }}</el-descriptions-item>
        <el-descriptions-item label="摘要状态">{{ evidence.summary?.status || '-' }}</el-descriptions-item>
      </el-descriptions>
      <el-button v-if="evidence.riskDetailRoute" v-hasPermi="['risk:decision:query']" type="primary" link @click="goRiskDecision">跳转既有风险决策详情（授权摘要嵌入）</el-button>
    </credit-detail-section>

    <el-dialog v-model="riskActionVisible" title="风险处置回执（按原请求号，不重新执行）" width="760px">
      <pre class="attribute-json">{{ JSON.stringify(riskAction, null, 2) }}</pre>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue';
import { useRoute, useRouter } from 'vue-router';
import modal from '@/plugins/modal';
import { parseTime } from '@/utils/ruoyi';
import { getCreditAuditTimeline, getCreditRiskAction, getCreditRiskEvidence } from '@/api/credit/audit';
import type {
  CreditAuditBusinessType, CreditAuditRiskEvidenceVO, CreditAuditTimelineVO
} from '@/api/credit/audit/types';
import { creditAmount, creditStatusLabel } from '@/views/credit/shared/creditBusiness';
import CreditDetailSection from '@/views/credit/shared/components/CreditDetailSection.vue';
import CreditStatusTag from '@/views/credit/shared/components/CreditStatusTag.vue';
import CreditUnavailable from '@/views/credit/shared/components/CreditUnavailable.vue';

const route = useRoute();
const router = useRouter();
const loading = ref(false);
const actionLoading = ref(false);
const riskActionVisible = ref(false);
const actionRequestId = ref('');
const riskAction = ref<Record<string, any>>();
const timeline = ref<CreditAuditTimelineVO>();
const evidence = ref<CreditAuditRiskEvidenceVO>();
const query = reactive<{ businessType: CreditAuditBusinessType; businessId: string }>({
  businessType: 'CREDIT',
  businessId: ''
});

async function loadTimeline() {
  if (!query.businessId.trim()) {
    modal.msgWarning('请输入业务ID（授信申请ID或贷后借据ID）');
    return;
  }
  loading.value = true;
  evidence.value = undefined;
  try {
    timeline.value = (await getCreditAuditTimeline(query.businessType, query.businessId.trim())).data;
    void router.replace({ query: { businessType: query.businessType, businessId: query.businessId.trim() } });
  } catch {
    modal.msgError('审计时间线加载失败或无权访问');
  } finally {
    loading.value = false;
  }
}

async function loadRiskEvidence() {
  if (!timeline.value) return;
  try {
    evidence.value = (await getCreditRiskEvidence('CREDIT', timeline.value.businessId)).data;
  } catch {
    modal.msgError('风险证据暂不可用或无权访问');
  }
}

async function loadRiskAction() {
  if (!actionRequestId.value.trim()) {
    modal.msgWarning('请输入原 actionRequestId');
    return;
  }
  actionLoading.value = true;
  try {
    riskAction.value = (await getCreditRiskAction(actionRequestId.value.trim())).data;
    riskActionVisible.value = true;
  } catch {
    modal.msgError('风险处置回执暂不可用');
  } finally {
    actionLoading.value = false;
  }
}

function goRiskDecision() {
  const step = evidence.value?.riskDetailRoute;
  if (step) void router.push(step);
}

onMounted(() => {
  const type = String(route.query.businessType || 'CREDIT').toUpperCase();
  query.businessType = type === 'LOAN' ? 'LOAN' : 'CREDIT';
  query.businessId = String(route.query.businessId || '');
  if (query.businessId) void loadTimeline();
});
</script>

<style scoped>
.summary-card { margin-bottom: 12px; }
.summary-head { display: flex; align-items: flex-start; justify-content: space-between; gap: 16px; }
.summary-head h3 { margin: 0 0 6px; }
.summary-head p { margin: 0; color: var(--el-text-color-secondary); }
.source-counts { display: flex; flex-wrap: wrap; gap: 8px; margin-top: 12px; }
.event-card { margin-bottom: 4px; }
.event-head { display: flex; align-items: center; justify-content: space-between; gap: 12px; flex-wrap: wrap; }
.event-meta { display: flex; flex-wrap: wrap; gap: 8px 18px; margin-top: 8px; color: var(--el-text-color-secondary); font-size: 13px; }
.event-detail { margin: 10px 0 6px; white-space: pre-wrap; word-break: break-word; }
.attribute-json { max-height: 300px; overflow: auto; background: var(--el-fill-color-light); padding: 10px; border-radius: 4px; white-space: pre-wrap; word-break: break-all; }
.muted { color: var(--el-text-color-secondary); }
</style>
