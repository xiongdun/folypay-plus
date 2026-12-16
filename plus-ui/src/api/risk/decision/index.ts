import type { PageResult } from "@/api/types";
import type {
    DecisionReplayReportVO,
    RiskDecisionDetailVO,
    RiskDecisionQuery,
    RiskDecisionVO,
    RiskId,
} from "@/api/risk/decision/types";
import type { AxiosPromise } from "@/utils/api-types";
import request from "@/utils/request";

/** 网关保留 /risk，StripPrefix=1 后映射服务内 /decision。 */
export const listDecision = (
    query: RiskDecisionQuery,
): AxiosPromise<PageResult<RiskDecisionVO>> => {
    return request({ url: "/risk/decision/list", method: "get", params: query });
};

export const getDecision = (decisionId: RiskId): AxiosPromise<RiskDecisionDetailVO> => {
    return request({ url: `/risk/decision/${decisionId}`, method: "get" });
};

export const getArchivedDecision = (decisionId: RiskId): AxiosPromise<RiskDecisionDetailVO> => {
    return request({ url: `/risk/decision/archive/${decisionId}`, method: "get" });
};

export const replayDecision = (decisionId: RiskId): AxiosPromise<DecisionReplayReportVO> => {
    return request({ url: `/risk/decision/${decisionId}/replay`, method: "post" });
};
