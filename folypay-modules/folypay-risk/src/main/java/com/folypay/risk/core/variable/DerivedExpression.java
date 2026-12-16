package com.folypay.risk.core.variable;

import java.math.BigDecimal;
import java.math.MathContext;
import java.util.Map;

/**
 * 受约束的派生计算表达式，只支持常量、上游引用和四种十进制运算。
 */
public sealed interface DerivedExpression {

    BigDecimal evaluate(Map<String, ResolvedVariable> dependencies);

    record Constant(BigDecimal value) implements DerivedExpression {
        public Constant {
            if (value == null) {
                throw new IllegalArgumentException("派生常量不能为空");
            }
        }

        @Override
        public BigDecimal evaluate(Map<String, ResolvedVariable> dependencies) {
            return value;
        }
    }

    record Reference(String variableCode) implements DerivedExpression {
        public Reference {
            if (variableCode == null || variableCode.isBlank()) {
                throw new IllegalArgumentException("派生引用变量不能为空");
            }
        }

        @Override
        public BigDecimal evaluate(Map<String, ResolvedVariable> dependencies) {
            ResolvedVariable variable = dependencies.get(variableCode);
            if (variable == null || variable.missing()) {
                throw new VariableResolutionException("派生依赖未就绪: " + variableCode);
            }
            if (variable.value() instanceof BigDecimal decimal) {
                return decimal;
            }
            if (variable.value() instanceof Number number) {
                return new BigDecimal(number.toString());
            }
            if (variable.value() instanceof String text) {
                return new BigDecimal(text.trim());
            }
            throw new VariableResolutionException("派生依赖不是数值: " + variableCode);
        }
    }

    record Binary(Operator operator, DerivedExpression left, DerivedExpression right) implements DerivedExpression {
        public Binary {
            if (operator == null || left == null || right == null) {
                throw new IllegalArgumentException("二元派生表达式不完整");
            }
        }

        @Override
        public BigDecimal evaluate(Map<String, ResolvedVariable> dependencies) {
            BigDecimal leftValue = left.evaluate(dependencies);
            BigDecimal rightValue = right.evaluate(dependencies);
            return switch (operator) {
                case ADD -> leftValue.add(rightValue, MathContext.DECIMAL128);
                case SUBTRACT -> leftValue.subtract(rightValue, MathContext.DECIMAL128);
                case MULTIPLY -> leftValue.multiply(rightValue, MathContext.DECIMAL128);
                case DIVIDE -> leftValue.divide(rightValue, MathContext.DECIMAL128);
            };
        }
    }

    enum Operator {
        ADD,
        SUBTRACT,
        MULTIPLY,
        DIVIDE
    }
}
