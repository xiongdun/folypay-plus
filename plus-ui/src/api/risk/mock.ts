import type { RiskAlertVO } from "@/api/risk/alert/types";
import type { DecisionReplayReportVO, RiskDecisionDetailVO } from "@/api/risk/decision/types";
import type { RiskListEntryVO } from "@/api/risk/list/types";
import type { RiskModelVersionVO } from "@/api/risk/model/types";
import type { RiskReviewTaskVO } from "@/api/risk/review/types";
import type { RiskStrategyReleaseVO, RiskStrategyVersionVO } from "@/api/risk/strategy/types";
import type { RiskVariableVersionForm } from "@/api/risk/variable/types";

/** 仅供离线组件契约与业务交互测试使用，不参与生产请求回退。 */
export const mockDecisionDetail: RiskDecisionDetailVO = {
    decision: {
        decisionId: 9001,
        sceneCode: "CREDIT_APPLY",
        requestId: "REQ-20261215-001",
        processStatus: "SUCCESS",
        riskResult: "MANUAL",
        finalFlag: "N",
        riskScore: 636.5,
        riskLevel: "MEDIUM",
        strategyVersion: "v3",
        releaseId: 31,
        variableSetVersion: "v5",
        offlineDataVersion: "offline-20261214",
        engineVersion: "engine-1.2",
        degradeCode: "OPTIONAL_BUREAU_TIMEOUT",
        sensitiveLevel: "SENSITIVE",
    },
    payloads: [],
    nodes: [
        {
            nodeRecordId: 1,
            decisionId: 9001,
            nodeSeq: 1,
            nodeId: "list_check",
            nodeStatus: "SUCCESS",
        },
        {
            nodeRecordId: 2,
            decisionId: 9001,
            nodeSeq: 2,
            nodeId: "anti_fraud",
            nodeStatus: "SUCCESS",
            degradeCode: "OPTIONAL_BUREAU_TIMEOUT",
        },
        {
            nodeRecordId: 3,
            decisionId: 9001,
            nodeSeq: 3,
            nodeId: "application_score",
            nodeStatus: "SUCCESS",
        },
    ],
    features: [
        {
            featureId: 1,
            decisionId: 9001,
            variableCode: "apply_count_30d",
            valueNumber: 0,
            qualityStatus: "NORMAL",
            sensitiveLevel: "LOW",
        },
        {
            featureId: 2,
            decisionId: 9001,
            variableCode: "curp",
            valueString: "CURP-RAW-001",
            sensitiveLevel: "SENSITIVE",
        },
    ],
    ruleHits: [
        {
            ruleHitId: 1,
            decisionId: 9001,
            ruleCode: "MULTI_APPLY",
            hitFlag: "Y",
            hitResult: "MANUAL",
            reasonCode: "R_MULTI_APPLY",
        },
    ],
    models: [
        {
            decisionModelId: 1,
            decisionId: 9001,
            modelCode: "anti_fraud",
            modelVersion: "v2",
            score: 710,
            artifactHash: "hash-af-v2",
        },
        {
            decisionModelId: 2,
            decisionId: 9001,
            modelCode: "application_score",
            modelVersion: "v5",
            score: 636.5,
            artifactHash: "hash-as-v5",
        },
    ],
    reviewActions: [],
    degrades: [
        {
            code: "OPTIONAL_BUREAU_TIMEOUT",
            source: "bureau",
            reason: "timeout",
            impactScope: "bureau_score",
            nodeId: "anti_fraud",
            occurredAt: "2026-12-15 10:00:01",
        },
        {
            code: "REDIS_FALLBACK",
            source: "redis",
            reason: "retry",
            impactScope: "apply_count_30d",
            nodeId: "list_check",
            occurredAt: "2026-12-15 10:00:02",
        },
    ],
    versions: {
        strategyVersion: "v3",
        releaseId: 31,
        variableSetVersion: "v5",
        offlineDataVersion: "offline-20261214",
        engineVersion: "engine-1.2",
        models: [
            { modelCode: "anti_fraud", modelVersion: "v2", artifactHash: "hash-af-v2", callSeq: 1 },
            {
                modelCode: "application_score",
                modelVersion: "v5",
                artifactHash: "hash-as-v5",
                callSeq: 2,
            },
        ],
    },
    timeline: [
        {
            eventType: "REQUEST_ACCEPTED",
            occurredAt: "2026-12-15 10:00:00",
            referenceId: "REQ-20261215-001",
        },
        {
            eventType: "MODEL_COMPLETED",
            occurredAt: "2026-12-15 10:00:03",
            referenceId: "anti_fraud",
            version: "v2",
        },
        {
            eventType: "MODEL_COMPLETED",
            occurredAt: "2026-12-15 10:00:04",
            referenceId: "application_score",
            version: "v5",
        },
        { eventType: "DECISION_ROUTED", occurredAt: "2026-12-15 10:00:05", summary: "MANUAL" },
    ],
    archived: false,
};

export const mockReplayReport: DecisionReplayReportVO = {
    decisionId: 9001,
    status: "DIFFERENCE",
    consistent: false,
    originalMachineResult: "MANUAL",
    replayedResult: "REJECT",
    originalRiskScore: 636.5,
    replayedRiskScore: 650,
    strategyVersion: "v3",
    replayedNodeIds: ["list_check", "anti_fraud", "application_score"],
    models: [
        {
            modelCode: "anti_fraud",
            modelVersion: "v2",
            originalScore: 710,
            replayedScore: 710,
            consistent: true,
            differences: [],
        },
        {
            modelCode: "application_score",
            modelVersion: "v5",
            originalScore: 636.5,
            replayedScore: 650,
            consistent: false,
            differences: ["score changed"],
        },
    ],
    differences: ["risk result: MANUAL -> REJECT"],
};

export const mockStrategyVersion: RiskStrategyVersionVO = {
    strategyVersionId: 301,
    strategyId: 30,
    versionNo: "v4",
    versionStatus: "DRAFT",
    definitionJson: JSON.stringify({
        nodes: [
            { nodeCode: "list_check", upstreamCodes: [] },
            { nodeCode: "application_score", upstreamCodes: ["list_check"] },
        ],
    }),
    engineVersion: "engine-1.2",
    staticCheckStatus: "PENDING",
    regressionStatus: "PENDING",
};

export const mockRelease: RiskStrategyReleaseVO = {
    releaseId: 41,
    releaseNo: "REL-41",
    strategyId: 30,
    strategyVersionId: 301,
    sceneCode: "CREDIT_APPLY",
    releaseMode: "GRAY",
    channel: "APP",
    customerGroup: "STANDARD",
    trafficRate: 5,
    approvalStatus: "APPROVED",
    releaseStatus: "ACTIVE",
};

export const mockVariableVersion: RiskVariableVersionForm = {
    variableId: 60,
    sourceType: "DERIVED",
    sourceCode: "apply_events",
    dataType: "INTEGER",
    calcLogic: '{"aggregation":"COUNT"}',
    windowType: "ROLLING",
    windowValue: 30,
    windowUnit: "DAY",
    engineVersion: "engine-1.2",
    nullRateThreshold: 0.05,
    consistencyTolerance: 0,
};

export const mockModelVersion: RiskModelVersionVO = {
    modelVersionId: 71,
    modelId: 70,
    versionNo: "v6",
    algorithmType: "SCORECARD",
    variableSetId: 60,
    variableSetVersion: "v5",
    yDefId: 3,
    artifactType: "JSON",
    artifactUri: "oss://risk/model-v6.json",
    artifactHash: "hash-model-v6",
    engineVersion: "engine-1.2",
    configJson: '{"scorecard":"v6"}',
    developerId: 1001,
    versionStatus: "APPROVED",
    approvalStatus: "APPROVED",
    approvedBy: 2002,
};

export const mockModelValidation = {
    validationId: 1,
    validationNo: "VAL-71-001",
    modelVersionId: 71,
    validationType: "INDEPENDENT",
    validatorId: 2002,
    independentFlag: "Y",
    sampleScope: '{"range":"2026-01/2026-06"}',
    ootFlag: "Y",
    ootStatus: "PASSED",
    discriminationMetric: 0.78,
    discriminationStatus: "PASSED",
    stabilityMetric: 0.08,
    stabilityStatus: "PASSED",
    calibrationStatus: "PASSED",
    explainabilityStatus: "PASSED",
    fairnessStatus: "PASSED",
    validationStatus: "PASSED",
    conclusion: "满足部署门禁",
};

export const mockReviewTask: RiskReviewTaskVO = {
    reviewTaskId: 81,
    taskNo: "REV-81",
    decisionId: 9001,
    taskStatus: "PENDING_SECOND_REVIEW",
    assigneeId: 1001,
    assigneeName: "reviewer-a",
    firstReviewerId: 1001,
    machineResult: "REJECT",
    overrideFlag: "Y",
    hardLimitFlag: "N",
};

export const mockAlert: RiskAlertVO = {
    alertId: 91,
    alertNo: "ALT-91",
    customerId: 501,
    loanContractId: 601,
    alertLevel: "HIGH",
    alertStatus: "PROCESSING",
    strategyVersion: "postloan-v2",
    evidenceData: '{"reason":"逾期超过 7 天"}',
};

export const mockRiskAction = {
    actionId: 1,
    alertId: 91,
    actionRequestId: "ACT-91-01",
    actionType: "FREEZE",
    actionStatus: "MANUAL_REQUIRED",
    creditStatus: "REJECTED",
    creditRejectReason: "当前额度状态不允许重复冻结",
    lastError: "CREDIT_STATE_CONFLICT",
    attemptNo: 1,
    reconcileStatus: "CONFIRMED",
};

export const mockListEntries: RiskListEntryVO[] = [
    {
        entryId: 1,
        listType: "BLACK",
        subjectType: "CURP",
        subjectValue: "CURP-RAW-001",
        sourceCode: "COMPLIANCE",
        reasonCode: "SANCTION",
        listVersion: "20261215",
        effectiveTime: "2026-12-15 00:00:00",
        entryStatus: "ACTIVE",
    },
];
