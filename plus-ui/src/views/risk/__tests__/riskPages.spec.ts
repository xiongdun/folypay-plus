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

    it("模型、复审、预警和名单覆盖验证部署、双人复核、脱敏及真实回执", () => {
        const model = readView("model/index.vue");
        for (const token of [
            "addModelValidation",
            "approveModelVersion",
            "deployModelVersion",
            "independentFlag",
            "artifactHash",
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
});
