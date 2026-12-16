export type RiskId = string | number;

export interface RiskStrategyQuery extends PageQuery {
    strategyCode?: string;
    strategyName?: string;
    sceneCode?: string;
    strategyStatus?: string;
    params?: Record<string, unknown>;
}

export interface RiskStrategyVO extends BaseEntity {
    strategyId: RiskId;
    strategyCode: string;
    strategyName: string;
    sceneCode: string;
    strategyType: string;
    currentVersion?: string;
    currentReleaseId?: RiskId;
    ownerId?: RiskId;
    strategyStatus?: string;
    description?: string;
    remark?: string;
}

export interface RiskStrategyForm extends BaseEntity {
    strategyId?: RiskId;
    strategyCode: string;
    strategyName: string;
    sceneCode: string;
    strategyType: string;
    ownerId?: RiskId;
    description?: string;
    remark?: string;
}

export interface RiskStrategyVersionQuery extends PageQuery {
    strategyId?: RiskId;
    versionNo?: string;
    versionStatus?: string;
}

export interface RiskStrategyVersionVO extends BaseEntity {
    strategyVersionId: RiskId;
    strategyId: RiskId;
    versionNo: string;
    versionStatus?: string;
    definitionJson: string;
    artifactUri?: string;
    artifactHash?: string;
    engineVersion?: string;
    variableSetId?: RiskId;
    variableSetVersion?: string;
    staticCheckStatus?: string;
    dependencyCheckStatus?: string;
    regressionStatus?: string;
    regressionReportUri?: string;
    regressionReportHash?: string;
    diffSummary?: string;
    changeSummary?: string;
    publishedTime?: string;
    retiredTime?: string;
    remark?: string;
}

export interface RiskStrategyVersionForm {
    strategyVersionId?: RiskId;
    strategyId: RiskId;
    versionNo?: string;
    definitionJson: string;
    engineVersion?: string;
    variableSetId?: RiskId;
    variableSetVersion?: string;
    changeSummary?: string;
    remark?: string;
}

export interface RiskStrategyNodeVO {
    strategyNodeId: RiskId;
    strategyVersionId: RiskId;
    nodeCode: string;
    nodeName?: string;
    nodeType?: string;
    nodeSeq?: number;
    upstreamCodes?: string;
    routeCondition?: string;
    configJson?: string;
    outputConfig?: string;
    ruleArtifactHash?: string;
    nodeStatus?: string;
    remark?: string;
}

export interface StrategyRegressionSample {
    sampleId: string;
    variables: Record<string, unknown>;
    expectedNodeIds: string[];
}

export interface RiskStrategyRegressionForm {
    samples: StrategyRegressionSample[];
    allowedDifferenceRate: number;
}

export interface StrategyRegressionDifference {
    sampleId: string;
    expectedNodeIds?: string[];
    actualNodeIds?: string[];
    description?: string;
    [key: string]: unknown;
}

export interface StrategyRegressionReport {
    sampleCount: number;
    differenceCount: number;
    differenceRate: number;
    allowedDifferenceRate: number;
    passed: boolean;
    differences: StrategyRegressionDifference[];
}

export interface RiskStrategyApprovalForm {
    approver: string;
    opinion?: string;
}

export interface RiskStrategyReleaseQuery extends PageQuery {
    strategyId?: RiskId;
    releaseNo?: string;
    releaseStatus?: string;
    approvalStatus?: string;
}

export interface RiskStrategyReleaseVO extends BaseEntity {
    releaseId: RiskId;
    releaseNo: string;
    strategyId: RiskId;
    strategyVersionId: RiskId;
    sceneCode: string;
    releaseType?: string;
    releaseMode: string;
    previousReleaseId?: RiskId;
    rollbackTargetVersionId?: RiskId;
    productId?: RiskId;
    channel?: string;
    customerGroup?: string;
    trafficRate?: number;
    routeRuleJson?: string;
    guardrailJson?: string;
    approvalStatus?: string;
    approver?: string;
    approvalTime?: string;
    approvalOpinion?: string;
    releaseStatus?: string;
    effectiveTime?: string;
    expireTime?: string;
    actualStartTime?: string;
    actualEndTime?: string;
    shadowDiffSummary?: string;
    remark?: string;
}

export interface RiskStrategyReleaseForm {
    releaseId?: RiskId;
    releaseNo?: string;
    strategyId: RiskId;
    strategyVersionId: RiskId;
    sceneCode: string;
    releaseMode: string;
    productId?: RiskId;
    channel?: string;
    customerGroup?: string;
    trafficRate?: number;
    routeRuleJson?: string;
    guardrailJson?: string;
    observationDays?: number;
    effectiveTime?: string;
    expireTime?: string;
    remark?: string;
}

export interface RiskStrategyRollbackForm {
    targetVersionId: RiskId;
    effectiveTime?: string;
    reason?: string;
}

export interface StrategyGuardrailMetrics {
    passRate: number;
    errorRate: number;
    latencyMillis: number;
    [key: string]: number;
}

export interface StrategyGuardrailResult {
    passed: boolean;
    paused: boolean;
    violations: string[];
    [key: string]: unknown;
}
