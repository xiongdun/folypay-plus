import type { AxiosPromise } from "@/utils/api-types";
import request from "@/utils/request";
import type {
    CreditRiskStepUpVO,
    CreditVerificationApplyVO,
    CreditVerificationReviewForm,
} from "./types";

const base = "/credit/admin/verification";

export const listCreditStepUps = (params?: {
    customerId?: string | number;
    status?: string;
}): AxiosPromise<CreditRiskStepUpVO[]> =>
    request({ url: `${base}/list`, method: "get", params });

export const getCreditApplyVerifications = (
    applyId: string | number,
    params?: { mallOrderNo?: string; creditApplyNo?: string; customerId?: string | number },
): AxiosPromise<CreditVerificationApplyVO> =>
    request({ url: `${base}/apply/${applyId}`, method: "get", params });

export const reviewCreditStepUp = (
    stepUpId: string | number,
    data: CreditVerificationReviewForm,
): AxiosPromise<Record<string, unknown>> =>
    request({ url: `${base}/${stepUpId}/review`, method: "post", data });

export const cancelCreditStepUp = (
    stepUpId: string | number,
    data?: { operator?: string; reason?: string },
): AxiosPromise<CreditRiskStepUpVO> =>
    request({ url: `${base}/${stepUpId}/cancel`, method: "post", data: data || {} });
