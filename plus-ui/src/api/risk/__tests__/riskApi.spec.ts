import { beforeEach, describe, expect, it, vi } from "vitest";

const requestMock = vi.hoisted(() => vi.fn().mockResolvedValue({ code: 200, data: {} }));
vi.mock("@/utils/request", () => ({ default: requestMock }));

import {
    getArchivedDecision,
    getDecision,
    listDecision,
    replayDecision,
} from "@/api/risk/decision";
import {
    confirmAlert,
    createRiskAction,
    getAlertClosure,
    listAlert,
    locateAlert,
    handleAlert,
    reconcileRiskAction,
    recoverAlert,
    reviewAlert,
    retryRiskAction,
    updateAlertStatus,
} from "@/api/risk/alert";
import { confirmFraud, listInsiderAlerts, reviewInsiderAlert } from "@/api/risk/fraud";
import { listInstitutionDimHistory, evaluateListMonitor, explainListEntry } from "@/api/risk/blacklist";
import {
    createMetricDefinition,
    getAssetQuality,
    getExternalCost,
    getFunnelDashboard,
    replayBatch,
} from "@/api/risk/operations";
import { listModelChallengers, autoMonitorModelVersion, rejectModelVersion } from "@/api/risk/model";
import {
    addStrategyExperiment,
    approveStrategyExperimentPromotion,
    listStrategyExperiment,
} from "@/api/risk/strategy";
import {
    applyRejectInference,
    getSampleLabelHistory,
    invalidateRiskSample,
    listRiskSample,
    listSampleLabel,
    listYDef,
    matureSampleLabels,
    updateRiskSample,
} from "@/api/risk/sample";
import { addRiskEntry, listRiskEntry, updateRiskEntry } from "@/api/risk/list";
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

const expectEncryptedRequest = (url: string, method: string) => {
    expectRequest(url, method);
    expect(requestMock).toHaveBeenLastCalledWith(
        expect.objectContaining({
            url,
            method,
            headers: expect.objectContaining({ isEncrypt: "true", repeatSubmit: false }),
        }),
    );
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
        expectEncryptedRequest("/risk/review/6/submit", "post");
        await secondReview(6, { finalResult: "PASS", reasonCode: "OK", opinion: "复核通过" });
        expectRequest("/risk/review/6/second-review", "post");
        await listAlert({ pageNum: 1, pageSize: 10 });
        expectRequest("/risk/alert/list", "get");
        await retryRiskAction("ACT-1");
        expectEncryptedRequest("/risk/alert/action/ACT-1/retry", "post");
        await reconcileRiskAction("ACT-1");
        expectEncryptedRequest("/risk/alert/action/ACT-1/reconcile", "post");
        await listRiskEntry({ pageNum: 1, pageSize: 10 });
        expectRequest("/risk/list/list", "get");
        await addRiskEntry({} as never);
        expectEncryptedRequest("/risk/list", "post");
        await updateRiskEntry({} as never);
        expectEncryptedRequest("/risk/list", "put");
    });
});


describe("risk 增强能力路由契约", () => {
    beforeEach(() => requestMock.mockClear());

    it("风险预警状态与处置写接口开启请求加密", async () => {
        await updateAlertStatus(9, { status: "ESCALATED", reason: "升级" });
        expectEncryptedRequest("/risk/alert/9/status", "put");
        await createRiskAction(9, { actionType: "MANUAL_CHECK", reason: "核查", requestPayload: "{}" });
        expectEncryptedRequest("/risk/alert/9/action", "post");
    });

    it("告警闭环、反欺诈与内部勾结路径映射", async () => {
        await confirmAlert(9, { category: "FRAUD" });
        expectEncryptedRequest("/risk/alert/9/closure/confirm", "post");
        await locateAlert(9, { reason: "原因" });
        expectEncryptedRequest("/risk/alert/9/closure/locate", "post");
        await handleAlert(9, { action: "处理" });
        expectEncryptedRequest("/risk/alert/9/closure/handle", "post");
        await recoverAlert(9, { result: "已恢复" });
        expectEncryptedRequest("/risk/alert/9/closure/recover", "post");
        await reviewAlert(9, { conclusion: "ok" });
        expectEncryptedRequest("/risk/alert/9/closure/review", "post");
        await getAlertClosure(9);
        expectRequest("/risk/alert/9/closure", "get");
        await confirmFraud({ decisionId: 1, confirmationSource: "MANUAL", reasonCode: "F", reason: "r" });
        expectEncryptedRequest("/risk/fraud/feedback/confirm", "post");
        await listInsiderAlerts({ pageNum: 1, pageSize: 10 });
        expectRequest("/risk/insider/alert/list", "get");
        await reviewInsiderAlert(3, { result: "CONFIRMED", opinion: "ok" });
        expectEncryptedRequest("/risk/insider/alert/3/review", "post");
    });

    it("名单证据、运营看板、回放、成本与指标定义路径映射", async () => {
        await listInstitutionDimHistory("INST-1");
        expectRequest("/risk/list/dimension/institution/INST-1/history", "get");
        await evaluateListMonitor({ queries: [] });
        expectRequest("/risk/list/monitor/snapshot", "post");
        await explainListEntry({ subjectType: "CUSTOMER", subjectHash: "h" });
        expectRequest("/risk/list/monitor/explain", "get");
        await getFunnelDashboard({ granularity: "DAY" });
        expectRequest("/risk/operations/funnel", "get");
        await getAssetQuality({});
        expectRequest("/risk/operations/asset-quality", "get");
        await getExternalCost({});
        expectRequest("/risk/operations/external-cost", "get");
        await replayBatch({ limit: 10 });
        expectRequest("/risk/operations/replay/batch", "post");
        await createMetricDefinition({
            metricCode: "M1",
            metricName: "指标",
            windowType: "DAY",
            windowDays: 7,
            definitionJson: "{}",
        });
        expectRequest("/risk/operations/metric-definitions", "post");
    });

    it("样本标签、模型监控/挑战者与策略实验路径映射", async () => {
        await listRiskSample({ pageNum: 1, pageSize: 10 });
        expectRequest("/risk/model/sample/list", "get");
        await listYDef({ pageNum: 1, pageSize: 10 });
        expectRequest("/risk/model/y-def/list", "get");
        await matureSampleLabels();
        expectRequest("/risk/model/sample/label/mature", "post");
        await autoMonitorModelVersion(5, { modelVersionId: 5 });
        expectRequest("/risk/model/version/5/monitor/auto", "post");
        await rejectModelVersion(5, { approverId: 1, opinion: "no" });
        expectRequest("/risk/model/version/5/reject", "put");
        await listModelChallengers();
        expectRequest("/risk/model/challenger/list", "get");
        await listStrategyExperiment({ pageNum: 1, pageSize: 10 });
        expectRequest("/risk/strategy/experiment/list", "get");
        await addStrategyExperiment({} as never);
        expectRequest("/risk/strategy/experiment", "post");
        await approveStrategyExperimentPromotion(8, { approver: "a" });
        expectRequest("/risk/strategy/experiment/8/promotion-approve", "put");
    });

    it("样本标签受控运维提交完整契约并读取版本历史", async () => {
        await updateRiskSample({ sampleId: 101, remark: "仅维护备注" });
        expect(requestMock).toHaveBeenLastCalledWith(
            expect.objectContaining({ url: "/risk/model/sample", method: "put", data: { sampleId: 101, remark: "仅维护备注" } }),
        );
        await invalidateRiskSample(101, "时点快照不可用");
        expect(requestMock).toHaveBeenLastCalledWith(
            expect.objectContaining({
                url: "/risk/model/sample/101/invalidate",
                method: "put",
                params: { reason: "时点快照不可用" },
            }),
        );
        await applyRejectInference(202, {
            method: "IPW",
            weightVersion: "APPROVED_IPW_V1",
            samplingRate: 0.2,
            inferredBadRate: 0.12,
        });
        expect(requestMock).toHaveBeenLastCalledWith(
            expect.objectContaining({
                url: "/risk/model/sample/202/reject-inference",
                method: "post",
                data: {
                    method: "IPW",
                    weightVersion: "APPROVED_IPW_V1",
                    samplingRate: 0.2,
                    inferredBadRate: 0.12,
                },
            }),
        );
        await listSampleLabel({ pageNum: 2, pageSize: 20, sampleId: 202, labelStatus: "MATURE" });
        expect(requestMock).toHaveBeenLastCalledWith(
            expect.objectContaining({
                url: "/risk/model/sample/label/list",
                method: "get",
                params: { pageNum: 2, pageSize: 20, sampleId: 202, labelStatus: "MATURE" },
            }),
        );
        await getSampleLabelHistory(202);
        expectRequest("/risk/model/sample/label/history/202", "get");
    });
});
