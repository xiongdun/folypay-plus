<template>
  <div class="p-2 page-shell postloan-strategy-page">
    <el-card shadow="hover" class="search-panel">
      <el-form inline class="query-form">
        <el-form-item label="策略编码"><el-input v-model="query.strategyCode" clearable placeholder="如 POSTLOAN_M1" /></el-form-item>
        <el-form-item label="状态"><el-select v-model="query.status" clearable style="width: 150px"><el-option v-for="item in statusOptions" :key="item.value" :label="item.label" :value="item.value" /></el-select></el-form-item>
        <el-form-item label="模式"><el-select v-model="query.mode" clearable style="width: 120px"><el-option label="冠军" value="CHAMPION" /><el-option label="影子" value="SHADOW" /><el-option label="灰度" value="GRAY" /></el-select></el-form-item>
        <el-form-item label="产品"><el-input v-model="query.productCode" clearable placeholder="INSTALLMENT_MX_STD" /></el-form-item>
        <el-form-item><el-button type="primary" icon="Search" @click="handleQuery">搜索</el-button><el-button icon="Refresh" @click="resetQuery">重置</el-button></el-form-item>
      </el-form>
    </el-card>

    <el-card shadow="hover" class="table-panel mt-3">
      <template #header><div class="toolbar-shell"><div class="table-heading"><h3>贷后策略版本</h3></div><div class="toolbar-actions"><el-button v-hasPermi="['risk:postloan:add']" type="primary" icon="Plus" @click="openCreate">新增结构化版本</el-button><right-toolbar :search="false" @query-table="load" /></div></div></template>
      <el-alert title="配置化策略总开关由部署配置控制。影子与灰度只观察或按比例生效，任何版本都不会自动晋级为冠军。" type="info" :closable="false" class="mb-3" />
      <el-table v-loading="loading" :data="rows" border>
        <el-table-column label="策略/版本" min-width="180"><template #default="{ row }"><strong>{{ row.strategyCode }}</strong><div>{{ row.versionNo }}<el-tag v-if="row.currentChampion" size="small" type="success" class="ml-1">当前冠军</el-tag></div></template></el-table-column>
        <el-table-column label="模式/状态" width="150"><template #default="{ row }"><el-tag :type="modeType(row.releaseMode)">{{ modeLabel(row.releaseMode) }}</el-tag><el-tag :type="statusType(row.versionStatus)" class="ml-1">{{ statusLabel(row.versionStatus) }}</el-tag></template></el-table-column>
        <el-table-column label="适用范围" min-width="210"><template #default="{ row }"><div>{{ row.productCode || '*' }} / {{ row.overdueStage || 'ALL' }} / {{ row.customerGroup || '*' }}</div><small>优先级 {{ row.priority ?? '-' }}</small></template></el-table-column>
        <el-table-column label="行为分" width="130"><template #default="{ row }">{{ row.minBehaviorScore ?? '不限' }} ~ {{ row.maxBehaviorScore ?? '不限' }}</template></el-table-column>
        <el-table-column label="生效/失效" min-width="190"><template #default="{ row }"><div>{{ row.effectiveTime || '-' }}</div><small>{{ row.expireTime || '长期有效' }}</small></template></el-table-column>
        <el-table-column label="操作" width="290" fixed="right"><template #default="{ row }">
          <el-button link type="primary" @click="openDetail(row as PostloanStrategyVersionVO)">详情</el-button>
          <el-button v-if="row.versionStatus === 'PENDING_APPROVAL'" v-hasPermi="['risk:postloan:approve']" link type="success" @click="approveRow(row as PostloanStrategyVersionVO)">审批</el-button>
          <el-button v-if="row.versionStatus === 'PENDING_APPROVAL'" v-hasPermi="['risk:postloan:approve']" link type="danger" @click="rejectRow(row as PostloanStrategyVersionVO)">驳回</el-button>
          <el-button v-if="row.versionStatus === 'APPROVED'" v-hasPermi="['risk:postloan:publish']" link type="warning" @click="activateRow(row as PostloanStrategyVersionVO)">激活</el-button>
          <el-button v-if="row.versionStatus === 'PUBLISHED'" v-hasPermi="['risk:postloan:publish']" link type="warning" @click="pauseRow(row as PostloanStrategyVersionVO)">暂停</el-button>
          <el-button v-if="['PUBLISHED','PAUSED'].includes(row.versionStatus)" v-hasPermi="['risk:postloan:publish']" link type="danger" @click="stopRow(row as PostloanStrategyVersionVO)">停止</el-button>
          <el-button v-if="isHistorical(row as PostloanStrategyVersionVO)" v-hasPermi="['risk:postloan:rollback']" link type="danger" @click="rollbackRow(row as PostloanStrategyVersionVO)">申请回滚</el-button>
        </template></el-table-column>
      </el-table>
      <pagination v-show="total > 0" v-model:page="query.pageNum" v-model:limit="query.pageSize" :total="total" @pagination="load" />
    </el-card>

    <el-dialog v-model="createVisible" title="新增结构化贷后策略版本" width="920px" append-to-body>
      <el-alert title="保存后直接进入待审批；必须由不同登录身份的审批人批准。行为评分缺失必须显式选择路径，系统不会按满分处理。" type="warning" :closable="false" class="mb-3" />
      <el-form label-width="130px">
        <el-row :gutter="14"><el-col :span="12"><el-form-item label="策略编码" required><el-input v-model="form.strategyCode" placeholder="POSTLOAN_M1" /></el-form-item></el-col><el-col :span="12"><el-form-item label="策略名称"><el-input v-model="form.strategyName" /></el-form-item></el-col><el-col :span="12"><el-form-item label="版本号" required><el-input v-model="form.versionNo" placeholder="V1" /></el-form-item></el-col><el-col :span="12"><el-form-item label="发布模式"><el-select v-model="form.releaseMode"><el-option label="冠军" value="CHAMPION" /><el-option label="影子" value="SHADOW" /><el-option label="灰度" value="GRAY" /></el-select></el-form-item></el-col>
          <el-col :span="12"><el-form-item label="产品编码"><el-input v-model="form.productCode" placeholder="* 或 INSTALLMENT_MX_STD" /></el-form-item></el-col><el-col :span="12"><el-form-item label="逾期阶段"><el-select v-model="form.overdueStage"><el-option label="全部" value="ALL" /><el-option v-for="n in stages" :key="n" :label="n" :value="n" /><el-option v-for="n in ['M1+','M2+','M3+']" :key="n" :label="n" :value="n" /></el-select></el-form-item></el-col>
          <el-col :span="12"><el-form-item label="客群"><el-input v-model="form.customerGroup" placeholder="* 或客群编码" /></el-form-item></el-col><el-col :span="12"><el-form-item label="优先级"><el-input-number v-model="form.priority" :min="1" /></el-form-item></el-col>
          <el-col :span="12"><el-form-item label="行为分下限"><el-input-number v-model="form.minBehaviorScore" :min="0" :max="1000" :precision="0" /></el-form-item></el-col><el-col :span="12"><el-form-item label="行为分上限"><el-input-number v-model="form.maxBehaviorScore" :min="0" :max="1000" :precision="0" /></el-form-item></el-col>
          <el-col v-if="form.releaseMode === 'GRAY'" :span="12"><el-form-item label="灰度比例%"><el-input-number v-model="form.grayPercentage" :min="1" :max="99" /></el-form-item></el-col>
        </el-row>
        <el-divider content-position="left">风险分级</el-divider>
        <el-row :gutter="14"><el-col :span="8"><el-form-item label="中风险阈值"><el-input-number v-model="form.definition.mediumThreshold" :min="0" :max="1000" /></el-form-item></el-col><el-col :span="8"><el-form-item label="高风险阈值"><el-input-number v-model="form.definition.highThreshold" :min="0" :max="1000" /></el-form-item></el-col><el-col :span="8"><el-form-item label="严重阈值"><el-input-number v-model="form.definition.criticalThreshold" :min="0" :max="1000" /></el-form-item></el-col><el-col :span="8"><el-form-item label="逾期增量"><el-input-number v-model="form.definition.overdueRiskDelta" :min="0" :max="1000" /></el-form-item></el-col><el-col :span="8"><el-form-item label="失联最低风险"><el-input-number v-model="form.definition.lostContactRisk" :min="0" :max="1000" /></el-form-item></el-col><el-col :span="8"><el-form-item label="缺失评分路径"><el-select v-model="form.definition.missingBehaviorScorePath"><el-option label="持续观察" value="OBSERVE" /><el-option label="人工核查" value="MANUAL_CHECK" /><el-option label="跳过版本" value="SKIP" /></el-select></el-form-item></el-col></el-row>
        <el-form-item label="原因说明"><el-input v-model="form.definition.reason" maxlength="200" /></el-form-item>
        <el-divider content-position="left">动作规则</el-divider>
        <div v-for="(rule, index) in form.definition.actions" :key="index" class="action-row"><el-select v-model="rule.type" style="width: 150px"><el-option v-for="a in actionOptions" :key="a" :label="a" :value="a" /></el-select><el-select v-model="rule.minLevel" style="width: 115px"><el-option v-for="l in levelOptions" :key="l" :label="l" :value="l" /></el-select><span>至</span><el-select v-model="rule.maxLevel" style="width: 115px"><el-option v-for="l in levelOptions" :key="l" :label="l" :value="l" /></el-select><el-select v-model="rule.eventType" clearable placeholder="全部事件" style="width: 180px"><el-option v-for="e in eventTypes" :key="e" :label="e" :value="e" /></el-select><el-button link type="danger" @click="form.definition.actions.splice(index, 1)">移除</el-button></div>
        <el-button link type="primary" icon="Plus" @click="form.definition.actions.push({ type: 'OBSERVE', minLevel: 'LOW', maxLevel: 'CRITICAL' })">添加动作</el-button>
        <el-form-item label="备注" class="mt-3"><el-input v-model="form.remark" type="textarea" :rows="2" /></el-form-item>
      </el-form>
      <template #footer><el-button @click="createVisible = false">取消</el-button><el-button type="primary" plain @click="previewUnsaved">事件试算</el-button><el-button v-hasPermi="['risk:postloan:add']" type="primary" :loading="acting" @click="saveCreate">提交审批</el-button></template>
    </el-dialog>

    <el-drawer v-model="detailVisible" title="贷后策略版本详情" size="70%">
      <template v-if="detail">
        <el-descriptions :column="3" border><el-descriptions-item label="策略">{{ detail.strategyCode }} / {{ detail.versionNo }}</el-descriptions-item><el-descriptions-item label="状态">{{ statusLabel(detail.versionStatus) }} · {{ modeLabel(detail.releaseMode) }}</el-descriptions-item><el-descriptions-item label="当前冠军">{{ detail.currentChampion ? '是' : '否' }}</el-descriptions-item><el-descriptions-item label="适用范围">{{ detail.productCode }} / {{ detail.overdueStage }} / {{ detail.customerGroup }}</el-descriptions-item><el-descriptions-item label="优先级">{{ detail.priority }}</el-descriptions-item><el-descriptions-item label="依赖冠军">{{ detail.dependentChampionVersionId || '-' }}</el-descriptions-item><el-descriptions-item label="提交人">{{ detail.submittedBy || '-' }}</el-descriptions-item><el-descriptions-item label="审批人">{{ detail.approvedBy || '-' }}</el-descriptions-item><el-descriptions-item label="审批意见">{{ detail.approvalOpinion || '-' }}</el-descriptions-item></el-descriptions>
        <el-alert class="mt-3" type="info" :closable="false" title="相对当前冠军变化"><template #default>{{ detail.championChangeSummary?.changedFields?.join('、') || '无当前冠军对照' }}</template></el-alert>
        <el-card v-if="detail.decodedDefinition" shadow="never" class="mt-3"><template #header>结构化定义</template><p>阈值：中 {{ detail.decodedDefinition.mediumThreshold }} / 高 {{ detail.decodedDefinition.highThreshold }} / 严重 {{ detail.decodedDefinition.criticalThreshold }}；逾期增量 {{ detail.decodedDefinition.overdueRiskDelta }}；失联最低风险 {{ detail.decodedDefinition.lostContactRisk }}</p><p>行为评分缺失：{{ detail.decodedDefinition.missingBehaviorScorePath }}</p><el-table :data="detail.decodedDefinition.actions" size="small"><el-table-column prop="type" label="动作" /><el-table-column prop="minLevel" label="最低等级" /><el-table-column prop="maxLevel" label="最高等级" /><el-table-column prop="eventType" label="事件类型" /></el-table></el-card>
        <el-card shadow="never" class="mt-3"><template #header>只读规范制品</template><pre class="raw-json">{{ detail.definitionJson }}</pre><small>制品哈希：{{ detail.artifactHash }}</small></el-card>
        <el-card shadow="never" class="mt-3"><template #header>生命周期时间线</template><el-timeline><el-timeline-item v-for="item in detail.lifecycle || []" :key="item.lifecycleId" :timestamp="item.occurredTime">{{ item.action }} · {{ item.actor || 'system' }}<div>{{ item.beforeStatus }} → {{ item.afterStatus }}；{{ item.reason }}</div></el-timeline-item></el-timeline></el-card>
        <el-card shadow="never" class="mt-3"><template #header><div class="toolbar-shell"><span>候选差异与成熟效果</span><el-button link type="primary" :loading="observing" @click="loadObservation(detail.versionId)">刷新观察</el-button></div></template><template v-if="observation"><el-alert :title="observation.summary.promotionConclusionAllowed === false ? '仅展示观察证据，系统不自动给出冠军晋级结论' : ''" type="warning" :closable="false" /><el-descriptions :column="4" border class="mt-2"><el-descriptions-item label="命中数">{{ observation.summary.hitCount }}</el-descriptions-item><el-descriptions-item label="差异数">{{ observation.summary.differentCount }}</el-descriptions-item><el-descriptions-item label="等级变化">{{ observation.summary.levelChangedCount }}</el-descriptions-item><el-descriptions-item label="动作变化">{{ observation.summary.actionChangedCount }}</el-descriptions-item><el-descriptions-item label="成熟状态">{{ observation.summary.maturityStatus }}</el-descriptions-item><el-descriptions-item label="剩余天数">{{ observation.summary.remainingDays }}</el-descriptions-item><el-descriptions-item label="催收结果">{{ observation.summary.outcomeCount }}</el-descriptions-item><el-descriptions-item label="成熟结果">{{ observation.summary.matureOutcomeCount }}</el-descriptions-item></el-descriptions><el-table :data="observation.samples" size="small" class="mt-2"><el-table-column prop="eventId" label="事件" /><el-table-column prop="candidateMode" label="模式" /><el-table-column prop="appliedFlag" label="是否应用" /><el-table-column prop="occurredTime" label="发生时间" /></el-table></template><el-empty v-else description="尚未加载差异观察" /></el-card>
      </template>
    </el-drawer>

    <el-dialog v-model="previewVisible" title="事件试算结果（只读，无业务副作用）" width="720px" append-to-body><template v-if="preview"><el-alert :type="preview.changed ? 'warning' : 'success'" :title="preview.changed ? '候选与当前冠军结果存在差异' : '候选与当前冠军结果一致'" :closable="false" /><el-descriptions :column="2" border class="mt-3"><el-descriptions-item label="当前冠军">{{ preview.champion?.versionNo || '无匹配冠军' }} / {{ preview.champion?.level || '不匹配' }} / {{ preview.champion?.actions?.join('、') || '-' }}</el-descriptions-item><el-descriptions-item label="候选">{{ preview.candidate?.versionNo }} / {{ preview.candidate?.level || '跳过' }} / {{ preview.candidate?.actions?.join('、') || '-' }}</el-descriptions-item><el-descriptions-item label="候选说明" :span="2">{{ preview.candidate?.reason }}</el-descriptions-item></el-descriptions><el-alert v-if="preview.behaviorScoreMissing" type="warning" :closable="false" class="mt-3" title="行为评分缺失：已按候选显式路径评估，没有按满分处理" /></template><template #footer><el-button @click="previewVisible = false">关闭</el-button></template></el-dialog>
  </div>
</template>

<script setup lang="ts">
import { onMounted, ref } from 'vue';
import modal from '@/plugins/modal';
import { activatePostloanStrategy, approvePostloanStrategy, createPostloanStrategy, getPostloanStrategy, listPostloanStrategies, observePostloanStrategy, pausePostloanStrategy, previewPostloanStrategy, rejectPostloanStrategy, rollbackPostloanStrategy, stopPostloanStrategy } from '@/api/risk/postloan-strategy';
import type { PostloanObservationResult, PostloanPolicyDefinition, PostloanPreviewResult, PostloanStrategyCreateForm, PostloanStrategyPreviewForm, PostloanStrategyVersionVO } from '@/api/risk/postloan-strategy/types';

const stages = ['M0', 'M1', 'M2', 'M3', 'M4'];
const levelOptions = ['LOW', 'MEDIUM', 'HIGH', 'CRITICAL'];
const actionOptions = ['OBSERVE', 'MANUAL_CHECK', 'INCREASE_LIMIT', 'REDUCE_LIMIT', 'FREEZE', 'UNFREEZE', 'COLLECTION'];
const eventTypes = ['OVERDUE', 'REPAY_VERIFIED', 'PROMISE_BROKEN', 'LOST_CONTACT', 'COLLECTION_RESULT', 'SETTLED'];
const statusOptions = ['PENDING_APPROVAL', 'APPROVED', 'PUBLISHED', 'PAUSED', 'STOPPED', 'ARCHIVED', 'ROLLED_BACK', 'REJECTED'].map(value => ({ value, label: statusLabel(value) }));
const loading = ref(false);
const acting = ref(false);
const observing = ref(false);
const rows = ref<PostloanStrategyVersionVO[]>([]);
const total = ref(0);
const query = ref({ pageNum: 1, pageSize: 20, strategyCode: '', status: '', mode: '', productCode: '', overdueStage: '' });
const createVisible = ref(false);
const detailVisible = ref(false);
const previewVisible = ref(false);
const detail = ref<PostloanStrategyVersionVO>();
const preview = ref<PostloanPreviewResult>();
const observation = ref<PostloanObservationResult>();

function definition(): PostloanPolicyDefinition {
  return { schemaVersion: 1, mediumThreshold: 100, highThreshold: 300, criticalThreshold: 600, overdueRiskDelta: 50, lostContactRisk: 650, missingBehaviorScorePath: 'MANUAL_CHECK', reason: '消费分期贷后风险预警', actions: [{ type: 'OBSERVE', minLevel: 'LOW', maxLevel: 'CRITICAL', eventType: undefined }, { type: 'COLLECTION', minLevel: 'MEDIUM', maxLevel: 'CRITICAL', eventType: 'OVERDUE' }, { type: 'MANUAL_CHECK', minLevel: 'HIGH', maxLevel: 'CRITICAL', eventType: undefined }] };
}

function formDefault(): PostloanStrategyCreateForm {
  return { strategyCode: 'POSTLOAN_M1', strategyName: '消费分期M1贷后策略', versionNo: 'V1', releaseMode: 'SHADOW', grayPercentage: 100, productCode: 'INSTALLMENT_MX_STD', overdueStage: 'M1', customerGroup: '*', priority: 100, definition: definition() };
}
const form = ref<PostloanStrategyCreateForm>(formDefault());

function statusLabel(value?: string) { return ({ PENDING_APPROVAL: '待审批', APPROVED: '已批准', PUBLISHED: '已发布', PAUSED: '已暂停', STOPPED: '已停止', ARCHIVED: '已归档', ROLLED_BACK: '已回滚', REJECTED: '已驳回' } as Record<string, string>)[value || ''] || value || '-'; }
function modeLabel(value?: string) { return ({ CHAMPION: '冠军', SHADOW: '影子', GRAY: '灰度' } as Record<string, string>)[value || ''] || value || '-'; }
function statusType(value?: string) { return value === 'PUBLISHED' || value === 'APPROVED' ? 'success' : value === 'PENDING_APPROVAL' || value === 'PAUSED' ? 'warning' : value === 'REJECTED' || value === 'STOPPED' ? 'danger' : 'info'; }
function modeType(value?: string) { return value === 'CHAMPION' ? 'success' : value === 'GRAY' ? 'warning' : 'info'; }
function isHistorical(row: PostloanStrategyVersionVO) { return ['PUBLISHED', 'ARCHIVED', 'ROLLED_BACK', 'PAUSED', 'STOPPED'].includes(row.versionStatus); }

async function load() { loading.value = true; try { const response = await listPostloanStrategies(query.value); rows.value = response.data?.rows || []; total.value = Number(response.data?.total || 0); } finally { loading.value = false; } }
function handleQuery() { query.value.pageNum = 1; void load(); }
function resetQuery() { Object.assign(query.value, { pageNum: 1, strategyCode: '', status: '', mode: '', productCode: '', overdueStage: '' }); void load(); }
function openCreate() { form.value = formDefault(); createVisible.value = true; }

function validateForm(): boolean {
  const d = form.value.definition;
  if (!form.value.strategyCode.trim() || !form.value.versionNo.trim()) { modal.msgError('策略编码和版本号不能为空'); return false; }
  if (!(d.mediumThreshold < d.highThreshold && d.highThreshold < d.criticalThreshold)) { modal.msgError('风险阈值必须严格递增'); return false; }
  if (!d.actions.length) { modal.msgError('至少配置一个动作'); return false; }
  if (d.actions.some(a => levelOptions.indexOf(a.minLevel) > levelOptions.indexOf(a.maxLevel))) { modal.msgError('动作最低等级不能高于最高等级'); return false; }
  if (form.value.minBehaviorScore !== undefined && form.value.maxBehaviorScore !== undefined && form.value.minBehaviorScore > form.value.maxBehaviorScore) { modal.msgError('行为分下限不能高于上限'); return false; }
  return true;
}

function previewInput(): PostloanStrategyPreviewForm { return { ...form.value, eventType: 'OVERDUE', overdueDays: 10, eventProductCode: form.value.productCode, eventCustomerGroup: form.value.customerGroup, behaviorScore: undefined, lostContact: false, occurredTime: undefined }; }
async function previewUnsaved() { if (!validateForm()) return; acting.value = true; try { preview.value = (await previewPostloanStrategy(previewInput())).data; previewVisible.value = true; } finally { acting.value = false; } }
async function saveCreate() { if (!validateForm()) return; acting.value = true; try { await createPostloanStrategy(form.value); modal.msgSuccess('已创建待审批版本'); createVisible.value = false; await load(); } finally { acting.value = false; } }

async function openDetail(row: PostloanStrategyVersionVO) { detail.value = (await getPostloanStrategy(row.versionId)).data; observation.value = undefined; detailVisible.value = true; await loadObservation(row.versionId); }
async function loadObservation(versionId: string | number) { observing.value = true; try { observation.value = (await observePostloanStrategy(versionId, { limit: 20 })).data; } finally { observing.value = false; } }
function reason(title: string) { const value = window.prompt(title, ''); return value?.trim() || ''; }

async function approveRow(row: PostloanStrategyVersionVO) { const value = reason('请输入独立审批意见'); if (!value) return; await modal.confirm(`确认批准 ${row.strategyCode} / ${row.versionNo}？`); await approvePostloanStrategy(row.versionId, { reason: value }); modal.msgSuccess('审批完成'); await load(); }
async function rejectRow(row: PostloanStrategyVersionVO) { const value = reason('请输入驳回原因'); if (!value) return; await rejectPostloanStrategy(row.versionId, { reason: value }); modal.msgSuccess('已驳回'); await load(); }
async function activateRow(row: PostloanStrategyVersionVO) { const value = reason(`激活 ${row.versionNo} 的原因`); if (!value) return; const champion = rows.value.find(item => item.strategyId === row.strategyId && item.currentChampion); await modal.confirm(`激活 ${modeLabel(row.releaseMode)} ${row.versionNo}？冠军激活会切换新申请路由。`); await activatePostloanStrategy(row.versionId, { reason: value, expectedChampionVersionId: champion?.versionId }); modal.msgSuccess('激活完成'); await load(); }
async function pauseRow(row: PostloanStrategyVersionVO) { const value = reason('暂停原因'); if (!value) return; await pausePostloanStrategy(row.versionId, { reason: value }); modal.msgSuccess('已暂停'); await load(); }
async function stopRow(row: PostloanStrategyVersionVO) { const value = reason('停止原因'); if (!value) return; await modal.confirm(`停止 ${row.versionNo} 后不能恢复，只能申请回滚。`); await stopPostloanStrategy(row.versionId, { reason: value }); modal.msgSuccess('已停止'); await load(); }
async function rollbackRow(row: PostloanStrategyVersionVO) { const value = reason('回滚申请原因'); if (!value) return; await modal.confirm('回滚将复制该历史版本为新的待审批冠军版本，不会立即生效。'); await rollbackPostloanStrategy(row.versionId, { reason: value }); modal.msgSuccess('回滚版本已创建，等待独立审批'); await load(); }

onMounted(load);
</script>

<style scoped>
.action-row { display: flex; align-items: center; gap: 8px; margin-bottom: 8px; flex-wrap: wrap; }
.raw-json { white-space: pre-wrap; word-break: break-all; max-height: 220px; overflow: auto; background: #f5f7fa; padding: 12px; border-radius: 4px; }
@media (max-width: 900px) { .toolbar-shell { align-items: flex-start; gap: 8px; flex-direction: column; } }
</style>
