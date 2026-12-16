<template>
    <div class="p-2 page-shell risk-alert-page">
        <div class="search-wrap">
            <el-card shadow="hover" class="search-panel" :class="{ 'is-collapsed': !showSearch }">
                <template #header
                    ><div
                        class="panel-heading search-panel-toggle"
                        @click="showSearch = !showSearch"
                    >
                        <h3>预警筛选</h3>
                    </div></template
                >
                <el-form ref="queryFormRef" :model="queryParams" :inline="true" class="query-form">
                    <el-form-item label="预警编号" prop="alertNo"
                        ><el-input
                            v-model="queryParams.alertNo"
                            clearable
                            @keyup.enter="handleQuery"
                    /></el-form-item>
                    <el-form-item label="客户ID" prop="customerId"
                        ><el-input
                            v-model="queryParams.customerId"
                            clearable
                            @keyup.enter="handleQuery"
                    /></el-form-item>
                    <el-form-item label="预警等级" prop="alertLevel"
                        ><el-select v-model="queryParams.alertLevel" clearable
                            ><el-option
                                v-for="dict in risk_alert_level"
                                :key="dict.value"
                                :label="dict.label"
                                :value="dict.value" /></el-select
                    ></el-form-item>
                    <el-form-item label="预警状态" prop="alertStatus"
                        ><el-select v-model="queryParams.alertStatus" clearable
                            ><el-option
                                v-for="dict in risk_alert_status"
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
                    <div class="table-heading"><h3>贷后风险预警</h3></div>
                    <div class="toolbar-actions">
                        <right-toolbar
                            v-model:show-search="showSearch"
                            :search="false"
                            @query-table="getList"
                        />
                    </div></div
            ></template>
            <el-table v-loading="loading" :data="alertList" border>
                <el-table-column label="预警编号" prop="alertNo" min-width="150" /><el-table-column
                    label="客户ID"
                    prop="customerId"
                    width="100"
                /><el-table-column
                    label="借据ID"
                    prop="loanContractId"
                    width="100"
                /><el-table-column label="等级" width="100"
                    ><template #default="scope"
                        ><dict-tag
                            :options="risk_alert_level"
                            :value="scope.row.alertLevel" /></template></el-table-column
                ><el-table-column label="状态" width="110"
                    ><template #default="scope"
                        ><dict-tag
                            :options="risk_alert_status"
                            :value="scope.row.alertStatus" /></template></el-table-column
                ><el-table-column
                    label="行为评分"
                    prop="behaviorScore"
                    width="100"
                /><el-table-column
                    label="策略版本"
                    prop="strategyVersion"
                    width="120"
                /><el-table-column
                    label="风险依据"
                    prop="evidenceData"
                    min-width="200"
                    show-overflow-tooltip
                /><el-table-column label="发生时间" width="165"
                    ><template #default="scope">{{
                        parseTime(scope.row.lastAlertTime || scope.row.createTime)
                    }}</template></el-table-column
                >
                <el-table-column label="操作" width="230" fixed="right"
                    ><template #default="scope"
                        ><el-button
                            v-hasPermi="['risk:alert:query']"
                            link
                            type="primary"
                            @click="handleView(scope.row as RiskAlertVO)"
                            >处置与回执</el-button
                        ><el-button
                            v-if="scope.row.alertStatus !== 'CLOSED'"
                            v-hasPermi="['risk:alert:action']"
                            link
                            type="primary"
                            @click="openAction(scope.row as RiskAlertVO)"
                            >发起处置</el-button
                        ><el-button
                            v-if="scope.row.alertStatus !== 'CLOSED'"
                            v-hasPermi="['risk:alert:edit']"
                            link
                            type="warning"
                            @click="openStatus(scope.row as RiskAlertVO)"
                            >升级/关闭</el-button
                        ></template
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

        <el-drawer v-model="detailVisible" title="预警处置与 credit 执行回执" size="82%">
            <template v-if="currentAlert">
                <el-descriptions :column="4" border
                    ><el-descriptions-item label="预警编号">{{
                        currentAlert.alertNo
                    }}</el-descriptions-item
                    ><el-descriptions-item label="等级">{{
                        currentAlert.alertLevel
                    }}</el-descriptions-item
                    ><el-descriptions-item label="状态">{{
                        currentAlert.alertStatus
                    }}</el-descriptions-item
                    ><el-descriptions-item label="行为评分">{{
                        currentAlert.behaviorScore ?? "-"
                    }}</el-descriptions-item
                    ><el-descriptions-item label="策略版本">{{
                        currentAlert.strategyVersion || "-"
                    }}</el-descriptions-item
                    ><el-descriptions-item label="预警类型">{{
                        currentAlert.alertType || "-"
                    }}</el-descriptions-item
                    ><el-descriptions-item label="发生时间">{{
                        parseTime(currentAlert.lastAlertTime)
                    }}</el-descriptions-item
                    ><el-descriptions-item label="关闭时间">{{
                        parseTime(currentAlert.closedTime)
                    }}</el-descriptions-item
                    ><el-descriptions-item label="风险依据" :span="4">{{
                        currentAlert.evidenceData || "-"
                    }}</el-descriptions-item
                    ><el-descriptions-item label="风险证据" :span="4">{{
                        currentAlert.statusHistory || "-"
                    }}</el-descriptions-item></el-descriptions
                >
                <el-alert
                    title="risk 只生成处置建议或批准动作；额度、借据和催收由 credit 执行。拒绝或超时不得展示为成功。"
                    type="info"
                    :closable="false"
                    class="mt-3 mb-3"
                />
                <el-table v-loading="actionsLoading" :data="actionList" border>
                    <el-table-column type="expand"
                        ><template #default="scope"
                            ><el-descriptions :column="2" border class="p-3"
                                ><el-descriptions-item label="credit 状态">{{
                                    scope.row.creditStatus || "待回执"
                                }}</el-descriptions-item
                                ><el-descriptions-item label="对账状态">{{
                                    scope.row.reconcileStatus || "-"
                                }}</el-descriptions-item
                                ><el-descriptions-item label="拒绝原因" :span="2">{{
                                    scope.row.creditRejectReason || "-"
                                }}</el-descriptions-item
                                ><el-descriptions-item label="最后异常" :span="2">{{
                                    scope.row.lastError || "-"
                                }}</el-descriptions-item
                                ><el-descriptions-item label="重试次数">{{
                                    scope.row.retryCount ?? 0
                                }}</el-descriptions-item
                                ><el-descriptions-item label="下次重试">{{
                                    parseTime(scope.row.nextRetryTime)
                                }}</el-descriptions-item
                                ><el-descriptions-item label="效果状态">{{
                                    scope.row.effectStatus || "-"
                                }}</el-descriptions-item
                                ><el-descriptions-item label="效果结果">{{
                                    scope.row.effectResult || "-"
                                }}</el-descriptions-item></el-descriptions
                            ></template
                        ></el-table-column
                    >
                    <el-table-column
                        label="处置请求号"
                        prop="actionRequestId"
                        min-width="180"
                    /><el-table-column label="类型" width="120"
                        ><template #default="scope"
                            ><dict-tag
                                :options="risk_action_type"
                                :value="scope.row.actionType" /></template></el-table-column
                    ><el-table-column label="动作状态" width="130"
                        ><template #default="scope"
                            ><dict-tag
                                :options="risk_action_status"
                                :value="scope.row.actionStatus" /></template></el-table-column
                    ><el-table-column label="回执状态" width="120"
                        ><template #default="scope"
                            ><el-tag :type="receiptTagType(scope.row.creditStatus)">{{
                                scope.row.creditStatus || "待回执"
                            }}</el-tag></template
                        ></el-table-column
                    ><el-table-column
                        label="回执摘要"
                        prop="creditRejectReason"
                        min-width="180"
                        show-overflow-tooltip
                    /><el-table-column label="尝试次数" prop="attemptNo" width="90" />
                    <el-table-column label="操作" width="170" fixed="right"
                        ><template #default="scope"
                            ><el-button
                                v-if="['FAILED', 'TIMEOUT'].includes(scope.row.actionStatus)"
                                v-hasPermi="['risk:alert:retry']"
                                link
                                type="primary"
                                @click="handleRetry(scope.row as RiskActionVO)"
                                >同号重试</el-button
                            ><el-button
                                v-hasPermi="['risk:alert:reconcile']"
                                link
                                type="primary"
                                @click="handleReconcile(scope.row as RiskActionVO)"
                                >同号对账</el-button
                            ></template
                        ></el-table-column
                    >
                </el-table>
            </template>
        </el-drawer>

        <el-dialog
            v-model="actionVisible"
            title="创建风险处置建议"
            width="600px"
            append-to-body
            :close-on-click-modal="false"
        >
            <el-alert
                title="需要审批的动作在批准前不会向 credit 发出可执行命令；处置请求号由服务端唯一生成。"
                type="warning"
                :closable="false"
                class="mb-3"
            />
            <el-form label-width="100px"
                ><el-form-item label="处置类型" required
                    ><el-select v-model="actionForm.actionType"
                        ><el-option
                            v-for="dict in risk_action_type"
                            :key="dict.value"
                            :label="dict.label"
                            :value="dict.value" /></el-select></el-form-item
                ><el-form-item label="处置理由" required
                    ><el-input
                        v-model="actionForm.reason"
                        type="textarea"
                        :rows="3" /></el-form-item
                ><el-form-item label="审批记录ID"
                    ><el-input
                        v-model="actionForm.approvalId"
                        type="number"
                        :min="1" /></el-form-item
                ><el-form-item label="请求参数 JSON"
                    ><el-input
                        v-model="actionForm.requestPayload"
                        type="textarea"
                        :rows="5"
                        class="code-input" /></el-form-item
            ></el-form>
            <template #footer
                ><el-button @click="actionVisible = false">取消</el-button
                ><el-button type="primary" :loading="buttonLoading" @click="submitAction"
                    >创建处置</el-button
                ></template
            >
        </el-dialog>

        <el-dialog v-model="statusVisible" title="预警状态流转" width="520px" append-to-body
            ><el-form label-width="90px"
                ><el-form-item label="目标状态"
                    ><el-radio-group v-model="statusForm.status"
                        ><el-radio value="ESCALATED">升级</el-radio
                        ><el-radio value="DOWNGRADED">降级</el-radio
                        ><el-radio value="CLOSED">关闭</el-radio></el-radio-group
                    ></el-form-item
                ><el-form-item label="流转原因" required
                    ><el-input
                        v-model="statusForm.reason"
                        type="textarea"
                        :rows="4" /></el-form-item></el-form
            ><template #footer
                ><el-button @click="statusVisible = false">取消</el-button
                ><el-button type="primary" @click="submitStatus">确认流转</el-button></template
            ></el-dialog
        >
    </div>
</template>

<script setup name="RiskAlert" lang="ts">
import {
    createRiskAction,
    getAlert,
    listAlert,
    listAlertActions,
    reconcileRiskAction,
    retryRiskAction,
    updateAlertStatus,
} from "@/api/risk/alert";
import type {
    RiskActionForm,
    RiskActionVO,
    RiskAlertQuery,
    RiskAlertStatusForm,
    RiskAlertVO,
} from "@/api/risk/alert/types";
import { useLoading } from "@/hooks/async/useLoading";
import { useSearchReset } from "@/hooks/form/useSearchReset";
import { useSearchToggle } from "@/hooks/form/useSearchToggle";
import modal from "@/plugins/modal";
import { useDict } from "@/utils/dict";
import { parseTime } from "@/utils/ruoyi";

const { risk_alert_level, risk_alert_status, risk_action_type, risk_action_status } = toRefs<any>(
    useDict("risk_alert_level", "risk_alert_status", "risk_action_type", "risk_action_status"),
);
const queryFormRef = ref<ElFormInstance>();
const { loading, withLoading } = useLoading(true);
const { showSearch } = useSearchToggle();
const alertList = ref<RiskAlertVO[]>([]);
const total = ref(0);
const queryParams = ref<RiskAlertQuery>({ pageNum: 1, pageSize: 10 });
const currentAlert = ref<RiskAlertVO>();
const actionList = ref<RiskActionVO[]>([]);
const detailVisible = ref(false);
const actionsLoading = ref(false);
const actionVisible = ref(false);
const statusVisible = ref(false);
const buttonLoading = ref(false);
const actionForm = reactive<RiskActionForm>({
    actionType: "MANUAL_CHECK",
    reason: "",
    requestPayload: "{}",
});
const statusForm = reactive<RiskAlertStatusForm>({ status: "ESCALATED", reason: "" });

const getList = async () => {
    await withLoading(async () => {
        const res = await listAlert(queryParams.value);
        alertList.value = res.data?.rows || [];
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
const loadActions = async () => {
    if (!currentAlert.value) return;
    actionsLoading.value = true;
    try {
        const res = await listAlertActions(currentAlert.value.alertId);
        actionList.value = res.data || [];
    } finally {
        actionsLoading.value = false;
    }
};
const handleView = async (row: RiskAlertVO) => {
    const res = await getAlert(row.alertId);
    currentAlert.value = res.data;
    actionList.value = [];
    detailVisible.value = true;
    await loadActions();
};
const openAction = (row: RiskAlertVO) => {
    currentAlert.value = row;
    Object.assign(actionForm, {
        actionType: "MANUAL_CHECK",
        reason: "",
        requestPayload: "{}",
        approvalId: undefined,
    });
    actionVisible.value = true;
};
const submitAction = async () => {
    if (!currentAlert.value || !actionForm.reason.trim()) {
        modal.msgError("处置理由不能为空");
        return;
    }
    if (actionForm.requestPayload) {
        try {
            JSON.parse(actionForm.requestPayload);
        } catch {
            modal.msgError("请求参数必须是合法 JSON");
            return;
        }
    }
    buttonLoading.value = true;
    try {
        await createRiskAction(currentAlert.value.alertId, actionForm);
        modal.msgSuccess("处置建议已创建，请按审批与回执状态跟踪");
        actionVisible.value = false;
        await handleView(currentAlert.value);
        await getList();
    } finally {
        buttonLoading.value = false;
    }
};
const openStatus = (row: RiskAlertVO) => {
    currentAlert.value = row;
    Object.assign(statusForm, { status: "ESCALATED", reason: "" });
    statusVisible.value = true;
};
const submitStatus = async () => {
    if (!currentAlert.value || !statusForm.reason.trim()) {
        modal.msgError("流转原因不能为空");
        return;
    }
    await updateAlertStatus(currentAlert.value.alertId, statusForm);
    modal.msgSuccess("预警状态已流转");
    statusVisible.value = false;
    await getList();
};
const handleRetry = async (row: RiskActionVO) => {
    await modal.confirm(
        `将使用原处置请求号 ${row.actionRequestId} 重试，不会创建新业务动作。确认继续？`,
    );
    await retryRiskAction(row.actionRequestId);
    modal.msgSuccess("已按原请求号发起重试，请等待真实回执");
    await loadActions();
};
const handleReconcile = async (row: RiskActionVO) => {
    await reconcileRiskAction(row.actionRequestId);
    modal.msgSuccess("已按原请求号完成对账");
    await loadActions();
};
const receiptTagType = (status?: string) =>
    status === "SUCCESS"
        ? "success"
        : status === "REJECTED" || status === "FAILED"
          ? "danger"
          : "warning";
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
