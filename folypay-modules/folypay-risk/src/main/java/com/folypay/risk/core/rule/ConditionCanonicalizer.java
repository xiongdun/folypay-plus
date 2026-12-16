package com.folypay.risk.core.rule;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * 将条件树转换为稳定、无运行时的规范化结构，供策略制品哈希使用。
 */
public final class ConditionCanonicalizer {

    private ConditionCanonicalizer() {
    }

    /**
     * 创建规范化条件结构。
     *
     * @param condition 条件树
     * @return 仅含字符串、布尔值、列表和有序 Map 的结构
     */
    public static Map<String, Object> canonicalize(Condition condition) {
        if (condition == null) {
            throw new ConditionEvaluationException("不能规范化 null 条件");
        }
        Map<String, Object> result = new TreeMap<>();
        if (condition instanceof LogicalCondition logical) {
            result.put("kind", "LOGICAL");
            result.put("operator", logical.operator().name());
            List<Object> children = new ArrayList<>(logical.children().size());
            for (Condition child : logical.children()) {
                children.add(canonicalize(child));
            }
            result.put("children", children);
            return result;
        }
        ComparisonCondition comparison = (ComparisonCondition) condition;
        result.put("kind", "COMPARISON");
        result.put("variableCode", comparison.variableCode());
        result.put("valueType", comparison.valueType().name());
        result.put("operator", comparison.operator().name());
        List<String> operands = new ArrayList<>(comparison.operands().size());
        for (Object operand : comparison.operands()) {
            operands.add(canonicalOperand(comparison.valueType(), operand));
        }
        result.put("operands", operands);
        return result;
    }

    private static String canonicalOperand(ValueType valueType, Object operand) {
        return switch (valueType) {
            case DECIMAL -> ((BigDecimal) operand).stripTrailingZeros().toPlainString();
            case DATETIME -> ((LocalDateTime) operand).format(DateTimeFormatter.ISO_LOCAL_DATE_TIME);
            case STRING, INTEGER, BOOLEAN -> operand.toString();
        };
    }
}
