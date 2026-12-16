package com.folypay.risk.core.rule;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.List;

/**
 * 对一个变量执行的类型化比较条件。
 *
 * @param variableCode 变量编码
 * @param valueType    变量及操作数类型
 * @param operator     固定比较操作符
 * @param operands     操作数；IN 使用集合，BETWEEN 使用下界和上界，空值判断不使用操作数
 */
public record ComparisonCondition(String variableCode, ValueType valueType, ConditionOperator operator,
                                  List<?> operands) implements Condition {

    public ComparisonCondition {
        if (variableCode == null || variableCode.isBlank()) {
            throw new ConditionEvaluationException("条件变量编码不能为空");
        }
        if (valueType == null) {
            throw new ConditionEvaluationException("变量类型不能为空，变量: " + variableCode);
        }
        if (operator == null) {
            throw new ConditionEvaluationException("条件操作符不能为空，变量: " + variableCode);
        }
        if (!operator.supports(valueType)) {
            throw new ConditionEvaluationException(operator + " 不支持 " + valueType + " 类型，变量: " + variableCode);
        }
        if (operands == null) {
            throw new ConditionEvaluationException("操作数列表不能为 null，变量: " + variableCode);
        }
        validateArity(variableCode, operator, operands);
        List<Object> converted = new ArrayList<>(operands.size());
        for (Object operand : operands) {
            converted.add(ConditionTypeConverter.convert(operand, valueType, variableCode, "条件操作数"));
        }
        if (operator == ConditionOperator.BETWEEN
            && ConditionTypeConverter.compare(valueType, converted.get(0), converted.get(1)) > 0) {
            throw new ConditionEvaluationException("BETWEEN 下界不能大于上界，变量: " + variableCode);
        }
        operands = Collections.unmodifiableList(converted);
    }

    /**
     * 创建单操作数条件。
     *
     * @param variableCode 变量编码
     * @param valueType    变量类型
     * @param operator     比较操作符
     * @param operand      操作数
     * @return 比较条件
     */
    public static ComparisonCondition of(String variableCode, ValueType valueType,
                                         ConditionOperator operator, Object operand) {
        return new ComparisonCondition(variableCode, valueType, operator, Collections.singletonList(operand));
    }

    /**
     * 创建集合条件。
     *
     * @param variableCode 变量编码
     * @param valueType    变量类型
     * @param operator     IN 或 NOT_IN
     * @param operands     集合操作数
     * @return 比较条件
     */
    public static ComparisonCondition set(String variableCode, ValueType valueType,
                                          ConditionOperator operator, Collection<?> operands) {
        if (operator != ConditionOperator.IN && operator != ConditionOperator.NOT_IN) {
            throw new ConditionEvaluationException("集合条件仅支持 IN/NOT_IN，变量: " + variableCode);
        }
        return new ComparisonCondition(variableCode, valueType, operator,
            operands == null ? null : new ArrayList<>(operands));
    }

    /**
     * 创建闭区间条件。
     *
     * @param variableCode 变量编码
     * @param valueType    变量类型
     * @param lower        下界
     * @param upper        上界
     * @return 比较条件
     */
    public static ComparisonCondition between(String variableCode, ValueType valueType,
                                              Object lower, Object upper) {
        return new ComparisonCondition(variableCode, valueType, ConditionOperator.BETWEEN,
            Arrays.asList(lower, upper));
    }

    /**
     * 创建空值判断条件。
     *
     * @param variableCode 变量编码
     * @param valueType    变量类型
     * @param operator     IS_NULL 或 IS_NOT_NULL
     * @return 比较条件
     */
    public static ComparisonCondition nullCheck(String variableCode, ValueType valueType,
                                                ConditionOperator operator) {
        if (operator != ConditionOperator.IS_NULL && operator != ConditionOperator.IS_NOT_NULL) {
            throw new ConditionEvaluationException("空值条件仅支持 IS_NULL/IS_NOT_NULL，变量: " + variableCode);
        }
        return new ComparisonCondition(variableCode, valueType, operator, List.of());
    }

    private static void validateArity(String variableCode, ConditionOperator operator, List<?> operands) {
        int size = operands.size();
        boolean valid = switch (operator) {
            case IS_NULL, IS_NOT_NULL -> size == 0;
            case IN, NOT_IN -> size > 0;
            case BETWEEN -> size == 2;
            case EQ, NE, GT, GE, LT, LE -> size == 1;
        };
        if (!valid) {
            throw new ConditionEvaluationException(operator + " 的操作数数量非法: " + size
                + "，变量: " + variableCode);
        }
    }
}
