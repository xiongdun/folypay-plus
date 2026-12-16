package com.folypay.risk.core.rule;

import java.util.Map;

/**
 * 结构化条件树求值器，不解析或执行 SQL、SpEL 及任意脚本。
 */
public final class ConditionEvaluator {

    /**
     * 按变量快照求值。除空值操作符外，变量缺失或为 null 时结果均为 false。
     *
     * @param condition 条件树
     * @param variables 变量快照
     * @return 条件是否成立
     */
    public boolean evaluate(Condition condition, Map<String, ?> variables) {
        if (condition == null) {
            throw new ConditionEvaluationException("条件树不能为 null");
        }
        Map<String, ?> context = variables == null ? Map.of() : variables;
        if (condition instanceof LogicalCondition logical) {
            return evaluateLogical(logical, context);
        }
        return evaluateComparison((ComparisonCondition) condition, context);
    }

    private boolean evaluateLogical(LogicalCondition condition, Map<String, ?> variables) {
        return switch (condition.operator()) {
            case ALL -> {
                for (Condition child : condition.children()) {
                    if (!evaluate(child, variables)) {
                        yield false;
                    }
                }
                yield true;
            }
            case ANY -> {
                for (Condition child : condition.children()) {
                    if (evaluate(child, variables)) {
                        yield true;
                    }
                }
                yield false;
            }
            case NOT -> !evaluate(condition.children().get(0), variables);
        };
    }

    private boolean evaluateComparison(ComparisonCondition condition, Map<String, ?> variables) {
        Object actualValue = variables.get(condition.variableCode());
        if (condition.operator() == ConditionOperator.IS_NULL) {
            return actualValue == null;
        }
        if (condition.operator() == ConditionOperator.IS_NOT_NULL) {
            return actualValue != null;
        }
        if (actualValue == null) {
            return false;
        }
        Object convertedActual = ConditionTypeConverter.convert(actualValue, condition.valueType(),
            condition.variableCode(), "变量值");
        return switch (condition.operator()) {
            case EQ -> compare(condition, convertedActual, condition.operands().get(0)) == 0;
            case NE -> compare(condition, convertedActual, condition.operands().get(0)) != 0;
            case GT -> compare(condition, convertedActual, condition.operands().get(0)) > 0;
            case GE -> compare(condition, convertedActual, condition.operands().get(0)) >= 0;
            case LT -> compare(condition, convertedActual, condition.operands().get(0)) < 0;
            case LE -> compare(condition, convertedActual, condition.operands().get(0)) <= 0;
            case IN -> in(condition, convertedActual);
            case NOT_IN -> !in(condition, convertedActual);
            case BETWEEN -> compare(condition, convertedActual, condition.operands().get(0)) >= 0
                && compare(condition, convertedActual, condition.operands().get(1)) <= 0;
            case IS_NULL, IS_NOT_NULL -> throw new ConditionEvaluationException("空值操作符求值状态非法");
        };
    }

    private boolean in(ComparisonCondition condition, Object actualValue) {
        for (Object operand : condition.operands()) {
            if (compare(condition, actualValue, operand) == 0) {
                return true;
            }
        }
        return false;
    }

    private int compare(ComparisonCondition condition, Object left, Object right) {
        return ConditionTypeConverter.compare(condition.valueType(), left, right);
    }
}
