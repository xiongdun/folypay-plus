import type { PageResult } from "@/api/types";
import type {
    RiskActionForm,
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
    return request({ url: `/risk/alert/${alertId}/status`, method: "put", data });
};

export const createRiskAction = (
    alertId: RiskId,
    data: RiskActionForm,
): AxiosPromise<RiskActionVO> => {
    return request({ url: `/risk/alert/${alertId}/action`, method: "post", data });
};

export const listAlertActions = (alertId: RiskId): AxiosPromise<RiskActionVO[]> => {
    return request({ url: `/risk/alert/${alertId}/actions`, method: "get" });
};

export const retryRiskAction = (actionRequestId: string): AxiosPromise<RiskActionVO> => {
    return request({
        url: `/risk/alert/action/${encodeURIComponent(actionRequestId)}/retry`,
        method: "post",
    });
};

export const reconcileRiskAction = (actionRequestId: string): AxiosPromise<RiskActionVO> => {
    return request({
        url: `/risk/alert/action/${encodeURIComponent(actionRequestId)}/reconcile`,
        method: "post",
    });
};
