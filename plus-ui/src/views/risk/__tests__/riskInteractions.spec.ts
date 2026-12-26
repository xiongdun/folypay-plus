import { describe, expect, it } from "vitest";
import {
    mockAlert,
    mockDecisionDetail,
    mockListEntries,
    mockModelValidation,
    mockModelVersion,
    mockReplayReport,
    mockReviewTask,
    mockRiskAction,
    mockStrategyVersion,
    mockVariableVersion,
} from "@/api/risk/mock";
import type { RiskReviewDecisionForm } from "@/api/risk/review/types";
import type { RiskStrategyReleaseForm } from "@/api/risk/strategy/types";
import {
    appendStrategyNode,
    inspectStrategyDefinition,
    maskSensitiveValue,
    parseRegressionSamples,
    reviewSubmissionErrors,
    validateReleaseApprovalForm,
    validateReleaseForm,
    validateStrategyDefinition,
    validateVariableVersion,
} from "@/views/risk/riskBusiness";

describe("本地 Mock 风控交互场景（非浏览器测试）", () => {
    it("多节点、多模型、多降级与回放差异均可逐项呈现", () => {
        expect(mockDecisionDetail.nodes).toHaveLength(3);
        expect(mockDecisionDetail.models.map((item) => item.modelCode)).toEqual([
            "anti_fraud",
            "application_score",
        ]);
        expect(mockDecisionDetail.degrades).toHaveLength(2);
        expect(mockDecisionDetail.versions?.models.map((item) => item.modelVersion)).toEqual([
            "v2",
            "v5",
        ]);
        expect(mockReplayReport.consistent).toBe(false);
        expect(mockReplayReport.differences).toContain("risk result: MANUAL -> REJECT");
        expect(mockReplayReport.models.filter((item) => !item.consistent)).toHaveLength(1);
    });

    it("敏感变量按角色场景脱敏，授权后仍显示服务端返回值", () => {
        const sensitive = mockDecisionDetail.features[1];
        expect(maskSensitiveValue(sensitive.valueString, sensitive.sensitiveLevel, false)).toBe(
            "******",
        );
        expect(maskSensitiveValue(sensitive.valueString, sensitive.sensitiveLevel, true)).toBe(
            "CURP-RAW-001",
        );
        expect(maskSensitiveValue(mockDecisionDetail.features[0].valueNumber, "LOW", false)).toBe(
            "0",
        );
        expect(maskSensitiveValue(mockListEntries[0].subjectValue, "SENSITIVE", false)).toBe(
            "******",
        );
    });

    it("策略编辑前预检有效 DAG、未知依赖与循环依赖", () => {
        expect(validateStrategyDefinition(mockStrategyVersion.definitionJson)).toEqual([]);
        expect(validateStrategyDefinition("{invalid")).toEqual(["策略定义必须是合法 JSON"]);
        const cyclic = JSON.stringify({
            nodes: [
                { nodeCode: "a", upstreamCodes: ["b"] },
                { nodeCode: "b", upstreamCodes: ["a"] },
                { nodeCode: "c", upstreamCodes: ["missing"] },
            ],
        });
        const errors = validateStrategyDefinition(cyclic);
        expect(errors.some((item) => item.includes("循环依赖"))).toBe(true);
        expect(errors.some((item) => item.includes("未知上游 missing"))).toBe(true);
    });

    it("回归样本与灰度发布在提交前完成本地校验", () => {
        const validSamples = JSON.stringify([
            { sampleId: "s1", variables: { score: 620 }, expectedNodeIds: ["list_check"] },
        ]);
        expect(parseRegressionSamples(validSamples).samples).toHaveLength(1);
        expect(parseRegressionSamples("[]").error).toContain("至少需要");
        const release: RiskStrategyReleaseForm = {
            strategyId: 30,
            strategyVersionId: 301,
            sceneCode: "CREDIT_APPLY",
            releaseMode: "GRAY",
            trafficRate: 0,
            guardrailJson: "{invalid",
        };
        expect(validateReleaseForm(release)).toEqual([
            "灰度流量比例必须大于 0 且不超过 100",
            "护栏配置必须是合法 JSON",
        ]);
        expect(
            validateReleaseForm({
                ...release,
                trafficRate: 5,
                guardrailJson: '{"maxErrorRate":0.01}',
            }),
        ).toEqual([]);
    });

    it("变量窗口、缺失护栏和计算口径校验覆盖正常及异常样本", () => {
        expect(validateVariableVersion(mockVariableVersion)).toEqual([]);
        const errors = validateVariableVersion({
            ...mockVariableVersion,
            windowValue: 0,
            nullRateThreshold: 1.2,
            calcLogic: "{invalid",
        });
        expect(errors).toEqual([
            "统计窗口长度必须大于 0",
            "空值率护栏必须在 0 到 1 之间",
            "计算口径必须是合法 JSON",
        ]);
    });

    it("模型独立验证和制品版本样本满足部署前置展示", () => {
        expect(mockModelValidation.validationStatus).toBe("PASSED");
        expect(mockModelValidation.independentFlag).toBe("Y");
        expect(mockModelValidation.ootStatus).toBe("PASSED");
        expect(mockModelVersion.artifactHash).toBe("hash-model-v6");
        expect(mockModelVersion.versionStatus).toBe("APPROVED");
        expect(mockModelVersion.approvalStatus).toBe("APPROVED");
    });

    it("双人复核阻止自审自批，并阻止推翻合规硬限制", () => {
        const form: RiskReviewDecisionForm = {
            result: "PASS",
            reasonCode: "MANUAL_OVERRIDE",
            opinion: "收入材料已核验",
            overrideMachine: true,
        };
        expect(reviewSubmissionErrors(mockReviewTask, form, 1001, "SECOND")).toContain(
            "复审人与复核人必须岗位分离，不能自审自批",
        );
        expect(reviewSubmissionErrors(mockReviewTask, form, 2002, "SECOND")).toEqual([]);
        const hardStopTask = { ...mockReviewTask, taskStatus: "IN_REVIEW", hardLimitFlag: "Y" };
        expect(reviewSubmissionErrors(hardStopTask, form, 1001)).toContain(
            "合规硬限制不允许人工推翻为通过",
        );
    });

    it("credit 拒绝回执保持待人工处置，不伪报成功，重试沿用原请求号", () => {
        expect(mockAlert.evidenceData).toContain("逾期");
        expect(mockRiskAction.creditStatus).toBe("REJECTED");
        expect(mockRiskAction.actionStatus).toBe("MANUAL_REQUIRED");
        expect(mockRiskAction.actionStatus).not.toBe("SUCCESS");
        expect(mockRiskAction.creditRejectReason).toContain("不允许");
        expect(mockRiskAction.actionRequestId).toBe("ACT-91-01");
    });
});


describe("策略结构设计与发布审批本地校验", () => {
    it("插入决策表、决策树、子策略与分层处置并汇总优先级和互斥组", () => {
        const base = JSON.stringify({
            strategyId: "S1",
            version: "V2",
            entryNodeId: "RULES",
            nodes: [{ nodeId: "RULES", nodeType: "RULE_SET", configuration: { rules: [] } }],
            edges: [],
        });
        const table = appendStrategyNode(base, "DECISION_TABLE", "TABLE_1");
        expect(table.definitionJson).toContain('"nodeType": "DECISION_TABLE"');
        const tree = appendStrategyNode(table.definitionJson || "", "DECISION_TREE", "TREE_1");
        const sub = appendStrategyNode(tree.definitionJson || "", "SUB_STRATEGY", "SUB_1");
        expect(sub.definitionJson).toContain('"fromNodeId": "TREE_1"');
        const duplicate = appendStrategyNode(base, "RULE_SET", "RULES");
        expect(duplicate.error).toContain("已存在");
        const ruleSet = appendStrategyNode(base, "RULE_SET", "RULE_2");
        const inspected = inspectStrategyDefinition(ruleSet.definitionJson || "");
        expect(inspected.errors).toEqual([]);
        expect(inspected.insight?.matrixTableCount).toBe(0);
        expect(inspected.insight?.mutexGroups).toContain("RULE_2_MUTEX");
        expect(inspected.insight?.dispositionCodes).toEqual(
            expect.arrayContaining(["STEP_UP", "REDUCE_LIMIT"]),
        );
        expect(inspected.insight?.priorities.some((item) => item.priority === 100)).toBe(true);
        const withTable = appendStrategyNode(base, "DECISION_TABLE", "TABLE_2");
        expect(
            inspectStrategyDefinition(withTable.definitionJson || "").insight?.matrixTableCount,
        ).toBe(1);
    });

    it("双人审批发布申请校验提交人与审批人岗位分离", () => {
        const release: RiskStrategyReleaseForm = {
            strategyId: 30,
            strategyVersionId: 301,
            sceneCode: "CREDIT_APPLY",
            submitter: "alice",
            requiredApprovals: 2,
            releaseMode: "GRAY",
            trafficRate: 5,
            guardrailJson: '{"maxErrorRate":0.01}',
        };
        expect(validateReleaseApprovalForm(release, "alice")).toContain(
            "双人审批的第一审批人不能与提交人相同",
        );
        expect(validateReleaseApprovalForm(release, "bob")).toEqual([]);
        expect(validateReleaseApprovalForm({ ...release, submitter: "" })).toContain(
            "发布提交人不能为空",
        );
        expect(validateReleaseApprovalForm({ ...release, requiredApprovals: 3 }, "bob")).toContain(
            "所需审批人数仅支持1或2",
        );
    });
});
