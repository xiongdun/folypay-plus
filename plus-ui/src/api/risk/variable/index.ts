import type { PageResult } from "@/api/types";
import type {
    RiskId,
    RiskVariableForm,
    RiskVariableImpactVO,
    RiskVariableQuery,
    RiskVariableSetForm,
    RiskVariableSetItemForm,
    RiskVariableSetItemVO,
    RiskVariableSetVO,
    RiskVariableVO,
    RiskVariableVersionForm,
    RiskVariableVersionQuery,
    RiskVariableVersionVO,
} from "@/api/risk/variable/types";
import type { AxiosPromise } from "@/utils/api-types";
import request from "@/utils/request";

export const listVariable = (
    query: RiskVariableQuery,
): AxiosPromise<PageResult<RiskVariableVO>> => {
    return request({ url: "/risk/variable/list", method: "get", params: query });
};

export const getVariable = (variableId: RiskId): AxiosPromise<RiskVariableVO> => {
    return request({ url: `/risk/variable/${variableId}`, method: "get" });
};

export const addVariable = (data: RiskVariableForm): AxiosPromise<void> => {
    return request({ url: "/risk/variable", method: "post", data });
};

export const updateVariable = (data: RiskVariableForm): AxiosPromise<void> => {
    return request({ url: "/risk/variable", method: "put", data });
};

export const listVariableVersion = (
    query: RiskVariableVersionQuery,
): AxiosPromise<PageResult<RiskVariableVersionVO>> => {
    return request({ url: "/risk/variable/version/list", method: "get", params: query });
};

export const getVariableVersionHistory = (
    variableId: RiskId,
): AxiosPromise<RiskVariableVersionVO[]> => {
    return request({ url: `/risk/variable/version/history/${variableId}`, method: "get" });
};

export const getVariableVersion = (
    variableVersionId: RiskId,
): AxiosPromise<RiskVariableVersionVO> => {
    return request({ url: `/risk/variable/version/${variableVersionId}`, method: "get" });
};

export const addVariableVersion = (
    data: RiskVariableVersionForm,
): AxiosPromise<RiskVariableVersionVO> => {
    return request({ url: "/risk/variable/version", method: "post", data });
};

export const updateVariableVersion = (data: RiskVariableVersionForm): AxiosPromise<void> => {
    return request({ url: "/risk/variable/version", method: "put", data });
};

export const publishVariableVersion = (
    variableVersionId: RiskId,
): AxiosPromise<RiskVariableVersionVO> => {
    return request({ url: `/risk/variable/version/${variableVersionId}/publish`, method: "put" });
};

export const getVariableImpact = (variableCode: string): AxiosPromise<RiskVariableImpactVO> => {
    return request({
        url: `/risk/variable/lineage/impact/${encodeURIComponent(variableCode)}`,
        method: "get",
    });
};

export const listVariableSet = (
    query: PageQuery & { setCode?: string; versionStatus?: string },
): AxiosPromise<PageResult<RiskVariableSetVO>> => {
    return request({ url: "/risk/variable/set/list", method: "get", params: query });
};

export const addVariableSet = (data: RiskVariableSetForm): AxiosPromise<void> => {
    return request({ url: "/risk/variable/set", method: "post", data });
};

export const updateVariableSet = (data: RiskVariableSetForm): AxiosPromise<void> => {
    return request({ url: "/risk/variable/set", method: "put", data });
};

export const publishVariableSet = (variableSetId: RiskId): AxiosPromise<RiskVariableSetVO> => {
    return request({ url: `/risk/variable/set/${variableSetId}/publish`, method: "put" });
};

export const listVariableSetItem = (
    query: PageQuery & { variableSetId: RiskId },
): AxiosPromise<PageResult<RiskVariableSetItemVO>> => {
    return request({ url: "/risk/variable/set/item/list", method: "get", params: query });
};

export const addVariableSetItem = (data: RiskVariableSetItemForm): AxiosPromise<void> => {
    return request({ url: "/risk/variable/set/item", method: "post", data });
};

export const updateVariableSetItem = (data: RiskVariableSetItemForm): AxiosPromise<void> => {
    return request({ url: "/risk/variable/set/item", method: "put", data });
};

export const deleteVariableSetItem = (itemIds: RiskId | RiskId[]): AxiosPromise<void> => {
    return request({ url: `/risk/variable/set/item/${itemIds}`, method: "delete" });
};
