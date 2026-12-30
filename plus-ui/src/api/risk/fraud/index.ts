import type { PageResult } from "@/api/types";
import type { RiskId } from "@/api/risk/alert/types";
import type {
    FraudConfirmationForm,
    FraudFeedbackResultVO,
    RiskInsiderAlertDetailVO,
    RiskInsiderAlertQuery,
    RiskInsiderAlertVO,
    RiskInsiderMetricVO,
    RiskInsiderReviewForm,
} from "@/api/risk/fraud/types";
import type { AxiosPromise } from "@/utils/api-types";
import request from "@/utils/request";

export const confirmFraud = (
    data: FraudConfirmationForm,
): AxiosPromise<FraudFeedbackResultVO> => {
    return request({
        url: "/risk/fraud/feedback/confirm",
        method: "post",
        data,
        headers: { isEncrypt: "true", repeatSubmit: false },
    });
};

export const listInsiderAlerts = (
    query: RiskInsiderAlertQuery,
): AxiosPromise<PageResult<RiskInsiderAlertVO>> => {
    return request({ url: "/risk/insider/alert/list", method: "get", params: query });
};

export const getInsiderAlert = (
    alertId: RiskId,
): AxiosPromise<RiskInsiderAlertDetailVO> => {
    return request({ url: `/risk/insider/alert/${alertId}`, method: "get" });
};

export const claimInsiderAlert = (alertId: RiskId): AxiosPromise<RiskInsiderAlertVO> => {
    return request({ url: `/risk/insider/alert/${alertId}/claim`, method: "post" });
};

export const reviewInsiderAlert = (
    alertId: RiskId,
    data: RiskInsiderReviewForm,
): AxiosPromise<RiskInsiderAlertDetailVO> => {
    return request({
        url: `/risk/insider/alert/${alertId}/review`,
        method: "post",
        data,
        headers: { isEncrypt: "true", repeatSubmit: false },
    });
};

export const listInsiderMetrics = (
    query?: Record<string, unknown>,
): AxiosPromise<RiskInsiderMetricVO[]> => {
    return request({ url: "/risk/insider/metrics", method: "get", params: query });
};
