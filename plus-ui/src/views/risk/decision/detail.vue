<template>
    <div class="p-2 page-shell risk-decision-detail-page">
        <el-page-header class="detail-header" @back="router.back">
            <template #content>
                <span>决策详情 {{ decisionId }}</span>
                <el-tag v-if="detail?.archived" class="ml-2" type="info">归档证据</el-tag>
            </template>
            <template #extra>
                <el-button
                    v-hasPermi="['risk:decision:replay']"
                    type="primary"
                    icon="RefreshRight"
                    :loading="replayLoading"
                    :disabled="!detail"
                    @click="handleReplay"
                    >确定性回放</el-button
                >
            </template>
        </el-page-header>

        <div v-loading="loading">
            <template v-if="detail && decision">
                <el-alert
                    title="回放仅使用原快照与历史制品，不重新获取当前外部数据；敏感值由服务端和页面权限双重控制。"
                    type="info"
                    :closable="false"
                    show-icon
                    class="mb-3"
                />
                <el-card shadow="never" class="mb-3">
                    <template #header><strong>决策摘要</strong></template>
                    <el-descriptions :column="4" border>
                        <el-descriptions-item label="请求流水号">{{
                            decision.requestId
                        }}</el-descriptions-item>
                        <el-descriptions-item label="业务单据号">{{
                            decision.bizNo || "-"
                        }}</el-descriptions-item>
                        <el-descriptions-item label="处理状态">
                            <dict-tag
                                :options="risk_process_status"
                                :value="decision.processStatus"
                            />
                        </el-descriptions-item>
                        <el-descriptions-item label="风险结果">
                            <dict-tag :options="risk_result" :value="decision.riskResult" />
                        </el-descriptions-item>
                        <el-descriptions-item label="最终标记">{{
                            decision.finalFlag || "-"
                        }}</el-descriptions-item>
                        <el-descriptions-item label="风险评分">{{
                            decision.riskScore ?? "-"
                        }}</el-descriptions-item>
                        <el-descriptions-item label="反欺诈评分">{{
                            decision.fraudScore ?? "-"
                        }}</el-descriptions-item>
                        <el-descriptions-item label="风险等级">{{
                            decision.riskLevel || "-"
                        }}</el-descriptions-item>
                        <el-descriptions-item label="建议额度"
                            >{{ decision.suggestAmount ?? "-" }}
                            {{ decision.currency || "" }}</el-descriptions-item
                        >
                        <el-descriptions-item label="建议期限">{{
                            decision.suggestTerm ?? "-"
                        }}</el-descriptions-item>
                        <el-descriptions-item label="执行模式">{{
                            decision.executionMode || "-"
                        }}</el-descriptions-item>
                        <el-descriptions-item label="耗时"
                            >{{ decision.costTime ?? "-" }} ms</el-descriptions-item
                        >
                        <el-descriptions-item
                            v-if="canViewSensitive"
                            label="内部原因码"
                            :span="2"
                            >{{ decision.reasonCodes || "-" }}</el-descriptions-item
                        >
                        <el-descriptions-item label="客户文案键" :span="2">{{
                            decision.customerMessageKey || "-"
                        }}</el-descriptions-item>
                        <el-descriptions-item label="技术错误" :span="2"
                            >{{ decision.errorCode || "-" }}
                            {{ decision.errorMsg || "" }}</el-descriptions-item
                        >
                        <el-descriptions-item label="链路ID" :span="2">{{
                            decision.traceId || "-"
                        }}</el-descriptions-item>
                    </el-descriptions>
                </el-card>

                <el-card shadow="never">
                    <el-tabs v-model="activeTab">
                        <el-tab-pane label="执行节点" name="nodes">
                            <el-table :data="detail.nodes" border>
                                <el-table-column type="expand">
                                    <template #default="scope">
                                        <el-descriptions :column="1" border class="p-3">
                                            <el-descriptions-item label="输入摘要">{{
                                                scope.row.inputSummary || "-"
                                            }}</el-descriptions-item>
                                            <el-descriptions-item label="输出摘要">{{
                                                scope.row.outputSummary || "-"
                                            }}</el-descriptions-item>
                                            <el-descriptions-item label="制品哈希">{{
                                                scope.row.ruleArtifactHash || "-"
                                            }}</el-descriptions-item>
                                            <el-descriptions-item label="异常"
                                                >{{ scope.row.errorCode || "-" }}
                                                {{ scope.row.errorMsg || "" }}</el-descriptions-item
                                            >
                                        </el-descriptions>
                                    </template>
                                </el-table-column>
                                <el-table-column
                                    label="顺序"
                                    prop="nodeSeq"
                                    width="70"
                                    align="center"
                                />
                                <el-table-column
                                    label="尝试"
                                    prop="attemptNo"
                                    width="70"
                                    align="center"
                                />
                                <el-table-column label="节点编码" prop="nodeId" min-width="150" />
                                <el-table-column label="节点名称" prop="nodeName" min-width="130" />
                                <el-table-column label="类型" prop="nodeType" width="120" />
                                <el-table-column
                                    label="策略版本"
                                    prop="strategyVersion"
                                    width="100"
                                />
                                <el-table-column label="状态" prop="nodeStatus" width="100" />
                                <el-table-column label="降级" prop="degradeCode" min-width="150" />
                                <el-table-column label="开始时间" width="165"
                                    ><template #default="scope">{{
                                        parseTime(scope.row.startTime)
                                    }}</template></el-table-column
                                >
                                <el-table-column
                                    label="耗时(ms)"
                                    prop="costTime"
                                    width="100"
                                    align="right"
                                />
                            </el-table>
                        </el-tab-pane>

                        <el-tab-pane label="变量快照" name="features">
                            <el-table :data="detail.features" border>
                                <el-table-column
                                    label="变量编码"
                                    prop="variableCode"
                                    min-width="160"
                                />
                                <el-table-column label="版本" prop="variableVersion" width="90" />
                                <el-table-column label="变量值" min-width="140">
                                    <template #default="scope">{{
                                        featureValue(scope.row as RiskDecisionFeatureVO)
                                    }}</template>
                                </el-table-column>
                                <el-table-column label="来源" width="180"
                                    ><template #default="scope"
                                        >{{ scope.row.sourceType }} /
                                        {{ scope.row.sourceCode }}</template
                                    ></el-table-column
                                >
                                <el-table-column label="发生时间" width="165"
                                    ><template #default="scope">{{
                                        parseTime(scope.row.eventTime)
                                    }}</template></el-table-column
                                >
                                <el-table-column label="可用时间" width="165"
                                    ><template #default="scope">{{
                                        parseTime(scope.row.availableTime)
                                    }}</template></el-table-column
                                >
                                <el-table-column label="质量" prop="qualityStatus" width="100" />
                                <el-table-column
                                    label="缺失原因"
                                    prop="missingReason"
                                    min-width="140"
                                />
                                <el-table-column
                                    label="必要"
                                    prop="requiredFlag"
                                    width="70"
                                    align="center"
                                />
                                <el-table-column label="密级" prop="sensitiveLevel" width="100" />
                            </el-table>
                        </el-tab-pane>

                        <el-tab-pane label="规则命中" name="rules">
                            <el-table :data="detail.ruleHits" border>
                                <el-table-column label="规则编码" prop="ruleCode" min-width="150" />
                                <el-table-column label="规则名称" prop="ruleName" min-width="150" />
                                <el-table-column label="版本" prop="ruleVersion" width="90" />
                                <el-table-column
                                    label="命中"
                                    prop="hitFlag"
                                    width="70"
                                    align="center"
                                />
                                <el-table-column label="结果" prop="hitResult" width="100" />
                                <el-table-column
                                    label="内部原因码"
                                    prop="reasonCode"
                                    min-width="140"
                                />
                                <el-table-column
                                    label="客户文案键"
                                    prop="customerMessageKey"
                                    min-width="150"
                                />
                                <el-table-column
                                    label="硬限制"
                                    prop="hardStopFlag"
                                    width="80"
                                    align="center"
                                />
                                <el-table-column
                                    label="允许推翻"
                                    prop="overrideAllowedFlag"
                                    width="90"
                                    align="center"
                                />
                                <el-table-column label="命中时间" width="165"
                                    ><template #default="scope">{{
                                        parseTime(scope.row.hitTime)
                                    }}</template></el-table-column
                                >
                            </el-table>
                        </el-tab-pane>

                        <el-tab-pane :label="`模型调用 (${detail.models.length})`" name="models">
                            <el-table :data="detail.models" border>
                                <el-table-column
                                    label="调用序"
                                    prop="callSeq"
                                    width="75"
                                    align="center"
                                />
                                <el-table-column
                                    label="模型编码"
                                    prop="modelCode"
                                    min-width="150"
                                />
                                <el-table-column label="模型版本" prop="modelVersion" width="100" />
                                <el-table-column
                                    label="制品哈希"
                                    prop="artifactHash"
                                    min-width="180"
                                    show-overflow-tooltip
                                />
                                <el-table-column
                                    label="引擎版本"
                                    prop="engineVersion"
                                    width="120"
                                />
                                <el-table-column
                                    label="评分"
                                    prop="score"
                                    width="90"
                                    align="right"
                                />
                                <el-table-column label="风险等级" prop="riskLevel" width="100" />
                                <el-table-column label="状态" prop="modelStatus" width="100" />
                                <el-table-column label="原因码" prop="reasonCode" min-width="130" />
                                <el-table-column
                                    label="耗时(ms)"
                                    prop="costTime"
                                    width="100"
                                    align="right"
                                />
                            </el-table>
                        </el-tab-pane>

                        <el-tab-pane label="版本证据" name="versions">
                            <el-descriptions v-if="detail.versions" :column="3" border>
                                <el-descriptions-item label="策略"
                                    >{{ detail.versions.strategyId || "-" }} /
                                    {{
                                        detail.versions.strategyVersion || "-"
                                    }}</el-descriptions-item
                                >
                                <el-descriptions-item label="发布ID">{{
                                    detail.versions.releaseId || "-"
                                }}</el-descriptions-item>
                                <el-descriptions-item label="变量集"
                                    >{{ detail.versions.variableSetId || "-" }} /
                                    {{
                                        detail.versions.variableSetVersion || "-"
                                    }}</el-descriptions-item
                                >
                                <el-descriptions-item label="离线数据">{{
                                    detail.versions.offlineDataVersion || "-"
                                }}</el-descriptions-item>
                                <el-descriptions-item label="引擎">{{
                                    detail.versions.engineVersion || "-"
                                }}</el-descriptions-item>
                                <el-descriptions-item label="规则制品哈希">{{
                                    detail.versions.ruleArtifactHash || "-"
                                }}</el-descriptions-item>
                            </el-descriptions>
                            <el-table :data="detail.versions?.models || []" border class="mt-3">
                                <el-table-column label="调用序" prop="callSeq" width="80" />
                                <el-table-column label="模型" prop="modelCode" min-width="150" />
                                <el-table-column label="版本" prop="modelVersion" width="100" />
                                <el-table-column label="版本ID" prop="modelVersionId" width="100" />
                                <el-table-column
                                    label="制品URI"
                                    prop="artifactUri"
                                    min-width="200"
                                    show-overflow-tooltip
                                />
                                <el-table-column
                                    label="制品哈希"
                                    prop="artifactHash"
                                    min-width="180"
                                    show-overflow-tooltip
                                />
                                <el-table-column label="引擎" prop="engineVersion" width="120" />
                            </el-table>
                        </el-tab-pane>

                        <el-tab-pane :label="`降级 (${detail.degrades.length})`" name="degrades">
                            <el-table :data="detail.degrades" border>
                                <el-table-column label="降级编码" prop="code" min-width="170" />
                                <el-table-column label="来源" prop="source" width="120" />
                                <el-table-column label="节点" prop="nodeId" width="140" />
                                <el-table-column label="尝试" prop="attemptNo" width="70" />
                                <el-table-column label="原因" prop="reason" min-width="180" />
                                <el-table-column
                                    label="影响范围"
                                    prop="impactScope"
                                    min-width="200"
                                />
                                <el-table-column label="原始发生时间" width="170"
                                    ><template #default="scope">{{
                                        parseTime(scope.row.occurredAt)
                                    }}</template></el-table-column
                                >
                            </el-table>
                        </el-tab-pane>

                        <el-tab-pane label="风险时间线" name="timeline">
                            <el-timeline class="p-3">
                                <el-timeline-item
                                    v-for="(item, index) in detail.timeline"
                                    :key="`${item.eventType}-${item.referenceId}-${index}`"
                                    :timestamp="parseTime(item.occurredAt) || item.occurredAt"
                                    placement="top"
                                >
                                    <el-card shadow="never">
                                        <strong>{{ item.eventType }}</strong>
                                        <span v-if="item.version" class="ml-2"
                                            >版本 {{ item.version }}</span
                                        >
                                        <span v-if="item.attemptNo" class="ml-2"
                                            >尝试 {{ item.attemptNo }}</span
                                        >
                                        <div>关联：{{ item.referenceId || "-" }}</div>
                                        <div>{{ item.summary || "-" }}</div>
                                    </el-card>
                                </el-timeline-item>
                            </el-timeline>
                        </el-tab-pane>

                        <el-tab-pane label="人工动作" name="reviews">
                            <el-table :data="detail.reviewActions" border>
                                <el-table-column label="轮次" prop="reviewRound" width="70" />
                                <el-table-column label="动作" prop="actionType" width="140" />
                                <el-table-column label="操作人" prop="operatorName" width="120" />
                                <el-table-column label="岗位" prop="operatorRole" width="120" />
                                <el-table-column label="前结论" prop="beforeResult" width="100" />
                                <el-table-column label="后结论" prop="afterResult" width="100" />
                                <el-table-column label="理由码" prop="reasonCode" width="130" />
                                <el-table-column label="意见" prop="opinion" min-width="200" />
                                <el-table-column
                                    label="岗位分离"
                                    prop="separationCheckStatus"
                                    width="100"
                                />
                                <el-table-column
                                    label="硬限制校验"
                                    prop="hardLimitCheckStatus"
                                    width="110"
                                />
                                <el-table-column label="动作时间" width="165"
                                    ><template #default="scope">{{
                                        parseTime(scope.row.actionTime)
                                    }}</template></el-table-column
                                >
                            </el-table>
                        </el-tab-pane>

                        <el-tab-pane label="报文证据" name="payloads">
                            <el-alert
                                v-if="!canViewSensitive"
                                title="当前角色仅可查看脱敏摘要，原始敏感报文不可见。"
                                type="warning"
                                :closable="false"
                            />
                            <el-table :data="detail.payloads" border>
                                <el-table-column label="类型" prop="payloadType" width="140" />
                                <el-table-column
                                    label="模式版本"
                                    prop="schemaVersion"
                                    width="110"
                                />
                                <el-table-column label="摘要" min-width="220"
                                    ><template #default="scope">{{
                                        maskSensitiveValue(
                                            scope.row.payloadSummary,
                                            scope.row.sensitiveLevel,
                                            canViewSensitive,
                                        )
                                    }}</template></el-table-column
                                >
                                <el-table-column label="存储" prop="storageType" width="90" />
                                <el-table-column
                                    label="哈希"
                                    prop="payloadHash"
                                    min-width="180"
                                    show-overflow-tooltip
                                />
                                <el-table-column label="加密" prop="encryptionFlag" width="70" />
                                <el-table-column label="密级" prop="sensitiveLevel" width="100" />
                                <el-table-column label="留存至" width="165"
                                    ><template #default="scope">{{
                                        parseTime(scope.row.retentionUntil)
                                    }}</template></el-table-column
                                >
                            </el-table>
                        </el-tab-pane>

                        <el-tab-pane label="回放报告" name="replay">
                            <el-empty
                                v-if="!replayReport"
                                description="尚未执行回放；点击右上角“确定性回放”生成报告"
                            />
                            <template v-else>
                                <el-alert
                                    :title="
                                        replayReport.consistent
                                            ? '回放结果一致'
                                            : '回放存在差异，请核对差异明细'
                                    "
                                    :type="replayReport.consistent ? 'success' : 'warning'"
                                    :closable="false"
                                    show-icon
                                    class="mb-3"
                                />
                                <el-descriptions :column="3" border>
                                    <el-descriptions-item label="状态">{{
                                        replayReport.status
                                    }}</el-descriptions-item>
                                    <el-descriptions-item label="原机器结果">{{
                                        replayReport.originalMachineResult || "-"
                                    }}</el-descriptions-item>
                                    <el-descriptions-item label="原最终结果">{{
                                        replayReport.originalFinalResult || "-"
                                    }}</el-descriptions-item>
                                    <el-descriptions-item label="回放结果">{{
                                        replayReport.replayedResult || "-"
                                    }}</el-descriptions-item>
                                    <el-descriptions-item label="原评分">{{
                                        replayReport.originalRiskScore ?? "-"
                                    }}</el-descriptions-item>
                                    <el-descriptions-item label="回放评分">{{
                                        replayReport.replayedRiskScore ?? "-"
                                    }}</el-descriptions-item>
                                    <el-descriptions-item label="策略版本">{{
                                        replayReport.strategyVersion || "-"
                                    }}</el-descriptions-item>
                                    <el-descriptions-item label="策略制品哈希" :span="2">{{
                                        replayReport.strategyArtifactHash || "-"
                                    }}</el-descriptions-item>
                                    <el-descriptions-item label="回放节点" :span="3">{{
                                        replayReport.replayedNodeIds.join(" → ") || "-"
                                    }}</el-descriptions-item>
                                </el-descriptions>
                                <el-table :data="replayReport.models" border class="mt-3">
                                    <el-table-column
                                        label="模型"
                                        prop="modelCode"
                                        min-width="140"
                                    />
                                    <el-table-column label="版本" prop="modelVersion" width="100" />
                                    <el-table-column
                                        label="原评分"
                                        prop="originalScore"
                                        width="100"
                                    />
                                    <el-table-column
                                        label="回放评分"
                                        prop="replayedScore"
                                        width="100"
                                    />
                                    <el-table-column
                                        label="原等级"
                                        prop="originalRiskLevel"
                                        width="100"
                                    />
                                    <el-table-column
                                        label="回放等级"
                                        prop="replayedRiskLevel"
                                        width="100"
                                    />
                                    <el-table-column label="一致" width="80"
                                        ><template #default="scope"
                                            ><el-tag
                                                :type="scope.row.consistent ? 'success' : 'danger'"
                                                >{{ scope.row.consistent ? "是" : "否" }}</el-tag
                                            ></template
                                        ></el-table-column
                                    >
                                    <el-table-column label="模型差异" min-width="200"
                                        ><template #default="scope">{{
                                            scope.row.differences.join("；") || "-"
                                        }}</template></el-table-column
                                    >
                                </el-table>
                                <el-card shadow="never" class="mt-3">
                                    <template #header><strong>差异明细</strong></template>
                                    <div
                                        v-if="replayReport.differences.length"
                                        v-for="(difference, index) in replayReport.differences"
                                        :key="index"
                                        class="difference-item"
                                    >
                                        {{ difference }}
                                    </div>
                                    <span v-else>无差异</span>
                                </el-card>
                            </template>
                        </el-tab-pane>
                    </el-tabs>
                </el-card>
            </template>
        </div>
    </div>
</template>

<script setup name="RiskDecisionDetail" lang="ts">
import { useRoute, useRouter } from "vue-router";
import { getArchivedDecision, getDecision, replayDecision } from "@/api/risk/decision";
import type {
    DecisionReplayReportVO,
    RiskDecisionDetailVO,
    RiskDecisionFeatureVO,
} from "@/api/risk/decision/types";
import { useLoading } from "@/hooks/async/useLoading";
import auth from "@/plugins/auth";
import modal from "@/plugins/modal";
import { useDict } from "@/utils/dict";
import { parseTime } from "@/utils/ruoyi";
import { maskSensitiveValue } from "@/views/risk/riskBusiness";

const route = useRoute();
const router = useRouter();
const { risk_process_status, risk_result } = toRefs<any>(
    useDict("risk_process_status", "risk_result"),
);
const { loading, withLoading } = useLoading(true);
const replayLoading = ref(false);
const detail = ref<RiskDecisionDetailVO>();
const replayReport = ref<DecisionReplayReportVO>();
const activeTab = ref("nodes");
const decisionId = computed(() => String(route.params.decisionId || ""));
const decision = computed(() => detail.value?.decision);
const canViewSensitive = computed(() => auth.hasPermi("risk:decision:sensitive"));

const loadDetail = async () => {
    if (!decisionId.value) return;
    await withLoading(async () => {
        const query =
            route.query.archived === "1"
                ? getArchivedDecision(decisionId.value)
                : getDecision(decisionId.value);
        const res = await query;
        detail.value = res.data;
        replayReport.value = undefined;
        activeTab.value = "nodes";
    });
};

const featureValue = (row: RiskDecisionFeatureVO) => {
    const value = row.valueString ?? row.valueNumber ?? row.valueBool ?? row.valueTime;
    return maskSensitiveValue(value, row.sensitiveLevel, canViewSensitive.value);
};

const handleReplay = async () => {
    if (!decisionId.value) return;
    replayLoading.value = true;
    try {
        const res = await replayDecision(decisionId.value);
        replayReport.value = res.data;
        activeTab.value = "replay";
        modal.msgSuccess(res.data?.consistent ? "回放完成，结果一致" : "回放完成，请查看差异");
    } finally {
        replayLoading.value = false;
    }
};

watch(decisionId, loadDetail);
onMounted(loadDetail);
</script>

<style scoped>
.detail-header {
    margin-bottom: 16px;
}
.difference-item {
    padding: 6px 0;
    color: var(--el-color-warning);
}
</style>
