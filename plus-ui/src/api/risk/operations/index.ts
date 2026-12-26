import type {
    AssetQualityDashboardVO,
    AssetQualityQuery,
    BatchReplayQuery,
    BatchReplayReportVO,
    ContributionAnalysisQuery,
    CostAttributionQuery,
    ExternalCostPanelVO,
    FunnelDashboardQuery,
    FunnelDashboardVO,
    MetricDefinitionForm,
    MetricDefinitionVO,
    RiskContributionAnalysisVO,
} from "@/api/risk/operations/types";
import type { AxiosPromise } from "@/utils/api-types";
import request from "@/utils/request";

export const getFunnelDashboard = (
    params: FunnelDashboardQuery,
): AxiosPromise<FunnelDashboardVO> => {
    return request({ url: "/risk/operations/funnel", method: "get", params });
};

export const getAssetQuality = (
    params: AssetQualityQuery,
): AxiosPromise<AssetQualityDashboardVO> => {
    return request({ url: "/risk/operations/asset-quality", method: "get", params });
};

export const getContributionAnalysis = (
    params: ContributionAnalysisQuery,
): AxiosPromise<RiskContributionAnalysisVO> => {
    return request({ url: "/risk/operations/contributions", method: "get", params });
};

export const replayBatch = (
    data: BatchReplayQuery,
): AxiosPromise<BatchReplayReportVO> => {
    return request({ url: "/risk/operations/replay/batch", method: "post", data });
};

export const getExternalCost = (
    params: CostAttributionQuery,
): AxiosPromise<ExternalCostPanelVO> => {
    return request({ url: "/risk/operations/external-cost", method: "get", params });
};

export const listLatestMetricDefinitions = (): AxiosPromise<MetricDefinitionVO[]> => {
    return request({ url: "/risk/operations/metric-definitions", method: "get" });
};

export const listMetricDefinitionVersions = (
    metricCode: string,
): AxiosPromise<MetricDefinitionVO[]> => {
    return request({
        url: `/risk/operations/metric-definitions/${encodeURIComponent(metricCode)}`,
        method: "get",
    });
};

export const createMetricDefinition = (
    data: MetricDefinitionForm,
): AxiosPromise<MetricDefinitionVO> => {
    return request({ url: "/risk/operations/metric-definitions", method: "post", data });
};
