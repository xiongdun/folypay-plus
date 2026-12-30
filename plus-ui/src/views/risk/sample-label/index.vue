<template>
    <div class="p-2 page-shell risk-sample-label-page">
        <el-tabs v-model="activeTab">
            <el-tab-pane label="模型样本" name="samples">
                <div class="search-wrap">
                    <el-card
                        shadow="hover"
                        class="search-panel"
                        :class="{ 'is-collapsed': !sampleShowSearch }"
                    >
                        <template #header>
                            <div
                                class="panel-heading search-panel-toggle"
                                @click.stop="sampleShowSearch = !sampleShowSearch"
                            >
                                <h3>样本筛选</h3>
                            </div>
                        </template>
                        <el-form :model="sampleQuery" :inline="true" class="query-form">
                            <el-form-item label="样本编号"
                                ><el-input v-model="sampleQuery.sampleNo" clearable
                            /></el-form-item>
                            <el-form-item label="样本类型"
                                ><el-select v-model="sampleQuery.sampleType" clearable placeholder="全部"
                                    ><el-option v-for="item in sampleTypeOptions" :key="item.value" :label="item.label" :value="item.value" /></el-select
                            ></el-form-item>
                            <el-form-item label="时点校验"
                                ><el-select v-model="sampleQuery.pointInTimeStatus" clearable placeholder="全部"
                                    ><el-option label="未校验" value="NOT_CHECKED" /><el-option label="通过" value="PASSED" /><el-option label="失败" value="FAILED" /></el-select
                            ></el-form-item>
                            <el-form-item
                                ><el-button
                                    v-hasPermi="['risk:model:list', 'risk:sample:list']"
                                    type="primary"
                                    icon="Search"
                                    @click="loadSamples"
                                    >查询</el-button
                                ></el-form-item
                            >
                        </el-form>
                    </el-card>
                </div>
                <el-card shadow="hover" class="table-panel">
                    <template #header>
                        <div class="toolbar-shell">
                            <div class="table-heading"><h3>决策样本与拒绝推断</h3></div>
                            <div class="toolbar-actions">
                                <span v-hasPermi="['risk:model:list', 'risk:sample:list']">
                                    <right-toolbar
                                        v-model:show-search="sampleShowSearch"
                                        :search="false"
                                        @query-table="loadSamples"
                                    />
                                </span>
                            </div>
                        </div>
                    </template>
                    <el-alert
                        title="样本快照仅展示摘要与哈希；拒绝样本不直接标记为好客户，放行/拒绝推断需经审批口径。"
                        type="info"
                        :closable="false"
                        class="mb-3"
                    />
                    <el-table v-loading="loading" :data="samples" border class="data-table">
                        <el-table-column label="样本编号" prop="sampleNo" min-width="160" />
                        <el-table-column label="决策ID" prop="decisionId" width="170" />
                        <el-table-column label="类型" prop="sampleType" width="90" />
                        <el-table-column label="时点校验" prop="pointInTimeStatus" width="110" />
                        <el-table-column label="样本状态" prop="sampleStatus" width="110" />
                        <el-table-column label="拒绝标志/口径" width="160"><template #default="scope">{{ scope.row.rejectFlag || "-" }} / {{ scope.row.rejectInferenceMethod || "-" }}</template></el-table-column>
                        <el-table-column label="快照哈希" prop="snapshotHash" min-width="170" show-overflow-tooltip />
                        <el-table-column label="标签" width="140"><template #default="scope">{{ (scope.row.labels || []).map((item: RiskSampleLabelVO) => `${item.yCode}:${item.labelValue}`).join("，") || "-" }}</template></el-table-column>
                        <el-table-column
                            label="操作"
                            width="125"
                            fixed="right"
                            align="center"
                            class-name="small-padding fixed-width"
                        >
                            <template #default="scope">
                                <el-tooltip content="维护备注" placement="top">
                                    <el-button
                                        v-hasPermi="['risk:model:edit', 'risk:sample:label']"
                                        link
                                        type="primary"
                                        icon="Edit"
                                        @click="openSampleDialog(scope.row as RiskSampleVO)"
                                    />
                                </el-tooltip>
                                <el-tooltip v-if="scope.row.sampleStatus === 'ACTIVE'" content="作废样本" placement="top">
                                    <el-button
                                        v-hasPermi="['risk:model:edit', 'risk:sample:label']"
                                        link
                                        type="warning"
                                        icon="CircleClose"
                                        @click="openInvalidateDialog(scope.row as RiskSampleVO)"
                                    />
                                </el-tooltip>
                                <el-tooltip v-if="canRejectInference(scope.row as RiskSampleVO)" content="拒绝推断" placement="top">
                                    <el-button
                                        v-hasPermi="['risk:model:edit', 'risk:sample:label']"
                                        link
                                        type="danger"
                                        icon="Remove"
                                        @click="openRejectInferenceDialog(scope.row as RiskSampleVO)"
                                    />
                                </el-tooltip>
                            </template>
                        </el-table-column>
                    </el-table>
                    <el-pagination
                        v-model:current-page="sampleQuery.pageNum"
                        v-model:page-size="sampleQuery.pageSize"
                        :total="sampleTotal"
                        layout="total, prev, pager, next"
                        class="mt-3"
                        @current-change="loadSamples"
                    />
                </el-card>
            </el-tab-pane>

            <el-tab-pane label="Y 定义" name="ydef">
                <el-card shadow="hover" class="table-panel">
                    <template #header>
                        <div class="toolbar-shell">
                            <div class="table-heading"><h3>产品 Y 定义与成熟规则</h3></div>
                            <div class="toolbar-actions">
                                <el-button
                                    v-hasPermi="['risk:model:add', 'risk:sample:label']"
                                    type="primary"
                                    plain
                                    icon="Plus"
                                    @click="openYDefDialog()"
                                    >新增 Y 定义</el-button
                                >
                                <right-toolbar
                                    v-model:show-search="yDefShowSearch"
                                    :search="false"
                                    @query-table="loadYDefs"
                                />
                            </div>
                        </div>
                    </template>
                    <el-table :data="yDefs" border class="data-table">
                        <el-table-column label="编码" prop="yCode" width="140" />
                        <el-table-column label="名称" prop="yName" min-width="150" />
                        <el-table-column label="版本" prop="versionNo" width="80" />
                        <el-table-column label="观察/表现期" width="110"><template #default="scope">{{ scope.row.observationDays ?? "-" }}/{{ scope.row.performanceDays ?? "-" }}天</template></el-table-column>
                        <el-table-column label="好/坏定义" min-width="220" show-overflow-tooltip><template #default="scope">{{ scope.row.goodDefinition }}；{{ scope.row.badDefinition }}</template></el-table-column>
                        <el-table-column label="成熟规则" prop="maturityRule" min-width="150" show-overflow-tooltip />
                        <el-table-column label="状态" prop="yStatus" width="100" />
                        <el-table-column
                            label="操作"
                            width="95"
                            fixed="right"
                            align="center"
                            class-name="small-padding fixed-width"
                        >
                            <template #default="scope">
                                <template v-if="scope.row.yStatus === 'DRAFT'">
                                <el-tooltip content="编辑" placement="top">
                                    <el-button
                                        v-hasPermi="['risk:model:edit', 'risk:sample:label']"
                                        link
                                        type="primary"
                                        icon="Edit"
                                        @click="openYDefDialog(scope.row as RiskYDefVO)"
                                    />
                                </el-tooltip>
                                <el-tooltip content="发布" placement="top">
                                    <el-button
                                        v-hasPermi="['risk:model:deploy', 'risk:sample:label']"
                                        link
                                        type="success"
                                        icon="Upload"
                                        @click="publishY(scope.row as RiskYDefVO)"
                                    />
                                </el-tooltip>
                                </template>
                                <span v-else>-</span>
                            </template>
                        </el-table-column>
                    </el-table>
                </el-card>
            </el-tab-pane>

            <el-tab-pane label="标签成熟" name="labels">
                <div class="search-wrap">
                    <el-card shadow="hover" class="search-panel">
                        <template #header><div class="panel-heading"><h3>标签筛选</h3></div></template>
                        <el-form :model="labelQuery" :inline="true" class="query-form">
                            <el-form-item label="样本ID"><el-input v-model="labelQuery.sampleId" clearable placeholder="请输入样本ID" /></el-form-item>
                            <el-form-item label="Y 编码"><el-input v-model="labelQuery.yCode" clearable placeholder="请输入Y编码" /></el-form-item>
                            <el-form-item label="标签类型">
                                <el-select v-model="labelQuery.labelType" clearable placeholder="全部">
                                    <el-option v-for="item in labelTypeOptions" :key="item.value" :label="item.label" :value="item.value" />
                                </el-select>
                            </el-form-item>
                            <el-form-item label="标签状态">
                                <el-select v-model="labelQuery.labelStatus" clearable placeholder="全部">
                                    <el-option v-for="item in labelStatusOptions" :key="item.value" :label="item.label" :value="item.value" />
                                </el-select>
                            </el-form-item>
                            <el-form-item>
                                <el-button type="primary" icon="Search" @click="handleLabelQuery">查询</el-button>
                                <el-button icon="Refresh" @click="resetLabelQuery">重置</el-button>
                            </el-form-item>
                        </el-form>
                    </el-card>
                </div>
                <el-card shadow="hover" class="table-panel">
                    <template #header>
                        <div class="toolbar-shell">
                            <div class="table-heading"><h3>样本标签与成熟状态</h3></div>
                            <div class="toolbar-actions">
                                <el-button v-hasPermi="['risk:model:edit', 'risk:sample:label']" type="warning" @click="runMaturity">执行标签成熟任务</el-button>
                                <right-toolbar
                                    v-model:show-search="labelShowSearch"
                                    :search="false"
                                    @query-table="loadLabels"
                                />
                            </div>
                        </div>
                    </template>
                    <el-table :data="labels" border class="data-table">
                        <el-table-column label="标签ID" prop="labelId" width="170" />
                        <el-table-column label="样本ID" prop="sampleId" width="170" />
                        <el-table-column label="Y 编码/版本" width="160"><template #default="scope">{{ scope.row.yCode }} / {{ scope.row.yVersion }}</template></el-table-column>
                        <el-table-column label="类型/值" width="160"><template #default="scope">{{ scope.row.labelType }} / {{ scope.row.labelValue }}</template></el-table-column>
                        <el-table-column label="标签状态" prop="labelStatus" width="110" />
                        <el-table-column label="成熟时间" prop="matureTime" width="170" />
                        <el-table-column label="失效/脱敏说明" min-width="180" show-overflow-tooltip><template #default="scope">{{ scope.row.invalidateReason || "-" }}</template></el-table-column>
                        <el-table-column
                            label="操作"
                            width="100"
                            fixed="right"
                            align="center"
                            class-name="small-padding fixed-width"
                        >
                            <template #default="scope">
                                <el-tooltip content="查看版本历史" placement="top">
                                    <el-button
                                        v-hasPermi="['risk:model:query', 'risk:sample:query']"
                                        link
                                        type="primary"
                                        text
                                        @click="openLabelHistory(scope.row as RiskSampleLabelVO)"
                                        >历史</el-button>
                                </el-tooltip>
                            </template>
                        </el-table-column>
                    </el-table>
                    <el-pagination
                        v-model:current-page="labelQuery.pageNum"
                        v-model:page-size="labelQuery.pageSize"
                        :total="labelTotal"
                        layout="total, prev, pager, next"
                        class="mt-3"
                        @current-change="loadLabels"
                    />
                </el-card>
            </el-tab-pane>
        </el-tabs>

        <el-dialog v-model="sampleDialogVisible" title="维护样本备注" width="720px" append-to-body>
            <el-alert title="模型样本由决策和贷后事件生成；来源、观察点、类型与快照属于审计字段，仅支持维护备注。" type="info" :closable="false" class="mb-3" />
            <el-descriptions :column="2" border class="mb-3">
                <el-descriptions-item label="样本编号">{{ sampleForm.sampleNo || "-" }}</el-descriptions-item>
                <el-descriptions-item label="决策ID">{{ sampleForm.decisionId || "-" }}</el-descriptions-item>
                <el-descriptions-item label="样本类型">{{ sampleForm.sampleType || "-" }}</el-descriptions-item>
                <el-descriptions-item label="时点状态">{{ sampleForm.pointInTimeStatus || "-" }}</el-descriptions-item>
                <el-descriptions-item label="样本状态">{{ sampleForm.sampleStatus || "-" }}</el-descriptions-item>
                <el-descriptions-item label="渠道">{{ sampleForm.channel || "-" }}</el-descriptions-item>
                <el-descriptions-item label="快照哈希" :span="2">{{ sampleForm.snapshotHash || "-" }}</el-descriptions-item>
            </el-descriptions>
            <el-form :model="sampleForm" label-width="90px">
                <el-form-item label="备注"><el-input v-model="sampleForm.remark" type="textarea" :rows="4" maxlength="500" show-word-limit placeholder="请输入运维备注" /></el-form-item>
            </el-form>
            <template #footer>
                <el-button @click="sampleDialogVisible = false">取消</el-button>
                <el-button type="primary" :loading="buttonLoading" @click="submitSample">保存</el-button>
            </template>
        </el-dialog>

        <el-dialog v-model="yDefDialogVisible" title="Y 定义" width="640px" append-to-body>
            <el-form :model="yDefForm" label-width="120px">
                <el-row :gutter="16">
                    <el-col :span="12"><el-form-item label="Y 编码" required><el-input v-model="yDefForm.yCode" /></el-form-item></el-col>
                    <el-col :span="12"><el-form-item label="名称" required><el-input v-model="yDefForm.yName" /></el-form-item></el-col>
                    <el-col :span="12"><el-form-item label="版本" required><el-input v-model="yDefForm.versionNo" /></el-form-item></el-col>
                    <el-col :span="12"><el-form-item label="观察期(天)"><el-input-number v-model="yDefForm.observationDays" :min="0" /></el-form-item></el-col>
                    <el-col :span="12"><el-form-item label="表现期(天)"><el-input-number v-model="yDefForm.performanceDays" :min="1" /></el-form-item></el-col>
                </el-row>
                <el-form-item label="业务定义" required><el-input v-model="yDefForm.businessDefinition" type="textarea" :rows="2" /></el-form-item>
                <el-form-item label="定义 JSON" required><el-input v-model="yDefForm.definitionJson" type="textarea" :rows="4" class="code-input" /></el-form-item>
                <el-form-item label="好客户定义" required><el-input v-model="yDefForm.goodDefinition" type="textarea" :rows="2" /></el-form-item>
                <el-form-item label="坏客户定义" required><el-input v-model="yDefForm.badDefinition" type="textarea" :rows="2" /></el-form-item>
                <el-form-item label="成熟规则"><el-input v-model="yDefForm.maturityRule" /></el-form-item>
            </el-form>
            <template #footer>
                <el-button @click="yDefDialogVisible = false">取消</el-button>
                <el-button type="primary" :loading="buttonLoading" @click="submitYDef">保存</el-button>
            </template>
        </el-dialog>

        <el-dialog v-model="invalidateDialogVisible" title="作废样本" width="560px" append-to-body>
            <el-alert title="作废后样本状态变为 INVALID，并按既有口径追加失效标签版本；原标签历史保留。" type="warning" :closable="false" class="mb-3" />
            <el-form label-width="90px">
                <el-form-item label="样本编号"><el-input :model-value="invalidateSampleNo" disabled /></el-form-item>
                <el-form-item label="作废原因" required><el-input v-model="invalidateReason" type="textarea" :rows="4" maxlength="500" show-word-limit placeholder="请填写作废原因" /></el-form-item>
            </el-form>
            <template #footer>
                <el-button @click="invalidateDialogVisible = false">取消</el-button>
                <el-button type="warning" :loading="buttonLoading" @click="submitInvalidate">确认作废</el-button>
            </template>
        </el-dialog>

        <el-dialog v-model="rejectInferenceDialogVisible" title="拒绝推断" width="620px" append-to-body>
            <el-alert :title="`样本 ${rejectInferenceSampleNo} 将按批准口径记录推断方法、权重版本和参数，推断标签不会冒充真实贷后表现。`" type="info" :closable="false" class="mb-3" />
            <el-form :model="rejectInferenceForm" label-width="150px">
                <el-form-item label="推断方法" required>
                    <el-select v-model="rejectInferenceForm.method">
                        <el-option label="IPW 逆概率加权" value="IPW" />
                        <el-option label="PARZEN 核密度推断" value="PARZEN" />
                        <el-option label="HECKMAN 选择模型" value="HECKMAN" />
                    </el-select>
                </el-form-item>
                <el-form-item label="权重版本" required><el-input v-model="rejectInferenceForm.weightVersion" placeholder="例如 APPROVED_IPW_V1" /></el-form-item>
                <el-form-item label="推断坏率" required><el-input-number v-model="rejectInferenceForm.inferredBadRate" :min="0" :max="1" :precision="6" :step="0.01" controls-position="right" /></el-form-item>
                <el-form-item v-if="rejectInferenceForm.method === 'IPW'" label="抽样概率" required><el-input-number v-model="rejectInferenceForm.samplingRate" :min="0.000001" :max="1" :precision="6" :step="0.01" controls-position="right" /></el-form-item>
                <el-form-item v-if="rejectInferenceForm.method === 'HECKMAN'" label="逆米尔斯比率" required><el-input-number v-model="rejectInferenceForm.inverseMillsLambda" :min="0.000001" :precision="6" :step="0.01" controls-position="right" /></el-form-item>
            </el-form>
            <template #footer>
                <el-button @click="rejectInferenceDialogVisible = false">取消</el-button>
                <el-button type="danger" :loading="buttonLoading" @click="submitRejectInference">确认推断</el-button>
            </template>
        </el-dialog>

        <el-dialog v-model="labelHistoryVisible" :title="`标签版本历史 · 样本 ${labelHistorySampleId}`" width="1080px" append-to-body>
            <el-table :data="labelHistoryRows" border max-height="480">
                <el-table-column label="标签ID" prop="labelId" width="170" />
                <el-table-column label="版本" prop="labelVersion" width="70" />
                <el-table-column label="Y 编码/版本" width="190"><template #default="scope">{{ scope.row.yCode }} / {{ scope.row.yVersion }}</template></el-table-column>
                <el-table-column label="类型/值" width="180"><template #default="scope">{{ scope.row.labelType }} / {{ scope.row.labelValue || "-" }}</template></el-table-column>
                <el-table-column label="状态" prop="labelStatus" width="120" />
                <el-table-column label="成熟时间" prop="matureTime" width="170" />
                <el-table-column label="失效说明" prop="invalidateReason" min-width="180" show-overflow-tooltip />
            </el-table>
            <template #footer><el-button @click="labelHistoryVisible = false">关闭</el-button></template>
        </el-dialog>
    </div>
</template>

<script setup lang="ts">
import {
    addYDef,
    applyRejectInference,
    getSampleLabelHistory,
    invalidateRiskSample,
    listRiskSample,
    listSampleLabel,
    listYDef,
    matureSampleLabels,
    publishYDef,
    updateRiskSample,
    updateYDef,
} from "@/api/risk/sample";
import type {
    RejectInferenceForm,
    RiskSampleLabelQuery,
    RiskSampleLabelVO,
    RiskSampleQuery,
    RiskSampleVO,
    RiskYDefForm,
    RiskYDefVO,
} from "@/api/risk/sample/types";
import { useSearchToggle } from "@/hooks/form/useSearchToggle";
import modal from "@/plugins/modal";

const { showSearch: sampleShowSearch } = useSearchToggle();
const { showSearch: yDefShowSearch } = useSearchToggle();
const { showSearch: labelShowSearch } = useSearchToggle();
const activeTab = ref("samples");
const loading = ref(false);
const buttonLoading = ref(false);
const samples = ref<RiskSampleVO[]>([]);
const sampleTotal = ref(0);
const sampleQuery = ref<RiskSampleQuery>({ pageNum: 1, pageSize: 10 });
const yDefs = ref<RiskYDefVO[]>([]);
const labels = ref<RiskSampleLabelVO[]>([]);
const labelTotal = ref(0);
const labelQuery = ref<RiskSampleLabelQuery>({ pageNum: 1, pageSize: 20 });
const sampleDialogVisible = ref(false);
const yDefDialogVisible = ref(false);
const invalidateDialogVisible = ref(false);
const rejectInferenceDialogVisible = ref(false);
const labelHistoryVisible = ref(false);
const invalidateSampleId = ref<RiskSampleVO["sampleId"]>("");
const invalidateSampleNo = ref("");
const invalidateReason = ref("");
const rejectInferenceSampleId = ref<RiskSampleVO["sampleId"]>("");
const rejectInferenceSampleNo = ref("");
const labelHistorySampleId = ref<RiskSampleVO["sampleId"]>("");
const labelHistoryRows = ref<RiskSampleLabelVO[]>([]);

const sampleTypeOptions = [
    { label: "原始样本", value: "ORIGINAL" },
    { label: "决策通过", value: "DECISION_PASS" },
    { label: "决策拒绝", value: "DECISION_REJECT" },
    { label: "决策人工", value: "DECISION_MANUAL" },
    { label: "决策补件", value: "DECISION_SUPPLEMENT" },
    { label: "抽样放行", value: "SAMPLING_RELEASE" },
    { label: "挑战放行", value: "CHALLENGE_RELEASE" },
    { label: "拒绝推断", value: "REJECT_INFERENCE" },
    { label: "跨时间验证", value: "OOT" },
    { label: "验证样本", value: "VALIDATION" },
];
const labelTypeOptions = [
    { label: "GOOD 好样本", value: "GOOD" },
    { label: "BAD 坏样本", value: "BAD" },
    { label: "FRAUD 欺诈", value: "FRAUD" },
    { label: "INDETERMINATE 不确定", value: "INDETERMINATE" },
    { label: "REJECT_INFERENCE 拒绝推断", value: "REJECT_INFERENCE" },
    { label: "NOT_APPLICABLE 不适用", value: "NOT_APPLICABLE" },
];
const labelStatusOptions = [
    { label: "IMMATURE 未成熟", value: "IMMATURE" },
    { label: "MATURE 已成熟", value: "MATURE" },
    { label: "GREY 灰样本", value: "GREY" },
    { label: "INDETERMINATE 不确定", value: "INDETERMINATE" },
    { label: "INVALID 已失效", value: "INVALID" },
    { label: "NOT_APPLICABLE 不适用", value: "NOT_APPLICABLE" },
];

const sampleForm = ref<Partial<RiskSampleVO>>({});
const rejectInferenceForm = ref<RejectInferenceForm>({
    method: "IPW",
    weightVersion: "",
});
const yDefForm = ref<RiskYDefForm>({
    yCode: "",
    yName: "",
    versionNo: "V1",
    definitionJson: '{"dpdThreshold":30}',
});

const loadSamples = async () => {
    loading.value = true;
    try {
        const res = await listRiskSample(sampleQuery.value);
        samples.value = res.data?.rows || [];
        sampleTotal.value = res.data?.total || 0;
    } finally {
        loading.value = false;
    }
};
const loadYDefs = async () => {
    const res = await listYDef({ pageNum: 1, pageSize: 50 });
    yDefs.value = res.data?.rows || [];
};
const loadLabels = async () => {
    const params: RiskSampleLabelQuery = {
        ...labelQuery.value,
        sampleId: labelQuery.value.sampleId ? String(labelQuery.value.sampleId).trim() : undefined,
        yCode: labelQuery.value.yCode?.trim() || undefined,
    };
    const res = await listSampleLabel(params);
    labels.value = res.data?.rows || [];
    labelTotal.value = res.data?.total || 0;
};
const handleLabelQuery = () => {
    labelQuery.value.pageNum = 1;
    loadLabels();
};
const resetLabelQuery = () => {
    labelQuery.value = { pageNum: 1, pageSize: 20 };
    loadLabels();
};
const openSampleDialog = (row: RiskSampleVO) => {
    sampleForm.value = { ...row };
    sampleDialogVisible.value = true;
};
const submitSample = async () => {
    if (!sampleForm.value.sampleId) {
        modal.msgError("样本ID不能为空");
        return;
    }
    buttonLoading.value = true;
    try {
        await updateRiskSample({ sampleId: sampleForm.value.sampleId, remark: sampleForm.value.remark?.trim() || "" });
        modal.msgSuccess("样本备注已保存");
        sampleDialogVisible.value = false;
        await loadSamples();
    } finally {
        buttonLoading.value = false;
    }
};
const openInvalidateDialog = (row: RiskSampleVO) => {
    invalidateSampleId.value = row.sampleId;
    invalidateSampleNo.value = row.sampleNo || String(row.sampleId);
    invalidateReason.value = "";
    invalidateDialogVisible.value = true;
};
const submitInvalidate = async () => {
    const reason = invalidateReason.value.trim();
    if (!reason) {
        modal.msgError("样本作废原因不能为空");
        return;
    }
    buttonLoading.value = true;
    try {
        await invalidateRiskSample(invalidateSampleId.value, reason);
        modal.msgSuccess("样本已作废");
        invalidateDialogVisible.value = false;
        await loadSamples();
    } finally {
        buttonLoading.value = false;
    }
};
const canRejectInference = (row: RiskSampleVO) =>
    row.sampleStatus === "ACTIVE" && row.rejectFlag === "Y" && !row.loanContractId;
const openRejectInferenceDialog = (row: RiskSampleVO) => {
    rejectInferenceSampleId.value = row.sampleId;
    rejectInferenceSampleNo.value = row.sampleNo || String(row.sampleId);
    rejectInferenceForm.value = { method: "IPW", weightVersion: "" };
    rejectInferenceDialogVisible.value = true;
};
const submitRejectInference = async () => {
    const form = rejectInferenceForm.value;
    if (!form.weightVersion.trim() || form.inferredBadRate === undefined || form.inferredBadRate === null) {
        modal.msgError("权重版本和推断坏率不能为空");
        return;
    }
    if (form.inferredBadRate < 0 || form.inferredBadRate > 1) {
        modal.msgError("推断坏率必须在0到1之间");
        return;
    }
    if (form.method === "IPW" && (form.samplingRate === undefined || form.samplingRate <= 0 || form.samplingRate > 1)) {
        modal.msgError("IPW方法必须填写大于0且不超过1的抽样概率");
        return;
    }
    if (form.method === "PARZEN" && (form.inferredBadRate <= 0 || form.inferredBadRate >= 1)) {
        modal.msgError("PARZEN方法推断坏率必须大于0且小于1");
        return;
    }
    if (form.method === "HECKMAN" && (form.inverseMillsLambda === undefined || form.inverseMillsLambda <= 0)) {
        modal.msgError("HECKMAN方法必须填写大于0的逆米尔斯比率");
        return;
    }
    buttonLoading.value = true;
    try {
        await applyRejectInference(rejectInferenceSampleId.value, { ...form, weightVersion: form.weightVersion.trim() });
        modal.msgSuccess("拒绝推断已记录");
        rejectInferenceDialogVisible.value = false;
        await loadSamples();
    } finally {
        buttonLoading.value = false;
    }
};
const openLabelHistory = async (row: RiskSampleLabelVO) => {
    labelHistorySampleId.value = row.sampleId;
    const res = await getSampleLabelHistory(row.sampleId);
    labelHistoryRows.value = res.data || [];
    labelHistoryVisible.value = true;
};
const openYDefDialog = (row?: RiskYDefVO) => {
    if (row && row.yStatus !== "DRAFT") {
        modal.msgError("已发布或退役Y定义不可修改，请创建新版本");
        return;
    }
    yDefForm.value = row
        ? {
              yDefId: row.yDefId,
              yCode: row.yCode,
              yName: row.yName,
              versionNo: row.versionNo,
              definitionJson: row.definitionJson || "{}",
              businessDefinition: row.businessDefinition,
              observationDays: row.observationDays,
              performanceDays: row.performanceDays,
              maturityRule: row.maturityRule,
              goodDefinition: row.goodDefinition,
              badDefinition: row.badDefinition,
          }
        : {
              yCode: "",
              yName: "",
              versionNo: "V1",
              definitionJson: '{"dpdThreshold":30}',
              businessDefinition: "",
              observationDays: 0,
              performanceDays: 60,
              maturityRule: "PERFORMANCE_END",
              goodDefinition: "",
              badDefinition: "",
          };
    yDefDialogVisible.value = true;
};
const submitYDef = async () => {
    if (!yDefForm.value.yCode.trim() || !yDefForm.value.yName.trim()) {
        modal.msgError("Y 编码与名称不能为空");
        return;
    }
    try {
        JSON.parse(yDefForm.value.definitionJson);
    } catch {
        modal.msgError("Y 定义 JSON 不合法");
        return;
    }
    buttonLoading.value = true;
    try {
        if (yDefForm.value.yDefId) await updateYDef(yDefForm.value);
        else await addYDef(yDefForm.value);
        modal.msgSuccess("Y 定义已保存");
        yDefDialogVisible.value = false;
        await loadYDefs();
    } finally {
        buttonLoading.value = false;
    }
};
const publishY = async (row: RiskYDefVO) => {
    if (row.yStatus !== "DRAFT") {
        modal.msgError("仅草稿Y定义可以发布");
        return;
    }
    await modal.confirm(`确认发布 ${row.yCode} ${row.versionNo}？`);
    await publishYDef(row.yDefId);
    modal.msgSuccess("Y 定义已发布");
    await loadYDefs();
};
const runMaturity = async () => {
    const res = await matureSampleLabels();
    modal.msgSuccess(`标签成熟任务执行完成，更新 ${res.data ?? 0} 条`);
    await loadLabels();
};

onMounted(() => {
    loadSamples();
    loadYDefs();
    loadLabels();
});
</script>
