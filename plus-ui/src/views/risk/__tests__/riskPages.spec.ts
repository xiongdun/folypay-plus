import { readdirSync, readFileSync, statSync } from "node:fs";
import { join } from "node:path";
import { fileURLToPath } from "node:url";
import { compileScript, compileTemplate, parse } from "@vue/compiler-sfc";
import { describe, expect, it } from "vitest";

const riskViewRoot = fileURLToPath(new URL("..", import.meta.url));
const collectVueFiles = (directory: string): string[] =>
    readdirSync(directory).flatMap((name) => {
        const path = join(directory, name);
        if (name === "__tests__") return [];
        return statSync(path).isDirectory()
            ? collectVueFiles(path)
            : path.endsWith(".vue")
              ? [path]
              : [];
    });
const vueFiles = collectVueFiles(riskViewRoot);
const readView = (relativePath: string) => readFileSync(join(riskViewRoot, relativePath), "utf8");

describe("risk Vue 3 SFC 静态组件契约", () => {
    it.each(vueFiles)("%s 可作为 script setup TypeScript 组件编译", (filename) => {
        const source = readFileSync(filename, "utf8");
        const { descriptor, errors } = parse(source, { filename });
        expect(errors).toEqual([]);
        expect(descriptor.scriptSetup?.lang).toBe("ts");
        const id = `risk-${filename.replace(/[^a-zA-Z0-9]/g, "-")}`;
        expect(() => compileScript(descriptor, { id })).not.toThrow();
        if (descriptor.template) {
            const result = compileTemplate({ source: descriptor.template.content, filename, id });
            expect(result.errors).toEqual([]);
        }
    });

    it("决策详情覆盖节点、变量、规则、多模型、版本、降级、时间线与回放权限", () => {
        const source = readView("decision/index.vue") + readView("decision/detail.vue");
        for (const token of [
            "detail.nodes",
            "detail.features",
            "detail.ruleHits",
            "detail.models",
            "detail.versions",
            "detail.degrades",
            "detail.timeline",
            "replayedNodeIds",
            "differences",
            "risk:decision:replay",
            "risk:decision:sensitive",
        ]) {
            expect(source).toContain(token);
        }
    });

    it("策略和变量覆盖编辑、校验、回归、审批、灰度、回滚及血缘", () => {
        const strategy = readView("strategy/index.vue");
        for (const token of [
            "updateStrategyVersion",
            "validateStrategyVersion",
            "regressStrategyVersion",
            "approveStrategyVersion",
            "approveStrategyRelease",
            "evaluateStrategyGuardrail",
            "guardrailMetrics.sampleCount",
            "guardrailMetrics.p99LatencyMillis",
            "rollbackStrategyRelease",
            "risk:strategy:approve",
            "risk:strategy:rollback",
        ]) {
            expect(strategy).toContain(token);
        }
        const variable = readView("variable/index.vue");
        for (const token of [
            "updateVariableVersion",
            "validateVariableVersion",
            "publishVariableVersion",
            "getVariableImpact",
            "validationReport",
            "risk:variable:publish",
        ]) {
            expect(variable).toContain(token);
        }
    });

    it("策略编辑器覆盖优先级、互斥组、决策表矩阵、决策树、子策略、分层处置、实验与双人审批", () => {
        const strategy = readView("strategy/index.vue");
        for (const token of [
            "appendStrategyNode",
            "inspectStrategyDefinition",
            "DECISION_TABLE",
            "DECISION_TREE",
            "SUB_STRATEGY",
            "mutexGroups",
            "dispositionCodes",
            "experimentList",
            "requiredApprovals",
            "secondApprover",
            "validateReleaseApprovalForm",
            "risk:operations:experiment",
        ]) {
            expect(strategy).toContain(token);
        }
    });

    it("新增反欺诈、内部勾结、名单证据、运营看板/回放/成本页面覆盖权限与只读隔离标识", () => {
        const fraud = readView("fraud/index.vue");
        for (const token of [
            "confirmFraud",
            "listInsiderAlerts",
            "risk:fraud:confirm",
            "risk:insider:review",
            "maskSensitiveValue",
            "insiderReviewForm.result",
            "DISMISSED",
            "CONFIRMED_FRAUD",
        ])
            expect(fraud).toContain(token);
        const insider = readView("insider/index.vue");
        for (const token of [
            "listInsiderAlerts",
            "risk:insider:query",
            "sensitiveMasked",
            "reviewStatusMap",
            "samples",
        ])
            expect(insider).toContain(token);
        const blacklist = readView("blacklist/index.vue");
        for (const token of [
            "explainListEntry",
            "evaluateListMonitor",
            "saveInstitutionDim",
            "approveListEntry",
            "submitListAppeal",
            "risk:blacklist:appeal",
            "risk:blacklist:approve",
            "decisionTime",
            "listCategory",
            "appealStatus",
        ])
            expect(blacklist).toContain(token);
        const riskList = readView("list/index.vue");
        for (const token of [
            "listTypeOptions",
            "sourceTypeOptions",
            "subjectTypeOptions",
            "sourceType: \"MANUAL\"",
            "strategyAction: \"MANUAL\"",
            "entryStatusOptions",
            "entryStatusLabel",
        ])
            expect(riskList).toContain(token);
        const operations = readView("operations/index.vue");
        for (const token of [
            "getFunnelDashboard",
            "getAssetQuality",
            "getContributionAnalysis",
            "replayBatch",
            "getExternalCost",
            "createMetricDefinition",
            "productionAffected",
            "externalDataQueried",
            "risk:operations:replay",
            "risk:operations:metric",
        ]) {
            expect(operations).toContain(token);
        }
    });

    it("新增样本标签、模型监控、挑战者与告警闭环页面覆盖脱敏、成熟度与处理人审计", () => {
        const sample = readView("sample-label/index.vue");
        for (const token of [
            "listRiskSample",
            "listYDef",
            "listSampleLabel",
            "matureSampleLabels",
            "applyRejectInference",
            "snapshotHash",
            "businessDefinition",
            "goodDefinition",
            "badDefinition",
            "risk:sample:list",
            "risk:sample:label",
        ])
            expect(sample).toContain(token);
        const monitor = readView("model-monitor/index.vue");
        for (const token of [
            "autoMonitorModelVersion",
            "listModelMonitorReports",
            "evaluateModelChallenger",
            "approveModelChallengerPromotion",
            "exitModelChallenger",
            "evaluationTaskRequired",
            "sensitiveMasked",
            "risk:monitor:query",
            "risk:model:challenger",
            "risk:model:explain",
        ])
            expect(monitor).toContain(token);
        const alert = readView("alert/index.vue");
        for (const token of [
            "confirmAlert",
            "locateAlert",
            "handleAlert",
            "recoverAlert",
            "reviewAlert",
            "closureHistory",
            "confirmedByName",
            "reviewedByName",
            "alertLevelOptions",
            "alertStatusOptions",
            "receiptStatusMap",
        ])
            expect(alert).toContain(token);
        const model = readView("model/index.vue");
        for (const token of ["rejectModelVersion", "standbyModelVersion"])
            expect(model).toContain(token);
    });

    it("模型、复审、预警和名单覆盖验证部署、双人复核、脱敏及真实回执", () => {
        const model = readView("model/index.vue");
        for (const token of [
            "addModelValidation",
            "approveModelVersion",
            "deployModelVersion",
            "independentFlag",
            "artifactHash",
            "trainingStartTime",
            "trainingEndTime",
            "ML_SERVICE",
            "retireModelVersion",
            "risk:model:deploy",
        ])
            expect(model).toContain(token);
        const review = readView("review/index.vue");
        for (const token of [
            "secondReview",
            "reviewSubmissionErrors",
            "PENDING_SECOND_REVIEW",
            "risk:review:sensitive",
            "maskSensitiveValue",
            "separationCheckStatus",
            "actionTypeMap",
            "checkStatusMap",
            "resultLabel",
            "riskLevelLabel",
        ])
            expect(review).toContain(token);
        const alert = readView("alert/index.vue");
        for (const token of [
            "retryRiskAction",
            "reconcileRiskAction",
            "actionRequestId",
            "creditRejectReason",
            "creditStatus",
            "actionStatus",
        ])
            expect(alert).toContain(token);
        const list = readView("list/index.vue");
        for (const token of [
            "risk:list:sensitive",
            "maskSensitiveValue",
            "effectiveTime",
            "expireTime",
            "listVersion",
        ])
            expect(list).toContain(token);
    });

    it("样本标签后台只暴露受控运维并提交完整拒绝推断契约", () => {
        const sample = readView("sample-label/index.vue");
        for (const removed of [
            "登记样本",
            "登记标签",
            "deleteSampleLabels",
            "addSampleLabel",
            "addRiskSample",
            "window.prompt",
            "WEIGHTING",
            "确认删除标签",
        ]) {
            expect(sample).not.toContain(removed);
        }
        for (const token of [
            "维护样本备注",
            "openInvalidateDialog",
            "invalidateReason",
            "rejectInferenceForm",
            "weightVersion",
            "samplingRate",
            "inferredBadRate",
            "inverseMillsLambda",
            "openLabelHistory",
            "getSampleLabelHistory",
            "labelStatusOptions",
            "scope.row.yStatus === 'DRAFT'",
            "handleLabelQuery",
            "labelTotal",
        ]) {
            expect(sample).toContain(token);
        }
    });
});
