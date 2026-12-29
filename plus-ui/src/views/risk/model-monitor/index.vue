<template>
    <div class="p-2 page-shell risk-model-monitor-page">
        <el-tabs v-model="activeTab">
            <el-tab-pane label="模型监控与评估任务" name="monitor">
                <div class="search-wrap">
                    <el-card
                        shadow="hover"
                        class="search-panel"
                        :class="{ 'is-collapsed': !monitorShowSearch }"
                    >
                        <template #header>
                            <div
                                class="panel-heading search-panel-toggle"
                                @click.stop="monitorShowSearch = !monitorShowSearch"
                            >
                                <h3>监控筛选</h3>
                            </div>
                        </template>
                        <el-form :model="monitorQuery" :inline="true" class="query-form">
                            <el-form-item label="模型版本">
                                <el-select v-model="monitorQuery.modelVersionId" filterable placeholder="选择模型版本" style="width: 260px">
                                    <el-option
                                        v-for="item in versionOptions"
                                        :key="item.modelVersionId"
                                        :label="`${item.modelVersionId} / ${item.versionNo}`"
                                        :value="item.modelVersionId"
                                    />
                                </el-select>
                            </el-form-item>
                            <el-form-item label="窗口类型">
                                <el-select v-model="monitorQuery.windowType">
                                    <el-option label="日" value="DAY" />
                                    <el-option label="周" value="WEEK" />
                                    <el-option label="月" value="MONTH" />
                                </el-select>
                            </el-form-item>
                            <el-form-item>
                                <el-button v-hasPermi="['risk:model:query', 'risk:monitor:query']" type="primary" icon="Search" @click="loadReports">查询监控报告</el-button>
                                <el-button v-hasPermi="['risk:model:query', 'risk:monitor:config']" type="warning" :loading="buttonLoading" @click="runAutoMonitor">触发自动监控</el-button>
                            </el-form-item>
                        </el-form>
                    </el-card>
                </div>
                <el-card shadow="hover" class="table-panel">
                    <template #header>
                        <div class="toolbar-shell">
                            <div class="table-heading"><h3>模型 PSI/KS/AUC 与成熟效果监控</h3></div>
                            <div class="toolbar-actions">
                                <span v-hasPermi="['risk:model:query', 'risk:monitor:query']">
                                    <right-toolbar
                                        v-model:show-search="monitorShowSearch"
                                        :search="false"
                                        @query-table="loadReports"
                                    />
                                </span>
                            </div>
                        </div>
                    </template>
                    <el-alert
                        v-if="monitorReport"
                        :title="monitorReport.evaluationTaskRequired ? '监控越界：已生成评估任务与告警' : '监控指标在阈值内'"
                        :type="monitorReport.evaluationTaskRequired ? 'warning' : 'success'"
                        :description="`PSI ${monitorReport.scorePsi ?? '-'}，缺失率 ${monitorReport.inputMissingRate ?? '-'}，成熟样本 ${monitorReport.matureSampleCount}，KS ${monitorReport.matureKs ?? '-'}，AUC ${monitorReport.matureAuc ?? '-'}，告警：${monitorReport.alerts.join('；') || '无'}`"
                        :closable="false"
                        class="mb-3"
                    />
                    <el-table :data="reports" border>
                        <el-table-column label="窗口类型" prop="windowType" width="100" />
                        <el-table-column label="窗口开始" prop="windowStartTime" width="170" />
                        <el-table-column label="窗口结束" prop="windowEndTime" width="170" />
                        <el-table-column label="样本/成熟" width="130"><template #default="scope">{{ scope.row.sampleCount ?? 0 }}/{{ scope.row.matureSampleCount ?? 0 }}</template></el-table-column>
                        <el-table-column label="PSI" prop="psi" width="100" />
                        <el-table-column label="KS" prop="ks" width="100" />
                        <el-table-column label="AUC" prop="auc" width="100" />
                        <el-table-column label="校准误差" prop="calibration" width="110" />
                        <el-table-column label="告警级别" prop="alertLevel" width="110" />
                        <el-table-column label="报告URI" prop="reportUri" min-width="170" show-overflow-tooltip />
                    </el-table>
                </el-card>
            </el-tab-pane>

            <el-tab-pane label="挑战者与晋级" name="challenger">
                <el-card shadow="hover" class="table-panel">
                    <template #header>
                        <div class="toolbar-shell">
                            <div class="table-heading"><h3>模型挑战者实验、成熟评价与退出回落</h3></div>
                            <div class="toolbar-actions">
                                <el-button v-hasPermi="['risk:model:challenger', 'risk:monitor:config']" type="primary" plain icon="Plus" @click="challengerVisible = true">新增挑战者实验</el-button>
                                <span v-hasPermi="['risk:model:query', 'risk:monitor:query']">
                                    <right-toolbar
                                        v-model:show-search="challengerShowSearch"
                                        :search="false"
                                        @query-table="loadChallengers"
                                    />
                                </span>
                            </div>
                        </div>
                    </template>
                    <el-alert
                        title="挑战者实验按稳定分组版本隔离统计成熟表现；晋级需审批，退出/失败后回落到原冠军并保留历史证据。"
                        type="info"
                        :closable="false"
                        class="mb-3"
                    />
                    <el-table :data="challengers" border class="data-table">
                        <el-table-column label="实验编码" prop="experimentCode" min-width="150" />
                        <el-table-column label="名称" prop="experimentName" min-width="150" />
                        <el-table-column label="冠军版本" prop="championVersionId" width="110" />
                        <el-table-column label="挑战者版本" prop="challengerVersionId" width="120" />
                        <el-table-column label="流量(%)" prop="trafficRate" width="90" />
                        <el-table-column label="样本/成熟" width="120"><template #default="scope">{{ scope.row.sampleCount ?? 0 }}/{{ scope.row.matureSampleCount ?? 0 }}</template></el-table-column>
                        <el-table-column label="状态" prop="experimentStatus" width="130" />
                        <el-table-column
                            label="操作"
                            width="180"
                            fixed="right"
                            align="center"
                            class-name="small-padding fixed-width"
                        >
                            <template #default="scope">
                                <el-tooltip content="启动" placement="top">
                                    <el-button v-hasPermi="['risk:model:challenger', 'risk:monitor:config']" link type="success" icon="VideoPlay" @click="startChallenger(scope.row as ModelChallengerRow)" />
                                </el-tooltip>
                                <el-tooltip content="成熟评价" placement="top">
                                    <el-button v-hasPermi="['risk:model:challenger', 'risk:monitor:alert']" link type="primary" icon="DataAnalysis" @click="evaluateChallenger(scope.row as ModelChallengerRow)" />
                                </el-tooltip>
                                <el-tooltip content="晋级申请" placement="top">
                                    <el-button v-hasPermi="['risk:model:challenger', 'risk:monitor:alert']" link type="warning" icon="Top" @click="requestPromotion(scope.row as ModelChallengerRow)" />
                                </el-tooltip>
                                <el-tooltip content="晋级审批" placement="top">
                                    <el-button v-hasPermi="['risk:model:deploy', 'risk:monitor:alert']" link type="success" icon="CircleCheck" @click="approvePromotion(scope.row as ModelChallengerRow)" />
                                </el-tooltip>
                                <el-tooltip content="退出回落" placement="top">
                                    <el-button v-hasPermi="['risk:model:deploy', 'risk:monitor:alert']" link type="danger" icon="SwitchButton" @click="exitChallenger(scope.row as ModelChallengerRow)" />
                                </el-tooltip>
                            </template>
                        </el-table-column>
                    </el-table>
                    <el-alert
                        v-if="challengerEvaluation"
                        class="mt-3"
                        :title="challengerEvaluation.passed ? '挑战者成熟指标满足晋级条件' : '挑战者成熟指标未满足晋级条件'"
                        :type="challengerEvaluation.passed ? 'success' : 'warning'"
                        :description="challengerEvaluation.reasons.join('；')"
                        :closable="false"
                    />
                </el-card>
            </el-tab-pane>

            <el-tab-pane label="解释与公平性" name="explain">
                <div class="search-wrap">
                    <el-card
                        shadow="hover"
                        class="search-panel"
                        :class="{ 'is-collapsed': !explainShowSearch }"
                    >
                        <template #header>
                            <div
                                class="panel-heading search-panel-toggle"
                                @click.stop="explainShowSearch = !explainShowSearch"
                            >
                                <h3>解释与公平性筛选</h3>
                            </div>
                        </template>
                        <el-form :inline="true" class="query-form">
                            <el-form-item label="决策ID"><el-input v-model="explainDecisionId" clearable /></el-form-item>
                            <el-form-item>
                                <el-button v-hasPermi="['risk:model:explain']" type="primary" icon="Search" @click="loadExplanation">查询解释</el-button>
                            </el-form-item>
                            <el-form-item label="模型版本ID"><el-input v-model="fairnessModelVersionId" clearable /></el-form-item>
                            <el-form-item>
                                <el-button v-hasPermi="['risk:model:query']" icon="Search" @click="loadFairness">查询公平性</el-button>
                            </el-form-item>
                        </el-form>
                    </el-card>
                </div>
                <el-card shadow="hover" class="table-panel">
                    <template #header>
                        <div class="toolbar-shell">
                            <div class="table-heading"><h3>模型解释与群体公平性证据</h3></div>
                            <div class="toolbar-actions">
                                <el-tooltip content="刷新解释" placement="top">
                                    <el-button v-hasPermi="['risk:model:explain']" circle icon="Refresh" @click="loadExplanation" />
                                </el-tooltip>
                                <el-tooltip content="刷新公平性" placement="top">
                                    <el-button v-hasPermi="['risk:model:query']" circle icon="Refresh" @click="loadFairness" />
                                </el-tooltip>
                            </div>
                        </div>
                    </template>
                    <template v-if="explanation">
                        <el-alert
                            :title="explanation.sensitiveMasked ? '解释特征已脱敏展示' : '已授权查看模型解释'"
                            type="info"
                            :closable="false"
                            class="mb-3"
                        />
                        <el-descriptions :column="3" border class="mb-3">
                            <el-descriptions-item label="模型/版本">{{ explanation.modelCode || "-" }} / {{ explanation.modelVersion || "-" }}</el-descriptions-item>
                            <el-descriptions-item label="得分">{{ explanation.score ?? "-" }}</el-descriptions-item>
                            <el-descriptions-item label="原因码">{{ (explanation.reasonCodes || []).join("、") || "-" }}</el-descriptions-item>
                        </el-descriptions>
                        <el-table :data="explanation.topVariables || []" border class="mb-3">
                            <el-table-column label="主要影响变量" prop="variableCode" />
                            <el-table-column label="贡献" prop="contribution" />
                            <el-table-column label="脱敏值" prop="maskedValue" />
                        </el-table>
                    </template>
                    <el-table :data="fairnessList" border>
                        <el-table-column label="群体属性" prop="groupAttribute" />
                        <el-table-column label="公平性结论" prop="conclusion" />
                        <el-table-column label="是否通过" width="100"><template #default="scope">{{ scope.row.passed ? "通过" : "未通过" }}</template></el-table-column>
                        <el-table-column label="指标 JSON" prop="metricsJson" show-overflow-tooltip />
                    </el-table>
                </el-card>
            </el-tab-pane>
        </el-tabs>

        <el-dialog v-model="challengerVisible" title="新增模型挑战者实验" width="680px" append-to-body>
            <el-form :model="challengerForm" label-width="130px">
                <el-row :gutter="16">
                    <el-col :span="12"><el-form-item label="实验编码" required><el-input v-model="challengerForm.experimentCode" /></el-form-item></el-col>
                    <el-col :span="12"><el-form-item label="实验名称" required><el-input v-model="challengerForm.experimentName" /></el-form-item></el-col>
                    <el-col :span="12"><el-form-item label="场景" required><el-input v-model="challengerForm.sceneCode" /></el-form-item></el-col>
                    <el-col :span="12"><el-form-item label="挑战者流量(%)"><el-input-number v-model="challengerForm.trafficRate" :min="0" :max="100" /></el-form-item></el-col>
                    <el-col :span="12"><el-form-item label="冠军模型ID" required><el-input v-model="challengerForm.championId" /></el-form-item></el-col>
                    <el-col :span="12"><el-form-item label="冠军版本ID" required><el-input v-model="challengerForm.championVersionId" /></el-form-item></el-col>
                    <el-col :span="12"><el-form-item label="挑战者模型ID" required><el-input v-model="challengerForm.challengerId" /></el-form-item></el-col>
                    <el-col :span="12"><el-form-item label="挑战者版本ID" required><el-input v-model="challengerForm.challengerVersionId" /></el-form-item></el-col>
                    <el-col :span="12"><el-form-item label="开始时间" required><el-date-picker v-model="challengerForm.startTime" type="datetime" value-format="YYYY-MM-DD HH:mm:ss" /></el-form-item></el-col>
                    <el-col :span="12"><el-form-item label="观察期(天)" required><el-input-number v-model="challengerForm.observationDays" :min="1" /></el-form-item></el-col>
                </el-row>
                <el-form-item label="晋级评价 JSON" required><el-input v-model="challengerForm.metricDefinitionJson" type="textarea" :rows="3" class="code-input" /></el-form-item>
            </el-form>
            <template #footer>
                <el-button @click="challengerVisible = false">取消</el-button>
                <el-button type="primary" :loading="buttonLoading" @click="submitChallenger">保存实验</el-button>
            </template>
        </el-dialog>
    </div>
</template>

<script setup lang="ts">
import {
    approveModelChallengerPromotion,
    autoMonitorModelVersion,
    createModelChallenger,
    evaluateModelChallenger,
    exitModelChallenger,
    getModelExplanation,
    listModel,
    listModelChallengers,
    listModelFairness,
    listModelMonitorReports,
    listModelVersion,
    requestModelChallengerPromotion,
    startModelChallenger,
} from "@/api/risk/model";
import type {
    ModelChallengerEvaluationVO,
    ModelExplanationVO,
    ModelFairnessEvidenceVO,
    RiskModelChallengerForm,
    RiskModelMonitorSnapshotVO,
    RiskModelMonitoringReportVO,
    RiskModelVersionVO,
} from "@/api/risk/model/types";
import { useSearchToggle } from "@/hooks/form/useSearchToggle";
import modal from "@/plugins/modal";

const { showSearch: monitorShowSearch } = useSearchToggle();
const { showSearch: challengerShowSearch } = useSearchToggle();
const { showSearch: explainShowSearch } = useSearchToggle();

type ModelChallengerRow = {
    experimentId: string | number;
    experimentCode?: string;
    experimentName?: string;
    experimentStatus?: string;
    sampleCount?: number;
    matureSampleCount?: number;
};

const activeTab = ref("monitor");
const buttonLoading = ref(false);
const versionOptions = ref<RiskModelVersionVO[]>([]);
const monitorQuery = reactive<{ modelVersionId: string | number; windowType: string }>({
    modelVersionId: "",
    windowType: "DAY",
});
const reports = ref<RiskModelMonitorSnapshotVO[]>([]);
const monitorReport = ref<RiskModelMonitoringReportVO>();
const challengers = ref<ModelChallengerRow[]>([]);
const challengerEvaluation = ref<ModelChallengerEvaluationVO>();
const challengerVisible = ref(false);
const challengerForm = ref<RiskModelChallengerForm>({
    experimentCode: "",
    experimentName: "",
    sceneCode: "CREDIT",
    championId: "",
    championVersionId: "",
    challengerId: "",
    challengerVersionId: "",
    trafficRate: 10,
    startTime: "",
    observationDays: 7,
    metricDefinitionJson: '{"minMatureSamples":100}',
});
const explainDecisionId = ref("");
const fairnessModelVersionId = ref("");
const explanation = ref<ModelExplanationVO>();
const fairnessList = ref<ModelFairnessEvidenceVO[]>([]);

const loadVersionOptions = async () => {
    const models = await listModel({ pageNum: 1, pageSize: 50 });
    const result: RiskModelVersionVO[] = [];
    for (const model of models.data?.rows || []) {
        const versions = await listModelVersion({ pageNum: 1, pageSize: 20, modelId: model.modelId });
        result.push(...(versions.data?.rows || []));
    }
    versionOptions.value = result;
    if (!monitorQuery.modelVersionId && result.length) {
        monitorQuery.modelVersionId = result[0].modelVersionId;
    }
};
const loadReports = async () => {
    if (!monitorQuery.modelVersionId) return;
    const res = await listModelMonitorReports(monitorQuery.modelVersionId, {
        windowType: monitorQuery.windowType,
    });
    reports.value = res.data || [];
};
const runAutoMonitor = async () => {
    if (!monitorQuery.modelVersionId) return modal.msgError("请选择模型版本");
    buttonLoading.value = true;
    try {
        const res = await autoMonitorModelVersion(monitorQuery.modelVersionId, {
            modelVersionId: monitorQuery.modelVersionId,
            windowType: monitorQuery.windowType,
        });
        monitorReport.value = res.data?.report;
        modal.msgSuccess(
            res.data?.report?.evaluationTaskRequired ? "监控越界，已生成评估任务" : "监控完成",
        );
        await loadReports();
    } finally {
        buttonLoading.value = false;
    }
};
const loadChallengers = async () => {
    const res = await listModelChallengers();
    challengers.value = (res.data || []) as unknown as ModelChallengerRow[];
};
const submitChallenger = async () => {
    if (
        !challengerForm.value.experimentCode.trim() ||
        !challengerForm.value.championVersionId ||
        !challengerForm.value.challengerVersionId
    ) {
        modal.msgError("实验编码与冠军/挑战者版本不能为空");
        return;
    }
    try {
        JSON.parse(challengerForm.value.metricDefinitionJson);
    } catch {
        modal.msgError("晋级条件必须是合法 JSON");
        return;
    }
    buttonLoading.value = true;
    try {
        await createModelChallenger(challengerForm.value);
        modal.msgSuccess("模型挑战者实验已创建");
        challengerVisible.value = false;
        await loadChallengers();
    } finally {
        buttonLoading.value = false;
    }
};
const startChallenger = async (row: ModelChallengerRow) => {
    await modal.confirm(`确认启动挑战者实验 ${row.experimentCode}？`);
    await startModelChallenger(row.experimentId);
    modal.msgSuccess("挑战者实验已启动");
    await loadChallengers();
};
const evaluateChallenger = async (row: ModelChallengerRow) => {
    const res = await evaluateModelChallenger(row.experimentId);
    challengerEvaluation.value = res.data;
    await loadChallengers();
};
const requestPromotion = async (row: ModelChallengerRow) => {
    await modal.confirm(`确认对 ${row.experimentCode} 发起挑战者晋级申请？`);
    await requestModelChallengerPromotion(row.experimentId);
    modal.msgSuccess("晋级申请已生成");
    await loadChallengers();
};
const approvePromotion = async (row: ModelChallengerRow) => {
    const approver = window.prompt("审批人", "") || "";
    if (!approver.trim()) return;
    await approveModelChallengerPromotion(row.experimentId, {
        approver,
        opinion: "成熟指标满足晋级门禁",
    });
    modal.msgSuccess("挑战者晋级已批准");
    await loadChallengers();
};
const exitChallenger = async (row: ModelChallengerRow) => {
    const reason = window.prompt("退出原因", "挑战者指标恶化") || "";
    if (!reason.trim()) return;
    await exitModelChallenger(row.experimentId, { operator: "operator", reason });
    modal.msgSuccess("挑战者已退出并回落原冠军");
    await loadChallengers();
};
const loadExplanation = async () => {
    if (!explainDecisionId.value.trim()) return modal.msgError("决策ID不能为空");
    const res = await getModelExplanation(explainDecisionId.value.trim());
    explanation.value = res.data;
};
const loadFairness = async () => {
    if (!fairnessModelVersionId.value.trim()) return modal.msgError("模型版本ID不能为空");
    const res = await listModelFairness(fairnessModelVersionId.value.trim());
    fairnessList.value = res.data || [];
};

onMounted(async () => {
    await loadVersionOptions();
    await loadReports();
    await loadChallengers();
});
</script>
