import type { PageResult } from "@/api/types";
import type {
    RiskActionForm,
    RiskAlertClosureForm,
    RiskActionVO,
    RiskAlertQuery,
    RiskAlertStatusForm,
    RiskAlertVO,
    RiskId,
} from "@/api/risk/alert/types";
import type { AxiosPromise } from "@/utils/api-types";
import request from "@/utils/request";

export const listAlert = (query: RiskAlertQuery): AxiosPromise<PageResult<RiskAlertVO>> => {
    return request({ url: "/risk/alert/list", method: "get", params: query });
};

export const getAlert = (alertId: RiskId): AxiosPromise<RiskAlertVO> => {
    return request({ url: `/risk/alert/${alertId}`, method: "get" });
};

export const updateAlertStatus = (
    alertId: RiskId,
    data: RiskAlertStatusForm,
): AxiosPromise<RiskAlertVO> => {
    return request({
        url: `/risk/alert/${alertId}/status`,
        method: "put",
        data,
        headers: { isEncrypt: "true", repeatSubmit: false },
    });
};

export const createRiskAction = (
    alertId: RiskId,
    data: RiskActionForm,
): AxiosPromise<RiskActionVO> => {
    return request({
        url: `/risk/alert/${alertId}/action`,
        method: "post",
        data,
        headers: { isEncrypt: "true", repeatSubmit: false },
    });
};

export const listAlertActions = (alertId: RiskId): AxiosPromise<RiskActionVO[]> => {
    return request({ url: `/risk/alert/${alertId}/actions`, method: "get" });
};

export const retryRiskAction = (actionRequestId: string): AxiosPromise<RiskActionVO> => {
    return request({
        url: `/risk/alert/action/${encodeURIComponent(actionRequestId)}/retry`,
        method: "post",
        headers: { isEncrypt: "true", repeatSubmit: false },
    });
};

export const reconcileRiskAction = (actionRequestId: string): AxiosPromise<RiskActionVO> => {
    return request({
        url: `/risk/alert/action/${encodeURIComponent(actionRequestId)}/reconcile`,
        method: "post",
        headers: { isEncrypt: "true", repeatSubmit: false },
    });
};


export const getAlertClosure = (alertId: RiskId): AxiosPromise<RiskAlertVO> => {
    return request({ url: `/risk/alert/${alertId}/closure`, method: "get" });
};

export const confirmAlert = (
    alertId: RiskId,
    data: RiskAlertClosureForm,
): AxiosPromise<RiskAlertVO> => {
    return request({
        url: `/risk/alert/${alertId}/closure/confirm`,
        method: "post",
        data,
        headers: { isEncrypt: "true", repeatSubmit: false },
    });
};

export const locateAlert = (
    alertId: RiskId,
    data: RiskAlertClosureForm,
): AxiosPromise<RiskAlertVO> => {
    return request({
        url: `/risk/alert/${alertId}/closure/locate`,
        method: "post",
        data,
        headers: { isEncrypt: "true", repeatSubmit: false },
    });
};

export const handleAlert = (
    alertId: RiskId,
    data: RiskAlertClosureForm,
): AxiosPromise<RiskAlertVO> => {
    return request({
        url: `/risk/alert/${alertId}/closure/handle`,
        method: "post",
        data,
        headers: { isEncrypt: "true", repeatSubmit: false },
    });
};

export const recoverAlert = (
    alertId: RiskId,
    data: RiskAlertClosureForm,
): AxiosPromise<RiskAlertVO> => {
    return request({
        url: `/risk/alert/${alertId}/closure/recover`,
        method: "post",
        data,
        headers: { isEncrypt: "true", repeatSubmit: false },
    });
};

export const reviewAlert = (
    alertId: RiskId,
    data: RiskAlertClosureForm,
): AxiosPromise<RiskAlertVO> => {
    return request({
        url: `/risk/alert/${alertId}/closure/review`,
        method: "post",
        data,
        headers: { isEncrypt: "true", repeatSubmit: false },
    });
};
