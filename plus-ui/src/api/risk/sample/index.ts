import type { PageResult } from "@/api/types";
import type { RiskId } from "@/api/risk/alert/types";
import type {
    RejectInferenceForm,
    RejectInferenceReportVO,
    RejectReleaseForm,
    RejectReleaseResultVO,
    RiskSampleForm,
    RiskSampleLabelForm,
    RiskSampleLabelQuery,
    RiskSampleLabelVO,
    RiskSampleQuery,
    RiskSampleRemarkForm,
    RiskSampleVO,
    RiskYDefForm,
    RiskYDefQuery,
    RiskYDefVO,
} from "@/api/risk/sample/types";
import type { AxiosPromise } from "@/utils/api-types";
import request from "@/utils/request";

export const listRiskSample = (
    query: RiskSampleQuery,
): AxiosPromise<PageResult<RiskSampleVO>> => {
    return request({ url: "/risk/model/sample/list", method: "get", params: query });
};

export const getRiskSample = (sampleId: RiskId): AxiosPromise<RiskSampleVO> => {
    return request({ url: `/risk/model/sample/${sampleId}`, method: "get" });
};

export const addRiskSample = (data: RiskSampleForm): AxiosPromise<RiskSampleVO> => {
    return request({ url: "/risk/model/sample", method: "post", data });
};

export const updateRiskSample = (data: RiskSampleRemarkForm): AxiosPromise<void> => {
    return request({ url: "/risk/model/sample", method: "put", data });
};

export const invalidateRiskSample = (
    sampleId: RiskId,
    reason: string,
): AxiosPromise<RiskSampleVO> => {
    return request({
        url: `/risk/model/sample/${sampleId}/invalidate`,
        method: "put",
        params: { reason },
    });
};

export const deleteRiskSample = (sampleIds: RiskId | RiskId[]): AxiosPromise<void> => {
    return request({ url: `/risk/model/sample/${sampleIds}`, method: "delete" });
};

export const releaseRejectSamples = (
    data: RejectReleaseForm,
): AxiosPromise<RejectReleaseResultVO> => {
    return request({ url: "/risk/model/sample/reject-release", method: "post", data });
};

export const applyRejectInference = (
    sampleId: RiskId,
    data: RejectInferenceForm,
): AxiosPromise<RejectInferenceReportVO> => {
    return request({
        url: `/risk/model/sample/${sampleId}/reject-inference`,
        method: "post",
        data,
    });
};

export const getRejectInferenceReport = (
    data: Record<string, unknown>,
): AxiosPromise<RejectInferenceReportVO> => {
    return request({
        url: "/risk/model/sample/reject-inference/report",
        method: "post",
        data,
    });
};

export const freezeRejectInference = (
    modelVersionId: RiskId,
    data: Record<string, unknown>,
): AxiosPromise<RejectInferenceReportVO> => {
    return request({
        url: `/risk/model/sample/reject-inference/freeze/${modelVersionId}`,
        method: "post",
        data,
    });
};

export const listYDef = (query: RiskYDefQuery): AxiosPromise<PageResult<RiskYDefVO>> => {
    return request({ url: "/risk/model/y-def/list", method: "get", params: query });
};

export const getYDef = (yDefId: RiskId): AxiosPromise<RiskYDefVO> => {
    return request({ url: `/risk/model/y-def/${yDefId}`, method: "get" });
};

export const addYDef = (data: RiskYDefForm): AxiosPromise<RiskYDefVO> => {
    return request({ url: "/risk/model/y-def", method: "post", data });
};

export const updateYDef = (data: RiskYDefForm): AxiosPromise<void> => {
    return request({ url: "/risk/model/y-def", method: "put", data });
};

export const publishYDef = (yDefId: RiskId): AxiosPromise<RiskYDefVO> => {
    return request({ url: `/risk/model/y-def/${yDefId}/publish`, method: "put" });
};

export const deleteYDef = (yDefIds: RiskId | RiskId[]): AxiosPromise<void> => {
    return request({ url: `/risk/model/y-def/${yDefIds}`, method: "delete" });
};

export const listSampleLabel = (
    query: RiskSampleLabelQuery,
): AxiosPromise<PageResult<RiskSampleLabelVO>> => {
    return request({ url: "/risk/model/sample/label/list", method: "get", params: query });
};

export const getSampleLabelHistory = (
    sampleId: RiskId,
): AxiosPromise<RiskSampleLabelVO[]> => {
    return request({ url: `/risk/model/sample/label/history/${sampleId}`, method: "get" });
};

export const addSampleLabel = (
    data: RiskSampleLabelForm,
): AxiosPromise<RiskSampleLabelVO> => {
    return request({ url: "/risk/model/sample/label", method: "post", data });
};

export const matureSampleLabels = (): AxiosPromise<number> => {
    return request({ url: "/risk/model/sample/label/mature", method: "post" });
};

export const deleteSampleLabels = (labelIds: RiskId | RiskId[]): AxiosPromise<void> => {
    return request({ url: `/risk/model/sample/label/${labelIds}`, method: "delete" });
};
