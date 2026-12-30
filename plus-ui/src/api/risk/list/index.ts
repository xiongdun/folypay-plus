import type { PageResult } from "@/api/types";
import type {
    RiskId,
    RiskListEntryForm,
    RiskListEntryVO,
    RiskListQuery,
} from "@/api/risk/list/types";
import type { AxiosPromise } from "@/utils/api-types";
import request from "@/utils/request";

export const listRiskEntry = (query: RiskListQuery): AxiosPromise<PageResult<RiskListEntryVO>> => {
    return request({ url: "/risk/list/list", method: "get", params: query });
};

export const getRiskEntry = (entryId: RiskId): AxiosPromise<RiskListEntryVO> => {
    return request({ url: `/risk/list/${entryId}`, method: "get" });
};

export const addRiskEntry = (data: RiskListEntryForm): AxiosPromise<void> => {
    return request({
        url: "/risk/list",
        method: "post",
        data,
        headers: { isEncrypt: "true", repeatSubmit: false },
    });
};

export const updateRiskEntry = (data: RiskListEntryForm): AxiosPromise<void> => {
    return request({
        url: "/risk/list",
        method: "put",
        data,
        headers: { isEncrypt: "true", repeatSubmit: false },
    });
};

export const deleteRiskEntry = (entryIds: RiskId | RiskId[]): AxiosPromise<void> => {
    return request({ url: `/risk/list/${entryIds}`, method: "delete" });
};
