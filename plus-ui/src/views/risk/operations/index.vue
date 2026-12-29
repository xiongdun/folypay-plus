<template>
    <div class="p-2 page-shell risk-operations-page">
        <el-tabs v-model="activeTab">
            <el-tab-pane label="业务漏斗看板" name="funnel">
                <el-card shadow="hover">
                    <template #header>
                        <div class="table-heading"><h3>风控业务漏斗与积压</h3></div>
                    </template>
                    <el-form :model="funnelQuery" :inline="true" class="query-form">
                        <el-form-item label="开始时间"><el-date-picker v-model="funnelQuery.fromTime" type="datetime" value-format="YYYY-MM-DD HH:mm:ss" /></el-form-item>
                        <el-form-item label="结束时间"><el-date-picker v-model="funnelQuery.toTime" type="datetime" value-format="YYYY-MM-DD HH:mm:ss" /></el-form-item>
                        <el-form-item label="渠道"><el-input v-model="funnelQuery.channel" clearable /></el-form-item>
                        <el-form-item label="门店"><el-input v-model="funnelQuery.storeCode" clearable /></el-form-item>
                        <el-form-item label="粒度"><el-select v-model="funnelQuery.granularity"><el-option label="日" value="DAY" /><el-option label="周" value="WEEK" /><el-option label="月" value="MONTH" /></el-select></el-form-item>
                        <el-form-item>
                            <el-button v-hasPermi="['risk:operations:query', 'risk:operations:list', 'risk:operations:summary']" type="primary" icon="Search" @click="loadFunnel">查询漏斗</el-button>
                        </el-form-item>
                    </el-form>
                    <template v-if="funnel">
                        <el-row :gutter="12" class="mb-3">
                            <el-col :span="4"><el-statistic title="申请总量" :value="funnel.totalCount" /></el-col>
                            <el-col :span="4"><el-statistic title="通过率" :value="funnel.passRate" :precision="4" /></el-col>
                            <el-col :span="4"><el-statistic title="拒绝率" :value="funnel.rejectRate" :precision="4" /></el-col>
                            <el-col :span="4"><el-statistic title="人工/补件率" :value="funnel.manualRate + funnel.supplementRate" :precision="4" /></el-col>
                            <el-col :span="4"><el-statistic title="失败率" :value="funnel.failureRate" :precision="4" /></el-col>
                            <el-col :span="4"><el-statistic title="平均耗时(ms)" :value="funnel.averageCostMs" :precision="2" /></el-col>
                        </el-row>
                        <el-alert
                            v-if="funnel.reviewBacklog?.backlogAlert"
                            :title="`复审队列积压：待处理 ${funnel.reviewBacklog.pendingCount}，最长等待 ${funnel.reviewBacklog.longestWaitMinutes} 分钟`"
                            type="error"
                            :closable="false"
                            class="mb-3"
                        />
                        <el-table :data="funnel.funnelStages" border class="mb-3">
                            <el-table-column label="漏斗阶段" prop="stage" />
                            <el-table-column label="数量" prop="count" />
                            <el-table-column label="占比" prop="rate" />
                        </el-table>
                        <el-table :data="funnel.trend" border>
                            <el-table-column label="时间桶" prop="bucket" />
                            <el-table-column label="申请量" prop="totalCount" />
                            <el-table-column label="通过量" prop="passCount" />
                            <el-table-column label="拒绝量" prop="rejectCount" />
                            <el-table-column label="通过率" prop="passRate" />
                            <el-table-column label="通过率变化" prop="passRateChange" />
                            <el-table-column label="平均耗时(ms)" prop="averageCostMs" />
                        </el-table>
                    </template>
                </el-card>
            </el-tab-pane>

            <el-tab-pane label="资产质量" name="asset">
                <el-card shadow="hover">
                    <template #header><div class="table-heading"><h3>FPD、Vintage 与 MOB 迁徙</h3></div></template>
                    <el-form :model="assetQuery" :inline="true" class="query-form">
                        <el-form-item label="决策开始"><el-date-picker v-model="assetQuery.fromDecisionTime" type="datetime" value-format="YYYY-MM-DD HH:mm:ss" /></el-form-item>
                        <el-form-item label="决策结束"><el-date-picker v-model="assetQuery.toDecisionTime" type="datetime" value-format="YYYY-MM-DD HH:mm:ss" /></el-form-item>
                        <el-form-item label="观察时点"><el-date-picker v-model="assetQuery.asOfTime" type="datetime" value-format="YYYY-MM-DD HH:mm:ss" /></el-form-item>
                        <el-form-item><el-button v-hasPermi="['risk:operations:query', 'risk:operations:list', 'risk:operations:summary']" type="primary" @click="loadAsset">查询资产质量</el-button></el-form-item>
                    </el-form>
                    <template v-if="asset">
                        <el-alert
                            :title="`总样本 ${asset.totalSamples}，已成熟 ${asset.maturedSamples}，未成熟 ${asset.immatureSamples}（未成熟不计入率值）`"
                            type="info"
                            :closable="false"
                            class="mb-3"
                        />
                        <el-table :data="asset.metrics" border class="mb-3">
                            <el-table-column label="指标" prop="metricCode" />
                            <el-table-column label="观察期" prop="horizonDays" width="90" />
                            <el-table-column label="样本总数" prop="totalSamples" />
                            <el-table-column label="成熟样本" prop="maturedSamples" />
                            <el-table-column label="未成熟样本" prop="immatureSamples" />
                            <el-table-column label="坏样本" prop="badSamples" />
                            <el-table-column label="率值" prop="rate" />
                        </el-table>
                        <el-table :data="asset.versions" border class="mb-3">
                            <el-table-column label="策略版本" prop="strategyVersion" />
                            <el-table-column label="变量集" prop="variableSetVersion" />
                            <el-table-column label="模型版本" prop="modelVersions" />
                            <el-table-column label="FPD7/FPD30/FPD60" width="210">
                                <template #default="scope">{{ scope.row.fpd7Rate }} / {{ scope.row.fpd30Rate }} / {{ scope.row.fpd60Rate }}</template>
                            </el-table-column>
                            <el-table-column label="逾期率" prop="overdueRate" />
                            <el-table-column label="Ever DPD" prop="everDpdRate" />
                            <el-table-column label="催收回收率" prop="collectionRecoveryRate" />
                        </el-table>
                        <el-row :gutter="16">
                            <el-col :span="12">
                                <h4>Vintage 分月表现</h4>
                                <el-table :data="asset.vintage" border>
                                    <el-table-column label="批次月" prop="cohortMonth" />
                                    <el-table-column label="MOB" prop="mob" width="70" />
                                    <el-table-column label="成熟样本" prop="maturedSamples" />
                                    <el-table-column label="坏样本" prop="badSamples" />
                                    <el-table-column label="坏账率" prop="badRate" />
                                </el-table>
                            </el-col>
                            <el-col :span="12">
                                <h4>MOB 迁徙</h4>
                                <el-table :data="asset.mobMigration" border>
                                    <el-table-column label="MOB" prop="mob" width="70" />
                                    <el-table-column label="成熟样本" prop="maturedSamples" />
                                    <el-table-column label="逾期样本" prop="overdueSamples" />
                                    <el-table-column label="逾期率" prop="overdueRate" />
                                    <el-table-column label="迁徙率" prop="migrationRate" />
                                </el-table>
                            </el-col>
                        </el-row>
                    </template>
                </el-card>
            </el-tab-pane>

            <el-tab-pane label="贡献分析" name="contribution">
                <el-card shadow="hover">
                    <template #header><div class="table-heading"><h3>规则、名单、模型与变量贡献</h3></div></template>
                    <el-form :model="contributionQuery" :inline="true" class="query-form">
                        <el-form-item label="决策开始"><el-date-picker v-model="contributionQuery.fromDecisionTime" type="datetime" value-format="YYYY-MM-DD HH:mm:ss" /></el-form-item>
                        <el-form-item label="策略版本"><el-input v-model="contributionQuery.strategyVersion" clearable /></el-form-item>
                        <el-form-item><el-button v-hasPermi="['risk:operations:query', 'risk:operations:list', 'risk:operations:summary']" type="primary" @click="loadContributions">查询贡献</el-button></el-form-item>
                    </el-form>
                    <template v-if="contributions">
                        <el-alert
                            v-if="contributions.conflictHints?.length"
                            :title="`规则冲突提示：${contributions.conflictHints.join('；')}`"
                            type="warning"
                            :closable="false"
                            class="mb-3"
                        />
                        <h4>规则贡献与冗余</h4>
                        <el-table :data="contributions.rules" border class="mb-3">
                            <el-table-column label="规则" prop="ruleCode" min-width="170" />
                            <el-table-column label="互斥组" prop="mutexGroup" width="130" />
                            <el-table-column label="命中数" prop="hitCount" width="90" />
                            <el-table-column label="命中率" prop="hitRate" width="100" />
                            <el-table-column label="独占拒绝" prop="exclusiveRejectCount" width="100" />
                            <el-table-column label="拒绝贡献率" prop="rejectContributionRate" width="120" />
                            <el-table-column label="后续坏账率" prop="subsequentBadRate" width="120" />
                            <el-table-column label="重叠规则" prop="overlapRuleCodes" min-width="170" />
                            <el-table-column label="冗余/冲突" min-width="180">
                                <template #default="scope">
                                    {{ scope.row.redundantFlag ? "疑似冗余" : "-" }} {{ scope.row.conflictHint || "" }}
                                </template>
                            </el-table-column>
                        </el-table>
                        <h4>模型监控指标</h4>
                        <el-table :data="contributions.models" border class="mb-3">
                            <el-table-column label="模型/版本" width="190"><template #default="scope">{{ scope.row.modelCode }} / {{ scope.row.modelVersion }}</template></el-table-column>
                            <el-table-column label="调用数" prop="callCount" />
                            <el-table-column label="PSI" prop="scorePsi" />
                            <el-table-column label="KS" prop="ks" />
                            <el-table-column label="AUC" prop="auc" />
                            <el-table-column label="校准误差" prop="calibrationError" />
                            <el-table-column label="缺失率" prop="missingRate" />
                            <el-table-column label="成熟样本/坏账率" width="160"><template #default="scope">{{ scope.row.matureSampleCount }} / {{ scope.row.badRate }}</template></el-table-column>
                        </el-table>
                        <h4>变量贡献</h4>
                        <el-table :data="contributions.variables" border class="mb-3">
                            <el-table-column label="变量" prop="variableCode" />
                            <el-table-column label="样本数" prop="sampleCount" />
                            <el-table-column label="平均贡献" prop="avgContribution" />
                            <el-table-column label="平均绝对贡献" prop="avgAbsContribution" />
                            <el-table-column label="缺失率" prop="missingRate" />
                        </el-table>
                        <h4>名单贡献</h4>
                        <el-table :data="contributions.lists" border>
                            <el-table-column label="主体/来源" width="190"><template #default="scope">{{ scope.row.subjectType }} / {{ scope.row.sourceType }}</template></el-table-column>
                            <el-table-column label="命中" prop="hitCount" />
                            <el-table-column label="有效命中" prop="activeHitCount" />
                            <el-table-column label="去重主体" prop="distinctSubjects" />
                            <el-table-column label="后续坏账率" prop="subsequentBadRate" />
                        </el-table>
                    </template>
                </el-card>
            </el-tab-pane>

            <el-tab-pane label="隔离批量回放" name="replay">
                <el-card shadow="hover">
                    <template #header><div class="table-heading"><h3>历史批量回放（不查外部数据、不影响生产）</h3></div></template>
                    <el-alert
                        title="回放只读读取历史快照、策略与模型制品；结果中的 productionAffected / externalDataQueried 必须为 false。"
                        type="info"
                        :closable="false"
                        class="mb-3"
                    />
                    <el-form :model="replayForm" label-width="150px">
                        <el-row :gutter="16">
                            <el-col :span="12"><el-form-item label="决策开始时间"><el-date-picker v-model="replayForm.fromDecisionTime" type="datetime" value-format="YYYY-MM-DD HH:mm:ss" /></el-form-item></el-col>
                            <el-col :span="12"><el-form-item label="决策结束时间"><el-date-picker v-model="replayForm.toDecisionTime" type="datetime" value-format="YYYY-MM-DD HH:mm:ss" /></el-form-item></el-col>
                            <el-col :span="12"><el-form-item label="候选策略版本"><el-input v-model="replayForm.candidateStrategyVersion" placeholder="如 V3" /></el-form-item></el-col>
                            <el-col :span="12"><el-form-item label="最大样本数"><el-input-number v-model="replayForm.limit" :min="1" :max="200" /></el-form-item></el-col>
                        </el-row>
                        <el-form-item label="候选策略定义 JSON">
                            <el-input v-model="replayForm.candidateStrategyDefinitionJson" type="textarea" :rows="4" class="code-input" />
                        </el-form-item>
                        <el-row :gutter="16">
                            <el-col :span="12"><el-form-item label="候选模型编码"><el-input v-model="replayForm.candidateModelCode" clearable /></el-form-item></el-col>
                            <el-col :span="12"><el-form-item label="候选模型版本"><el-input v-model="replayForm.candidateModelVersion" clearable /></el-form-item></el-col>
                        </el-row>
                        <el-form-item>
                            <el-button v-hasPermi="['risk:operations:replay']" type="primary" :loading="buttonLoading" @click="submitBatchReplay"
                                >执行隔离批量回放</el-button
                            >
                        </el-form-item>
                    </el-form>
                    <template v-if="replayReport">
                        <el-alert
                            :title="`回放模式 ${replayReport.replayMode}，生产影响 ${replayReport.productionAffected}，外部查询 ${replayReport.externalDataQueried}`"
                            :type="replayReport.productionAffected || replayReport.externalDataQueried ? 'error' : 'success'"
                            :closable="false"
                            class="mb-3"
                        />
                        <el-descriptions :column="3" border class="mb-3">
                            <el-descriptions-item label="总样本">{{ replayReport.totalCount }}</el-descriptions-item>
                            <el-descriptions-item label="一致/差异">{{ replayReport.consistentCount }} / {{ replayReport.diffCount }}</el-descriptions-item>
                            <el-descriptions-item label="原/回放通过率">{{ replayReport.originalPassRate }} / {{ replayReport.replayedPassRate }}</el-descriptions-item>
                            <el-descriptions-item label="贷后成熟样本">{{ replayReport.postloanMatureCount }}</el-descriptions-item>
                            <el-descriptions-item label="贷后坏样本率">{{ replayReport.postloanBadRate }}</el-descriptions-item>
                            <el-descriptions-item label="候选版本">{{ replayReport.candidateStrategyVersion || replayReport.candidateModelVersion || "-" }}</el-descriptions-item>
                        </el-descriptions>
                        <el-table :data="replayReport.diffSamples" border max-height="420">
                            <el-table-column label="决策ID" prop="decisionId" width="170" />
                            <el-table-column label="原/回放结果" width="170"><template #default="scope">{{ scope.row.originalResult }} → {{ scope.row.replayedResult }}</template></el-table-column>
                            <el-table-column label="额度差异" prop="amountDiff" />
                            <el-table-column label="期限差异" prop="termDiff" />
                            <el-table-column label="利率差异" prop="rateDiff" />
                            <el-table-column label="原因码差异" min-width="220" show-overflow-tooltip><template #default="scope">{{ scope.row.differences?.join("；") }}</template></el-table-column>
                            <el-table-column label="贷后状态" min-width="140"><template #default="scope">{{ scope.row.postloanStatus }} / {{ scope.row.postloanBad }}</template></el-table-column>
                        </el-table>
                    </template>
                </el-card>
            </el-tab-pane>

            <el-tab-pane label="外部成本与 ROI" name="cost">
                <el-card shadow="hover">
                    <template #header><div class="table-heading"><h3>外部数据成本归因、预算与 ROI</h3></div></template>
                    <el-form :model="costQuery" :inline="true" class="query-form">
                        <el-form-item label="开始时间"><el-date-picker v-model="costQuery.fromTime" type="datetime" value-format="YYYY-MM-DD HH:mm:ss" /></el-form-item>
                        <el-form-item label="结束时间"><el-date-picker v-model="costQuery.toTime" type="datetime" value-format="YYYY-MM-DD HH:mm:ss" /></el-form-item>
                        <el-form-item label="渠道"><el-input v-model="costQuery.channelCode" clearable /></el-form-item>
                        <el-form-item><el-button v-hasPermi="['risk:operations:query', 'risk:operations:list', 'risk:operations:summary']" type="primary" @click="loadCost">查询成本</el-button></el-form-item>
                    </el-form>
                    <template v-if="costPanel">
                        <el-alert
                            v-if="costPanel.budgetAlertRequired"
                            :title="`存在 ${costPanel.budgetAlerts.length} 条预算越限/逼近告警：${costPanel.budgetAlerts.map((item) => item.message).join('；')}`"
                            type="warning"
                            :closable="false"
                            class="mb-3"
                        />
                        <el-row :gutter="12" class="mb-3">
                            <el-col :span="4"><el-statistic title="总调用" :value="costPanel.totalCallCount" /></el-col>
                            <el-col :span="4"><el-statistic title="实际调用" :value="costPanel.actualCallCount" /></el-col>
                            <el-col :span="4"><el-statistic title="缓存命中" :value="costPanel.cacheHitCount" /></el-col>
                            <el-col :span="4"><el-statistic title="总费用" :value="costPanel.totalFee" :precision="2" /></el-col>
                            <el-col :span="4"><el-statistic title="节省费用" :value="costPanel.savedFee" :precision="2" /></el-col>
                            <el-col :span="4"><el-statistic title="单决策成本" :value="costPanel.averageCostPerDecision" :precision="4" /></el-col>
                        </el-row>
                        <el-descriptions :column="3" border class="mb-3">
                            <el-descriptions-item label="使用外部数据通过率">{{ costPanel.withExternalPassRate }}</el-descriptions-item>
                            <el-descriptions-item label="未使用通过率">{{ costPanel.withoutExternalPassRate }}</el-descriptions-item>
                            <el-descriptions-item label="通过率提升">{{ costPanel.passRateLift }}</el-descriptions-item>
                            <el-descriptions-item label="使用外部数据坏账率">{{ costPanel.withExternalBadRate }}</el-descriptions-item>
                            <el-descriptions-item label="未使用坏账率">{{ costPanel.withoutExternalBadRate }}</el-descriptions-item>
                            <el-descriptions-item label="坏账率变化">{{ costPanel.badRateChange }}</el-descriptions-item>
                        </el-descriptions>
                        <el-table :data="costPanel.byDatasource" border class="mb-3">
                            <el-table-column label="数据源" prop="key" />
                            <el-table-column label="调用/实际/缓存/拦截" width="220"><template #default="scope">{{ scope.row.callCount }}/{{ scope.row.actualCallCount }}/{{ scope.row.cacheHitCount }}/{{ scope.row.duplicateBlockedCount }}</template></el-table-column>
                            <el-table-column label="计费模式" prop="billingMode" />
                            <el-table-column label="费用" prop="feeAmount" />
                            <el-table-column label="节省" prop="savedAmount" />
                        </el-table>
                        <el-table :data="costPanel.budgetAlerts" border>
                            <el-table-column label="预算日期" prop="budgetDate" />
                            <el-table-column label="数据源" prop="datasourceCode" />
                            <el-table-column label="级别" prop="alertLevel" />
                            <el-table-column label="用量比例" prop="usageRatio" />
                            <el-table-column label="告警信息" prop="message" />
                        </el-table>
                    </template>
                </el-card>
            </el-tab-pane>

            <el-tab-pane label="指标定义版本" name="metric">
                <el-card shadow="hover">
                    <template #header><div class="table-heading"><h3>版本化指标定义</h3></div></template>
                    <el-form :model="metricForm" label-width="130px">
                        <el-row :gutter="16">
                            <el-col :span="12"><el-form-item label="指标编码"><el-input v-model="metricForm.metricCode" /></el-form-item></el-col>
                            <el-col :span="12"><el-form-item label="指标名称"><el-input v-model="metricForm.metricName" /></el-form-item></el-col>
                            <el-col :span="12"><el-form-item label="窗口类型"><el-select v-model="metricForm.windowType"><el-option label="日" value="DAY" /><el-option label="周" value="WEEK" /><el-option label="月" value="MONTH" /></el-select></el-form-item></el-col>
                            <el-col :span="12"><el-form-item label="窗口天数"><el-input-number v-model="metricForm.windowDays" :min="1" /></el-form-item></el-col>
                        </el-row>
                        <el-form-item label="定义 JSON"><el-input v-model="metricForm.definitionJson" type="textarea" :rows="4" class="code-input" /></el-form-item>
                        <el-form-item label="变更说明"><el-input v-model="metricForm.changeNote" /></el-form-item>
                        <el-form-item>
                            <el-button v-hasPermi="['risk:operations:experiment', 'risk:operations:guardrail', 'risk:operations:metric']" type="primary" :loading="buttonLoading" @click="submitMetricDefinition"
                                >发布新指标版本</el-button
                            >
                            <el-tooltip content="刷新版本" placement="top">
                                <el-button circle icon="Refresh" @click="loadMetricDefinitions" />
                            </el-tooltip>
                        </el-form-item>
                    </el-form>
                    <el-table :data="metricDefinitions" border>
                        <el-table-column label="指标编码" prop="metricCode" />
                        <el-table-column label="名称" prop="metricName" />
                        <el-table-column label="版本" prop="versionNo" width="80" />
                        <el-table-column label="窗口" width="130"><template #default="scope">{{ scope.row.windowType }} / {{ scope.row.windowDays }}天</template></el-table-column>
                        <el-table-column label="状态" prop="status" width="100" />
                        <el-table-column label="定义哈希" prop="definitionHash" min-width="160" show-overflow-tooltip />
                        <el-table-column label="变更说明" prop="changeNote" min-width="180" />
                    </el-table>
                </el-card>
            </el-tab-pane>
        </el-tabs>
    </div>
</template>

<script setup lang="ts">
import {
    createMetricDefinition,
    getAssetQuality,
    getContributionAnalysis,
    getExternalCost,
    getFunnelDashboard,
    listLatestMetricDefinitions,
    replayBatch,
} from "@/api/risk/operations";
import type {
    AssetQualityDashboardVO,
    AssetQualityQuery,
    BatchReplayQuery,
    BatchReplayReportVO,
    ContributionAnalysisQuery,
    CostAttributionQuery,
    ExternalCostPanelVO,
    FunnelDashboardQuery,
    FunnelDashboardVO,
    MetricDefinitionForm,
    MetricDefinitionVO,
    RiskContributionAnalysisVO,
} from "@/api/risk/operations/types";
import modal from "@/plugins/modal";

const activeTab = ref("funnel");
const buttonLoading = ref(false);
const funnelQuery = ref<FunnelDashboardQuery>({ granularity: "DAY" });
const funnel = ref<FunnelDashboardVO>();
const assetQuery = ref<AssetQualityQuery>({});
const asset = ref<AssetQualityDashboardVO>();
const contributionQuery = ref<ContributionAnalysisQuery>({});
const contributions = ref<RiskContributionAnalysisVO>();
const replayForm = ref<BatchReplayQuery>({ limit: 100 });
const replayReport = ref<BatchReplayReportVO>();
const costQuery = ref<CostAttributionQuery>({});
const costPanel = ref<ExternalCostPanelVO>();
const metricDefinitions = ref<MetricDefinitionVO[]>([]);
const metricForm = ref<MetricDefinitionForm>({
    metricCode: "",
    metricName: "",
    windowType: "DAY",
    windowDays: 7,
    definitionJson: '{"metric":"decision_pass_rate"}',
    changeNote: "",
});

const loadFunnel = async () => {
    const res = await getFunnelDashboard(funnelQuery.value);
    funnel.value = res.data;
};
const loadAsset = async () => {
    const res = await getAssetQuality(assetQuery.value);
    asset.value = res.data;
};
const loadContributions = async () => {
    const res = await getContributionAnalysis(contributionQuery.value);
    contributions.value = res.data;
};
const submitBatchReplay = async () => {
    try {
        if (replayForm.value.candidateStrategyDefinitionJson) {
            JSON.parse(replayForm.value.candidateStrategyDefinitionJson);
        }
    } catch {
        modal.msgError("候选策略定义必须是合法 JSON");
        return;
    }
    buttonLoading.value = true;
    try {
        const res = await replayBatch(replayForm.value);
        replayReport.value = res.data;
        modal.msgSuccess("隔离批量回放完成");
    } finally {
        buttonLoading.value = false;
    }
};
const loadCost = async () => {
    const res = await getExternalCost(costQuery.value);
    costPanel.value = res.data;
};
const loadMetricDefinitions = async () => {
    const res = await listLatestMetricDefinitions();
    metricDefinitions.value = res.data || [];
};
const submitMetricDefinition = async () => {
    if (!metricForm.value.metricCode.trim() || !metricForm.value.metricName.trim()) {
        modal.msgError("指标编码与名称不能为空");
        return;
    }
    try {
        JSON.parse(metricForm.value.definitionJson);
    } catch {
        modal.msgError("指标定义必须是合法 JSON 对象");
        return;
    }
    buttonLoading.value = true;
    try {
        await createMetricDefinition(metricForm.value);
        modal.msgSuccess("新指标版本已发布");
        await loadMetricDefinitions();
    } finally {
        buttonLoading.value = false;
    }
};

onMounted(() => {
    loadFunnel();
    loadAsset();
    loadContributions();
    loadCost();
    loadMetricDefinitions();
});
</script>
