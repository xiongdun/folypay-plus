import type { RiskReviewDecisionForm, RiskReviewTaskVO, RiskId } from "@/api/risk/review/types";
import type { RiskStrategyReleaseForm, StrategyRegressionSample } from "@/api/risk/strategy/types";
import type { RiskVariableVersionForm } from "@/api/risk/variable/types";

interface StrategyDefinitionNode {
    nodeCode?: string;
    upstreamCodes?: string[] | string;
}

/** 前端仅做展示层脱敏，原始数据访问仍由服务端权限控制。 */
export const maskSensitiveValue = (
    value: unknown,
    sensitiveLevel?: string,
    granted = false,
): string => {
    if (value === undefined || value === null || value === "") return "-";
    if (
        granted ||
        !sensitiveLevel ||
        ["PUBLIC", "LOW", "NONE"].includes(sensitiveLevel.toUpperCase())
    ) {
        return String(value);
    }
    return "******";
};

const parseUpstreamCodes = (value: StrategyDefinitionNode["upstreamCodes"]): string[] => {
    if (Array.isArray(value)) return value;
    if (!value) return [];
    const parsed = JSON.parse(value);
    if (!Array.isArray(parsed) || parsed.some((item) => typeof item !== "string")) {
        throw new Error("upstreamCodes 必须是字符串数组");
    }
    return parsed;
};

/** 在调用服务端编译前，阻止空节点、重复编码、未知依赖和明显循环。 */
export const validateStrategyDefinition = (definitionJson: string): string[] => {
    const errors: string[] = [];
    let definition: { nodes?: StrategyDefinitionNode[] };
    try {
        definition = JSON.parse(definitionJson);
    } catch {
        return ["策略定义必须是合法 JSON"];
    }
    if (!definition || !Array.isArray(definition.nodes) || definition.nodes.length === 0) {
        return ["策略定义至少包含一个节点"];
    }

    const upstreamMap = new Map<string, string[]>();
    definition.nodes.forEach((node, index) => {
        const code = node.nodeCode?.trim();
        if (!code) {
            errors.push(`第 ${index + 1} 个节点缺少 nodeCode`);
            return;
        }
        if (upstreamMap.has(code)) errors.push(`节点编码 ${code} 重复`);
        try {
            upstreamMap.set(code, parseUpstreamCodes(node.upstreamCodes));
        } catch (error) {
            errors.push(`节点 ${code}: ${(error as Error).message}`);
        }
    });

    for (const [code, upstreamCodes] of upstreamMap) {
        upstreamCodes.forEach((upstream) => {
            if (!upstreamMap.has(upstream)) errors.push(`节点 ${code} 引用了未知上游 ${upstream}`);
        });
    }

    const visiting = new Set<string>();
    const visited = new Set<string>();
    const visit = (code: string, path: string[]) => {
        if (visiting.has(code)) {
            errors.push(`检测到循环依赖: ${[...path, code].join(" -> ")}`);
            return;
        }
        if (visited.has(code)) return;
        visiting.add(code);
        (upstreamMap.get(code) || []).forEach((upstream) => {
            if (upstreamMap.has(upstream)) visit(upstream, [...path, code]);
        });
        visiting.delete(code);
        visited.add(code);
    };
    upstreamMap.forEach((_, code) => visit(code, []));
    return [...new Set(errors)];
};

export const validateReleaseForm = (form: RiskStrategyReleaseForm): string[] => {
    const errors: string[] = [];
    if (
        form.releaseMode === "GRAY" &&
        (form.trafficRate === undefined || form.trafficRate <= 0 || form.trafficRate > 100)
    ) {
        errors.push("灰度流量比例必须大于 0 且不超过 100");
    }
    for (const [field, value] of [
        ["路由规则", form.routeRuleJson],
        ["护栏配置", form.guardrailJson],
    ] as const) {
        if (!value) continue;
        try {
            JSON.parse(value);
        } catch {
            errors.push(`${field}必须是合法 JSON`);
        }
    }
    return errors;
};

export const parseRegressionSamples = (
    json: string,
): { samples: StrategyRegressionSample[]; error?: string } => {
    try {
        const samples = JSON.parse(json);
        if (!Array.isArray(samples) || samples.length === 0)
            return { samples: [], error: "至少需要一个历史回归样本" };
        const invalid = samples.some(
            (sample) =>
                !sample?.sampleId ||
                typeof sample.variables !== "object" ||
                !Array.isArray(sample.expectedNodeIds),
        );
        if (invalid)
            return {
                samples: [],
                error: "每个样本必须包含 sampleId、variables 和 expectedNodeIds",
            };
        return { samples };
    } catch {
        return { samples: [], error: "回归样本必须是合法 JSON 数组" };
    }
};

export const validateVariableVersion = (form: RiskVariableVersionForm): string[] => {
    const errors: string[] = [];
    if (form.windowType !== "NONE" && (!form.windowValue || form.windowValue <= 0))
        errors.push("统计窗口长度必须大于 0");
    if (form.consistencyTolerance !== undefined && form.consistencyTolerance < 0)
        errors.push("离在线允许误差不能小于 0");
    if (
        form.nullRateThreshold !== undefined &&
        (form.nullRateThreshold < 0 || form.nullRateThreshold > 1)
    ) {
        errors.push("空值率护栏必须在 0 到 1 之间");
    }
    if (form.driftThreshold !== undefined && form.driftThreshold < 0)
        errors.push("分布漂移护栏不能小于 0");
    if (form.calcLogic) {
        try {
            JSON.parse(form.calcLogic);
        } catch {
            errors.push("计算口径必须是合法 JSON");
        }
    }
    return errors;
};

/** 双人复核和不可覆盖硬限制的前端交互门禁，服务端仍需重复校验。 */
export const reviewSubmissionErrors = (
    task: RiskReviewTaskVO,
    form: RiskReviewDecisionForm,
    operatorId: RiskId,
    phase: "FIRST" | "SECOND" = "FIRST",
): string[] => {
    const errors: string[] = [];
    if (!form.reasonCode.trim()) errors.push("理由码不能为空");
    if (!form.opinion.trim()) errors.push("复审意见不能为空");
    if (
        phase === "FIRST" &&
        form.overrideMachine &&
        form.result === "PASS" &&
        task.hardLimitFlag === "Y"
    ) {
        errors.push("合规硬限制不允许人工推翻为通过");
    }
    if (phase === "SECOND") {
        if (!task.firstReviewerId) errors.push("首次复审人缺失，不能执行双人复核");
        if (String(task.firstReviewerId) === String(operatorId))
            errors.push("复审人与复核人必须岗位分离，不能自审自批");
        if (task.taskStatus !== "PENDING_SECOND_REVIEW") errors.push("当前任务不在待双人复核状态");
    }
    return errors;
};
