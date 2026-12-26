import type { AxiosPromise } from "@/utils/api-types";
import request from "@/utils/request";
import type {
    CreditProductRiskConfigForm,
    CreditProductRiskConfigQuery,
    CreditProductRiskConfigVO,
} from "./types";

const base = "/credit/admin/product/risk-config";

export const listCreditProductRiskConfig = (
    query?: CreditProductRiskConfigQuery,
): AxiosPromise<CreditProductRiskConfigVO[]> =>
    request({ url: `${base}/list`, method: "get", params: query });

export const getCreditProductRiskConfig = (
    riskConfigId: string | number,
): AxiosPromise<CreditProductRiskConfigVO> =>
    request({ url: `${base}/${riskConfigId}`, method: "get" });

export const createCreditProductRiskConfig = (
    data: CreditProductRiskConfigForm,
): AxiosPromise<CreditProductRiskConfigVO> =>
    request({ url: base, method: "post", data });

export const updateCreditProductRiskConfig = (
    data: CreditProductRiskConfigForm,
): AxiosPromise<CreditProductRiskConfigVO> =>
    request({ url: base, method: "put", data });

export const submitCreditProductRiskConfig = (
    riskConfigId: string | number,
    data?: CreditProductRiskConfigForm,
): AxiosPromise<CreditProductRiskConfigVO> =>
    request({ url: `${base}/${riskConfigId}/submit`, method: "post", data: data || {} });

export const approveCreditProductRiskConfig = (
    riskConfigId: string | number,
    data?: CreditProductRiskConfigForm,
): AxiosPromise<CreditProductRiskConfigVO> =>
    request({ url: `${base}/${riskConfigId}/approve`, method: "post", data: data || {} });

export const rejectCreditProductRiskConfig = (
    riskConfigId: string | number,
    data: CreditProductRiskConfigForm,
): AxiosPromise<CreditProductRiskConfigVO> =>
    request({ url: `${base}/${riskConfigId}/reject`, method: "post", data });

export const rollbackCreditProductRiskConfig = (
    riskConfigId: string | number,
    data?: CreditProductRiskConfigForm,
): AxiosPromise<CreditProductRiskConfigVO> =>
    request({ url: `${base}/${riskConfigId}/rollback`, method: "post", data: data || {} });
