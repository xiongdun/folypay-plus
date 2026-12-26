import type { PageResult } from "@/api/types";
import type {
    RiskId,
    RiskStrategyApprovalForm,
    RiskStrategyForm,
    RiskStrategyNodeVO,
    RiskStrategyQuery,
    RiskStrategyRegressionForm,
    RiskStrategyReleaseForm,
    RiskStrategyReleaseQuery,
    RiskStrategyReleaseVO,
    RiskStrategyRollbackForm,
    RiskStrategyVO,
    RiskStrategyVersionForm,
    RiskStrategyVersionQuery,
    RiskStrategyVersionVO,
    RiskExperimentForm,
    RiskExperimentQuery,
    RiskExperimentVO,
    ExperimentEvaluationForm,
    StrategyGuardrailMetrics,
    StrategyGuardrailResult,
    StrategyRegressionReport,
} from "@/api/risk/strategy/types";
import type { AxiosPromise } from "@/utils/api-types";
import request from "@/utils/request";

export const listStrategy = (
    query: RiskStrategyQuery,
): AxiosPromise<PageResult<RiskStrategyVO>> => {
    return request({ url: "/risk/strategy/list", method: "get", params: query });
};

export const getStrategy = (strategyId: RiskId): AxiosPromise<RiskStrategyVO> => {
    return request({ url: `/risk/strategy/${strategyId}`, method: "get" });
};

export const addStrategy = (data: RiskStrategyForm): AxiosPromise<void> => {
    return request({ url: "/risk/strategy", method: "post", data });
};

export const updateStrategy = (data: RiskStrategyForm): AxiosPromise<void> => {
    return request({ url: "/risk/strategy", method: "put", data });
};

export const deleteStrategy = (strategyIds: RiskId | RiskId[]): AxiosPromise<void> => {
    return request({ url: `/risk/strategy/${strategyIds}`, method: "delete" });
};

export const listStrategyVersion = (
    query: RiskStrategyVersionQuery,
): AxiosPromise<PageResult<RiskStrategyVersionVO>> => {
    return request({ url: "/risk/strategy/version/list", method: "get", params: query });
};

export const getStrategyVersionHistory = (
    strategyId: RiskId,
): AxiosPromise<RiskStrategyVersionVO[]> => {
    return request({ url: `/risk/strategy/version/history/${strategyId}`, method: "get" });
};

export const getStrategyVersion = (
    strategyVersionId: RiskId,
): AxiosPromise<RiskStrategyVersionVO> => {
    return request({ url: `/risk/strategy/version/${strategyVersionId}`, method: "get" });
};

export const getStrategyVersionNodes = (
    strategyVersionId: RiskId,
): AxiosPromise<RiskStrategyNodeVO[]> => {
    return request({ url: `/risk/strategy/version/${strategyVersionId}/nodes`, method: "get" });
};

export const addStrategyVersion = (
    data: RiskStrategyVersionForm,
): AxiosPromise<RiskStrategyVersionVO> => {
    return request({ url: "/risk/strategy/version", method: "post", data });
};

export const updateStrategyVersion = (data: RiskStrategyVersionForm): AxiosPromise<void> => {
    return request({ url: "/risk/strategy/version", method: "put", data });
};

export const copyStrategyVersion = (
    sourceVersionId: RiskId,
    changeSummary?: string,
): AxiosPromise<RiskStrategyVersionVO> => {
    return request({
        url: `/risk/strategy/version/${sourceVersionId}/copy`,
        method: "post",
        params: { changeSummary },
    });
};

export const validateStrategyVersion = (
    strategyVersionId: RiskId,
): AxiosPromise<RiskStrategyVersionVO> => {
    return request({ url: `/risk/strategy/version/${strategyVersionId}/validate`, method: "post" });
};

export const regressStrategyVersion = (
    strategyVersionId: RiskId,
    data: RiskStrategyRegressionForm,
): AxiosPromise<StrategyRegressionReport> => {
    return request({
        url: `/risk/strategy/version/${strategyVersionId}/regression`,
        method: "post",
        data,
    });
};

export const approveStrategyVersion = (
    strategyVersionId: RiskId,
    data: RiskStrategyApprovalForm,
): AxiosPromise<RiskStrategyVersionVO> => {
    return request({
        url: `/risk/strategy/version/${strategyVersionId}/approve`,
        method: "put",
        data,
    });
};

export const listStrategyRelease = (
    query: RiskStrategyReleaseQuery,
): AxiosPromise<PageResult<RiskStrategyReleaseVO>> => {
    return request({ url: "/risk/strategy/release/list", method: "get", params: query });
};

export const getStrategyReleaseHistory = (
    strategyId: RiskId,
): AxiosPromise<RiskStrategyReleaseVO[]> => {
    return request({ url: `/risk/strategy/release/history/${strategyId}`, method: "get" });
};

export const getStrategyRelease = (releaseId: RiskId): AxiosPromise<RiskStrategyReleaseVO> => {
    return request({ url: `/risk/strategy/release/${releaseId}`, method: "get" });
};

export const addStrategyRelease = (
    data: RiskStrategyReleaseForm,
): AxiosPromise<RiskStrategyReleaseVO> => {
    return request({ url: "/risk/strategy/release", method: "post", data });
};

export const approveStrategyRelease = (
    releaseId: RiskId,
    data: RiskStrategyApprovalForm,
): AxiosPromise<RiskStrategyReleaseVO> => {
    return request({ url: `/risk/strategy/release/${releaseId}/approve`, method: "put", data });
};

export const activateStrategyRelease = (releaseId: RiskId): AxiosPromise<RiskStrategyReleaseVO> => {
    return request({ url: `/risk/strategy/release/${releaseId}/activate`, method: "post" });
};

export const pauseStrategyRelease = (releaseId: RiskId): AxiosPromise<RiskStrategyReleaseVO> => {
    return request({ url: `/risk/strategy/release/${releaseId}/pause`, method: "post" });
};

export const stopStrategyRelease = (releaseId: RiskId): AxiosPromise<RiskStrategyReleaseVO> => {
    return request({ url: `/risk/strategy/release/${releaseId}/stop`, method: "post" });
};

export const rollbackStrategyRelease = (
    currentReleaseId: RiskId,
    data: RiskStrategyRollbackForm,
): AxiosPromise<RiskStrategyReleaseVO> => {
    return request({
        url: `/risk/strategy/release/${currentReleaseId}/rollback`,
        method: "post",
        data,
    });
};

export const evaluateStrategyGuardrail = (
    releaseId: RiskId,
    data: StrategyGuardrailMetrics,
): AxiosPromise<StrategyGuardrailResult> => {
    return request({ url: `/risk/strategy/release/${releaseId}/guardrail`, method: "post", data });
};


export const listStrategyExperiment = (
    query: RiskExperimentQuery,
): AxiosPromise<PageResult<RiskExperimentVO>> => {
    return request({ url: "/risk/strategy/experiment/list", method: "get", params: query });
};

export const getStrategyExperiment = (
    experimentId: RiskId,
): AxiosPromise<RiskExperimentVO> => {
    return request({ url: `/risk/strategy/experiment/${experimentId}`, method: "get" });
};

export const addStrategyExperiment = (
    data: RiskExperimentForm,
): AxiosPromise<RiskExperimentVO> => {
    return request({ url: "/risk/strategy/experiment", method: "post", data });
};

export const updateStrategyExperiment = (
    data: RiskExperimentForm,
): AxiosPromise<RiskExperimentVO> => {
    return request({ url: "/risk/strategy/experiment", method: "put", data });
};

export const startStrategyExperiment = (
    experimentId: RiskId,
): AxiosPromise<RiskExperimentVO> => {
    return request({ url: `/risk/strategy/experiment/${experimentId}/start`, method: "post" });
};

export const pauseStrategyExperiment = (
    experimentId: RiskId,
): AxiosPromise<RiskExperimentVO> => {
    return request({ url: `/risk/strategy/experiment/${experimentId}/pause`, method: "post" });
};

export const terminateStrategyExperiment = (
    experimentId: RiskId,
    data: { operator: string; reason: string },
): AxiosPromise<RiskExperimentVO> => {
    return request({
        url: `/risk/strategy/experiment/${experimentId}/terminate`,
        method: "post",
        data,
    });
};

export const recordStrategyExperimentEvaluation = (
    experimentId: RiskId,
    data: ExperimentEvaluationForm,
): AxiosPromise<Record<string, unknown>> => {
    return request({
        url: `/risk/strategy/experiment/${experimentId}/evaluation`,
        method: "post",
        data,
    });
};

export const requestStrategyExperimentPromotion = (
    experimentId: RiskId,
): AxiosPromise<RiskExperimentVO> => {
    return request({
        url: `/risk/strategy/experiment/${experimentId}/promotion-request`,
        method: "post",
    });
};

export const approveStrategyExperimentPromotion = (
    experimentId: RiskId,
    data: RiskStrategyApprovalForm,
): AxiosPromise<RiskExperimentVO> => {
    return request({
        url: `/risk/strategy/experiment/${experimentId}/promotion-approve`,
        method: "put",
        data,
    });
};

export const rejectStrategyExperimentPromotion = (
    experimentId: RiskId,
    data: RiskStrategyApprovalForm,
): AxiosPromise<RiskExperimentVO> => {
    return request({
        url: `/risk/strategy/experiment/${experimentId}/promotion-reject`,
        method: "put",
        data,
    });
};
