import type { PageResult } from "@/api/types";
import type {
    RiskId,
    RiskModelApprovalForm,
    RiskModelForm,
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
