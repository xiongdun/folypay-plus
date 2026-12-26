<template>
    <div class="p-2 page-shell risk-blacklist-page">
        <el-tabs v-model="activeTab">
            <el-tab-pane label="维度与证据" name="evidence">
                <el-card shadow="hover">
                    <template #header>
                        <div class="table-heading"><h3>名单对象维度历史</h3></div>
                    </template>
                    <el-form :inline="true" class="query-form">
                        <el-form-item label="机构编码">
                            <el-input v-model="institutionCode" clearable />
                        </el-form-item>
                        <el-form-item>
                            <el-button v-hasPermi="['risk:blacklist:query']" type="primary" @click="loadInstitutionHistory"
                                >查询机构维度</el-button
                            >
                        </el-form-item>
                        <el-form-item label="产品编码">
                            <el-input v-model="productCode" clearable />
                        </el-form-item>
                        <el-form-item>
                            <el-button v-hasPermi="['risk:blacklist:query']" type="primary" @click="loadProductHistory"
                                >查询产品维度</el-button
                            >
                        </el-form-item>
                    </el-form>
                    <el-table :data="institutionHistory" border class="mb-3">
                        <el-table-column label="机构编码" prop="institutionCode" />
                        <el-table-column label="机构名称" prop="institutionName" />
                        <el-table-column label="层级" prop="institutionLevel" width="100" />
                        <el-table-column label="可信度" prop="credibilityScore" width="100" />
                        <el-table-column label="版本" prop="versionNo" width="80" />
                        <el-table-column label="状态" prop="dimStatus" width="100" />
                        <el-table-column label="生效时间" prop="effectiveTime" width="170" />
                    </el-table>
                    <el-table :data="productHistory" border>
                        <el-table-column label="产品编码" prop="productCode" />
                        <el-table-column label="产品名称" prop="productName" />
                        <el-table-column label="产品类型" prop="productType" width="120" />
                        <el-table-column label="期限(最小/最大)" width="150">
                            <template #default="scope">{{ scope.row.termMin ?? "-" }}/{{ scope.row.termMax ?? "-" }}</template>
                        </el-table-column>
                        <el-table-column label="版本" prop="versionNo" width="80" />
                        <el-table-column label="状态" prop="dimStatus" width="100" />
                    </el-table>
                </el-card>

                <el-card shadow="hover" class="mt-3">
                    <template #header>
                        <div class="table-heading"><h3>单笔名单评分与等级解释</h3></div>
                    </template>
                    <el-form :inline="true" class="query-form">
                        <el-form-item label="主体类型">
                            <el-select v-model="explainQuery.subjectType">
                                <el-option label="客户" value="CUSTOMER" />
                                <el-option label="CURP" value="CURP" />
                                <el-option label="手机号" value="PHONE" />
                                <el-option label="设备" value="DEVICE" />
                            </el-select>
                        </el-form-item>
                        <el-form-item label="主体哈希">
                            <el-input v-model="explainQuery.subjectHash" clearable />
                        </el-form-item>
                        <el-form-item label="产品类型">
                            <el-input v-model="explainQuery.productType" clearable />
                        </el-form-item>
                        <el-form-item>
                            <el-button v-hasPermi="['risk:blacklist:query']" type="primary" @click="loadExplanation"
                                >查询解释</el-button
                            >
                        </el-form-item>
                    </el-form>
                    <el-descriptions v-if="explanation" :column="3" border>
                        <el-descriptions-item label="名单等级">
                            <el-tag :type="levelTagType(explanation.listLevel)">{{ explanation.listLevel || "-" }}</el-tag>
                        </el-descriptions-item>
                        <el-descriptions-item label="原始分">{{ explanation.rawScore ?? "-" }}</el-descriptions-item>
                        <el-descriptions-item label="评分版本">{{ explanation.scoringVersion || "-" }}</el-descriptions-item>
                        <el-descriptions-item label="触发动作">{{ explanation.primaryAction || "-" }}</el-descriptions-item>
                        <el-descriptions-item label="候选拒绝">{{ explanation.rejectCandidate ? "是" : "否" }}</el-descriptions-item>
                        <el-descriptions-item label="允许硬拒绝">{{ explanation.allowHardReject ? "是" : "否" }}</el-descriptions-item>
                        <el-descriptions-item label="命中分层" :span="3">
                            一层 {{ explanation.tier1HitCount ?? 0 }} / 二层 {{ explanation.tier2HitCount ?? 0 }} /
                            三层 {{ explanation.tier3HitCount ?? 0 }}，近期命中距离 {{ explanation.recentHitDays ?? "-" }} 天
                        </el-descriptions-item>
                        <el-descriptions-item label="说明" :span="3">{{ explanation.reason || "-" }}</el-descriptions-item>
                    </el-descriptions>
                    <el-table v-if="explanation" :data="explanation.hits" border class="mt-3">
                        <el-table-column label="命中明细 JSON" show-overflow-tooltip>
                            <template #default="scope">{{ JSON.stringify(scope.row) }}</template>
                        </el-table-column>
                    </el-table>
                </el-card>
            </el-tab-pane>

            <el-tab-pane label="维度维护" name="dimension">
                <el-card shadow="hover">
                    <template #header>
                        <div class="table-heading"><h3>机构与产品维度新版本</h3></div>
                    </template>
                    <el-form :model="institutionForm" label-width="120px">
                        <el-row :gutter="16">
                            <el-col :span="12"><el-form-item label="机构编码"><el-input v-model="institutionForm.institutionCode" /></el-form-item></el-col>
                            <el-col :span="12"><el-form-item label="机构名称"><el-input v-model="institutionForm.institutionName" /></el-form-item></el-col>
                            <el-col :span="12"><el-form-item label="机构类型"><el-input v-model="institutionForm.institutionType" /></el-form-item></el-col>
                            <el-col :span="12"><el-form-item label="可信度"><el-input-number v-model="institutionForm.credibilityScore" :min="0" :max="1" :step="0.01" :precision="4" /></el-form-item></el-col>
                            <el-col :span="12"><el-form-item label="生效时间"><el-date-picker v-model="institutionForm.effectiveTime" type="datetime" value-format="YYYY-MM-DD HH:mm:ss" /></el-form-item></el-col>
                        </el-row>
                        <el-form-item>
                            <el-button v-hasPermi="['risk:blacklist:import']" type="primary" @click="saveInstitution"
                                >保存机构维度版本</el-button
                            >
                        </el-form-item>
                    </el-form>
                    <el-divider />
                    <el-form :model="productForm" label-width="120px">
                        <el-row :gutter="16">
                            <el-col :span="12"><el-form-item label="产品编码"><el-input v-model="productForm.productCode" /></el-form-item></el-col>
                            <el-col :span="12"><el-form-item label="产品名称"><el-input v-model="productForm.productName" /></el-form-item></el-col>
                            <el-col :span="12"><el-form-item label="产品类型"><el-input v-model="productForm.productType" /></el-form-item></el-col>
                            <el-col :span="12"><el-form-item label="机构ID"><el-input v-model="productForm.institutionId" /></el-form-item></el-col>
                            <el-col :span="12"><el-form-item label="期限下限"><el-input v-model="productForm.termMin" type="number" /></el-form-item></el-col>
                            <el-col :span="12"><el-form-item label="期限上限"><el-input v-model="productForm.termMax" type="number" /></el-form-item></el-col>
                        </el-row>
                        <el-form-item>
                            <el-button v-hasPermi="['risk:blacklist:import']" type="primary" @click="saveProduct"
                                >保存产品维度版本</el-button
                            >
                        </el-form-item>
                    </el-form>
                </el-card>
            </el-tab-pane>

            <el-tab-pane label="名单生命周期与申诉" name="lifecycle">
                <el-card shadow="hover">
                    <template #header>
                        <div class="table-heading"><h3>永久名单审批与误判纠正</h3></div>
                    </template>
                    <el-form :inline="true" class="query-form">
                        <el-form-item label="名单类型"><el-select v-model="entryQuery.listType" clearable><el-option label="黑名单" value="BLACK" /><el-option label="灰名单" value="GRAY" /><el-option label="白名单" value="WHITE" /></el-select></el-form-item>
                        <el-form-item label="对象类型"><el-input v-model="entryQuery.subjectType" clearable /></el-form-item>
                        <el-form-item><el-button v-hasPermi="['risk:blacklist:query']" type="primary" @click="loadEntries">查询名单</el-button></el-form-item>
                    </el-form>
                    <el-table :data="entries" border>
                        <el-table-column label="名单ID" prop="entryId" width="170" />
                        <el-table-column label="类型" prop="listType" width="100" />
                        <el-table-column label="对象类型" prop="subjectType" width="100" />
                        <el-table-column label="检索哈希" prop="subjectHash" min-width="170" />
                        <el-table-column label="生命周期" prop="lifecycleStatus" width="120" />
                        <el-table-column label="等级" prop="listLevel" width="90" />
                        <el-table-column label="操作" width="360" fixed="right">
                            <template #default="scope">
                                <el-button v-hasPermi="['risk:blacklist:approve']" link type="success" @click="approvePermanent(scope.row as RiskListEntryVO)"
                                    >永久项审批</el-button
                                >
                                <el-button v-hasPermi="['risk:blacklist:appeal']" link type="warning" @click="appealEntry(scope.row as RiskListEntryVO)"
                                    >提交申诉</el-button
                                >
                                <el-button v-hasPermi="['risk:blacklist:approve']" link type="primary" @click="reviewAppealEntry(scope.row as RiskListEntryVO)"
                                    >申诉复核</el-button
                                >
                            </template>
                        </el-table-column>
                    </el-table>
                </el-card>
            </el-tab-pane>
        </el-tabs>
    </div>
</template>

<script setup lang="ts">
import {
    approveListEntry,
    evaluateListMonitor,
    explainListEntry,
    listInstitutionDimHistory,
    listProductDimHistory,
    reviewListAppeal,
    saveInstitutionDim,
    saveProductDim,
    submitListAppeal,
} from "@/api/risk/blacklist";
import type {
    RiskListExplanationVO,
    RiskListInstitutionDimVO,
    RiskListProductDimVO,
} from "@/api/risk/blacklist/types";
import { listRiskEntry } from "@/api/risk/list";
import type { RiskListEntryVO, RiskListQuery } from "@/api/risk/list/types";
import modal from "@/plugins/modal";

const activeTab = ref("evidence");
const institutionCode = ref("");
const productCode = ref("");
const institutionHistory = ref<RiskListInstitutionDimVO[]>([]);
const productHistory = ref<RiskListProductDimVO[]>([]);
const explanation = ref<RiskListExplanationVO>();
const explainQuery = reactive({ subjectType: "CUSTOMER", subjectHash: "", productType: "" });
const institutionForm = reactive<RiskListInstitutionDimVO>({
    institutionCode: "",
    institutionName: "",
    institutionType: "",
    credibilityScore: 0.8,
    effectiveTime: "",
});
const productForm = reactive<RiskListProductDimVO>({
    productCode: "",
    productName: "",
    productType: "",
});
const entryQuery = ref<RiskListQuery>({ pageNum: 1, pageSize: 20 });
const entries = ref<RiskListEntryVO[]>([]);
const monitorQueriesJson = ref(
    JSON.stringify([{ subjectKey: "customer-1", listConsulted: true, hit: false }]),
);

const levelTagType = (level?: string) => {
    if (level === "A" || level === "WHITE") return "success";
    if (level === "C" || level === "D" || level === "BLACK") return "danger";
    return "warning";
};
const loadInstitutionHistory = async () => {
    if (!institutionCode.value.trim()) return modal.msgError("机构编码不能为空");
    const res = await listInstitutionDimHistory(institutionCode.value.trim());
    institutionHistory.value = res.data || [];
};
const loadProductHistory = async () => {
    if (!productCode.value.trim()) return modal.msgError("产品编码不能为空");
    const res = await listProductDimHistory(productCode.value.trim());
    productHistory.value = res.data || [];
};
const loadExplanation = async () => {
    if (!explainQuery.subjectHash.trim()) return modal.msgError("主体哈希不能为空");
    const res = await explainListEntry({ ...explainQuery });
    explanation.value = res.data;
};
const saveInstitution = async () => {
    if (!institutionForm.institutionCode.trim()) return modal.msgError("机构编码不能为空");
    await saveInstitutionDim({ ...institutionForm });
    modal.msgSuccess("机构维度版本已保存");
    institutionCode.value = institutionForm.institutionCode;
    await loadInstitutionHistory();
};
const saveProduct = async () => {
    if (!productForm.productCode.trim()) return modal.msgError("产品编码不能为空");
    await saveProductDim({ ...productForm });
    modal.msgSuccess("产品维度版本已保存");
    productCode.value = productForm.productCode;
    await loadProductHistory();
};
const loadEntries = async () => {
    const res = await listRiskEntry(entryQuery.value);
    entries.value = res.data?.rows || [];
};
const approvePermanent = async (row: RiskListEntryVO) => {
    const approver = window.prompt("审批人（不得为提交人）", "") || "";
    if (!approver.trim()) return;
    await approveListEntry(row.entryId, { approver, approved: true, comment: "运营审批通过" });
    modal.msgSuccess("永久名单审批完成");
    await loadEntries();
};
const appealEntry = async (row: RiskListEntryVO) => {
    const evidence = window.prompt("误判证据说明", "") || "";
    if (!evidence.trim()) return;
    await submitListAppeal(row.entryId, { evidence, applicant: "operator" });
    modal.msgSuccess("申诉已提交");
    await loadEntries();
};
const reviewAppealEntry = async (row: RiskListEntryVO) => {
    const reviewer = window.prompt("复核人", "") || "";
    if (!reviewer.trim()) return;
    await reviewListAppeal(row.entryId, { reviewer, approved: true, reason: "证据核验通过" });
    modal.msgSuccess("申诉复核完成");
    await loadEntries();
};

const loadMonitorSnapshot = async () => {
    try {
        const queries = JSON.parse(monitorQueriesJson.value);
        const res = await evaluateListMonitor({ queries });
        modal.msgSuccess(`名单监控：覆盖率 ${res.data?.coverageRate ?? 0}，命中率 ${res.data?.hitRate ?? 0}`);
    } catch {
        modal.msgError("名单监控样本必须是合法 JSON 数组");
    }
};

onMounted(() => {
    loadEntries();
});
</script>
