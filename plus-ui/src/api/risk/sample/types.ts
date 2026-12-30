import type { RiskId } from "@/api/risk/alert/types";

export interface RiskSampleQuery extends PageQuery {
    sampleNo?: string;
    decisionId?: RiskId;
    customerId?: RiskId;
    sampleType?: string;
    sampleStatus?: string;
    pointInTimeStatus?: string;
    rejectFlag?: string;
    yCode?: string;
}

export interface RiskSampleLabelVO extends BaseEntity {
    labelId: RiskId;
    sampleId: RiskId;
    yDefId?: RiskId;
    yCode?: string;
    yVersion?: string;
    labelVersion?: number;
    labelType?: string;
    labelValue?: string;
    numericValue?: number;
    labelStatus?: string;
    observationTime?: string;
    performanceStartTime?: string;
    performanceEndTime?: string;
    matureTime?: string;
    maturityCheckTime?: string;
    invalidateReason?: string;
    sourceEventId?: string;
    rejectInferenceFlag?: string;
    remark?: string;
}

export interface RiskSampleVO extends BaseEntity {
    sampleId: RiskId;
    sampleNo?: string;
    decisionId?: RiskId;
    sourceEventId?: string;
    actionId?: RiskId;
    customerId?: RiskId;
    bizType?: string;
    bizId?: RiskId;
    creditContractId?: RiskId;
    loanContractId?: RiskId;
    sampleType?: string;
    observationTime?: string;
    observationStartTime?: string;
    observationEndTime?: string;
    performanceStartTime?: string;
    performanceEndTime?: string;
    variableSetId?: RiskId;
    variableSetVersion?: string;
    offlineDataVersion?: string;
    snapshotUri?: string;
    snapshotHash?: string;
    pointInTimeStatus?: string;
    sampleStatus?: string;
    rejectFlag?: string;
    rejectInferenceMethod?: string;
    sampleWeight?: number;
    channel?: string;
    customerGroup?: string;
    remark?: string;
    labels?: RiskSampleLabelVO[];
    createTime?: string;
    updateTime?: string;
}

export interface RiskSampleForm {
    sampleId?: RiskId;
    sampleNo: string;
    decisionId: RiskId;
    sourceEventId?: string;
    actionId?: RiskId;
    customerId?: RiskId;
    bizType?: string;
    bizId?: RiskId;
    sampleType: string;
    observationTime?: string;
    yDefId?: RiskId;
    variableSetId?: RiskId;
    variableSetVersion?: string;
    offlineDataVersion?: string;
    snapshotUri?: string;
    snapshotHash?: string;
    pointInTimeStatus?: string;
    sampleStatus?: string;
    rejectFlag?: string;
    rejectInferenceMethod?: string;
    sampleWeight?: number;
    channel?: string;
    customerGroup?: string;
    remark?: string;
}

/** 已登记模型样本仅允许维护后台备注，来源、观察点、快照与类型保持只读。 */
export interface RiskSampleRemarkForm {
    sampleId: RiskId;
    remark?: string;
}

export interface RejectReleaseForm {
    decisionId?: RiskId;
    sampleIds?: RiskId[];
    releaseRatio: number;
    operator?: string;
    reason?: string;
}

export interface RejectReleaseResultVO {
    releasedSampleIds?: RiskId[];
    releasedCount?: number;
    duplicate?: boolean;
    [key: string]: unknown;
}

export interface RejectInferenceForm {
    method: string;
    weightVersion: string;
    samplingRate?: number;
    inferredBadRate?: number;
    inverseMillsLambda?: number;
    sampleIds?: RiskId[];
}

export interface RejectInferenceReportVO {
    report?: Record<string, unknown>;
    [key: string]: unknown;
}

export interface RiskYDefQuery extends PageQuery {
    yCode?: string;
    yName?: string;
    yStatus?: string;
    versionNo?: string;
}

export interface RiskYDefVO extends BaseEntity {
    yDefId: RiskId;
    yCode: string;
    yName: string;
    versionNo: string;
    businessDefinition?: string;
    definitionJson?: string;
    observationDays?: number;
    performanceDays?: number;
    goodDefinition?: string;
    badDefinition?: string;
    indeterminateDefinition?: string;
    maturityRule?: string;
    yStatus?: string;
    remark?: string;
}

export type RiskYDefForm = Partial<RiskYDefVO> & {
    yCode: string;
    yName: string;
    versionNo: string;
    definitionJson: string;
};

export interface RiskSampleLabelQuery extends PageQuery {
    sampleId?: RiskId;
    yCode?: string;
    labelStatus?: string;
    labelType?: string;
}

export interface RiskSampleLabelForm {
    labelId?: RiskId;
    sampleId: RiskId;
    yDefId?: RiskId;
    yCode?: string;
    yVersion?: string;
    labelType: string;
    labelValue: string;
    numericValue?: number;
    sourceEventId?: string;
    performanceEndTime?: string;
    remark?: string;
}
