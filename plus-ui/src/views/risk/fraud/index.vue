<template>
    <div class="p-2 page-shell risk-fraud-page">
        <el-tabs v-model="activeTab">
            <el-tab-pane label="反欺诈确认工作台" name="fraud">
                <div class="search-wrap">
                    <el-card
                        shadow="hover"
                        class="search-panel"
                        :class="{ 'is-collapsed': !showDecisionSearch }"
                    >
                        <template #header>
                            <div
                                class="panel-heading search-panel-toggle"
                                @click.stop="showDecisionSearch = !showDecisionSearch"
                            >
                                <h3>反欺诈确认筛选</h3>
                            </div>
                        </template>
                        <el-form :model="decisionQuery" :inline="true" class="query-form">
                            <el-form-item label="决策ID">
                                <el-input v-model="decisionQuery.decisionId" clearable />
                            </el-form-item>
                            <el-form-item label="场景">
                                <el-input v-model="decisionQuery.sceneCode" clearable />
                            </el-form-item>
                            <el-form-item label="风险结果">
                                <el-select v-model="decisionQuery.riskResult" clearable>
                                    <el-option label="通过" value="PASS" />
                                    <el-option label="拒绝" value="REJECT" />
                                    <el-option label="人工" value="MANUAL" />
                                </el-select>
                            </el-form-item>
                            <el-form-item>
                                <el-button type="primary" icon="Search" @click="loadDecisions"
                                    >查询</el-button
                                >
                            </el-form-item>
                        </el-form>
                    </el-card>
                </div>
                <el-card shadow="hover" class="table-panel">
                    <template #header>
                        <div class="toolbar-shell">
                            <div class="table-heading"><h3>欺诈案件确认与回流</h3></div>
                            <div class="toolbar-actions">
                                <right-toolbar
                                    v-model:show-search="showDecisionSearch"
                                    :search="false"
                                    @query-table="loadDecisions"
                                />
                            </div>
                        </div>
                    </template>
                    <el-alert
                        title="确认欺诈后由服务端写入观察/挑战名单、设备与关系事实及拒绝样本；前端不直接标记好客户。"
                        type="warning"
                        :closable="false"
                        class="mb-3"
                    />
                    <el-table v-loading="loading" :data="decisionList" border class="data-table">
                        <el-table-column label="决策ID" prop="decisionId" width="180" />
                        <el-table-column label="业务单号" prop="bizNo" min-width="150" />
                        <el-table-column label="场景" prop="sceneCode" width="120" />
                        <el-table-column label="风险/欺诈分" width="150">
                            <template #default="scope">
                                {{ scope.row.riskScore ?? "-" }} / {{ scope.row.fraudScore ?? "-" }}
                            </template>
                        </el-table-column>
                        <el-table-column label="结果" width="110">
                            <template #default="scope">
                                {{ labelOf(riskResultMap, scope.row.riskResult) }}
                            </template>
                        </el-table-column>
                        <el-table-column label="原因码" prop="reasonCodes" min-width="180" show-overflow-tooltip />
                        <el-table-column
                            label="操作"
                            width="95"
                            fixed="right"
                            align="center"
                            class-name="small-padding fixed-width"
                        >
                            <template #default="scope">
                                <el-tooltip content="欺诈确认" placement="top">
                                    <el-button
                                        v-hasPermi="['risk:fraud:query']"
                                        link
                                        type="primary"
                                        icon="Warning"
                                        @click="openConfirm(scope.row as RiskDecisionVO)"
                                    />
                                </el-tooltip>
                                <el-tooltip content="查看证据" placement="top">
                                    <el-button
                                        v-hasPermi="['risk:fraud:evidence']"
                                        link
                                        icon="View"
                                        @click="openDetail(scope.row as RiskDecisionVO)"
                                    />
                                </el-tooltip>
                            </template>
                        </el-table-column>
                    </el-table>
                    <el-pagination
                        v-model:current-page="decisionQuery.pageNum"
                        v-model:page-size="decisionQuery.pageSize"
                        :total="decisionTotal"
                        layout="total, prev, pager, next"
                        class="mt-3"
                        @current-change="loadDecisions"
                    />
                </el-card>

                <el-card v-if="selectedDecision" shadow="hover" class="mt-3">
                    <template #header>
                        <div class="table-heading">
                            <h3>决策证据摘要（默认脱敏）</h3>
                        </div>
                    </template>
                    <el-descriptions :column="3" border>
                        <el-descriptions-item label="决策ID">{{ selectedDecision.decisionId }}</el-descriptions-item>
                        <el-descriptions-item label="策略版本">{{ selectedDecision.strategyVersion || "-" }}</el-descriptions-item>
                        <el-descriptions-item label="引擎版本">{{ selectedDecision.engineVersion || "-" }}</el-descriptions-item>
                        <el-descriptions-item label="设备风险分">{{ selectedDecision.fraudScore ?? "-" }}</el-descriptions-item>
                        <el-descriptions-item label="敏感等级">{{ selectedDecision.sensitiveLevel || "-" }}</el-descriptions-item>
                        <el-descriptions-item label="快照哈希">
                            {{ maskSensitiveValue(selectedDecision.snapshotHash, "SENSITIVE") }}
                        </el-descriptions-item>
                        <el-descriptions-item label="降级详情" :span="3">
                            {{ selectedDecision.degradeDetail || "-" }}
                        </el-descriptions-item>
                    </el-descriptions>
                </el-card>
            </el-tab-pane>

            <el-tab-pane label="内部勾结预警" name="insider">
                <el-card shadow="hover" class="table-panel">
                    <template #header>
                        <div class="toolbar-shell">
                            <div class="table-heading"><h3>门店与员工异常预警</h3></div>
                            <div class="toolbar-actions">
                                <span v-hasPermi="['risk:insider:list']">
                                    <right-toolbar
                                        v-model:show-search="showInsiderSearch"
                                        :search="false"
                                        @query-table="loadInsider"
                                    />
                                </span>
                            </div>
                        </div>
                    </template>
                    <el-table v-loading="insiderLoading" :data="insiderAlerts" border class="data-table">
                        <el-table-column label="预警编号" prop="alertNo" min-width="150" />
                        <el-table-column label="主体" min-width="150">
                            <template #default="scope">
                                {{ scope.row.subjectType }} / {{ scope.row.subjectRefHash || "-" }}
                            </template>
                        </el-table-column>
                        <el-table-column label="通过率偏离" prop="passRateDeviation" width="120" />
                        <el-table-column label="坏账率偏离" prop="badDebtRateDeviation" width="120" />
                        <el-table-column label="非工作时间操作" prop="offHoursCount7d" width="140" />
                        <el-table-column label="集中度" prop="customerConcentrationRatio" width="100" />
                        <el-table-column label="状态" width="110">
                            <template #default="scope">
                                {{ labelOf(alertStatusMap, scope.row.alertStatus) }}
                            </template>
                        </el-table-column>
                        <el-table-column label="复核状态" width="120">
                            <template #default="scope">
                                {{ labelOf(reviewStatusMap, scope.row.reviewStatus) }}
                            </template>
                        </el-table-column>
                        <el-table-column
                            label="操作"
                            width="125"
                            fixed="right"
                            align="center"
                            class-name="small-padding fixed-width"
                        >
                            <template #default="scope">
                                <el-tooltip content="详情" placement="top">
                                    <el-button
                                        v-hasPermi="['risk:insider:query']"
                                        link
                                        type="primary"
                                        icon="View"
                                        @click="loadInsiderDetail(scope.row as RiskInsiderAlertVO)"
                                    />
                                </el-tooltip>
                                <el-tooltip content="认领" placement="top">
                                    <el-button
                                        v-hasPermi="['risk:insider:review']"
                                        link
                                        type="warning"
                                        icon="User"
                                        @click="claimAlert(scope.row as RiskInsiderAlertVO)"
                                    />
                                </el-tooltip>
                                <el-tooltip content="复核" placement="top">
                                    <el-button
                                        v-hasPermi="['risk:insider:review']"
                                        link
                                        type="success"
                                        icon="EditPen"
                                        @click="openInsiderReview(scope.row as RiskInsiderAlertVO)"
                                    />
                                </el-tooltip>
                            </template>
                        </el-table-column>
                    </el-table>
                </el-card>
            </el-tab-pane>
        </el-tabs>

        <el-dialog v-model="confirmVisible" title="确认欺诈并回流" width="620px" append-to-body>
            <el-form :model="confirmForm" label-width="120px">
                <el-form-item label="决策ID">
                    <el-input v-model="confirmForm.decisionId" disabled />
                </el-form-item>
                <el-form-item label="确认来源" required>
                    <el-select v-model="confirmForm.confirmationSource">
                        <el-option label="人工复审" value="MANUAL_REVIEW" />
                        <el-option label="门店核查" value="STORE_CHECK" />
                        <el-option label="外部调查" value="INVESTIGATION" />
                    </el-select>
                </el-form-item>
                <el-form-item label="原因码" required>
                    <el-input v-model="confirmForm.reasonCode" />
                </el-form-item>
                <el-form-item label="确认说明" required>
                    <el-input v-model="confirmForm.reason" type="textarea" :rows="3" />
                </el-form-item>
                <el-form-item label="名单等级">
                    <el-select v-model="confirmForm.listCategory" clearable>
                        <el-option label="观察名单" value="OBSERVATION" />
                        <el-option label="挑战名单" value="CHALLENGE" />
                    </el-select>
                </el-form-item>
            </el-form>
            <el-alert
                v-if="feedbackResult"
                :title="feedbackResult.duplicate ? '重复确认已幂等处理' : '欺诈确认回流完成'"
                type="success"
                :description="`名单项 ${feedbackResult.listEntries?.length || 0} 条，特征 ${feedbackResult.featureFactCount} 条，关系边 ${feedbackResult.relationEdgeCount} 条，样本标签 ${feedbackResult.sampleLabelType || '-'}`"
                :closable="false"
            />
            <template #footer>
                <el-button @click="confirmVisible = false">关闭</el-button>
                <el-button
                    v-hasPermi="['risk:fraud:confirm']"
                    type="danger"
                    :loading="buttonLoading"
                    @click="submitFraudConfirm"
                    >确认欺诈并回流</el-button
                >
            </template>
        </el-dialog>

        <el-dialog v-model="insiderDetailVisible" title="内部勾结预警详情" width="760px" append-to-body>
            <template v-if="insiderDetail">
                <el-alert
                    :title="insiderDetail.sensitiveMasked ? '当前角色查看脱敏样本' : '当前角色已授权查看样本'"
                    type="info"
                    :closable="false"
                    class="mb-3"
                />
                <el-descriptions :column="2" border>
                    <el-descriptions-item label="预警编号">{{ insiderDetail.alert?.alertNo }}</el-descriptions-item>
                    <el-descriptions-item label="主体">{{ insiderDetail.alert?.subjectType }} / {{ insiderDetail.alert?.subjectRefHash }}</el-descriptions-item>
                    <el-descriptions-item label="经手数">{{ insiderDetail.alert?.handledCount ?? 0 }}</el-descriptions-item>
                    <el-descriptions-item label="通过率">{{ insiderDetail.alert?.passRate ?? 0 }}</el-descriptions-item>
                    <el-descriptions-item label="坏账率">{{ insiderDetail.alert?.badDebtRate ?? 0 }}</el-descriptions-item>
                    <el-descriptions-item label="复核意见">{{ insiderDetail.alert?.reviewOpinion || "-" }}</el-descriptions-item>
                </el-descriptions>
                <el-table :data="insiderDetail.samples || []" border class="mt-3" max-height="240">
                    <el-table-column
                        v-for="(_, key) in insiderDetail.samples?.[0] || {}"
                        :key="String(key)"
                        :label="String(key)"
                        :prop="String(key)"
                        show-overflow-tooltip
                    />
                </el-table>
            </template>
        </el-dialog>

        <el-dialog v-model="insiderReviewVisible" title="内部勾结预警复核" width="520px" append-to-body>
            <el-form :model="insiderReviewForm" label-width="110px">
                <el-form-item label="复核结论" required>
                    <el-select v-model="insiderReviewForm.result">
                        <el-option label="确认勾结" value="CONFIRMED" />
                        <el-option label="排除误报" value="DISMISSED" />
                    </el-select>
                </el-form-item>
                <el-form-item label="复核意见">
                    <el-input v-model="insiderReviewForm.opinion" type="textarea" :rows="3" />
                </el-form-item>
            </el-form>
            <template #footer>
                <el-button @click="insiderReviewVisible = false">取消</el-button>
                <el-button type="primary" :loading="buttonLoading" @click="submitInsiderReview">提交复核</el-button>
            </template>
        </el-dialog>
    </div>
</template>

<script setup lang="ts">
import { listDecision } from "@/api/risk/decision";
import type { RiskDecisionQuery, RiskDecisionVO } from "@/api/risk/decision/types";
import {
    claimInsiderAlert,
    confirmFraud,
    getInsiderAlert,
    listInsiderAlerts,
    reviewInsiderAlert,
} from "@/api/risk/fraud";
import type {
    FraudConfirmationForm,
    FraudFeedbackResultVO,
    RiskInsiderAlertDetailVO,
    RiskInsiderAlertQuery,
    RiskInsiderAlertVO,
    RiskInsiderReviewForm,
} from "@/api/risk/fraud/types";
import { useSearchToggle } from "@/hooks/form/useSearchToggle";
import modal from "@/plugins/modal";
import { maskSensitiveValue } from "@/views/risk/riskBusiness";

const { showSearch: showDecisionSearch } = useSearchToggle();
const { showSearch: showInsiderSearch } = useSearchToggle();
const activeTab = ref("fraud");
const loading = ref(false);
const insiderLoading = ref(false);
const buttonLoading = ref(false);
const decisionList = ref<RiskDecisionVO[]>([]);
const decisionTotal = ref(0);
const selectedDecision = ref<RiskDecisionVO>();
const decisionQuery = ref<RiskDecisionQuery>({ pageNum: 1, pageSize: 10 });
const insiderAlerts = ref<RiskInsiderAlertVO[]>([]);
const insiderQuery = ref<RiskInsiderAlertQuery>({ pageNum: 1, pageSize: 20 });
const confirmVisible = ref(false);
const confirmForm = ref<FraudConfirmationForm>({
    decisionId: "",
    confirmationSource: "MANUAL_REVIEW",
    reasonCode: "",
    reason: "",
    listCategory: "OBSERVATION",
});
const feedbackResult = ref<FraudFeedbackResultVO>();
const insiderDetailVisible = ref(false);
const insiderDetail = ref<RiskInsiderAlertDetailVO>();
const insiderReviewVisible = ref(false);
const insiderReviewTarget = ref<RiskInsiderAlertVO>();
const insiderReviewForm = reactive<RiskInsiderReviewForm>({ result: "CONFIRMED", opinion: "" });
const alertStatusMap: Record<string, string> = { OPEN: "待处理", CLOSED: "已关闭" };
const reviewStatusMap: Record<string, string> = {
    PENDING: "待认领",
    CLAIMED: "已认领",
    CONFIRMED: "确认勾结",
    DISMISSED: "排除误报",
};
const riskResultMap: Record<string, string> = { PASS: "通过", REJECT: "拒绝", MANUAL: "转人工" };
const labelOf = (map: Record<string, string>, value?: string) => (value ? map[value] || value : "-");

const loadDecisions = async () => {
    loading.value = true;
    try {
        const res = await listDecision(decisionQuery.value);
        decisionList.value = res.data?.rows || [];
        decisionTotal.value = res.data?.total || 0;
    } finally {
        loading.value = false;
    }
};
const loadInsider = async () => {
    insiderLoading.value = true;
    try {
        const res = await listInsiderAlerts(insiderQuery.value);
        insiderAlerts.value = res.data?.rows || [];
        if (res.data?.rows?.length) {
            insiderQuery.value.pageNum = 1;
        }
    } finally {
        insiderLoading.value = false;
    }
};
const openDetail = (row: RiskDecisionVO) => {
    selectedDecision.value = row;
};
const openConfirm = (row: RiskDecisionVO) => {
    confirmForm.value = {
        decisionId: row.decisionId,
        confirmationSource: "MANUAL_REVIEW",
        reasonCode: row.reasonCodes || "FRAUD_CONFIRMED",
        reason: "",
        listCategory: "OBSERVATION",
    };
    feedbackResult.value = undefined;
    confirmVisible.value = true;
};
const submitFraudConfirm = async () => {
    if (!confirmForm.value.reasonCode.trim() || !confirmForm.value.reason.trim()) {
        modal.msgError("原因码和确认说明不能为空");
        return;
    }
    buttonLoading.value = true;
    try {
        const res = await confirmFraud(confirmForm.value);
        feedbackResult.value = res.data;
        modal.msgSuccess("欺诈确认回流已处理");
        await loadDecisions();
    } finally {
        buttonLoading.value = false;
    }
};
const loadInsiderDetail = async (row: RiskInsiderAlertVO) => {
    const res = await getInsiderAlert(row.alertId);
    insiderDetail.value = res.data;
    insiderDetailVisible.value = true;
};
const claimAlert = async (row: RiskInsiderAlertVO) => {
    await modal.confirm(`确认认领预警 ${row.alertNo}？`);
    await claimInsiderAlert(row.alertId);
    modal.msgSuccess("已认领");
    await loadInsider();
};
const openInsiderReview = (row: RiskInsiderAlertVO) => {
    insiderReviewTarget.value = row;
    insiderReviewForm.result = "CONFIRMED";
    insiderReviewForm.opinion = "";
    insiderReviewVisible.value = true;
};
const submitInsiderReview = async () => {
    if (!insiderReviewTarget.value) return;
    buttonLoading.value = true;
    try {
        await reviewInsiderAlert(insiderReviewTarget.value.alertId, {
            result: insiderReviewForm.result,
            opinion: insiderReviewForm.opinion.trim(),
        });
        modal.msgSuccess("复核完成");
        insiderReviewVisible.value = false;
        await loadInsider();
    } finally {
        buttonLoading.value = false;
    }
};

onMounted(() => {
    loadDecisions();
    loadInsider();
});
</script>
