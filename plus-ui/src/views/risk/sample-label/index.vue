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
                                ><el-select v-model="sampleQuery.sampleType" clearable
                                    ><el-option label="通过" value="PASS" /><el-option
                                        label="拒绝"
                                        value="REJECT" /><el-option
                                        label="人工"
                                        value="MANUAL" /></el-select
                            ></el-form-item>
                            <el-form-item label="时点校验"
                                ><el-select v-model="sampleQuery.pointInTimeStatus" clearable
                                    ><el-option label="通过" value="PASSED" /><el-option
                                        label="失败"
                                        value="FAILED" /></el-select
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
                                <el-button
                                    v-hasPermi="['risk:model:add', 'risk:sample:label']"
                                    type="primary"
                                    plain
                                    icon="Plus"
                                    @click="openSampleDialog(null)"
                                    >登记样本</el-button
                                >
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
                                <el-tooltip content="编辑" placement="top">
                                    <el-button
                                        v-hasPermi="['risk:model:edit', 'risk:sample:label']"
                                        link
                                        type="primary"
                                        icon="Edit"
                                        @click="openSampleDialog(scope.row as RiskSampleVO)"
                                    />
                                </el-tooltip>
                                <el-tooltip content="作废样本" placement="top">
                                    <el-button
                                        v-hasPermi="['risk:model:edit', 'risk:sample:label']"
                                        link
                                        type="warning"
                                        icon="CircleClose"
                                        @click="invalidateSample(scope.row as RiskSampleVO)"
                                    />
                                </el-tooltip>
                                <el-tooltip content="拒绝推断" placement="top">
                                    <el-button
                                        v-hasPermi="['risk:model:edit', 'risk:sample:label']"
                                        link
                                        type="danger"
                                        icon="Remove"
                                        @click="applyRejectInferenceRow(scope.row as RiskSampleVO)"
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
                        </el-table-column>
                    </el-table>
                </el-card>
            </el-tab-pane>

            <el-tab-pane label="标签成熟" name="labels">
                <el-card shadow="hover" class="table-panel">
                    <template #header>
                        <div class="toolbar-shell">
                            <div class="table-heading"><h3>样本标签与成熟状态</h3></div>
                            <div class="toolbar-actions">
                                <el-button v-hasPermi="['risk:model:edit', 'risk:sample:label']" type="warning" @click="runMaturity">执行标签成熟任务</el-button>
                                <el-button v-hasPermi="['risk:model:add', 'risk:sample:label']" type="primary" plain icon="Plus" @click="labelDialogVisible = true">登记标签</el-button>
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
                            width="76"
                            fixed="right"
                            align="center"
                            class-name="small-padding fixed-width"
                        >
                            <template #default="scope">
                                <el-tooltip content="删除" placement="top">
                                    <el-button
                                        v-hasPermi="['risk:model:remove', 'risk:sample:label']"
                                        link
                                        type="danger"
                                        icon="Delete"
                                        @click="removeLabel(scope.row as RiskSampleLabelVO)"
                                    />
                                </el-tooltip>
                            </template>
                        </el-table-column>
                    </el-table>
                </el-card>
            </el-tab-pane>
        </el-tabs>

        <el-dialog v-model="sampleDialogVisible" :title="sampleForm.sampleId ? '编辑样本' : '登记样本'" width="620px" append-to-body>
            <el-form :model="sampleForm" label-width="120px">
                <el-row :gutter="16">
                    <el-col :span="12"><el-form-item label="样本编号" required><el-input v-model="sampleForm.sampleNo" /></el-form-item></el-col>
                    <el-col :span="12"><el-form-item label="决策ID" required><el-input v-model="sampleForm.decisionId" /></el-form-item></el-col>
                    <el-col :span="12"><el-form-item label="样本类型"><el-select v-model="sampleForm.sampleType"><el-option label="通过" value="PASS" /><el-option label="拒绝" value="REJECT" /><el-option label="人工" value="MANUAL" /></el-select></el-form-item></el-col>
                    <el-col :span="12"><el-form-item label="时点状态"><el-select v-model="sampleForm.pointInTimeStatus" clearable><el-option label="通过" value="PASSED" /><el-option label="失败" value="FAILED" /></el-select></el-form-item></el-col>
                    <el-col :span="12"><el-form-item label="快照哈希"><el-input v-model="sampleForm.snapshotHash" /></el-form-item></el-col>
                    <el-col :span="12"><el-form-item label="渠道"><el-input v-model="sampleForm.channel" /></el-form-item></el-col>
                </el-row>
                <el-form-item label="备注"><el-input v-model="sampleForm.remark" type="textarea" :rows="3" /></el-form-item>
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

        <el-dialog v-model="labelDialogVisible" title="登记标签" width="540px" append-to-body>
            <el-form :model="labelForm" label-width="110px">
                <el-form-item label="样本ID" required><el-input v-model="labelForm.sampleId" /></el-form-item>
                <el-form-item label="Y 编码"><el-input v-model="labelForm.yCode" /></el-form-item>
                <el-form-item label="标签类型"><el-input v-model="labelForm.labelType" /></el-form-item>
                <el-form-item label="标签值"><el-input v-model="labelForm.labelValue" /></el-form-item>
                <el-form-item label="数值"><el-input-number v-model="labelForm.numericValue" :precision="4" /></el-form-item>
            </el-form>
            <template #footer>
                <el-button @click="labelDialogVisible = false">取消</el-button>
                <el-button type="primary" :loading="buttonLoading" @click="submitLabel">保存</el-button>
            </template>
        </el-dialog>
    </div>
</template>

<script setup lang="ts">
import {
    addRiskSample,
    addSampleLabel,
    addYDef,
    applyRejectInference,
    deleteSampleLabels,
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
    RiskSampleForm,
    RiskSampleLabelForm,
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
const labelQuery = ref<RiskSampleLabelQuery>({ pageNum: 1, pageSize: 20 });
const sampleDialogVisible = ref(false);
const yDefDialogVisible = ref(false);
const labelDialogVisible = ref(false);
const sampleForm = ref<RiskSampleForm>({
    sampleNo: "",
    decisionId: "",
    sampleType: "PASS",
});
const yDefForm = ref<RiskYDefForm>({
    yCode: "",
    yName: "",
    versionNo: "V1",
    definitionJson: '{"dpdThreshold":30}',
});
const labelForm = ref<RiskSampleLabelForm>({
    sampleId: "",
    labelType: "BAD",
    labelValue: "0",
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
    const res = await listSampleLabel(labelQuery.value);
    labels.value = res.data?.rows || [];
};
const openSampleDialog = (row: RiskSampleVO | null) => {
    sampleForm.value = row
        ? ({
              sampleId: row.sampleId,
              sampleNo: row.sampleNo || "",
              decisionId: row.decisionId || "",
              sampleType: row.sampleType || "PASS",
              pointInTimeStatus: row.pointInTimeStatus,
              snapshotHash: row.snapshotHash,
              channel: row.channel,
              remark: row.remark,
          } as RiskSampleForm)
        : { sampleNo: "", decisionId: "", sampleType: "PASS" };
    sampleDialogVisible.value = true;
};
const submitSample = async () => {
    if (!sampleForm.value.sampleNo.trim() || !sampleForm.value.decisionId) {
        modal.msgError("样本编号和决策ID不能为空");
        return;
    }
    buttonLoading.value = true;
    try {
        if (sampleForm.value.sampleId) await updateRiskSample(sampleForm.value);
        else await addRiskSample(sampleForm.value);
        modal.msgSuccess("样本已保存");
        sampleDialogVisible.value = false;
        await loadSamples();
    } finally {
        buttonLoading.value = false;
    }
};
const invalidateSample = async (row: RiskSampleVO) => {
    const reason = window.prompt("样本作废原因", "点时不满足或数据质量异常") || "";
    if (!reason.trim()) return;
    await invalidateRiskSample(row.sampleId, reason);
    modal.msgSuccess("样本已作废");
    await loadSamples();
};
const applyRejectInferenceRow = async (row: RiskSampleVO) => {
    const method = window.prompt("拒绝推断口径（如 PARCELING/WEIGHTING）", "WEIGHTING") || "";
    if (!method.trim()) return;
    await applyRejectInference(row.sampleId, { method, weight: 0.5, reason: "拒绝样本推断入模" });
    modal.msgSuccess("拒绝推断已记录");
    await loadSamples();
};
const openYDefDialog = (row?: RiskYDefVO) => {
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
const submitLabel = async () => {
    if (!labelForm.value.sampleId || !labelForm.value.labelType.trim()) {
        modal.msgError("样本ID与标签类型不能为空");
        return;
    }
    buttonLoading.value = true;
    try {
        await addSampleLabel(labelForm.value);
        modal.msgSuccess("标签已登记");
        labelDialogVisible.value = false;
        await loadLabels();
    } finally {
        buttonLoading.value = false;
    }
};
const removeLabel = async (row: RiskSampleLabelVO) => {
    await modal.confirm(`确认删除标签 ${row.labelId}？`);
    await deleteSampleLabels(row.labelId);
    modal.msgSuccess("标签已删除");
    await loadLabels();
};

onMounted(() => {
    loadSamples();
    loadYDefs();
    loadLabels();
});
</script>
