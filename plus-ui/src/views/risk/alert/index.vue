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
                                v-for="item in alertLevelOptions"
                                :key="item.value"
                                :label="item.label"
                                :value="item.value" /></el-select
                    ></el-form-item>
                    <el-form-item label="预警状态" prop="alertStatus"
                        ><el-select v-model="queryParams.alertStatus" clearable
                            ><el-option
                                v-for="item in alertStatusOptions"
                                :key="item.value"
                                :label="item.label"
                                :value="item.value" /></el-select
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
            <el-table v-loading="loading" :data="alertList" border class="data-table">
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
                        ><el-tag :type="alertLevelTagType(scope.row.alertLevel)">{{
                            alertLevelLabel(scope.row.alertLevel)
                        }}</el-tag></template
                    ></el-table-column
                ><el-table-column label="状态" width="110"
                    ><template #default="scope"
                        ><el-tag :type="alertStatusTagType(scope.row.alertStatus)">{{
                            alertStatusLabel(scope.row.alertStatus)
                        }}</el-tag></template
                    ></el-table-column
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
                <el-table-column
                    label="操作"
                    width="180"
                    fixed="right"
                    align="center"
                    class-name="small-padding fixed-width"
                    ><template #default="scope"
                        ><el-tooltip content="处置与回执" placement="top"
                            ><el-button
                                v-hasPermi="['risk:alert:query']"
                                link
                                type="primary"
                                icon="View"
                                @click="handleView(scope.row as RiskAlertVO)"
                        /></el-tooltip>
                        <el-tooltip
                            v-if="scope.row.alertStatus !== 'CLOSED'"
                            content="发起处置"
                            placement="top"
                            ><el-button
                                v-hasPermi="['risk:alert:action']"
                                link
                                type="primary"
                                icon="CirclePlus"
                                @click="openAction(scope.row as RiskAlertVO)"
                        /></el-tooltip>
                        <el-tooltip
                            v-if="scope.row.alertStatus !== 'CLOSED'"
                            content="升级/关闭"
                            placement="top"
                            ><el-button
                                v-hasPermi="['risk:alert:edit']"
                                link
                                type="warning"
                                icon="SwitchButton"
                                @click="openStatus(scope.row as RiskAlertVO)"
                        /></el-tooltip>
                        <el-tooltip
                            v-if="scope.row.alertStatus !== 'CLOSED'"
                            content="闭环处理"
                            placement="top"
                            ><el-button
                                v-hasPermi="['risk:alert:close', 'risk:alert:closure']"
                                link
                                type="success"
                                icon="CircleCheck"
                                @click="openClosure(scope.row as RiskAlertVO)"
                        /></el-tooltip>
                        <el-tooltip content="闭环轨迹" placement="top"
                            ><el-button
                                v-hasPermi="['risk:alert:query']"
                                link
                                icon="Tickets"
                                @click="openClosureDetail(scope.row as RiskAlertVO)"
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

        <el-drawer v-model="detailVisible" title="预警处置与 credit 执行回执" size="82%">
            <template v-if="currentAlert">
                <el-descriptions :column="4" border
                    ><el-descriptions-item label="预警编号">{{
                        currentAlert.alertNo
                    }}</el-descriptions-item
                    ><el-descriptions-item label="等级">{{
                        alertLevelLabel(currentAlert.alertLevel)
                    }}</el-descriptions-item
                    ><el-descriptions-item label="状态">{{
                        alertStatusLabel(currentAlert.alertStatus)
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
                <el-table v-loading="actionsLoading" :data="actionList" border class="data-table">
                    <el-table-column type="expand"
                        ><template #default="scope"
                            ><el-descriptions :column="2" border class="p-3"
                                ><el-descriptions-item label="credit 状态">{{
                                    labelOf(receiptStatusMap, scope.row.creditStatus, "待回执")
                                }}</el-descriptions-item
                                ><el-descriptions-item label="对账状态">{{
                                    labelOf(reconcileStatusMap, scope.row.reconcileStatus, "-")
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
                                    labelOf(effectStatusMap, scope.row.effectStatus, "-")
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
                                labelOf(receiptStatusMap, scope.row.creditStatus, "待回执")
                            }}</el-tag></template
                        ></el-table-column
                    ><el-table-column
                        label="回执摘要"
                        prop="creditRejectReason"
                        min-width="180"
                        show-overflow-tooltip
                    /><el-table-column label="尝试次数" prop="attemptNo" width="90" />
                    <el-table-column
                        label="操作"
                        width="95"
                        fixed="right"
                        align="center"
                        class-name="small-padding fixed-width"
                        ><template #default="scope"
                            ><el-tooltip
                                v-if="['FAILED', 'TIMEOUT'].includes(scope.row.actionStatus)"
                                content="同号重试"
                                placement="top"
                                ><el-button
                                    v-hasPermi="['risk:alert:retry']"
                                    link
                                    type="primary"
                                    icon="RefreshRight"
                                    @click="handleRetry(scope.row as RiskActionVO)"
                            /></el-tooltip>
                            <el-tooltip content="同号对账" placement="top"
                                ><el-button
                                    v-hasPermi="['risk:alert:reconcile']"
                                    link
                                    type="primary"
                                    icon="DocumentChecked"
                                    @click="handleReconcile(scope.row as RiskActionVO)"
                            /></el-tooltip></template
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
        <el-dialog v-model="closureVisible" title="告警确认、定位、处理、恢复复核与复盘" width="640px" append-to-body>
            <el-alert
                title="告警闭环必须按确认、定位、处理、恢复复核、复盘顺序执行，自动记录处理人与时间。"
                type="info"
                :closable="false"
                class="mb-3"
            />
            <el-form :model="closureForm" label-width="110px">
                <el-form-item label="闭环阶段">
                    <el-select v-model="closureStage">
                        <el-option label="确认（类别）" value="confirm" />
                        <el-option label="定位（原因/版本）" value="locate" />
                        <el-option label="处理（动作）" value="handle" />
                        <el-option label="恢复复核" value="recover" />
                        <el-option label="复盘结论" value="review" />
                    </el-select>
                </el-form-item>
                <el-form-item v-if="closureStage === 'confirm'" label="告警类别" required>
                    <el-select v-model="closureForm.category">
                        <el-option label="系统" value="SYSTEM" />
                        <el-option label="业务" value="BUSINESS" />
                        <el-option label="欺诈" value="FRAUD" />
                        <el-option label="数据质量" value="DATA_QUALITY" />
                    </el-select>
                </el-form-item>
                <el-form-item v-if="closureStage === 'confirm'" label="确认备注">
                    <el-input v-model="closureForm.note" />
                </el-form-item>
                <el-form-item v-if="closureStage === 'locate'" label="定位原因" required>
                    <el-input v-model="closureForm.reason" type="textarea" :rows="2" />
                </el-form-item>
                <el-form-item v-if="closureStage === 'locate'" label="定位版本">
                    <el-input v-model="closureForm.locatedVersion" placeholder="如 S1:2 / M1:3" />
                </el-form-item>
                <el-form-item v-if="closureStage === 'handle'" label="处理动作" required>
                    <el-input v-model="closureForm.action" type="textarea" :rows="2" />
                </el-form-item>
                <el-form-item v-if="closureStage === 'recover'" label="是否恢复">
                    <el-switch v-model="closureForm.recovered" />
                </el-form-item>
                <el-form-item v-if="closureStage === 'recover'" label="复核结果" required>
                    <el-input v-model="closureForm.result" type="textarea" :rows="2" />
                </el-form-item>
                <el-form-item v-if="closureStage === 'review'" label="复盘结论" required>
                    <el-input v-model="closureForm.conclusion" type="textarea" :rows="3" />
                </el-form-item>
            </el-form>
            <el-descriptions v-if="closureAlert" :column="2" border>
                <el-descriptions-item label="当前状态">{{ alertStatusLabel(closureAlert.alertStatus) }}</el-descriptions-item>
                <el-descriptions-item label="告警类别">{{ labelOf(categoryMap, closureAlert.alertCategory, "-") }}</el-descriptions-item>
                <el-descriptions-item label="确认人/时间">{{ closureAlert.confirmedByName || "-" }} / {{ parseTime(closureAlert.confirmedTime) || "-" }}</el-descriptions-item>
                <el-descriptions-item label="定位人/版本">{{ closureAlert.locatedByName || "-" }} / {{ closureAlert.locatedVersion || "-" }}</el-descriptions-item>
                <el-descriptions-item label="处理人/时间">{{ closureAlert.handledByName || "-" }} / {{ parseTime(closureAlert.handledTime) || "-" }}</el-descriptions-item>
                <el-descriptions-item label="恢复复核人">{{ closureAlert.recoveredByName || "-" }} / {{ labelOf(yesNoMap, closureAlert.recoveredFlag, "-") }}</el-descriptions-item>
                <el-descriptions-item label="复盘人/结论" :span="2">{{ closureAlert.reviewedByName || "-" }} / {{ closureAlert.reviewConclusion || "-" }}</el-descriptions-item>
                <el-descriptions-item label="闭环审计轨迹" :span="2">
                    <pre class="json-block">{{ closureAlert.closureHistory || "[]" }}</pre>
                </el-descriptions-item>
            </el-descriptions>
            <template #footer>
                <el-button @click="closureVisible = false">关闭</el-button>
                <el-button type="primary" :loading="buttonLoading" @click="submitClosure">提交闭环动作</el-button>
            </template>
        </el-dialog>

        <el-dialog v-model="closureDetailVisible" title="告警闭环审计轨迹" width="640px" append-to-body>
            <template v-if="closureAlert">
                <el-descriptions :column="2" border class="mb-3">
                    <el-descriptions-item label="状态">{{ alertStatusLabel(closureAlert.alertStatus) }}</el-descriptions-item>
                    <el-descriptions-item label="类别">{{ labelOf(categoryMap, closureAlert.alertCategory, "-") }}</el-descriptions-item>
                    <el-descriptions-item label="确认">{{ closureAlert.confirmedByName || "-" }} / {{ parseTime(closureAlert.confirmedTime) || "-" }}</el-descriptions-item>
                    <el-descriptions-item label="定位">{{ closureAlert.locatedByName || "-" }} / {{ closureAlert.locatedReason || "-" }}</el-descriptions-item>
                    <el-descriptions-item label="处理">{{ closureAlert.handledByName || "-" }} / {{ closureAlert.handledAction || "-" }}</el-descriptions-item>
                    <el-descriptions-item label="恢复">{{ closureAlert.recoveredByName || "-" }} / {{ closureAlert.recoveredResult || "-" }}</el-descriptions-item>
                    <el-descriptions-item label="复盘" :span="2">{{ closureAlert.reviewedByName || "-" }} / {{ closureAlert.reviewConclusion || "-" }}</el-descriptions-item>
                </el-descriptions>
                <pre class="json-block">{{ closureAlert.closureHistory || "[]" }}</pre>
            </template>
        </el-dialog>
    </div>
</template>

<script setup name="RiskAlert" lang="ts">
import {
    confirmAlert,
    createRiskAction,
    getAlert,
    getAlertClosure,
    handleAlert,
    listAlert,
    listAlertActions,
    locateAlert,
    reconcileRiskAction,
    recoverAlert,
    retryRiskAction,
    reviewAlert,
    updateAlertStatus,
} from "@/api/risk/alert";
import type {
    RiskActionForm,
    RiskActionVO,
    RiskAlertClosureForm,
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

const { risk_action_type, risk_action_status } = toRefs<any>(
    useDict("risk_action_type", "risk_action_status"),
);
const alertLevelOptions = [
    { label: "严重", value: "CRITICAL", tagType: "danger" as const },
    { label: "高", value: "HIGH", tagType: "danger" as const },
    { label: "中", value: "MEDIUM", tagType: "warning" as const },
    { label: "低", value: "LOW", tagType: "info" as const },
];
const alertStatusOptions = [
    { label: "已打开", value: "OPEN", tagType: "warning" as const },
    { label: "已确认", value: "ACKNOWLEDGED", tagType: "primary" as const },
    { label: "处理中", value: "HANDLING", tagType: "primary" as const },
    { label: "已升级", value: "ESCALATED", tagType: "danger" as const },
    { label: "已降级", value: "DOWNGRADED", tagType: "warning" as const },
    { label: "已恢复", value: "RECOVERED", tagType: "success" as const },
    { label: "已关闭", value: "CLOSED", tagType: "success" as const },
];
const receiptStatusMap: Record<string, string> = {
    SUCCESS: "成功",
    REJECTED: "已拒绝",
    FAILED: "失败",
    TIMEOUT: "超时",
    PENDING: "待回执",
    EXECUTING: "执行中",
};
const reconcileStatusMap: Record<string, string> = {
    PENDING: "待对账",
    MATCHED: "已对账",
    NOT_REQUIRED: "无需对账",
};
const effectStatusMap: Record<string, string> = {
    PENDING: "待观察",
    OBSERVING: "观察中",
    CONFIRMED: "已确认",
    INVALID: "已失效",
};
const categoryMap: Record<string, string> = {
    SYSTEM: "系统",
    BUSINESS: "业务",
    FRAUD: "欺诈",
    DATA_QUALITY: "数据质量",
};
const yesNoMap: Record<string, string> = { Y: "是", N: "否" };
const labelOf = (map: Record<string, string>, value?: string, fallback = "-") =>
    value ? map[value] || value : fallback;
const optionLabel = (options: Array<{ label: string; value: string }>, value?: string) =>
    value ? options.find(item => item.value === value)?.label || value : "-";
type AlertTagType = "primary" | "success" | "info" | "warning" | "danger";
const optionTagType = (
    options: Array<{ value: string; tagType: AlertTagType }>,
    value?: string,
): AlertTagType => options.find(item => item.value === value)?.tagType || "info";
const alertLevelLabel = (value?: string) => optionLabel(alertLevelOptions, value);
const alertLevelTagType = (value?: string) => optionTagType(alertLevelOptions, value);
const alertStatusLabel = (value?: string) => optionLabel(alertStatusOptions, value);
const alertStatusTagType = (value?: string) => optionTagType(alertStatusOptions, value);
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
const closureVisible = ref(false);
const closureDetailVisible = ref(false);
const closureStage = ref<"confirm" | "locate" | "handle" | "recover" | "review">("confirm");
const closureAlert = ref<RiskAlertVO>();
const closureForm = ref<RiskAlertClosureForm>({
    category: "SYSTEM",
    reason: "",
    locatedVersion: "",
    action: "",
    recovered: true,
    result: "",
    conclusion: "",
    note: "",
});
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
const openClosure = (row: RiskAlertVO) => {
    closureAlert.value = row;
    closureStage.value = !row.confirmedTime
        ? "confirm"
        : !row.locatedTime
          ? "locate"
          : !row.handledTime
            ? "handle"
            : !row.recoveredTime
              ? "recover"
              : "review";
    Object.assign(closureForm.value, {
        category: "SYSTEM",
        reason: "",
        locatedVersion: "",
        action: "",
        recovered: true,
        result: "",
        conclusion: "",
        note: "",
    });
    closureVisible.value = true;
};
const openClosureDetail = async (row: RiskAlertVO) => {
    const res = await getAlertClosure(row.alertId);
    closureAlert.value = res.data;
    closureDetailVisible.value = true;
};
const submitClosure = async () => {
    if (!closureAlert.value) return;
    const alertId = closureAlert.value.alertId;
    const form = closureForm.value;
    if (closureStage.value === "locate" && !form.reason?.trim()) return modal.msgError("定位原因不能为空");
    if (closureStage.value === "handle" && !form.action?.trim()) return modal.msgError("处理动作不能为空");
    if (closureStage.value === "recover" && !form.result?.trim()) return modal.msgError("恢复复核结果不能为空");
    if (closureStage.value === "review" && !form.conclusion?.trim()) return modal.msgError("复盘结论不能为空");
    buttonLoading.value = true;
    try {
        const res =
            closureStage.value === "confirm"
                ? await confirmAlert(alertId, form)
                : closureStage.value === "locate"
                  ? await locateAlert(alertId, form)
                  : closureStage.value === "handle"
                    ? await handleAlert(alertId, form)
                    : closureStage.value === "recover"
                      ? await recoverAlert(alertId, form)
                      : await reviewAlert(alertId, form);
        closureAlert.value = res.data;
        if (closureStage.value === "confirm") closureStage.value = "locate";
        else if (closureStage.value === "locate") closureStage.value = "handle";
        else if (closureStage.value === "handle") closureStage.value = "recover";
        else if (closureStage.value === "recover") closureStage.value = "review";
        modal.msgSuccess("告警闭环动作已记录");
        await getList();
    } finally {
        buttonLoading.value = false;
    }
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
          : status === "TIMEOUT"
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
