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
