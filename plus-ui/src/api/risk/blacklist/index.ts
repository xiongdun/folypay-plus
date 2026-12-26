import type { RiskId } from "@/api/risk/alert/types";
import type {
    ListLifecycleForm,
    ListMonitorEvaluateForm,
    ListMonitorSnapshotVO,
    RiskListExplanationVO,
    RiskListInstitutionDimVO,
    RiskListProductDimVO,
} from "@/api/risk/blacklist/types";
import type { AxiosPromise } from "@/utils/api-types";
import request from "@/utils/request";

export const listInstitutionDimHistory = (
    code: string,
): AxiosPromise<RiskListInstitutionDimVO[]> => {
    return request({
        url: `/risk/list/dimension/institution/${encodeURIComponent(code)}/history`,
        method: "get",
    });
};

export const saveInstitutionDim = (
    data: RiskListInstitutionDimVO,
): AxiosPromise<RiskListInstitutionDimVO> => {
    return request({ url: "/risk/list/dimension/institution", method: "post", data });
};

export const listProductDimHistory = (
    code: string,
): AxiosPromise<RiskListProductDimVO[]> => {
    return request({
        url: `/risk/list/dimension/product/${encodeURIComponent(code)}/history`,
        method: "get",
    });
};

export const saveProductDim = (
    data: RiskListProductDimVO,
): AxiosPromise<RiskListProductDimVO> => {
    return request({ url: "/risk/list/dimension/product", method: "post", data });
};

export const evaluateListMonitor = (
    data: ListMonitorEvaluateForm,
): AxiosPromise<ListMonitorSnapshotVO> => {
    return request({ url: "/risk/list/monitor/snapshot", method: "post", data });
};

export const explainListEntry = (params: {
    subjectType: string;
    subjectHash: string;
    productType?: string;
    decisionTime?: string;
    featureId?: RiskId;
}): AxiosPromise<RiskListExplanationVO> => {
    return request({ url: "/risk/list/monitor/explain", method: "get", params });
};

export const approveListEntry = (
    entryId: RiskId,
    data: ListLifecycleForm,
): AxiosPromise<Record<string, unknown>> => {
    return request({
        url: `/risk/list/lifecycle/${entryId}/approval`,
        method: "post",
        params: {
            approver: data.approver,
            approved: data.approved,
            comment: data.comment,
        },
    });
};

export const submitListAppeal = (
    entryId: RiskId,
    data: ListLifecycleForm,
): AxiosPromise<Record<string, unknown>> => {
    return request({
        url: `/risk/list/lifecycle/${entryId}/appeal`,
        method: "post",
        params: { evidence: data.evidence, applicant: data.applicant },
    });
};

export const reviewListAppeal = (
    entryId: RiskId,
    data: ListLifecycleForm,
): AxiosPromise<Record<string, unknown>> => {
    return request({
        url: `/risk/list/lifecycle/${entryId}/appeal/review`,
        method: "post",
        params: {
            approved: data.approved,
            reviewer: data.reviewer,
            reason: data.reason,
        },
    });
};
