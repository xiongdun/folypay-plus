<template>
    <div class="p-2 page-shell risk-review-page">
        <div class="search-wrap">
            <el-card shadow="hover" class="search-panel" :class="{ 'is-collapsed': !showSearch }">
                <template #header>
                    <div class="panel-heading search-panel-toggle" @click="showSearch = !showSearch">
                        <h3>复审队列筛选</h3>
                    </div>
                </template>
                <el-form ref="queryFormRef" :model="queryParams" :inline="true" class="query-form">
                    <el-form-item label="任务编号" prop="taskNo">
                        <el-input v-model="queryParams.taskNo" clearable @keyup.enter="handleQuery" />
                    </el-form-item>
                    <el-form-item label="业务单据ID" prop="bizId">
                        <el-input v-model="queryParams.bizId" clearable @keyup.enter="handleQuery" />
                    </el-form-item>
                    <el-form-item label="任务状态" prop="taskStatus">
                        <el-select v-model="queryParams.taskStatus" clearable>
                            <el-option
                                v-for="dict in risk_review_status"
                                :key="dict.value"
                                :label="dict.label"
                                :value="dict.value"
                            />
                        </el-select>
                    </el-form-item>
                    <el-form-item>
                        <el-button type="primary" icon="Search" @click="handleQuery">搜索</el-button>
                        <el-button icon="Refresh" @click="resetQuery">重置</el-button>
                    </el-form-item>
                </el-form>
            </el-card>
        </div>

        <el-card shadow="hover" class="table-panel">
            <template #header>
                <div class="toolbar-shell">
                    <div class="table-heading"><h3>人工复审队列</h3></div>
                    <div class="toolbar-actions">
                        <right-toolbar v-model:show-search="showSearch" :search="false" @query-table="getList" />
                    </div>
                </div>
            </template>
            <el-table v-loading="loading" :data="reviewList" border class="data-table">
                <el-table-column label="任务编号" prop="taskNo" min-width="150" />
                <el-table-column label="决策ID" prop="decisionId" width="100" />
                <el-table-column label="业务单据ID" prop="bizId" width="110" />
                <el-table-column label="机器结果" width="100">
                    <template #default="scope">
                        <dict-tag :options="risk_result" :value="scope.row.machineResult" />
                    </template>
                </el-table-column>
                <el-table-column label="金额/等级" width="150">
                    <template #default="scope">
                        {{ scope.row.applyAmount ?? '-' }} {{ scope.row.currency || '' }} /
                        {{ riskLevelLabel(scope.row.riskLevel) }}
                    </template>
                </el-table-column>
                <el-table-column label="状态" width="145">
                    <template #default="scope">
                        <dict-tag :options="risk_review_status" :value="scope.row.taskStatus" />
                    </template>
                </el-table-column>
                <el-table-column label="处理人" prop="assigneeName" width="110" />
                <el-table-column label="复核阶段" width="120">
                    <template #default="scope">
                        <el-tag :type="scope.row.taskStatus === 'PENDING_SECOND_REVIEW' ? 'warning' : 'info'">
                            {{ reviewStageText(scope.row as RiskReviewTaskVO) }}
                        </el-tag>
                    </template>
                </el-table-column>
                <el-table-column label="第二复核人ID" prop="secondReviewerId" width="125" />
                <el-table-column label="截止时间" width="165">
                    <template #default="scope">{{ parseTime(scope.row.dueTime) }}</template>
                </el-table-column>
                <el-table-column
                    label="操作"
                    width="280"
                    fixed="right"
                    align="center"
                    class-name="small-padding fixed-width"
                >
                    <template #default="scope">
                        <el-tooltip content="依据" placement="top">
                            <el-button
                                v-hasPermi="['risk:review:query']"
                                link
                                type="primary"
                                icon="Document"
                                @click="handleView(scope.row as RiskReviewTaskVO)"
                            />
                        </el-tooltip>
                        <el-tooltip
                            v-if="scope.row.taskStatus === 'PENDING'"
                            content="领取"
                            placement="top"
                        >
                            <el-button
                                v-hasPermi="['risk:review:claim']"
                                link
                                type="primary"
                                icon="User"
                                @click="handleClaim(scope.row as RiskReviewTaskVO)"
                            />
                        </el-tooltip>
                        <el-tooltip
                            v-if="scope.row.taskStatus === 'PENDING'"
                            content="分派"
                            placement="top"
                        >
                            <el-button
                                v-hasPermi="['risk:review:assign']"
                                link
                                type="primary"
                                icon="Share"
                                @click="openAssign(scope.row as RiskReviewTaskVO)"
                            />
                        </el-tooltip>
                        <el-tooltip
                            v-if="['CLAIMED', 'IN_REVIEW', 'WAITING_SUPPLEMENT'].includes(scope.row.taskStatus)"
                            content="复审意见"
                            placement="top"
                        >
                            <el-button
                                v-hasPermi="['risk:review:submit']"
                                link
                                type="success"
                                icon="EditPen"
                                @click="openDecision(scope.row as RiskReviewTaskVO, 'REVIEW')"
                            />
                        </el-tooltip>
                        <el-tooltip
                            v-if="
                                ['CLAIMED', 'IN_REVIEW', 'PENDING_SECOND_REVIEW', 'WAITING_SUPPLEMENT'].includes(
                                    scope.row.taskStatus
                                )
                            "
                            content="要求补件"
                            placement="top"
                        >
                            <el-button
                                v-hasPermi="['risk:review:supplement']"
                                link
                                type="primary"
                                icon="DocumentAdd"
                                @click="openDecision(scope.row as RiskReviewTaskVO, 'REQUEST')"
                            />
                        </el-tooltip>
                        <el-tooltip
                            v-if="scope.row.taskStatus === 'WAITING_SUPPLEMENT'"
                            content="提交补件"
                            placement="top"
                        >
                            <el-button
                                v-hasPermi="['risk:review:supplement']"
                                link
                                type="primary"
                                icon="Upload"
                                @click="openDecision(scope.row as RiskReviewTaskVO, 'SUBMIT')"
                            />
                        </el-tooltip>
                        <el-tooltip
                            v-if="scope.row.taskStatus === 'PENDING_SECOND_REVIEW'"
                            content="双人复核"
                            placement="top"
                        >
                            <el-button
                                v-hasPermi="['risk:review:secondReview']"
                                link
                                type="warning"
                                icon="UserFilled"
                                @click="openSecondReview(scope.row as RiskReviewTaskVO)"
                            />
                        </el-tooltip>
                        <el-tooltip
                            v-if="['APPROVED', 'REJECTED'].includes(scope.row.taskStatus)"
                            content="结果恢复"
                            placement="top"
                        >
                            <el-button
                                v-hasPermi="['risk:review:query']"
                                link
                                type="primary"
                                icon="RefreshLeft"
                                @click="handleRecover(scope.row as RiskReviewTaskVO)"
                            />
                        </el-tooltip>
                    </template>
                </el-table-column>
            </el-table>
            <pagination
                v-show="total > 0"
                v-model:page="queryParams.pageNum"
                v-model:limit="queryParams.pageSize"
                :total="total"
                @pagination="getList"
            />
        </el-card>

        <el-drawer v-model="detailVisible" title="复审机器依据与敏感证据" size="82%">
            <template v-if="currentTask">
                <el-alert
                    v-if="sensitiveMasked || !canViewSensitive"
                    title="服务端已按当前角色脱敏；变量值、原始报文和补件材料地址不向未授权角色展示。"
                    type="warning"
                    :closable="false"
                    class="mb-3"
                />
                <el-descriptions :column="4" border>
                    <el-descriptions-item label="任务编号">{{ currentTask.taskNo }}</el-descriptions-item>
                    <el-descriptions-item label="决策ID">{{ currentTask.decisionId }}</el-descriptions-item>
                    <el-descriptions-item label="机器结果">{{ resultLabel(currentTask.machineResult) }}</el-descriptions-item>
                    <el-descriptions-item label="首次意见">{{ resultLabel(firstProposalResult) }}</el-descriptions-item>
                    <el-descriptions-item label="处理人">{{ currentTask.assigneeName || '-' }}</el-descriptions-item>
                    <el-descriptions-item label="首次复审人ID">
                        {{ currentTask.firstReviewerId || '-' }}
                    </el-descriptions-item>
                    <el-descriptions-item label="第二复核人ID">
                        {{ currentTask.secondReviewerId || '-' }}
                    </el-descriptions-item>
                    <el-descriptions-item label="合规硬限制">
                        {{ currentTask.hardLimitFlag === 'Y' ? '是' : '否' }}
                    </el-descriptions-item>
                    <el-descriptions-item label="最终结果">
                        {{
                            currentTask.finalResult
                                ? resultLabel(currentTask.finalResult)
                                : currentTask.taskStatus === 'PENDING_SECOND_REVIEW'
                                  ? '待双人复核'
                                  : '-'
                        }}
                    </el-descriptions-item>
                    <el-descriptions-item label="是否推翻">
                        {{ currentTask.overrideFlag === 'Y' ? '是' : '否' }}
                    </el-descriptions-item>
                    <el-descriptions-item label="机器原因码" :span="2">
                        {{ currentTask.machineReasonCodes || '-' }}
                    </el-descriptions-item>
                </el-descriptions>
                <div class="mt-3 mb-3">
                    <el-button
                        v-hasPermi="['risk:decision:query']"
                        type="primary"
                        icon="View"
                        @click="openDecisionDetail"
                    >
                        查看完整决策与回放
                    </el-button>
                </div>
                <el-tabs>
                    <el-tab-pane label="变量与数据时点">
                        <el-table :data="reviewEvidence?.features || []" border>
                            <el-table-column label="变量" prop="variableCode" min-width="160" />
                            <el-table-column label="版本" prop="variableVersion" width="90" />
                            <el-table-column label="值" min-width="150">
                                <template #default="scope">
                                    {{ featureValue(scope.row as RiskDecisionFeatureVO) }}
                                </template>
                            </el-table-column>
                            <el-table-column label="来源" min-width="140">
                                <template #default="scope">
                                    {{ scope.row.sourceType }} / {{ scope.row.sourceCode }}
                                </template>
                            </el-table-column>
                            <el-table-column label="发生时间" width="165">
                                <template #default="scope">{{ parseTime(scope.row.eventTime) }}</template>
                            </el-table-column>
                            <el-table-column label="可用时间" width="165">
                                <template #default="scope">{{ parseTime(scope.row.availableTime) }}</template>
                            </el-table-column>
                            <el-table-column label="质量/缺失" min-width="130">
                                <template #default="scope">
                                    {{ scope.row.qualityStatus || '-' }} / {{ scope.row.missingReason || '-' }}
                                </template>
                            </el-table-column>
                        </el-table>
                    </el-tab-pane>
                    <el-tab-pane label="规则与模型">
                        <el-table :data="reviewEvidence?.ruleHits || []" border class="mb-3">
                            <el-table-column label="规则" prop="ruleCode" min-width="150" />
                            <el-table-column label="版本" prop="ruleVersion" width="90" />
                            <el-table-column label="命中" prop="hitFlag" width="70" />
                            <el-table-column label="结果" prop="hitResult" width="100" />
                            <el-table-column label="原因码" prop="reasonCode" width="140" />
                            <el-table-column label="硬限制" prop="hardStopFlag" width="80" />
                            <el-table-column label="允许推翻" prop="overrideAllowedFlag" width="90" />
                        </el-table>
                        <el-table :data="reviewEvidence?.models || []" border>
                            <el-table-column label="模型" prop="modelCode" min-width="150" />
                            <el-table-column label="版本" prop="modelVersion" width="100" />
                            <el-table-column
                                label="制品哈希"
                                prop="artifactHash"
                                min-width="180"
                                show-overflow-tooltip
                            />
                            <el-table-column label="评分" prop="score" width="100" />
                            <el-table-column label="状态" prop="modelStatus" width="100" />
                        </el-table>
                    </el-tab-pane>
                    <el-tab-pane label="版本与降级">
                        <el-descriptions :column="3" border>
                            <el-descriptions-item label="策略版本">
                                {{ reviewEvidence?.versions?.strategyVersion || '-' }}
                            </el-descriptions-item>
                            <el-descriptions-item label="发布ID">
                                {{ reviewEvidence?.versions?.releaseId || '-' }}
                            </el-descriptions-item>
                            <el-descriptions-item label="变量集版本">
                                {{ reviewEvidence?.versions?.variableSetVersion || '-' }}
                            </el-descriptions-item>
                            <el-descriptions-item label="离线数据">
                                {{ reviewEvidence?.versions?.offlineDataVersion || '-' }}
                            </el-descriptions-item>
                            <el-descriptions-item label="引擎版本">
                                {{ reviewEvidence?.versions?.engineVersion || '-' }}
                            </el-descriptions-item>
                            <el-descriptions-item label="主要降级">
                                {{ reviewEvidence?.decision.degradeCode || '-' }}
                            </el-descriptions-item>
                        </el-descriptions>
                        <el-table :data="reviewEvidence?.degrades || []" border class="mt-3">
                            <el-table-column label="降级" prop="code" min-width="160" />
                            <el-table-column label="来源" prop="source" width="120" />
                            <el-table-column label="原因" prop="reason" min-width="160" />
                            <el-table-column label="影响范围" prop="impactScope" min-width="180" />
                            <el-table-column label="时间" width="165">
                                <template #default="scope">{{ parseTime(scope.row.occurredAt) }}</template>
                            </el-table-column>
                        </el-table>
                    </el-tab-pane>
                    <el-tab-pane label="人工审计动作">
                        <el-table :data="reviewEvidence?.reviewActions || []" border>
                            <el-table-column label="轮次" prop="reviewRound" width="70" />
                            <el-table-column label="动作" width="130">
                                <template #default="scope">{{ labelOf(actionTypeMap, scope.row.actionType) }}</template>
                            </el-table-column>
                            <el-table-column label="操作人" prop="operatorName" width="110" />
                            <el-table-column label="岗位" width="120">
                                <template #default="scope">{{ labelOf(operatorRoleMap, scope.row.operatorRole) }}</template>
                            </el-table-column>
                            <el-table-column label="前结论" width="90">
                                <template #default="scope">{{ resultLabel(scope.row.beforeResult) }}</template>
                            </el-table-column>
                            <el-table-column label="后结论" width="90">
                                <template #default="scope">{{ resultLabel(scope.row.afterResult) }}</template>
                            </el-table-column>
                            <el-table-column label="理由码" prop="reasonCode" width="120" />
                            <el-table-column label="意见" prop="opinion" min-width="180" />
                            <el-table-column label="岗位分离" width="100">
                                <template #default="scope">{{ labelOf(checkStatusMap, scope.row.separationCheckStatus) }}</template>
                            </el-table-column>
                            <el-table-column label="硬限制校验" width="100">
                                <template #default="scope">{{ labelOf(checkStatusMap, scope.row.hardLimitCheckStatus) }}</template>
                            </el-table-column>
                            <el-table-column label="时间" width="165">
                                <template #default="scope">{{ parseTime(scope.row.actionTime) }}</template>
                            </el-table-column>
                        </el-table>
                    </el-tab-pane>
                </el-tabs>
            </template>
        </el-drawer>

        <el-dialog v-model="assignVisible" title="分派复审任务" width="500px" append-to-body>
            <el-form label-width="100px">
                <el-form-item label="处理人ID" required>
                    <el-input v-model="assignForm.assigneeId" type="number" :min="1" />
                </el-form-item>
                <el-form-item label="处理人姓名" required><el-input v-model="assignForm.assigneeName" /></el-form-item>
            </el-form>
            <template #footer>
                <el-button @click="assignVisible = false">取消</el-button>
                <el-button type="primary" @click="submitAssign">确认分派</el-button>
            </template>
        </el-dialog>

        <el-dialog
            v-model="decisionVisible"
            :title="
                decisionMode === 'REVIEW'
                    ? '提交首次人工意见'
                    : decisionMode === 'REQUEST'
                      ? '要求客户补件'
                      : '提交补件材料'
            "
            width="650px"
            append-to-body
            :close-on-click-modal="false"
        >
            <el-alert
                v-if="currentTask?.hardLimitFlag === 'Y' && decisionMode === 'REVIEW'"
                title="该决策包含不可人工覆盖的合规硬限制，不能推翻为通过。"
                type="error"
                :closable="false"
                class="mb-3"
            />
            <el-alert
                v-else-if="decisionMode === 'REVIEW'"
                title="首次提交只形成人工意见，任务将进入待双人复核，不会直接形成最终结果。"
                type="info"
                :closable="false"
                class="mb-3"
            />
            <el-form :model="decisionForm" label-width="110px">
                <el-form-item v-if="decisionMode === 'REVIEW'" label="人工意见" required>
                    <el-radio-group v-model="decisionForm.result">
                        <el-radio value="PASS">通过</el-radio>
                        <el-radio value="REJECT">拒绝</el-radio>
                    </el-radio-group>
                </el-form-item>
                <el-form-item v-if="decisionMode === 'REVIEW'" label="人工推翻">
                    <el-checkbox v-model="decisionForm.overrideMachine">
                        结论与机器结果不同，保留推翻前后证据
                    </el-checkbox>
                </el-form-item>
                <el-form-item v-if="decisionMode === 'REVIEW'" label="理由码" required>
                    <el-input v-model="decisionForm.reasonCode" />
                </el-form-item>
                <el-form-item :label="decisionMode === 'REVIEW' ? '复审意见' : '补件说明'" required>
                    <el-input v-model="decisionForm.opinion" type="textarea" :rows="4" />
                </el-form-item>
                <template v-if="decisionMode !== 'REVIEW'">
                    <el-form-item label="补件项目" required>
                        <el-input
                            v-model="decisionForm.supplementItems"
                            type="textarea"
                            :rows="3"
                            placeholder="多个项目以换行分隔"
                        />
                    </el-form-item>
                    <el-form-item v-if="decisionMode === 'REQUEST'" label="补件期限" required>
                        <el-date-picker
                            v-model="decisionForm.supplementDeadline"
                            type="datetime"
                            value-format="YYYY-MM-DD HH:mm:ss"
                        />
                    </el-form-item>
                    <el-form-item v-if="decisionMode === 'SUBMIT'" label="补件材料URI">
                        <el-input v-model="supplementUri" />
                    </el-form-item>
                </template>
            </el-form>
            <template #footer>
                <el-button @click="decisionVisible = false">取消</el-button>
                <el-button type="primary" :loading="buttonLoading" @click="submitDecision">提交</el-button>
            </template>
        </el-dialog>

        <el-dialog
            v-model="secondVisible"
            title="第二人独立复核"
            width="560px"
            append-to-body
            :close-on-click-modal="false"
        >
            <el-alert
                title="第二复核人不得与首次复审人相同；服务端强制岗位分离并记录违规尝试。"
                type="warning"
                :closable="false"
                class="mb-3"
            />
            <el-descriptions :column="2" border class="mb-3">
                <el-descriptions-item label="首次复审人ID">
                    {{ currentTask?.firstReviewerId || '-' }}
                </el-descriptions-item>
                <el-descriptions-item label="首次意见">{{ resultLabel(firstProposalResult) }}</el-descriptions-item>
            </el-descriptions>
            <el-form label-width="90px">
                <el-form-item label="复核结论">
                    <el-radio-group v-model="secondForm.approved">
                        <el-radio :value="true">同意首次意见</el-radio>
                        <el-radio :value="false">最终拒绝</el-radio>
                    </el-radio-group>
                </el-form-item>
                <el-form-item label="理由码" required><el-input v-model="secondForm.reasonCode" /></el-form-item>
                <el-form-item label="复核意见" required>
                    <el-input v-model="secondForm.opinion" type="textarea" :rows="4" />
                </el-form-item>
            </el-form>
            <template #footer>
                <el-button @click="secondVisible = false">取消</el-button>
                <el-button type="warning" :loading="buttonLoading" @click="submitSecondReview">提交独立复核</el-button>
            </template>
        </el-dialog>
    </div>
</template>

<script setup name="RiskReview" lang="ts">
import { useRouter } from 'vue-router';
import type { RiskDecisionDetailVO, RiskDecisionFeatureVO } from '@/api/risk/decision/types';
import type {
    RiskId,
    RiskReviewAssignForm,
    RiskReviewDecisionForm,
    RiskReviewQuery,
    RiskReviewSecondForm,
    RiskReviewTaskVO
} from '@/api/risk/review/types';
import {
    assignReview,
    claimReview,
    getReview,
    listReview,
    recoverReviewResult,
    requestReviewSupplement,
    secondReview,
    submitReviewDecision,
    submitReviewSupplement
} from '@/api/risk/review';
import { useLoading } from '@/hooks/async/useLoading';
import { useSearchReset } from '@/hooks/form/useSearchReset';
import { useSearchToggle } from '@/hooks/form/useSearchToggle';
import auth from '@/plugins/auth';
import modal from '@/plugins/modal';
import { useUserStore } from '@/store/modules/user';
import { useDict } from '@/utils/dict';
import { parseTime } from '@/utils/ruoyi';
import { maskSensitiveValue, reviewSubmissionErrors } from '@/views/risk/riskBusiness';

const router = useRouter();
const userStore = useUserStore();
const { risk_review_status, risk_result } = toRefs<any>(useDict('risk_review_status', 'risk_result'));
const queryFormRef = ref<ElFormInstance>();
const { loading, withLoading } = useLoading(true);
const { showSearch } = useSearchToggle();
const reviewList = ref<RiskReviewTaskVO[]>([]);
const total = ref(0);
const queryParams = ref<RiskReviewQuery>({ pageNum: 1, pageSize: 10 });
const currentTask = ref<RiskReviewTaskVO>();
const reviewEvidence = ref<RiskDecisionDetailVO>();
const sensitiveMasked = ref(false);
const detailVisible = ref(false);
const assignVisible = ref(false);
const decisionVisible = ref(false);
const secondVisible = ref(false);
const buttonLoading = ref(false);
const decisionMode = ref<'REVIEW' | 'REQUEST' | 'SUBMIT'>('REVIEW');
const supplementUri = ref('');
const canViewSensitive = computed(() => auth.hasPermi('risk:review:sensitive'));
const assignForm = reactive<RiskReviewAssignForm>({ assigneeId: '', assigneeName: '' });
const decisionForm = reactive<RiskReviewDecisionForm>({
    result: 'PASS',
    reasonCode: '',
    opinion: '',
    overrideMachine: false
});
const secondForm = reactive<RiskReviewSecondForm>({ approved: true, reasonCode: '', opinion: '' });
const firstProposalResult = computed(() => {
    const actions = reviewEvidence.value?.reviewActions || [];
    const proposal = actions.reduce(
        (latest, action) =>
            ['SUBMIT', 'OVERRIDE'].includes(action.actionType || '') && action.afterStatus === 'PENDING_SECOND_REVIEW'
                ? action
                : latest,
        undefined as (typeof actions)[number] | undefined
    );
    return proposal?.afterResult || currentTask.value?.finalResult || '';
});

const getList = async () => {
    await withLoading(async () => {
        const res = await listReview(queryParams.value);
        reviewList.value = res.data?.rows || [];
        total.value = res.data?.total || 0;
    });
};
const handleQuery = () => {
    queryParams.value.pageNum = 1;
    getList();
};
const { resetQuery } = useSearchReset({
    queryFormRef,
    queryParams,
    pageNumKey: 'pageNum',
    pageSizeKey: 'pageSize',
    initialPageSize: 10,
    afterReset: handleQuery
});
const loadReview = async (taskId: RiskId) => {
    const res = await getReview(taskId);
    currentTask.value = res.data?.task;
    reviewEvidence.value = res.data?.evidence;
    sensitiveMasked.value = res.data?.sensitiveMasked || false;
};
const refreshCurrent = async (taskId: RiskId) => {
    await loadReview(taskId);
    await getList();
};
const handleView = async (row: RiskReviewTaskVO) => {
    await loadReview(row.reviewTaskId);
    detailVisible.value = true;
};
const handleClaim = async (row: RiskReviewTaskVO) => {
    await modal.confirm(`确认领取复审任务 ${row.taskNo}？`);
    await claimReview(row.reviewTaskId);
    modal.msgSuccess('任务已领取');
    await getList();
};
const openAssign = (row: RiskReviewTaskVO) => {
    currentTask.value = row;
    Object.assign(assignForm, {
        assigneeId: row.assigneeId || '',
        assigneeName: row.assigneeName || ''
    });
    assignVisible.value = true;
};
const submitAssign = async () => {
    if (!currentTask.value || !assignForm.assigneeId || !assignForm.assigneeName.trim()) {
        modal.msgError('处理人ID和姓名不能为空');
        return;
    }
    await assignReview(currentTask.value.reviewTaskId, assignForm);
    modal.msgSuccess('分派成功');
    assignVisible.value = false;
    await getList();
};
const openDecision = (row: RiskReviewTaskVO, mode: 'REVIEW' | 'REQUEST' | 'SUBMIT') => {
    currentTask.value = row;
    decisionMode.value = mode;
    supplementUri.value = '';
    Object.assign(decisionForm, {
        result: mode === 'REVIEW' ? (row.machineResult === 'REJECT' ? 'REJECT' : 'PASS') : 'SUPPLEMENT',
        reasonCode: '',
        opinion: '',
        overrideMachine: false,
        supplementItems: '',
        supplementDeadline: ''
    });
    decisionVisible.value = true;
};
const submitDecision = async () => {
    if (!currentTask.value) return;
    const taskId = currentTask.value.reviewTaskId;
    if (decisionMode.value !== 'REVIEW') {
        const items = (decisionForm.supplementItems || '')
            .split('\n')
            .map(item => item.trim())
            .filter(Boolean);
        if (
            !items.length ||
            !decisionForm.opinion.trim() ||
            (decisionMode.value === 'REQUEST' && !decisionForm.supplementDeadline)
        ) {
            modal.msgError('补件项目、说明及要求的补件期限不能为空');
            return;
        }
        const payload = {
            items,
            deadline: decisionForm.supplementDeadline,
            supplementUri: supplementUri.value || undefined,
            opinion: decisionForm.opinion
        };
        buttonLoading.value = true;
        try {
            if (decisionMode.value === 'REQUEST') await requestReviewSupplement(taskId, payload);
            else await submitReviewSupplement(taskId, payload);
            modal.msgSuccess(decisionMode.value === 'REQUEST' ? '补件要求已登记' : '补件材料已提交，可继续复审');
            decisionVisible.value = false;
            await refreshCurrent(taskId);
        } finally {
            buttonLoading.value = false;
        }
        return;
    }
    decisionForm.overrideMachine = currentTask.value.machineResult !== decisionForm.result;
    const errors = reviewSubmissionErrors(currentTask.value, decisionForm, userStore.userId);
    if (errors.length) {
        modal.msgError(errors.join('；'));
        return;
    }
    buttonLoading.value = true;
    try {
        await submitReviewDecision(taskId, {
            finalResult: decisionForm.result as 'PASS' | 'REJECT',
            reasonCode: decisionForm.reasonCode,
            opinion: decisionForm.opinion
        });
        modal.msgSuccess('首次意见已提交，等待不同人员完成双人复核');
        decisionVisible.value = false;
        await refreshCurrent(taskId);
    } finally {
        buttonLoading.value = false;
    }
};
const openSecondReview = async (row: RiskReviewTaskVO) => {
    await loadReview(row.reviewTaskId);
    Object.assign(secondForm, { approved: true, reasonCode: '', opinion: '' });
    secondVisible.value = true;
};
const submitSecondReview = async () => {
    if (!currentTask.value) return;
    const proposed = ['PASS', 'REJECT'].includes(firstProposalResult.value)
        ? (firstProposalResult.value as 'PASS' | 'REJECT')
        : 'REJECT';
    const finalResult = secondForm.approved ? proposed : 'REJECT';
    const guardForm: RiskReviewDecisionForm = {
        result: finalResult,
        reasonCode: secondForm.reasonCode,
        opinion: secondForm.opinion,
        overrideMachine: currentTask.value.machineResult !== finalResult
    };
    const errors = reviewSubmissionErrors(currentTask.value, guardForm, userStore.userId, 'SECOND');
    if (errors.length) {
        modal.msgError(errors.join('；'));
        return;
    }
    buttonLoading.value = true;
    try {
        await secondReview(currentTask.value.reviewTaskId, {
            finalResult,
            reasonCode: secondForm.reasonCode,
            opinion: secondForm.opinion
        });
        modal.msgSuccess('双人复核完成，最终结果已按原决策关联恢复');
        secondVisible.value = false;
        await refreshCurrent(currentTask.value.reviewTaskId);
    } finally {
        buttonLoading.value = false;
    }
};
const handleRecover = async (row: RiskReviewTaskVO) => {
    await modal.confirm(`确认按复审任务 ${row.taskNo} 恢复同一最终结果投递？`);
    await recoverReviewResult(row.reviewTaskId);
    modal.msgSuccess('已恢复同一最终结果，不产生新决策');
};
const resultLabelMap: Record<string, string> = {
    PASS: '通过',
    REJECT: '拒绝',
    MANUAL: '人工复审',
    SUPPLEMENT: '补件'
};
const riskLevelMap: Record<string, string> = {
    CRITICAL: '严重',
    HIGH: '高',
    MEDIUM: '中',
    LOW: '低'
};
const actionTypeMap: Record<string, string> = {
    CLAIM: '领取',
    ASSIGN: '分派',
    SUBMIT: '提交复审意见',
    OVERRIDE: '推翻机器结论',
    SECOND_REVIEW: '双人复核',
    REQUEST_SUPPLEMENT: '要求补件',
    SUBMIT_SUPPLEMENT: '提交补件',
    TIMEOUT: '补件超时',
    REASSESS: '重新评估'
};
const operatorRoleMap: Record<string, string> = {
    REVIEWER: '复审人',
    SECOND_REVIEWER: '复核人',
    DISPATCHER: '分派人',
    SYSTEM: '系统'
};
const checkStatusMap: Record<string, string> = {
    PASSED: '通过',
    FAILED: '不通过',
    NOT_REQUIRED: '无需校验'
};
const labelOf = (map: Record<string, string>, value?: string) =>
    value ? map[value] || value : '-';
const resultLabel = (value?: string) => (value ? resultLabelMap[value] || value : '-');
const riskLevelLabel = (value?: string) => (value ? riskLevelMap[value] || value : '-');
const reviewStageText = (row: RiskReviewTaskVO) =>
    row.taskStatus === 'PENDING_SECOND_REVIEW' ? '待第二人复核' : row.secondReviewerId ? '复核完成' : '待首次意见';
const featureValue = (row: RiskDecisionFeatureVO) =>
    maskSensitiveValue(
        row.valueString ?? row.valueNumber ?? row.valueBool ?? row.valueTime,
        row.sensitiveLevel,
        canViewSensitive.value && !sensitiveMasked.value
    );
const openDecisionDetail = () => {
    if (currentTask.value)
        router.push({
            name: 'RiskDecisionDetail',
            params: { decisionId: String(currentTask.value.decisionId) }
        });
};
onMounted(getList);
</script>
