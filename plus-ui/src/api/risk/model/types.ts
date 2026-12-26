export type RiskId = string | number;

export interface RiskModelQuery extends PageQuery {
    modelCode?: string;
    modelName?: string;
    sceneCode?: string;
    modelStatus?: string;
    params?: Record<string, unknown>;
}

export interface RiskModelVO extends BaseEntity {
    modelId: RiskId;
    modelCode: string;
    modelName: string;
    modelPurpose: string;
    sceneCode: string;
    algorithmType: string;
    currentVersion?: string;
    championVersionId?: RiskId;
    ownerId?: RiskId;
    modelStatus?: string;
    description?: string;
    remark?: string;
}

export interface RiskModelForm {
    modelId?: RiskId;
    modelCode: string;
    modelName: string;
    modelPurpose: string;
    sceneCode: string;
    algorithmType: string;
    ownerId?: RiskId;
    description?: string;
    remark?: string;
}

export interface RiskModelVersionQuery extends PageQuery {
    modelId?: RiskId;
    versionNo?: string;
    versionStatus?: string;
    approvalStatus?: string;
}

export interface RiskModelVersionVO extends BaseEntity {
    modelVersionId: RiskId;
    modelId: RiskId;
    versionNo: string;
    versionStatus?: string;
    algorithmType: string;
    variableSetId: RiskId;
    variableSetVersion: string;
    yDefId: RiskId;
    artifactType: string;
    artifactUri: string;
    artifactHash: string;
    artifactSize?: number;
    engineVersion: string;
    configJson: string;
    developerId: RiskId;
    trainingScope?: string;
    trainingStartTime?: string;
    trainingEndTime?: string;
    trainingSampleCount?: number;
    approvalStatus?: string;
    approvedBy?: RiskId;
    approvedTime?: string;
    approvalOpinion?: string;
    deployedTime?: string;
    retiredTime?: string;
    retireReason?: string;
    remark?: string;
}

export interface RiskModelVersionForm {
    modelVersionId?: RiskId;
    modelId: RiskId;
    versionNo?: string;
    algorithmType: string;
    variableSetId: RiskId;
    variableSetVersion: string;
    yDefId: RiskId;
    artifactType: string;
    artifactUri: string;
    artifactHash: string;
    engineVersion: string;
    configJson: string;
    developerId: RiskId;
    trainingScope?: string;
    trainingStartTime?: string;
    trainingEndTime?: string;
    trainingSampleCount?: number;
    remark?: string;
}

export interface RiskModelValidationVO extends BaseEntity {
    validationId: RiskId;
    validationNo: string;
    modelVersionId: RiskId;
    validationType: string;
    validatorId: RiskId;
    developerId?: RiskId;
    independentFlag: string;
    sampleScope?: string;
    sampleStartTime?: string;
    sampleEndTime?: string;
    sampleCount?: number;
    ootFlag?: string;
    discriminationMetric?: number;
    stabilityMetric?: number;
    calibrationMetric?: number;
    metricsJson?: string;
    ootStatus?: string;
    discriminationStatus?: string;
    stabilityStatus?: string;
    calibrationStatus?: string;
    explainabilityStatus?: string;
    fairnessStatus?: string;
    validationStatus: string;
    reportUri?: string;
    reportHash?: string;
    conclusion?: string;
    validatedTime?: string;
    remark?: string;
}

export interface RiskModelValidationForm {
    validationId?: RiskId;
    validationNo: string;
    modelVersionId: RiskId;
    validationType: string;
    validatorId: RiskId;
    sampleScope: string;
    sampleStartTime?: string;
    sampleEndTime?: string;
    sampleCount?: number;
    ootFlag: string;
    discriminationMetric?: number;
    stabilityMetric?: number;
    calibrationMetric?: number;
    metricsJson: string;
    ootStatus: string;
    discriminationStatus: string;
    stabilityStatus: string;
    calibrationStatus: string;
    explainabilityStatus: string;
    fairnessStatus?: string;
    validationStatus: string;
    reportUri?: string;
    reportHash?: string;
    conclusion: string;
    remark?: string;
}

export interface RiskModelApprovalForm {
    approverId: RiskId;
    opinion: string;
    artifactContent: string;
}

export interface RiskModelRetireForm {
    operatorId: RiskId;
    reason: string;
}


export interface RiskModelRejectForm {
    approverId: RiskId;
    opinion: string;
}

export interface RiskModelMonitorWindow {
    modelVersionId: RiskId;
    baselineScores: number[];
    currentObservations: Array<{
        score?: number;
        predictedBadProbability?: number;
        labelStatus?: string;
        labelValue?: string;
        inputMissing?: boolean;
    }>;
    maxPsi?: number;
    maxMissingRate?: number;
    minAuc?: number;
    minKs?: number;
    maxCalibrationError?: number;
}

export interface RiskModelMonitoringReportVO {
    modelVersionId: RiskId;
    scorePsi?: number;
    inputMissingRate?: number;
    matureSampleCount: number;
    matureBadRate?: number;
    matureAuc?: number;
    matureKs?: number;
    calibrationError?: number;
    alerts: string[];
    evaluationTaskRequired: boolean;
}

export interface RiskModelMonitoringAutoWindow {
    modelVersionId: RiskId;
    windowType?: string;
    windowStart?: string;
    windowEnd?: string;
    baselineStart?: string;
    baselineEnd?: string;
    baselineScores?: number[];
    maxPsi?: number;
    maxMissingRate?: number;
    minAuc?: number;
    minKs?: number;
    maxCalibrationError?: number;
}

export interface RiskModelMonitorSnapshotVO {
    snapshotId: RiskId;
    modelId?: RiskId;
    modelVersionId: RiskId;
    modelCode?: string;
    modelVersion?: string;
    windowType?: string;
    windowStartTime?: string;
    windowEndTime?: string;
    sampleCount?: number;
    matureSampleCount?: number;
    psi?: number;
    ks?: number;
    auc?: number;
    calibration?: number;
    alertLevel?: string;
    metricsJson?: string;
    reportUri?: string;
    remark?: string;
}

export interface ModelChallengerArmMetrics {
    sampleCount?: number;
    matureSampleCount?: number;
    badRate?: number;
    ks?: number;
    auc?: number;
    psi?: number;
    calibrationError?: number;
    [key: string]: unknown;
}

export interface ModelChallengerEvaluationVO {
    experimentId: RiskId;
    passed: boolean;
    reasons: string[];
    champion?: ModelChallengerArmMetrics;
    challenger?: ModelChallengerArmMetrics;
    metrics: Record<string, number>;
}

export interface RiskModelChallengerForm {
    experimentId?: RiskId;
    experimentCode: string;
    experimentName: string;
    sceneCode: string;
    championId: RiskId;
    championVersionId: RiskId;
    challengerId: RiskId;
    challengerVersionId: RiskId;
    productId?: RiskId;
    channel?: string;
    customerGroup?: string;
    trafficRate?: number;
    startTime: string;
    endTime?: string;
    observationDays: number;
    metricDefinitionJson: string;
    guardrailJson?: string;
    remark?: string;
}

export interface ModelExplanationVO {
    decisionId: RiskId;
    modelCode?: string;
    modelVersion?: string;
    score?: number;
    reasonCodes?: string[];
    topVariables?: Array<Record<string, unknown>>;
    contributions?: Array<Record<string, unknown>>;
    sensitiveMasked?: boolean;
    [key: string]: unknown;
}

export interface ModelFairnessEvidenceVO {
    fairnessId?: RiskId;
    modelVersionId: RiskId;
    groupAttribute?: string;
    conclusion?: string;
    passed?: boolean;
    metricsJson?: string;
    [key: string]: unknown;
}
