<template>
    <div class="p-2 page-shell risk-variable-page">
        <div class="search-wrap">
            <el-card shadow="hover" class="search-panel" :class="{ 'is-collapsed': !showSearch }">
                <template #header
                    ><div
                        class="panel-heading search-panel-toggle"
                        @click="showSearch = !showSearch"
                    >
                        <h3>变量筛选</h3>
                    </div></template
                >
                <el-form ref="queryFormRef" :model="queryParams" :inline="true" class="query-form">
                    <el-form-item label="变量编码" prop="variableCode"
                        ><el-input
                            v-model="queryParams.variableCode"
                            clearable
                            @keyup.enter="handleQuery"
                    /></el-form-item>
                    <el-form-item label="变量名称" prop="variableName"
                        ><el-input
                            v-model="queryParams.variableName"
                            clearable
                            @keyup.enter="handleQuery"
                    /></el-form-item>
                    <el-form-item label="来源类型" prop="sourceType"
                        ><el-select v-model="queryParams.sourceType" clearable
                            ><el-option
                                v-for="dict in risk_variable_source"
                                :key="dict.value"
                                :label="dict.label"
                                :value="dict.value" /></el-select
                    ></el-form-item>
                    <el-form-item
                        ><el-button type="primary" icon="Search" @click="handleQuery"
                            >搜索</el-button
                        ><el-button icon="Refresh" @click="resetQuery"
                            >重置</el-button
                        ></el-form-item
                    >
                </el-form>
            </el-card>
        </div>

        <el-card shadow="hover" class="table-panel">
            <template #header
                ><div class="toolbar-shell">
                    <div class="table-heading"><h3>变量资产</h3></div>
                    <div class="toolbar-actions">
                        <el-button
                            v-hasPermi="['risk:variable:add']"
                            type="primary"
                            plain
                            icon="Plus"
                            @click="handleAdd"
                            >登记变量</el-button
                        ><right-toolbar
                            v-model:show-search="showSearch"
                            :search="false"
                            @query-table="getList"
                        />
                    </div></div
            ></template>
            <el-table
                v-loading="loading"
                :data="variableList"
                border
                class="data-table"
                highlight-current-row
                row-key="variableId"
                @row-click="selectVariable"
            >
                <el-table-column label="变量编码" prop="variableCode" min-width="170" />
                <el-table-column label="变量名称" prop="variableName" min-width="160" />
                <el-table-column
                    label="业务定义"
                    prop="businessDefinition"
                    min-width="200"
                    show-overflow-tooltip
                />
                <el-table-column label="数据类型" prop="dataType" width="100" />
                <el-table-column label="来源" min-width="160"
                    ><template #default="scope"
                        >{{ scope.row.sourceType }} / {{ scope.row.sourceCode }}</template
                    ></el-table-column
                >
                <el-table-column label="当前版本" prop="currentVersion" width="100" />
                <el-table-column label="密级" prop="sensitiveLevel" width="100" />
                <el-table-column label="状态" prop="variableStatus" width="100" />
                <el-table-column
                    label="操作"
                    width="125"
                    fixed="right"
                    align="center"
                    class-name="small-padding fixed-width"
                    ><template #default="scope"
                        ><el-tooltip content="编辑" placement="top"
                            ><el-button
                                v-hasPermi="['risk:variable:edit']"
                                link
                                type="primary"
                                icon="Edit"
                                @click.stop="handleEdit(scope.row as RiskVariableVO)"
                        /></el-tooltip>
                        <el-tooltip content="新口径版本" placement="top"
                            ><el-button
                                v-hasPermi="['risk:variable:add']"
                                link
                                type="primary"
                                icon="Plus"
                                @click.stop="handleAddVersion(scope.row as RiskVariableVO)"
                        /></el-tooltip>
                        <el-tooltip content="下游影响" placement="top"
                            ><el-button
                                v-hasPermi="['risk:variable:query']"
                                link
                                type="primary"
                                icon="Connection"
                                @click.stop="handleImpact(scope.row as RiskVariableVO)"
                        /></el-tooltip></template
                    ></el-table-column
                >
            </el-table>
            <pagination
                v-show="total > 0"
                v-model:page="queryParams.pageNum"
                v-model:limit="queryParams.pageSize"
                :total="total"
                @pagination="getList"
            />
        </el-card>

        <el-card v-if="selectedVariable" shadow="never" class="mt-3">
            <template #header
                ><div class="toolbar-shell">
                    <div>
                        <strong>{{ selectedVariable.variableName }}</strong
                        ><span class="ml-2">{{ selectedVariable.variableCode }}</span>
                    </div>
                    <el-button
                        v-hasPermi="['risk:variable:add']"
                        type="primary"
                        plain
                        icon="Plus"
                        @click="handleAddVersion(selectedVariable)"
                        >创建计算口径版本</el-button
                    >
                </div></template
            >
            <el-alert
                title="计算口径或窗口变更必须生成新版本；发布由服务端执行依赖、循环、时点和离在线一致性门禁。"
                type="info"
                :closable="false"
                class="mb-3"
            />
            <el-table v-loading="historyLoading" :data="versionList" border class="data-table">
                <el-table-column type="expand"
                    ><template #default="scope"
                        ><el-descriptions :column="2" border class="p-3"
                            ><el-descriptions-item label="计算口径" :span="2">
                                <pre class="json-block">{{
                                    scope.row.calcLogic || "-"
                                }}</pre></el-descriptions-item
                            ><el-descriptions-item label="验证报告" :span="2">
                                <pre class="json-block">{{
                                    scope.row.validationReport || "-"
                                }}</pre></el-descriptions-item
                            ><el-descriptions-item label="在线实现哈希">{{
                                scope.row.onlineImplHash || "-"
                            }}</el-descriptions-item
                            ><el-descriptions-item label="离线实现哈希">{{
                                scope.row.offlineImplHash || "-"
                            }}</el-descriptions-item
                            ><el-descriptions-item label="缺失路径">{{
                                scope.row.missingPolicy || "-"
                            }}</el-descriptions-item
                            ><el-descriptions-item label="默认值">{{
                                scope.row.defaultValue || "-"
                            }}</el-descriptions-item></el-descriptions
                        ></template
                    ></el-table-column
                >
                <el-table-column label="版本" prop="versionNo" width="80" />
                <el-table-column label="窗口" min-width="130"
                    ><template #default="scope"
                        >{{ scope.row.windowType }} {{ scope.row.windowValue || "" }}
                        {{ scope.row.windowUnit }}</template
                    ></el-table-column
                >
                <el-table-column label="数据类型" prop="dataType" width="100" />
                <el-table-column label="版本状态" prop="versionStatus" width="100" />
                <el-table-column label="验证状态" prop="validationStatus" width="100" />
                <el-table-column label="一致性误差" prop="consistencyTolerance" width="110" />
                <el-table-column label="空值率护栏" prop="nullRateThreshold" width="110" />
                <el-table-column label="新鲜度(ms)" prop="freshnessThresholdMs" width="110" />
                <el-table-column label="漂移护栏" prop="driftThreshold" width="100" />
                <el-table-column
                    label="操作"
                    width="95"
                    fixed="right"
                    align="center"
                    class-name="small-padding fixed-width"
                    ><template #default="scope"
                        ><el-tooltip
                            v-if="scope.row.versionStatus === 'DRAFT'"
                            content="编辑"
                            placement="top"
                            ><el-button
                                v-hasPermi="['risk:variable:edit']"
                                link
                                type="primary"
                                icon="Edit"
                                @click="handleEditVersion(scope.row as RiskVariableVersionVO)"
                        /></el-tooltip>
                        <el-tooltip
                            v-if="scope.row.versionStatus !== 'PUBLISHED'"
                            content="校验并发布"
                            placement="top"
                            ><el-button
                                v-hasPermi="['risk:variable:publish']"
                                link
                                type="success"
                                icon="CircleCheck"
                                @click="handlePublish(scope.row as RiskVariableVersionVO)"
                        /></el-tooltip></template
                    ></el-table-column
                >
            </el-table>
        </el-card>

        <el-dialog
            v-model="variableDialog.visible"
            :title="variableDialog.title"
            width="760px"
            append-to-body
            :close-on-click-modal="false"
        >
            <el-form
                ref="variableFormRef"
                :model="variableForm"
                :rules="variableRules"
                label-width="110px"
            >
                <el-row :gutter="16"
                    ><el-col :span="12"
                        ><el-form-item label="变量编码" prop="variableCode"
                            ><el-input
                                v-model="variableForm.variableCode"
                                :disabled="!!variableForm.variableId" /></el-form-item></el-col
                    ><el-col :span="12"
                        ><el-form-item label="变量名称" prop="variableName"
                            ><el-input v-model="variableForm.variableName" /></el-form-item></el-col
                    ><el-col :span="12"
                        ><el-form-item label="数据类型" prop="dataType"
                            ><el-select v-model="variableForm.dataType"
                                ><el-option
                                    v-for="type in [
                                        'STRING',
                                        'INTEGER',
                                        'DECIMAL',
                                        'BOOLEAN',
                                        'DATETIME',
                                    ]"
                                    :key="type"
                                    :label="type"
                                    :value="type" /></el-select></el-form-item></el-col
                    ><el-col :span="12"
                        ><el-form-item label="来源类型" prop="sourceType"
                            ><el-select v-model="variableForm.sourceType"
                                ><el-option
                                    v-for="dict in risk_variable_source"
                                    :key="dict.value"
                                    :label="dict.label"
                                    :value="dict.value" /></el-select></el-form-item></el-col
                    ><el-col :span="12"
                        ><el-form-item label="来源编码" prop="sourceCode"
                            ><el-input v-model="variableForm.sourceCode" /></el-form-item></el-col
                    ><el-col :span="12"
                        ><el-form-item label="责任人ID"
                            ><el-input
                                v-model="variableForm.ownerId"
                                type="number"
                                :min="1" /></el-form-item></el-col
                    ><el-col :span="12"
                        ><el-form-item label="数值精度"
                            ><el-input-number
                                v-model="variableForm.numericPrecision"
                                :min="1"
                                :max="65" /></el-form-item></el-col
                    ><el-col :span="12"
                        ><el-form-item label="小数位"
                            ><el-input-number
                                v-model="variableForm.numericScale"
                                :min="0"
                                :max="30" /></el-form-item></el-col
                    ><el-col :span="12"
                        ><el-form-item label="计量单位"
                            ><el-input v-model="variableForm.unit" /></el-form-item></el-col
                    ><el-col :span="12"
                        ><el-form-item label="数据密级"
                            ><el-select v-model="variableForm.sensitiveLevel"
                                ><el-option label="公开" value="PUBLIC" /><el-option
                                    label="内部"
                                    value="INTERNAL" /><el-option
                                    label="敏感"
                                    value="SENSITIVE" /><el-option
                                    label="高敏"
                                    value="HIGHLY_SENSITIVE" /></el-select></el-form-item></el-col
                ></el-row>
                <el-form-item label="业务定义" prop="businessDefinition"
                    ><el-input
                        v-model="variableForm.businessDefinition"
                        type="textarea"
                        :rows="3" /></el-form-item
                ><el-form-item label="备注"
                    ><el-input v-model="variableForm.remark" type="textarea" :rows="2"
                /></el-form-item>
            </el-form>
            <template #footer
                ><el-button @click="closeVariableDialog">取消</el-button
                ><el-button type="primary" :loading="buttonLoading" @click="submitVariable"
                    >保存</el-button
                ></template
            >
        </el-dialog>

        <el-dialog
            v-model="versionDialog.visible"
            :title="versionDialog.title"
            width="900px"
            append-to-body
            :close-on-click-modal="false"
        >
            <el-form
                ref="versionFormRef"
                :model="versionForm"
                :rules="versionRules"
                label-width="140px"
            >
                <el-row :gutter="16"
                    ><el-col :span="12"
                        ><el-form-item label="版本号"
                            ><el-input
                                v-model="versionForm.versionNo"
                                placeholder="留空自动递增" /></el-form-item></el-col
                    ><el-col :span="12"
                        ><el-form-item label="引擎版本" prop="engineVersion"
                            ><el-input v-model="versionForm.engineVersion" /></el-form-item></el-col
                    ><el-col :span="12"
                        ><el-form-item label="来源类型" prop="sourceType"
                            ><el-select v-model="versionForm.sourceType"
                                ><el-option
                                    v-for="dict in risk_variable_source"
                                    :key="dict.value"
                                    :label="dict.label"
                                    :value="dict.value" /></el-select></el-form-item></el-col
                    ><el-col :span="12"
                        ><el-form-item label="来源编码" prop="sourceCode"
                            ><el-input v-model="versionForm.sourceCode" /></el-form-item></el-col
                    ><el-col :span="12"
                        ><el-form-item label="数据类型" prop="dataType"
                            ><el-select v-model="versionForm.dataType"
                                ><el-option
                                    v-for="type in [
                                        'STRING',
                                        'INTEGER',
                                        'DECIMAL',
                                        'BOOLEAN',
                                        'DATETIME',
                                    ]"
                                    :key="type"
                                    :label="type"
                                    :value="type" /></el-select></el-form-item></el-col
                    ><el-col :span="12"
                        ><el-form-item label="窗口类型" prop="windowType"
                            ><el-select v-model="versionForm.windowType"
                                ><el-option label="无窗口" value="NONE" /><el-option
                                    label="滚动窗口"
                                    value="ROLLING" /><el-option
                                    label="固定窗口"
                                    value="FIXED" /></el-select></el-form-item></el-col
                    ><el-col :span="12"
                        ><el-form-item label="窗口长度"
                            ><el-input-number
                                v-model="versionForm.windowValue"
                                :min="0" /></el-form-item></el-col
                    ><el-col :span="12"
                        ><el-form-item label="窗口单位" prop="windowUnit"
                            ><el-select v-model="versionForm.windowUnit"
                                ><el-option label="无" value="NONE" /><el-option
                                    label="天"
                                    value="DAY" /><el-option
                                    label="小时"
                                    value="HOUR" /></el-select></el-form-item></el-col
                    ><el-col :span="12"
                        ><el-form-item label="离在线允许误差"
                            ><el-input-number
                                v-model="versionForm.consistencyTolerance"
                                :min="0"
                                :precision="6" /></el-form-item></el-col
                    ><el-col :span="12"
                        ><el-form-item label="空值率护栏(0-1)"
                            ><el-input-number
                                v-model="versionForm.nullRateThreshold"
                                :min="0"
                                :max="1"
                                :precision="4" /></el-form-item></el-col
                    ><el-col :span="12"
                        ><el-form-item label="新鲜度护栏(ms)"
                            ><el-input-number
                                v-model="versionForm.freshnessThresholdMs"
                                :min="0" /></el-form-item></el-col
                    ><el-col :span="12"
                        ><el-form-item label="漂移护栏"
                            ><el-input-number
                                v-model="versionForm.driftThreshold"
                                :min="0"
                                :precision="4" /></el-form-item></el-col
                    ><el-col :span="12"
                        ><el-form-item label="缺失路径"
                            ><el-select v-model="versionForm.missingPolicy" clearable
                                ><el-option label="挂起" value="SUSPEND" /><el-option
                                    label="转人工"
                                    value="MANUAL" /><el-option
                                    label="降级继续"
                                    value="DEGRADE" /></el-select></el-form-item></el-col
                    ><el-col :span="12"
                        ><el-form-item label="批准默认值"
                            ><el-input
                                v-model="versionForm.defaultValue"
                                placeholder="缺失不得默认转零" /></el-form-item></el-col
                ></el-row>
                <el-form-item label="计算口径 JSON"
                    ><el-input
                        v-model="versionForm.calcLogic"
                        type="textarea"
                        :rows="7"
                        class="code-input"
                /></el-form-item>
            </el-form>
            <template #footer
                ><el-button @click="closeVersionDialog">取消</el-button
                ><el-button type="primary" :loading="buttonLoading" @click="submitVersion"
                    >校验并保存</el-button
                ></template
            >
        </el-dialog>

        <el-drawer v-model="impactVisible" title="变量下游影响" size="55%">
            <el-descriptions v-if="impact" :column="1" border
                ><el-descriptions-item label="变量编码">{{
                    impact.variableCode
                }}</el-descriptions-item></el-descriptions
            >
            <h3>受影响对象与固定版本</h3>
            <el-table :data="impact?.affectedNodes || []" border
                ><el-table-column label="对象类型" prop="objectType" width="130" /><el-table-column
                    label="对象编码"
                    prop="objectCode"
                    min-width="180" /><el-table-column
                    label="固定版本"
                    prop="objectVersion"
                    width="130"
            /></el-table>
            <h3>血缘记录</h3>
            <el-table :data="impact?.affectedLineages || []" border
                ><el-table-column
                    label="上游对象"
                    prop="sourceCode"
                    min-width="150" /><el-table-column
                    label="上游版本"
                    prop="sourceVersion"
                    width="110" /><el-table-column
                    label="下游对象"
                    prop="targetCode"
                    min-width="150" /><el-table-column
                    label="下游版本"
                    prop="targetVersion"
                    width="110" /><el-table-column
                    label="关系"
                    prop="relationType"
                    width="110" /><el-table-column
                    label="依赖路径"
                    prop="dependencyPath"
                    min-width="180"
                    show-overflow-tooltip
            /></el-table>
        </el-drawer>
    </div>
</template>

<script setup name="RiskVariable" lang="ts">
import {
    addVariable,
    addVariableVersion,
    getVariable,
    getVariableImpact,
    getVariableVersionHistory,
    listVariable,
    publishVariableVersion,
    updateVariable,
    updateVariableVersion,
} from "@/api/risk/variable";
import type {
    RiskVariableForm,
    RiskVariableImpactVO,
    RiskVariableQuery,
    RiskVariableVO,
    RiskVariableVersionForm,
    RiskVariableVersionVO,
} from "@/api/risk/variable/types";
import { useLoading } from "@/hooks/async/useLoading";
import { useFormDialog } from "@/hooks/dialog/useFormDialog";
import { useSearchReset } from "@/hooks/form/useSearchReset";
import { useSearchToggle } from "@/hooks/form/useSearchToggle";
import modal from "@/plugins/modal";
import { useDict } from "@/utils/dict";
import { validateVariableVersion } from "@/views/risk/riskBusiness";

const { risk_variable_source } = toRefs<any>(useDict("risk_variable_source"));
const queryFormRef = ref<ElFormInstance>();
const variableFormRef = ref<ElFormInstance>();
const versionFormRef = ref<ElFormInstance>();
const { loading, withLoading } = useLoading(true);
const { showSearch } = useSearchToggle();
const variableList = ref<RiskVariableVO[]>([]);
const versionList = ref<RiskVariableVersionVO[]>([]);
const selectedVariable = ref<RiskVariableVO>();
const total = ref(0);
const historyLoading = ref(false);
const buttonLoading = ref(false);
const impactVisible = ref(false);
const impact = ref<RiskVariableImpactVO>();
const queryParams = ref<RiskVariableQuery>({ pageNum: 1, pageSize: 10 });
const initialVariable: RiskVariableForm = {
    variableCode: "",
    variableName: "",
    businessDefinition: "",
    dataType: "DECIMAL",
    sourceType: "CONTEXT",
    sourceCode: "",
    sensitiveLevel: "INTERNAL",
};
const variableForm = ref<RiskVariableForm>({ ...initialVariable });
const {
    dialog: variableDialog,
    openDialog: openVariableDialog,
    showDialog: showVariableDialog,
    closeDialog: closeVariableDialog,
} = useFormDialog({
    form: variableForm,
    formRef: variableFormRef,
    initialFormData: initialVariable,
});
const initialVersion: RiskVariableVersionForm = {
    variableId: "",
    sourceType: "CONTEXT",
    sourceCode: "",
    dataType: "DECIMAL",
    windowType: "NONE",
    windowUnit: "NONE",
    engineVersion: "engine-1.0",
    calcLogic: "{}",
    consistencyTolerance: 0,
    nullRateThreshold: 0.05,
};
const versionForm = ref<RiskVariableVersionForm>({ ...initialVersion });
const {
    dialog: versionDialog,
    openDialog: openVersionDialog,
    showDialog: showVersionDialog,
    closeDialog: closeVersionDialog,
} = useFormDialog({ form: versionForm, formRef: versionFormRef, initialFormData: initialVersion });
const variableRules = {
    variableCode: [{ required: true, message: "变量编码不能为空", trigger: "blur" }],
    variableName: [{ required: true, message: "变量名称不能为空", trigger: "blur" }],
    businessDefinition: [{ required: true, message: "业务定义不能为空", trigger: "blur" }],
    dataType: [{ required: true, message: "数据类型不能为空", trigger: "change" }],
    sourceType: [{ required: true, message: "来源类型不能为空", trigger: "change" }],
    sourceCode: [{ required: true, message: "来源编码不能为空", trigger: "blur" }],
};
const versionRules = {
    sourceType: [{ required: true, message: "来源类型不能为空", trigger: "change" }],
    sourceCode: [{ required: true, message: "来源编码不能为空", trigger: "blur" }],
    dataType: [{ required: true, message: "数据类型不能为空", trigger: "change" }],
    windowType: [{ required: true, message: "窗口类型不能为空", trigger: "change" }],
    windowUnit: [{ required: true, message: "窗口单位不能为空", trigger: "change" }],
    engineVersion: [{ required: true, message: "引擎版本不能为空", trigger: "blur" }],
};

const getList = async () => {
    await withLoading(async () => {
        const res = await listVariable(queryParams.value);
        variableList.value = res.data?.rows || [];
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
    pageNumKey: "pageNum",
    pageSizeKey: "pageSize",
    initialPageSize: 10,
    afterReset: handleQuery,
});
const loadVersions = async () => {
    if (!selectedVariable.value) return;
    historyLoading.value = true;
    try {
        const res = await getVariableVersionHistory(selectedVariable.value.variableId);
        versionList.value = res.data || [];
    } finally {
        historyLoading.value = false;
    }
};
const selectVariable = async (row: RiskVariableVO) => {
    selectedVariable.value = row;
    await loadVersions();
};
const handleAdd = () => openVariableDialog("登记变量");
const handleEdit = async (row: RiskVariableVO) => {
    const res = await getVariable(row.variableId);
    variableForm.value = { ...initialVariable, ...res.data };
    showVariableDialog("编辑变量定义");
};
const submitVariable = async () => {
    await variableFormRef.value?.validate();
    buttonLoading.value = true;
    try {
        if (variableForm.value.variableId) await updateVariable(variableForm.value);
        else await addVariable(variableForm.value);
        modal.msgSuccess("保存成功");
        closeVariableDialog();
        await getList();
    } finally {
        buttonLoading.value = false;
    }
};
const handleAddVersion = (row: RiskVariableVO) => {
    openVersionDialog("创建变量口径版本");
    versionForm.value = {
        ...initialVersion,
        variableId: row.variableId,
        sourceType: row.sourceType,
        sourceCode: row.sourceCode,
        dataType: row.dataType,
        numericPrecision: row.numericPrecision,
        numericScale: row.numericScale,
    };
    selectedVariable.value = row;
};
const handleEditVersion = (row: RiskVariableVersionVO) => {
    versionForm.value = {
        variableVersionId: row.variableVersionId,
        variableId: row.variableId,
        versionNo: row.versionNo,
        sourceType: row.sourceType,
        sourceCode: row.sourceCode,
        dataType: row.dataType,
        numericPrecision: row.numericPrecision,
        numericScale: row.numericScale,
        calcLogic: row.calcLogic,
        windowType: row.windowType,
        windowValue: row.windowValue,
        windowUnit: row.windowUnit,
        engineVersion: row.engineVersion,
        onlineImplHash: row.onlineImplHash,
        offlineImplHash: row.offlineImplHash,
        consistencyTolerance: row.consistencyTolerance,
        nullRateThreshold: row.nullRateThreshold,
        freshnessThresholdMs: row.freshnessThresholdMs,
        driftThreshold: row.driftThreshold,
        missingPolicy: row.missingPolicy,
        defaultValue: row.defaultValue,
        effectiveTime: row.effectiveTime,
        expireTime: row.expireTime,
        remark: row.remark,
    };
    showVersionDialog(`编辑草稿 ${row.versionNo}`);
};
const submitVersion = async () => {
    await versionFormRef.value?.validate();
    const errors = validateVariableVersion(versionForm.value);
    if (errors.length) {
        modal.msgError(errors.join("；"));
        return;
    }
    buttonLoading.value = true;
    try {
        if (versionForm.value.variableVersionId) await updateVariableVersion(versionForm.value);
        else await addVariableVersion(versionForm.value);
        modal.msgSuccess("变量版本已保存");
        closeVersionDialog();
        await loadVersions();
    } finally {
        buttonLoading.value = false;
    }
};
const handlePublish = async (row: RiskVariableVersionVO) => {
    await modal.confirm(`发布变量版本 ${row.versionNo} 将执行依赖与离在线校验，确认继续？`);
    await publishVariableVersion(row.variableVersionId);
    modal.msgSuccess("发布门禁通过，版本已生效");
    await loadVersions();
    await getList();
};
const handleImpact = async (row: RiskVariableVO) => {
    const res = await getVariableImpact(row.variableCode);
    impact.value = res.data;
    impactVisible.value = true;
};
onMounted(getList);
</script>

<style scoped>
.code-input :deep(textarea),
.json-block {
    font-family: Consolas, Monaco, monospace;
}
.json-block {
    margin: 0;
    white-space: pre-wrap;
    word-break: break-all;
}
</style>
