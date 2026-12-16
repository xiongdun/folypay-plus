export type RiskId = string | number;

export interface RiskDecisionQuery extends PageQuery {
    decisionId?: RiskId;
    sceneCode?: string;
    requestId?: string;
    bizNo?: string;
    customerId?: RiskId;
    processStatus?: string;
    riskResult?: string;
    finalFlag?: string;
    archiveStatus?: string;
    params?: Record<string, unknown>;
}

export interface RiskDecisionVO extends BaseEntity {
    decisionId: RiskId;
    sceneCode: string;
    requestId: string;
    originalDecisionId?: RiskId;
    bizType?: string;
    bizId?: RiskId;
    bizNo?: string;
    customerId?: RiskId;
    productId?: RiskId;
    channel?: string;
    customerGroup?: string;
    requestTime?: string;
    decisionTime?: string;
    processStatus: string;
    riskResult?: string;
    finalFlag?: string;
    riskScore?: number;
    fraudScore?: number;
    riskLevel?: string;
    reasonCodes?: string;
    customerMessageKey?: string;
    suggestAmount?: number;
    currency?: string;
    suggestTerm?: number;
    suggestInterestRate?: number;
    suggestCatRate?: number;
    strategyId?: RiskId;
    strategyVersion?: string;
    releaseId?: RiskId;
    variableSetId?: RiskId;
    variableSetVersion?: string;
    offlineDataVersion?: string;
    engineVersion?: string;
    ruleArtifactHash?: string;
    requestHash?: string;
    snapshotUri?: string;
    snapshotHash?: string;
    sensitiveLevel?: string;
    degradeCode?: string;
    degradeDetail?: string;
    executionMode?: string;
    attemptNo?: number;
    errorCode?: string;
    errorMsg?: string;
    startTime?: string;
    endTime?: string;
    costTime?: number;
    archiveStatus?: string;
    archiveUri?: string;
    archiveTime?: string;
    retentionUntil?: string;
    traceId?: string;
    version?: number;
    remark?: string;
}

export interface RiskDecisionPayloadVO extends BaseEntity {
    payloadId: RiskId;
    decisionId: RiskId;
    payloadType?: string;
    attemptNo?: number;
    schemaVersion?: string;
    payloadFormat?: string;
    payloadSummary?: string;
    storageType?: string;
    payloadUri?: string;
    payloadHash?: string;
    encryptionFlag?: string;
    sensitiveLevel?: string;
    retentionUntil?: string;
}

export interface RiskDecisionNodeVO extends BaseEntity {
    nodeRecordId: RiskId;
    decisionId: RiskId;
    attemptNo?: number;
    nodeSeq?: number;
    nodeId: string;
    nodeName?: string;
    nodeType?: string;
    strategyNodeId?: RiskId;
    strategyVersion?: string;
    ruleArtifactHash?: string;
    executionMode?: string;
    nodeStatus?: string;
    inputSummary?: string;
    outputSummary?: string;
    inputUri?: string;
    inputHash?: string;
    outputUri?: string;
    outputHash?: string;
    degradeCode?: string;
    degradeSource?: string;
    degradeReason?: string;
    impactScope?: string;
    errorCode?: string;
    errorMsg?: string;
    startTime?: string;
    endTime?: string;
    costTime?: number;
}

export interface RiskDecisionFeatureVO extends BaseEntity {
    featureId: RiskId;
    decisionId: RiskId;
    attemptNo?: number;
    variableId?: RiskId;
    variableCode: string;
    variableVersion?: string;
    variableSetId?: RiskId;
    variableSetVersion?: string;
    dataType?: string;
    valueString?: string;
    valueNumber?: number;
    valueBool?: string;
    valueTime?: string;
    sourceType?: string;
    sourceCode?: string;
    eventTime?: string;
    availableTime?: string;
    calculateTime?: string;
    offlineDataVersion?: string;
    qualityStatus?: string;
    missingReason?: string;
    requiredFlag?: string;
    sensitiveLevel?: string;
    encryptionFlag?: string;
}

export interface RiskDecisionRuleHitVO extends BaseEntity {
    ruleHitId: RiskId;
    decisionId: RiskId;
    nodeRecordId?: RiskId;
    attemptNo?: number;
    ruleCode: string;
    ruleName?: string;
    ruleVersion?: string;
    ruleSetCode?: string;
    ruleArtifactHash?: string;
    conditionExpr?: string;
    hitFlag?: string;
    hitResult?: string;
    reasonCode?: string;
    customerMessageKey?: string;
    evidenceData?: string;
    hardStopFlag?: string;
    overrideAllowedFlag?: string;
    hitTime?: string;
}

export interface RiskDecisionModelVO extends BaseEntity {
    decisionModelId: RiskId;
    decisionId: RiskId;
    nodeRecordId?: RiskId;
    attemptNo?: number;
    callSeq?: number;
    modelId?: RiskId;
    modelVersionId?: RiskId;
    modelCode: string;
    modelVersion: string;
    artifactUri?: string;
    artifactHash?: string;
    engineVersion?: string;
    inputSummary?: string;
    inputUri?: string;
    inputHash?: string;
    encryptionFlag?: string;
    sensitiveLevel?: string;
    outputData?: string;
    score?: number;
    riskLevel?: string;
    modelStatus?: string;
    reasonCode?: string;
    errorMsg?: string;
    startTime?: string;
    endTime?: string;
    costTime?: number;
}

export interface RiskReviewActionVO extends BaseEntity {
    actionId: RiskId;
    reviewTaskId?: RiskId;
    decisionId: RiskId;
    actionSeq?: number;
    reviewRound?: number;
    actionType?: string;
    operatorId?: RiskId;
    operatorName?: string;
    operatorRole?: string;
    beforeStatus?: string;
    afterStatus?: string;
    beforeResult?: string;
    afterResult?: string;
    reasonCode?: string;
    opinion?: string;
    supplementItems?: string;
    supplementUri?: string;
    supplementDeadline?: string;
    separationCheckStatus?: string;
    hardLimitCheckStatus?: string;
    actionStatus?: string;
    actionTime?: string;
    errorMsg?: string;
}

export interface DecisionDegradeVO {
    code: string;
    source?: string;
    reason?: string;
    impactScope?: string;
    nodeId?: string;
    attemptNo?: number;
    occurredAt?: string;
}

export interface DecisionTimelineItemVO {
    eventType: string;
    occurredAt: string;
    attemptNo?: number;
    referenceId?: string;
    version?: string;
    summary?: string;
}

export interface ModelVersionEvidenceVO {
    modelCode: string;
    modelVersion: string;
    modelVersionId?: RiskId;
    artifactUri?: string;
    artifactHash?: string;
    engineVersion?: string;
    callSeq?: number;
}

export interface DecisionVersionEvidenceVO {
    strategyId?: RiskId;
    strategyVersion?: string;
    releaseId?: RiskId;
    variableSetId?: RiskId;
    variableSetVersion?: string;
    offlineDataVersion?: string;
    engineVersion?: string;
    ruleArtifactHash?: string;
    models: ModelVersionEvidenceVO[];
}

export interface RiskDecisionDetailVO {
    decision: RiskDecisionVO;
    payloads: RiskDecisionPayloadVO[];
    nodes: RiskDecisionNodeVO[];
    features: RiskDecisionFeatureVO[];
    ruleHits: RiskDecisionRuleHitVO[];
    models: RiskDecisionModelVO[];
    reviewActions: RiskReviewActionVO[];
    degrades: DecisionDegradeVO[];
    versions?: DecisionVersionEvidenceVO;
    timeline: DecisionTimelineItemVO[];
    archived: boolean;
}

export interface ModelReplayResultVO {
    modelCode: string;
    modelVersion: string;
    artifactHash?: string;
    originalScore?: number;
    replayedScore?: number;
    originalRiskLevel?: string;
    replayedRiskLevel?: string;
    consistent: boolean;
    differences: string[];
}

export interface DecisionReplayReportVO {
    decisionId: RiskId;
    status: string;
    consistent: boolean;
    originalMachineResult?: string;
    originalFinalResult?: string;
    replayedResult?: string;
    originalRiskScore?: number;
    replayedRiskScore?: number;
    strategyVersion?: string;
    strategyArtifactHash?: string;
    replayedNodeIds: string[];
    models: ModelReplayResultVO[];
    differences: string[];
}
