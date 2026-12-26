import type { RiskReviewDecisionForm, RiskReviewTaskVO, RiskId } from "@/api/risk/review/types";
import type {
    RiskStrategyReleaseForm,
    StrategyDefinitionInsight,
    StrategyRegressionSample,
} from "@/api/risk/strategy/types";
import type { RiskVariableVersionForm } from "@/api/risk/variable/types";

interface StrategyDefinitionNode {
    nodeCode?: string;
    nodeId?: string;
    nodeType?: string;
    upstreamCodes?: string[] | string;
    priority?: number | string;
    mutexGroup?: string;
    configJson?: unknown;
    configuration?: Record<string, unknown>;
    outputConfig?: unknown;
    [key: string]: unknown;
}

interface StrategyDefinitionEdge {
    fromNodeId?: string;
    toNodeId?: string;
    fromNodeCode?: string;
    toNodeCode?: string;
    condition?: unknown;
}

interface StrategyDefinitionLike {
    nodes?: StrategyDefinitionNode[];
    edges?: StrategyDefinitionEdge[];
    entryNodeId?: string;
    [key: string]: unknown;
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
    let definition: StrategyDefinitionLike;
    try {
        definition = JSON.parse(definitionJson);
    } catch {
        return ["策略定义必须是合法 JSON"];
    }
    if (!definition || !Array.isArray(definition.nodes) || definition.nodes.length === 0) {
        return ["策略定义至少包含一个节点"];
    }

    const upstreamMap = new Map<string, string[]>();
    const edgeUpstreams = new Map<string, string[]>();
    (definition.edges || []).forEach((edge) => {
        const from = edge.fromNodeId || edge.fromNodeCode;
        const to = edge.toNodeId || edge.toNodeCode;
        if (!from || !to) return;
        edgeUpstreams.set(to, [...(edgeUpstreams.get(to) || []), from]);
    });
    definition.nodes.forEach((node, index) => {
        const code = (node.nodeCode || node.nodeId)?.trim();
        if (!code) {
            errors.push(`第 ${index + 1} 个节点缺少 nodeId/nodeCode`);
            return;
        }
        if (upstreamMap.has(code)) errors.push(`节点编码 ${code} 重复`);
        try {
            const declared = node.upstreamCodes
                ? parseUpstreamCodes(node.upstreamCodes)
                : edgeUpstreams.get(code) || [];
            upstreamMap.set(code, [...new Set(declared)]);
        } catch (error) {
            errors.push(`节点 ${code}: ${(error as Error).message}`);
        }
        const configuration =
            node.configuration && typeof node.configuration === "object"
                ? node.configuration
                : node.configJson && typeof node.configJson === "object"
                  ? (node.configJson as Record<string, unknown>)
                  : {};
        const priority = node.priority ?? configuration.priority;
        if (priority !== undefined && priority !== null && priority !== "") {
            const numericPriority = Number(priority);
            if (!Number.isFinite(numericPriority)) {
                errors.push(`节点 ${code} 的 priority 必须为数值`);
            }
        }
        if (node.mutexGroup !== undefined && typeof node.mutexGroup !== "string") {
            errors.push(`节点 ${code} 的 mutexGroup 必须为字符串`);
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


const asRecord = (value: unknown): Record<string, unknown> =>
    value && typeof value === "object" && !Array.isArray(value)
        ? (value as Record<string, unknown>)
        : {};

const collectDispositionCodes = (value: unknown, result: Set<string>) => {
    if (Array.isArray(value)) {
        value.forEach((item) => collectDispositionCodes(item, result));
        return;
    }
    const record = asRecord(value);
    if (typeof record.code === "string" && record.code.trim()) {
        if (record.priority !== undefined || record.description !== undefined) {
            result.add(record.code.trim());
        }
    }
    Object.values(record).forEach((item) => {
        if (typeof item === "object") collectDispositionCodes(item, result);
    });
};

/** 汇总策略 DAG 中的优先级、互斥组、决策表、决策树、子策略与分层处置，便于编辑和发布前核对。 */
export const inspectStrategyDefinition = (
    definitionJson: string,
): { insight?: StrategyDefinitionInsight; errors: string[] } => {
    const errors = validateStrategyDefinition(definitionJson);
    if (errors.length) return { errors };
    let definition: StrategyDefinitionLike;
    try {
        definition = JSON.parse(definitionJson);
    } catch {
        return { errors: ["策略定义必须是合法 JSON"] };
    }
    const nodes = definition.nodes || [];
    const priorities: StrategyDefinitionInsight["priorities"] = [];
    const mutexGroups = new Set<string>();
    const subStrategies: string[] = [];
    const dispositionCodes = new Set<string>();
    let decisionTreeNodeCount = 0;
    let treeBranchCount = 0;
    let matrixTableCount = 0;
    let tieredDispositionNodes = 0;
    nodes.forEach((node) => {
        const code = (node.nodeCode || node.nodeId || "").trim();
        const configuration = {
            ...asRecord(node.configJson),
            ...asRecord(node.configuration),
        };
        const rules = Array.isArray(configuration.rules) ? configuration.rules : [];
        rules.forEach((rule) => {
            const record = asRecord(rule);
            const priority =
                record.priority !== undefined ? Number(record.priority) : Number(node.priority ?? 0);
            const mutexGroup =
                typeof record.mutexGroup === "string"
                    ? record.mutexGroup
                    : typeof node.mutexGroup === "string"
                      ? node.mutexGroup
                      : undefined;
            if (record.priority !== undefined || rule !== undefined) {
                priorities.push({
                    nodeCode: `${code}${record.ruleCode ? `:${String(record.ruleCode)}` : ""}`,
                    priority: Number.isFinite(priority) ? priority : undefined,
                    mutexGroup,
                });
            }
            if (mutexGroup?.trim()) mutexGroups.add(mutexGroup.trim());
            if (Array.isArray(record.dispositions) && record.dispositions.length) {
                tieredDispositionNodes++;
                collectDispositionCodes(record.dispositions, dispositionCodes);
            }
        });
        if (node.priority !== undefined && !rules.length) {
            priorities.push({
                nodeCode: code,
                priority: Number(node.priority),
                mutexGroup: typeof node.mutexGroup === "string" ? node.mutexGroup : undefined,
            });
        }
        if (typeof node.mutexGroup === "string" && node.mutexGroup.trim()) {
            mutexGroups.add(node.mutexGroup.trim());
        }
        if (node.nodeType === "DECISION_TABLE") {
            const columns = configuration.columns || configuration.matrixColumns;
            const rows = configuration.rows || configuration.matrixRows;
            if (Array.isArray(columns) && Array.isArray(rows)) matrixTableCount++;
        }
        if (node.nodeType === "DECISION_TREE") {
            decisionTreeNodeCount++;
            const treeNodes = configuration.nodes;
            if (Array.isArray(treeNodes)) {
                treeBranchCount += treeNodes.length;
            } else if (treeNodes && typeof treeNodes === "object") {
                treeBranchCount += Object.keys(treeNodes).length;
            } else {
                treeBranchCount += Array.isArray(configuration.branches)
                    ? configuration.branches.length
                    : 0;
            }
        }
        if (node.nodeType === "SUB_STRATEGY") {
            const reference =
                configuration.subStrategyCode ||
                configuration.strategyCode ||
                configuration.subStrategyVersion ||
                configuration.version ||
                (asRecord(configuration.definition).strategyId as string) ||
                "inline";
            subStrategies.push(
                `${code} -> ${String(configuration.subStrategyCode || configuration.strategyCode || reference)}`,
            );
        }
    });
    return {
        errors: [],
        insight: {
            nodeCount: nodes.length,
            ruleNodes: nodes.filter((node) => node.nodeType === "RULE_SET").length,
            decisionTableNodes: nodes.filter((node) => node.nodeType === "DECISION_TABLE").length,
            decisionTreeNodeCount,
            subStrategyNodes: nodes.filter((node) => node.nodeType === "SUB_STRATEGY").length,
            tieredDispositionNodes,
            priorities,
            mutexGroups: [...mutexGroups],
            matrixTableCount,
            subStrategies,
            treeBranchCount,
            dispositionCodes: [...dispositionCodes],
        },
    };
};

/** 生成与后端 StrategyDefinitionCodec 一致的节点模板，用于页面可视化插入后仍走服务端编译校验。 */
export const buildStrategyNode = (
    nodeType:
        | "RULE_SET"
        | "DECISION_TABLE"
        | "DECISION_TREE"
        | "SUB_STRATEGY"
        | "LIMIT"
        | "PRICING",
    nodeId: string,
) => {
    if (nodeType === "DECISION_TABLE") {
        return {
            nodeId,
            nodeType,
            configuration: {
                columns: [
                    { code: "score", variableCode: "bureau_score", operator: "LT", valueType: "DECIMAL" },
                    { code: "overdue", variableCode: "overdue_days", operator: "GE", valueType: "DECIMAL" },
                ],
                rows: [
                    {
                        rowNo: 1,
                        priority: 100,
                        mutexGroup: `${nodeId}_MUTEX`,
                        cells: { score: 600, overdue: 0 },
                        output: {
                            ruleCode: `${nodeId}_R1`,
                            ruleName: "高风险拒绝",
                            action: "REJECT",
                            reasonCode: "TABLE_REJECT",
                        },
                    },
                    {
                        rowNo: 2,
                        priority: 10,
                        defaultRow: true,
                        output: {
                            ruleCode: `${nodeId}_DEFAULT`,
                            ruleName: "默认通过",
                            action: "PASS",
                            reasonCode: "TABLE_DEFAULT",
                        },
                    },
                ],
            },
        };
    }
    if (nodeType === "DECISION_TREE") {
        return {
            nodeId,
            nodeType,
            configuration: {
                root: "root",
                nodes: {
                    root: {
                        nodeId: "root",
                        variableCode: "bureau_score",
                        operator: "LT",
                        value: 550,
                        branches: [
                            {
                                value: true,
                                target: "reject_leaf",
                                node: {
                                    nodeId: "reject_leaf",
                                    ruleCode: `${nodeId}_REJECT`,
                                    ruleName: "低分拒绝",
                                    action: "REJECT",
                                    reasonCode: "TREE_LOW_SCORE",
                                },
                            },
                            { value: false, target: "pass_leaf" },
                        ],
                    },
                    pass_leaf: {
                        nodeId: "pass_leaf",
                        ruleCode: `${nodeId}_PASS`,
                        ruleName: "标准通过",
                        action: "PASS",
                        reasonCode: "TREE_PASS",
                    },
                },
            },
        };
    }
    if (nodeType === "SUB_STRATEGY") {
        return {
            nodeId,
            nodeType,
            configuration: {
                strategyCode: "SUB_STRATEGY_CODE",
                version: "V1",
                onFailure: "MANUAL",
            },
        };
    }
    if (nodeType === "RULE_SET") {
        return {
            nodeId,
            nodeType,
            configuration: {
                rules: [
                    {
                        ruleCode: `${nodeId}_R1`,
                        ruleName: "多头加验",
                        priority: 100,
                        mutexGroup: `${nodeId}_MUTEX`,
                        hardStopFlag: false,
                        condition: {
                            kind: "COMPARISON",
                            variableCode: "multi_institution_count_30d",
                            valueType: "DECIMAL",
                            operator: "GE",
                            operands: [4],
                        },
                        action: "MANUAL",
                        reasonCode: "MULTI_BORROWING",
                        dispositions: [
                            {
                                code: "STEP_UP",
                                priority: 10,
                                description: "加验活体与人脸",
                                requiredVerifications: ["LIVENESS", "FACE_MATCH"],
                            },
                            {
                                code: "REDUCE_LIMIT",
                                priority: 20,
                                description: "降额并缩短期限",
                                parameters: { amount: 3000, term: 6 },
                            },
                        ],
                    },
                ],
            },
        };
    }
    if (nodeType === "LIMIT") {
        return {
            nodeId,
            nodeType,
            configuration: { amountVariable: "applyAmount", limitVariable: "riskAmountLimit" },
        };
    }
    return {
        nodeId,
        nodeType,
        configuration: {
            baseRateVariable: "baseRate",
            riskPremiumVariable: "riskPremium",
        },
    };
};

/** 可视化插入节点并自动从上一节点补齐边，避免新节点不可达。 */
export const appendStrategyNode = (
    definitionJson: string,
    nodeType: Parameters<typeof buildStrategyNode>[0],
    nodeId: string,
): { definitionJson?: string; error?: string } => {
    if (!nodeId.trim()) return { error: "节点编码不能为空" };
    let definition: StrategyDefinitionLike;
    try {
        definition = definitionJson.trim() ? JSON.parse(definitionJson) : { nodes: [], edges: [] };
    } catch {
        return { error: "策略定义必须是合法 JSON" };
    }
    const nodes = Array.isArray(definition.nodes) ? [...definition.nodes] : [];
    const edges = Array.isArray(definition.edges) ? [...definition.edges] : [];
    if (nodes.some((node) => (node.nodeId || node.nodeCode) === nodeId)) {
        return { error: `节点编码 ${nodeId} 已存在` };
    }
    nodes.push(buildStrategyNode(nodeType, nodeId));
    if (!definition.entryNodeId && nodes.length === 1) definition.entryNodeId = nodeId;
    if (edges.length || nodes.length > 1) {
        const previous = nodes[nodes.length - 2];
        const previousId = previous?.nodeId || previous?.nodeCode;
        if (previousId && !edges.some((edge) => edge.toNodeId === nodeId)) {
            edges.push({ fromNodeId: previousId, toNodeId: nodeId });
        }
    }
    definition.nodes = nodes;
    definition.edges = edges;
    return { definitionJson: JSON.stringify(definition, null, 2) };
};

/** 双人审批前校验发布申请必备字段，服务端仍会再次校验提交人不能自审。 */
export const validateReleaseApprovalForm = (
    form: RiskStrategyReleaseForm,
    approver?: string,
): string[] => {
    const errors = validateReleaseForm(form);
    if (!form.submitter?.trim()) errors.push("发布提交人不能为空");
    if (form.requiredApprovals === 2 && approver && approver.trim() === form.submitter.trim()) {
        errors.push("双人审批的第一审批人不能与提交人相同");
    }
    if (form.requiredApprovals !== undefined && ![1, 2].includes(form.requiredApprovals)) {
        errors.push("所需审批人数仅支持1或2");
    }
    return [...new Set(errors)];
};
