import type { RiskId } from "@/api/risk/alert/types";

export interface FraudConfirmationForm {
    decisionId: RiskId;
    confirmationSource: string;
    reasonCode: string;
    reason: string;
    listCategory?: string;
    expireTime?: string;
    relatedSubjects?: Record<string, string[]>;
}

export interface FraudFeedbackResultVO {
    decisionId: RiskId;
    confirmationSource?: string;
    reasonCode?: string;
    listEntries: Array<Record<string, unknown>>;
    featureFactCount: number;
    relationEdgeCount: number;
    sampleId?: RiskId;
    sampleLabelId?: RiskId;
    sampleLabelType?: string;
    rejectFlag?: string;
    rejectInferenceMethod?: string;
    duplicate: boolean;
}

export interface RiskInsiderAlertQuery extends PageQuery {
    alertNo?: string;
    alertType?: string;
    subjectType?: string;
    alertLevel?: string;
    alertStatus?: string;
    reviewStatus?: string;
    assigneeId?: RiskId;
    beginTime?: string;
    endTime?: string;
}

export interface RiskInsiderAlertVO extends BaseEntity {
    alertId: RiskId;
    alertNo?: string;
    alertType?: string;
    subjectType?: string;
    subjectKey?: string;
    subjectRefHash?: string;
    storeRefHash?: string;
    employeeRefHash?: string;
    alertLevel?: string;
    alertStatus?: string;
    reviewStatus?: string;
    assigneeId?: RiskId;
    assigneeName?: string;
    windowStartTime?: string;
    windowEndTime?: string;
    handledCount?: number;
    passCount?: number;
    badDebtCount?: number;
    passRate?: number;
    badDebtRate?: number;
    peerPassRate?: number;
    peerBadDebtRate?: number;
    passRateDeviation?: number;
    badDebtRateDeviation?: number;
    offHoursCount7d?: number;
    customerConcentrationRatio?: number;
    keyFieldEditCount?: number;
    firstDetectedTime?: string;
    lastDetectedTime?: string;
    claimTime?: string;
    reviewTime?: string;
    closedTime?: string;
    reviewResult?: string;
    reviewOpinion?: string;
}

export interface RiskInsiderAlertDetailVO {
    alert: RiskInsiderAlertVO;
    comparisonMetrics?: Record<string, unknown>;
    samples?: Array<Record<string, unknown>>;
    sensitiveMasked?: boolean;
}

export interface RiskInsiderMetricVO {
    subjectType?: string;
    subjectKey?: string;
    handledCount?: number;
    passCount?: number;
    badDebtCount?: number;
    passRate?: number;
    badDebtRate?: number;
    peerPassRate?: number;
    peerBadDebtRate?: number;
    passRateDeviation?: number;
    badDebtRateDeviation?: number;
    offHoursCount7d?: number;
    customerConcentrationRatio?: number;
    keyFieldEditCount?: number;
    sampleCount?: number;
}

export interface RiskInsiderReviewForm {
    approved: boolean;
    conclusion: string;
    opinion?: string;
}
