import { beforeEach, describe, expect, it, vi } from "vitest";

const requestMock = vi.hoisted(() => vi.fn().mockResolvedValue({ code: 200, data: {} }));
vi.mock("@/utils/request", () => ({ default: requestMock }));

import {
    getArchivedDecision,
    getDecision,
    listDecision,
    replayDecision,
} from "@/api/risk/decision";
import { listAlert, reconcileRiskAction, retryRiskAction } from "@/api/risk/alert";
import { addRiskEntry, listRiskEntry } from "@/api/risk/list";
import {
    addModelValidation,
    approveModelVersion,
    deployModelVersion,
    listModel,
} from "@/api/risk/model";
import { listReview, secondReview, submitReviewDecision } from "@/api/risk/review";
import {
    approveStrategyVersion,
    regressStrategyVersion,
    rollbackStrategyRelease,
    validateStrategyVersion,
} from "@/api/risk/strategy";
import { getVariableImpact, listVariable, publishVariableVersion } from "@/api/risk/variable";

const expectRequest = (url: string, method: string) => {
    expect(requestMock).toHaveBeenLastCalledWith(expect.objectContaining({ url, method }));
    expect(url.replace(/^\/risk/, "")).not.toContain("/risk/");
};

describe("risk API StripPrefix=1 路由契约", () => {
    beforeEach(() => requestMock.mockClear());

    it("映射决策查询、归档与回放", async () => {
        await listDecision({ pageNum: 1, pageSize: 10 });
        expectRequest("/risk/decision/list", "get");
        await getDecision(1);
        expectRequest("/risk/decision/1", "get");
        await getArchivedDecision(1);
        expectRequest("/risk/decision/archive/1", "get");
        await replayDecision(1);
        expectRequest("/risk/decision/1/replay", "post");
    });

    it("映射策略校验、回归、审批和新增记录式回滚", async () => {
        await validateStrategyVersion(2);
        expectRequest("/risk/strategy/version/2/validate", "post");
        await regressStrategyVersion(2, { samples: [], allowedDifferenceRate: 0.1 });
        expectRequest("/risk/strategy/version/2/regression", "post");
        await approveStrategyVersion(2, { approver: "approver" });
        expectRequest("/risk/strategy/version/2/approve", "put");
        await rollbackStrategyRelease(3, { targetVersionId: 1, reason: "guardrail" });
        expectRequest("/risk/strategy/release/3/rollback", "post");
    });

    it("映射变量、模型、复审、预警和名单契约", async () => {
        await listVariable({ pageNum: 1, pageSize: 10 });
        expectRequest("/risk/variable/list", "get");
        await publishVariableVersion(4);
        expectRequest("/risk/variable/version/4/publish", "put");
        await getVariableImpact("apply_count_30d");
        expectRequest("/risk/variable/lineage/impact/apply_count_30d", "get");
        await listModel({ pageNum: 1, pageSize: 10 });
        expectRequest("/risk/model/list", "get");
        await addModelValidation({} as never);
        expectRequest("/risk/model/validation", "post");
        await approveModelVersion(5, { approverId: 1, opinion: "ok", artifactContent: "{}" });
        expectRequest("/risk/model/version/5/approve", "put");
        await deployModelVersion(5);
        expectRequest("/risk/model/version/5/deploy", "put");
        await listReview({ pageNum: 1, pageSize: 10 });
        expectRequest("/risk/review/list", "get");
        await submitReviewDecision(6, {
            finalResult: "PASS",
            reasonCode: "OK",
            opinion: "首次意见",
        });
        expectRequest("/risk/review/6/submit", "post");
        await secondReview(6, { finalResult: "PASS", reasonCode: "OK", opinion: "复核通过" });
        expectRequest("/risk/review/6/second-review", "post");
        await listAlert({ pageNum: 1, pageSize: 10 });
        expectRequest("/risk/alert/list", "get");
        await retryRiskAction("ACT-1");
        expectRequest("/risk/alert/action/ACT-1/retry", "post");
        await reconcileRiskAction("ACT-1");
        expectRequest("/risk/alert/action/ACT-1/reconcile", "post");
        await listRiskEntry({ pageNum: 1, pageSize: 10 });
        expectRequest("/risk/list/list", "get");
        await addRiskEntry({} as never);
        expectRequest("/risk/list", "post");
    });
});
