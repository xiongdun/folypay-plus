import type { PageResult } from "@/api/types";
import type { RiskDecisionVO } from "@/api/risk/decision/types";
import type {
    RiskId,
    RiskReviewAssignForm,
    RiskReviewCompleteForm,
    RiskReviewDetailVO,
    RiskReviewQuery,
    RiskReviewSupplementForm,
    RiskReviewTaskVO,
} from "@/api/risk/review/types";
import type { AxiosPromise } from "@/utils/api-types";
import request from "@/utils/request";

export const listReview = (query: RiskReviewQuery): AxiosPromise<PageResult<RiskReviewTaskVO>> => {
    return request({ url: "/risk/review/list", method: "get", params: query });
};

export const getReview = (reviewTaskId: RiskId): AxiosPromise<RiskReviewDetailVO> => {
    return request({ url: `/risk/review/${reviewTaskId}`, method: "get" });
};

export const claimReview = (reviewTaskId: RiskId): AxiosPromise<RiskReviewTaskVO> => {
    return request({ url: `/risk/review/${reviewTaskId}/claim`, method: "post" });
};

export const assignReview = (
    reviewTaskId: RiskId,
    data: RiskReviewAssignForm,
): AxiosPromise<RiskReviewTaskVO> => {
    return request({ url: `/risk/review/${reviewTaskId}/assign`, method: "put", data });
};

export const submitReviewDecision = (
    reviewTaskId: RiskId,
    data: RiskReviewCompleteForm,
): AxiosPromise<RiskDecisionVO> => {
    return request({
        url: `/risk/review/${reviewTaskId}/submit`,
        method: "post",
        data,
        headers: { isEncrypt: "true", repeatSubmit: false },
    });
};

export const secondReview = (
    reviewTaskId: RiskId,
    data: RiskReviewCompleteForm,
): AxiosPromise<RiskDecisionVO> => {
    return request({ url: `/risk/review/${reviewTaskId}/second-review`, method: "post", data });
};

export const requestReviewSupplement = (
    reviewTaskId: RiskId,
    data: RiskReviewSupplementForm,
): AxiosPromise<RiskReviewTaskVO> => {
    return request({
        url: `/risk/review/${reviewTaskId}/supplement/request`,
        method: "post",
        data,
    });
};

export const submitReviewSupplement = (
    reviewTaskId: RiskId,
    data: RiskReviewSupplementForm,
): AxiosPromise<RiskReviewTaskVO> => {
    return request({ url: `/risk/review/${reviewTaskId}/supplement/submit`, method: "post", data });
};

export const recoverReviewResult = (reviewTaskId: RiskId): AxiosPromise<RiskDecisionVO> => {
    return request({ url: `/risk/review/${reviewTaskId}/recover-result`, method: "post" });
};
