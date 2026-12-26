import type { RiskId } from "@/api/risk/alert/types";

export interface FunnelDashboardQuery {
    fromTime?: string;
    toTime?: string;
    productId?: RiskId;
    channel?: string;
    storeCode?: string;
    customerGroup?: string;
    strategyVersion?: string;
    granularity?: "DAY" | "WEEK" | "MONTH";
}

export interface FunnelStageVO {
    stage: string;
    count: number;
    rate: number;
}

export interface FunnelTrendPointVO {
    bucket: string;
    totalCount: number;
    passCount: number;
    rejectCount: number;
    manualCount: number;
    supplementCount: number;
    waitingCount: number;
    failedCount: number;
    passRate: number;
    passRateChange: number;
    averageCostMs: number;
}

export interface ReviewBacklogVO {
    pendingCount: number;
    longestWaitMinutes: number;
    backlogAlert: boolean;
    countThreshold: number;
    waitThresholdMinutes: number;
    assigneeDistribution: Record<string, number>;
    statusDistribution: Record<string, number>;
}

export interface FunnelDashboardVO {
    totalCount: number;
    passCount: number;
    rejectCount: number;
    manualCount: number;
    supplementCount: number;
    waitingCount: number;
    failedCount: number;
    passRate: number;
    rejectRate: number;
    manualRate: number;
    supplementRate: number;
    waitingRate: number;
    failureRate: number;
    averageCostMs: number;
    funnelStages: FunnelStageVO[];
    trend: FunnelTrendPointVO[];
    reviewBacklog: ReviewBacklogVO;
}

export interface AssetQualityQuery {
    fromDecisionTime?: string;
    toDecisionTime?: string;
    asOfTime?: string;
    productId?: RiskId;
    strategyVersion?: string;
}

export interface AssetQualityMetricVO {
    metricCode: string;
    horizonDays?: number;
    totalSamples: number;
    maturedSamples: number;
    immatureSamples: number;
    badSamples: number;
    rate: number;
    averageValue: number;
}

export interface AssetQualityVersionVO {
    productId?: RiskId;
    strategyVersion?: string;
    ruleArtifactHash?: string;
    variableSetVersion?: string;
    modelVersions?: string;
    totalSamples: number;
    maturedSamples: number;
    immatureSamples: number;
    fpd7Rate: number;
    fpd30Rate: number;
    fpd60Rate: number;
    overdueRate: number;
    everDpdRate: number;
    collectionRecoveryRate: number;
}

export interface VintagePointVO {
    cohortMonth: string;
    mob: number;
    maturedSamples: number;
    badSamples: number;
    badRate: number;
}

export interface MobMigrationVO {
    mob: number;
    maturedSamples: number;
    overdueSamples: number;
    overdueRate: number;
    migrationRate: number;
}

export interface AssetQualityDashboardVO {
    asOfTime?: string;
    totalSamples: number;
    maturedSamples: number;
    immatureSamples: number;
    collectionRecoveryRate: number;
    metrics: AssetQualityMetricVO[];
    versions: AssetQualityVersionVO[];
    vintage: VintagePointVO[];
    mobMigration: MobMigrationVO[];
}

export interface ContributionAnalysisQuery {
    fromDecisionTime?: string;
    toDecisionTime?: string;
    asOfTime?: string;
    productId?: RiskId;
    strategyVersion?: string;
}

export interface RuleContributionVO {
    ruleCode: string;
    ruleName?: string;
    ruleSetCode?: string;
    mutexGroup?: string;
    hitCount: number;
    hitRate: number;
    exclusiveRejectCount: number;
    rejectContributionRate: number;
    subsequentBadRate: number;
    overlapCount: number;
    overlapRuleCodes: string[];
    redundantFlag: boolean;
    conflictHint?: string;
}

export interface ListContributionVO {
    subjectType?: string;
    sourceType?: string;
    hitCount: number;
    activeHitCount: number;
    distinctSubjects: number;
    subsequentBadRate: number;
    hitTypeDistribution: Record<string, number>;
}

export interface ModelContributionVO {
    modelCode: string;
    modelVersion: string;
    callCount: number;
    avgScore: number;
    minScore: number;
    maxScore: number;
    scoreDistribution: Record<string, number>;
    scorePsi?: number;
    ks?: number;
    auc?: number;
    calibrationError?: number;
    missingRate: number;
    matureSampleCount: number;
    badRate: number;
}

export interface VariableContributionVO {
    variableCode: string;
    sampleCount: number;
    totalContribution: number;
    avgContribution: number;
    avgAbsContribution: number;
    missingRate: number;
}

export interface RiskContributionAnalysisVO {
    decisionCount: number;
    rules: RuleContributionVO[];
    lists: ListContributionVO[];
    models: ModelContributionVO[];
    variables: VariableContributionVO[];
    conflictHints: string[];
}

export interface BatchReplayQuery {
    fromDecisionTime?: string;
    toDecisionTime?: string;
    productId?: RiskId;
    channel?: string;
    strategyVersion?: string;
    candidateStrategyVersion?: string;
    candidateStrategyDefinitionJson?: string;
    candidateModelCode?: string;
    candidateModelVersion?: string;
    candidateModelType?: string;
    candidateModelConfigJson?: string;
    candidateModelEngineVersion?: string;
    limit?: number;
}

export interface BatchReplayDiffSampleVO {
    decisionId: RiskId;
    replayStatus?: string;
    originalResult?: string;
    replayedResult?: string;
    resultChanged: boolean;
    originalAmount?: number;
    replayedAmount?: number;
    amountDiff?: number;
    originalTerm?: number;
    replayedTerm?: number;
    termDiff?: number;
    originalRate?: number;
    replayedRate?: number;
    rateDiff?: number;
    originalReasonCodes: string[];
    replayedReasonCodes: string[];
    reasonCodeChanged: boolean;
    differences: string[];
    postloanMature: boolean;
    postloanBad?: boolean;
    postloanStatus?: string;
}

export interface BatchReplayReportVO {
    replayMode: string;
    externalDataQueried: boolean;
    productionAffected: boolean;
    fromDecisionTime?: string;
    toDecisionTime?: string;
    candidateStrategyVersion?: string;
    candidateModelVersion?: string;
    totalCount: number;
    consistentCount: number;
    diffCount: number;
    originalPassRate: number;
    replayedPassRate: number;
    postloanMatureCount: number;
    postloanBadCount: number;
    postloanBadRate: number;
    diffSamples: BatchReplayDiffSampleVO[];
}

export interface CostAttributionQuery {
    fromTime?: string;
    toTime?: string;
    productId?: RiskId;
    channelCode?: string;
    asOfTime?: string;
}

export interface ExternalCostItemVO {
    dimension: string;
    key: string;
    label: string;
    callCount: number;
    actualCallCount: number;
    cacheHitCount: number;
    duplicateBlockedCount: number;
    feeAmount: number;
    savedAmount: number;
    billingMode?: string;
}

export interface BudgetAlertVO {
    budgetId?: RiskId;
    datasourceCode?: string;
    productId?: RiskId;
    budgetDate?: string;
    budgetStatus?: string;
    alertLevel?: string;
    usedCount: number;
    quotaLimit: number;
    costAmount: number;
    costLimit: number;
    usageRatio: number;
    message?: string;
}

export interface ExternalCostPanelVO {
    fromTime?: string;
    toTime?: string;
    totalCallCount: number;
    actualCallCount: number;
    cacheHitCount: number;
    duplicateBlockedCount: number;
    decisionCount: number;
    totalFee: number;
    savedFee: number;
    averageCostPerDecision: number;
    byDatasource: ExternalCostItemVO[];
    byNode: ExternalCostItemVO[];
    byProduct: ExternalCostItemVO[];
    byChannel: ExternalCostItemVO[];
    budgetAlerts: BudgetAlertVO[];
    budgetAlertRequired: boolean;
    withExternalDecisionCount: number;
    withoutExternalDecisionCount: number;
    withExternalPassRate: number;
    withoutExternalPassRate: number;
    passRateLift: number;
    withExternalBadRate: number;
    withoutExternalBadRate: number;
    badRateChange: number;
    withExternalMatureSamples: number;
    withoutExternalMatureSamples: number;
}

export interface MetricDefinitionQuery {
    metricCode: string;
}

export interface MetricDefinitionForm {
    metricCode: string;
    metricName: string;
    versionNo?: number;
    windowType: "DAY" | "WEEK" | "MONTH";
    windowDays: number;
    definitionJson: string;
    dataSource?: string;
    effectiveTime?: string;
    changeNote?: string;
}

export interface MetricDefinitionVO {
    definitionId: RiskId;
    metricCode: string;
    metricName: string;
    versionNo: number;
    windowType: string;
    windowDays: number;
    definitionJson: string;
    definitionHash: string;
    dataSource?: string;
    status?: string;
    effectiveTime?: string;
    changeNote?: string;
    createTime?: string;
}
