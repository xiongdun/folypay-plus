import type { PageResult } from "@/api/types";
import type {
    RiskId,
    ModelChallengerEvaluationVO,
    ModelExplanationVO,
    ModelFairnessEvidenceVO,
    RiskModelApprovalForm,
    RiskModelChallengerForm,
    RiskModelForm,
    RiskModelMonitorSnapshotVO,
    RiskModelMonitoringAutoWindow,
    RiskModelMonitoringReportVO,
    RiskModelMonitorWindow,
    RiskModelRejectForm,
    RiskModelQuery,
    RiskModelRetireForm,
    RiskModelVO,
    RiskModelValidationForm,
    RiskModelValidationVO,
    RiskModelVersionForm,
    RiskModelVersionQuery,
    RiskModelVersionVO,
} from "@/api/risk/model/types";
import type { AxiosPromise } from "@/utils/api-types";
import request from "@/utils/request";

/** 网关在 StripPrefix=1 后将 /risk/model/** 转发至服务内 /model/**。 */
export const listModel = (query: RiskModelQuery): AxiosPromise<PageResult<RiskModelVO>> => {
    return request({ url: "/risk/model/list", method: "get", params: query });
};

export const getModel = (modelId: RiskId): AxiosPromise<RiskModelVO> => {
    return request({ url: `/risk/model/${modelId}`, method: "get" });
};

export const addModel = (data: RiskModelForm): AxiosPromise<RiskModelVO> => {
    return request({ url: "/risk/model", method: "post", data });
};

export const updateModel = (data: RiskModelForm): AxiosPromise<void> => {
    return request({ url: "/risk/model", method: "put", data });
};

export const listModelVersion = (
    query: RiskModelVersionQuery,
): AxiosPromise<PageResult<RiskModelVersionVO>> => {
    return request({ url: "/risk/model/version/list", method: "get", params: query });
};

export const getModelVersionHistory = (modelId: RiskId): AxiosPromise<RiskModelVersionVO[]> => {
    return request({ url: `/risk/model/version/history/${modelId}`, method: "get" });
};

export const addModelVersion = (data: RiskModelVersionForm): AxiosPromise<RiskModelVersionVO> => {
    return request({ url: "/risk/model/version", method: "post", data });
};

export const updateModelVersion = (data: RiskModelVersionForm): AxiosPromise<void> => {
    return request({ url: "/risk/model/version", method: "put", data });
};

export const getModelValidationHistory = (
    modelVersionId: RiskId,
): AxiosPromise<RiskModelValidationVO[]> => {
    return request({ url: `/risk/model/validation/history/${modelVersionId}`, method: "get" });
};

export const addModelValidation = (
    data: RiskModelValidationForm,
): AxiosPromise<RiskModelValidationVO> => {
    return request({ url: "/risk/model/validation", method: "post", data });
};

export const updateModelValidation = (data: RiskModelValidationForm): AxiosPromise<void> => {
    return request({ url: "/risk/model/validation", method: "put", data });
};

export const approveModelVersion = (
    modelVersionId: RiskId,
    data: RiskModelApprovalForm,
): AxiosPromise<RiskModelVersionVO> => {
    return request({ url: `/risk/model/version/${modelVersionId}/approve`, method: "put", data });
};

export const deployModelVersion = (modelVersionId: RiskId): AxiosPromise<RiskModelVersionVO> => {
    return request({ url: `/risk/model/version/${modelVersionId}/deploy`, method: "put" });
};

export const retireModelVersion = (
    modelVersionId: RiskId,
    data: RiskModelRetireForm,
): AxiosPromise<RiskModelVersionVO> => {
    return request({ url: `/risk/model/version/${modelVersionId}/retire`, method: "put", data });
};


export const rejectModelVersion = (
    modelVersionId: RiskId,
    data: RiskModelRejectForm,
): AxiosPromise<RiskModelVersionVO> => {
    return request({ url: `/risk/model/version/${modelVersionId}/reject`, method: "put", data });
};

export const standbyModelVersion = (
    modelVersionId: RiskId,
    data: RiskModelRetireForm,
): AxiosPromise<RiskModelVersionVO> => {
    return request({ url: `/risk/model/version/${modelVersionId}/standby`, method: "put", data });
};

export const monitorModelVersion = (
    modelVersionId: RiskId,
    data: RiskModelMonitorWindow,
): AxiosPromise<RiskModelMonitoringReportVO> => {
    return request({
        url: `/risk/model/version/${modelVersionId}/monitor`,
        method: "post",
        data,
    });
};

export const autoMonitorModelVersion = (
    modelVersionId: RiskId,
    data: RiskModelMonitoringAutoWindow,
): AxiosPromise<{ report: RiskModelMonitoringReportVO; snapshot: RiskModelMonitorSnapshotVO }> => {
    return request({
        url: `/risk/model/version/${modelVersionId}/monitor/auto`,
        method: "post",
        data,
    });
};

export const listModelMonitorReports = (
    modelVersionId: RiskId,
    params?: { from?: string; to?: string; windowType?: string },
): AxiosPromise<RiskModelMonitorSnapshotVO[]> => {
    return request({
        url: `/risk/model/version/${modelVersionId}/monitor/reports`,
        method: "get",
        params,
    });
};

export const createModelChallenger = (
    data: RiskModelChallengerForm,
): AxiosPromise<{ experimentId: RiskId; experimentCode: string; experimentName: string; experimentStatus?: string }> => {
    return request({ url: "/risk/model/challenger", method: "post", data });
};

export const listModelChallengers = (params?: {
    sceneCode?: string;
    experimentStatus?: string;
}): AxiosPromise<Array<Record<string, unknown>>> => {
    return request({ url: "/risk/model/challenger/list", method: "get", params });
};

export const getModelChallenger = (
    experimentId: RiskId,
): AxiosPromise<Record<string, unknown>> => {
    return request({ url: `/risk/model/challenger/${experimentId}`, method: "get" });
};

export const startModelChallenger = (
    experimentId: RiskId,
): AxiosPromise<Record<string, unknown>> => {
    return request({ url: `/risk/model/challenger/${experimentId}/start`, method: "post" });
};

export const evaluateModelChallenger = (
    experimentId: RiskId,
): AxiosPromise<ModelChallengerEvaluationVO> => {
    return request({
        url: `/risk/model/challenger/${experimentId}/evaluation`,
        method: "post",
    });
};

export const requestModelChallengerPromotion = (
    experimentId: RiskId,
): AxiosPromise<Record<string, unknown>> => {
    return request({
        url: `/risk/model/challenger/${experimentId}/promotion-request`,
        method: "post",
    });
};

export const approveModelChallengerPromotion = (
    experimentId: RiskId,
    data: { approver: string; opinion?: string },
): AxiosPromise<Record<string, unknown>> => {
    return request({
        url: `/risk/model/challenger/${experimentId}/promotion-approve`,
        method: "put",
        data,
    });
};

export const exitModelChallenger = (
    experimentId: RiskId,
    data: { operator: string; reason: string },
): AxiosPromise<Record<string, unknown>> => {
    return request({
        url: `/risk/model/challenger/${experimentId}/exit`,
        method: "post",
        data,
    });
};

export const getModelExplanation = (decisionId: RiskId): AxiosPromise<ModelExplanationVO> => {
    return request({ url: `/risk/model/explain/${decisionId}`, method: "get" });
};

export const listModelFairness = (
    modelVersionId: RiskId,
): AxiosPromise<ModelFairnessEvidenceVO[]> => {
    return request({ url: `/risk/model/explain/fairness/${modelVersionId}`, method: "get" });
};

export const saveModelFairness = (
    data: ModelFairnessEvidenceVO,
): AxiosPromise<ModelFairnessEvidenceVO> => {
    return request({ url: "/risk/model/explain/fairness", method: "post", data });
};
