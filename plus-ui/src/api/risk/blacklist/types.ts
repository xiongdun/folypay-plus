import type { RiskId } from "@/api/risk/alert/types";

export interface RiskListInstitutionDimVO extends BaseEntity {
    institutionId?: RiskId;
    institutionCode: string;
    institutionName?: string;
    institutionLevel?: string;
    institutionType?: string;
    countryCode?: string;
    credibilityScore?: number;
    dimStatus?: string;
    effectiveTime?: string;
    expireTime?: string;
    versionNo?: number;
    remark?: string;
}

export interface RiskListProductDimVO extends BaseEntity {
    productDimId?: RiskId;
    productCode: string;
    productName?: string;
    institutionId?: RiskId;
    productType?: string;
    termMin?: number;
    termMax?: number;
    installmentCount?: number;
    countryCode?: string;
    dimStatus?: string;
    effectiveTime?: string;
    expireTime?: string;
    versionNo?: number;
    remark?: string;
}

export interface ListMonitorQuery {
    subjectKey: string;
    queryTime?: string;
    listConsulted: boolean;
    hit: boolean;
    channel?: string;
    institutionCode?: string;
    productCode?: string;
    hitType?: string;
    hitOverdue?: boolean;
}

export interface ListEffectSample {
    subjectKey: string;
    month?: string;
    hit: boolean;
    mature: boolean;
    goodBadFlag?: string;
    pointInTimeValid: boolean;
    observationTime?: string;
    expectedLoss?: number;
    revenue?: number;
    queryCost?: number;
}

export interface ListMonitorBaseline {
    channelHitRateBaseline?: Record<string, number>;
    channelOverdueRateBaseline?: Record<string, number>;
    institutionShareBaseline?: Record<string, number>;
    falsePositiveBaseline?: number;
    psiThreshold?: number;
    hitRateSpikeThreshold?: number;
    overdueRateSpikeThreshold?: number;
    institutionDriftThreshold?: number;
    falsePositiveFluctuationThreshold?: number;
}

export interface ListMonitorEvaluateForm {
    queries: ListMonitorQuery[];
    samples?: ListEffectSample[];
    baseline?: ListMonitorBaseline;
    asOf?: string;
}

export interface ListMonitorSnapshotVO {
    asOf?: string;
    totalQueries: number;
    consultedQueries: number;
    coverageRate: number;
    hitQueries: number;
    hitRate: number;
    hitOverdueRate: number;
    falsePositiveRate: number;
    falsePositiveFluctuation: number;
    psi: number;
    monthlyLift: Array<Record<string, unknown>>;
    channelDistribution: Record<string, number>;
    institutionDistribution: Record<string, number>;
    productDistribution: Record<string, number>;
    hitTypeDistribution: Record<string, number>;
    institutionContribution: Record<string, number>;
    institutionContributionDrift: Record<string, number>;
    channelMetrics: Record<string, unknown>;
    alerts: Array<Record<string, unknown>>;
    effectMetrics?: Record<string, unknown>;
}

export interface ListHitExplanation {
    [key: string]: unknown;
}

export interface RiskListExplanationVO {
    subjectType: string;
    subjectHash: string;
    decisionTime?: string;
    productType?: string;
    featureId?: RiskId;
    scoringVersion?: string;
    scoringWeights?: Record<string, unknown>;
    listLevel?: string;
    rawScore?: number;
    tier1HitCount?: number;
    tier2HitCount?: number;
    tier3HitCount?: number;
    recentHitDays?: number;
    maxSeverity?: string;
    actions: string[];
    primaryAction?: string;
    rejectCandidate?: boolean;
    allowHardReject?: boolean;
    reason?: string;
    evidenceVersion?: string;
    hits: ListHitExplanation[];
}

export interface ListLifecycleForm {
    approver?: string;
    approved?: boolean;
    comment?: string;
    evidence?: string;
    applicant?: string;
    reviewer?: string;
    reason?: string;
}
