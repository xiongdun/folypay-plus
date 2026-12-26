package com.folypay.risk.core.variable;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 将受控 JSON 解析为函数树，并输出非法函数所在位置，禁止任意表达式。
 */
public final class DerivedExpressionParser {

    private DerivedExpressionParser() {
    }

    /** 解析根表达式。 */
    public static DerivedExpression parse(Object root) {
        return parse(root, "$");
    }

    /** 校验变量版本计算口径中的表达式，非法时抛出带位置的异常。 */
    public static DerivedExpression parseLogic(Map<?, ?> logic) {
        if (logic == null || logic.isEmpty()) {
            throw new VariableResolutionException("派生变量计算口径不能为空 位置: $");
        }
        Object expression = logic.containsKey("expression") ? logic.get("expression") : logic;
        return parse(expression, "$.expression");
    }

    private static DerivedExpression parse(Object value, String position) {
        if (value instanceof Number number) {
            return new DerivedExpression.Constant(decimal(number, position));
        }
        if (value instanceof Boolean bool) {
            return new DerivedExpression.BooleanValue(bool);
        }
        if (value instanceof CharSequence text) {
            return new DerivedExpression.Text(text.toString());
        }
        if (value instanceof List<?> list) {
            List<DerivedExpression> items = new ArrayList<>(list.size());
            for (int index = 0; index < list.size(); index++) {
                items.add(parse(list.get(index), position + "[" + index + "]"));
            }
            return new DerivedExpression.ListExpression(items);
        }
        if (!(value instanceof Map<?, ?> map)) {
            throw new VariableResolutionException("派生表达式节点类型非法 位置: " + position);
        }
        if (map.containsKey("function") || map.containsKey("name")) {
            Object rawName = map.containsKey("function") ? map.get("function") : map.get("name");
            if (!(rawName instanceof CharSequence name)) {
                throw new VariableResolutionException("派生表达式函数名非法 位置: " + position + ".function");
            }
            String canonical = DerivedExpression.canonicalFunction(name.toString(), position + ".function");
            Object rawArguments = map.containsKey("arguments") ? map.get("arguments") : map.get("args");
            List<DerivedExpression> arguments = new ArrayList<>();
            if (rawArguments != null) {
                if (!(rawArguments instanceof List<?> list)) {
                    throw new VariableResolutionException("派生表达式函数参数必须为数组 位置: " + position + ".arguments");
                }
                for (int index = 0; index < list.size(); index++) {
                    arguments.add(parse(list.get(index), position + ".arguments[" + index + "]"));
                }
            }
            Map<String, Object> options = new LinkedHashMap<>();
            if (map.get("options") instanceof Map<?, ?> optionMap) {
                optionMap.forEach((key, optionValue) -> options.put(key.toString(), optionValue));
            }
            return new DerivedExpression.Function(canonical, arguments, options);
        }
        if (map.get("constant") != null || map.get("number") != null) {
            Object number = map.get("constant") != null ? map.get("constant") : map.get("number");
            if (!(number instanceof Number numeric)) {
                throw new VariableResolutionException("派生常量必须为数值 位置: " + position);
            }
            return new DerivedExpression.Constant(decimal(numeric, position));
        }
        if (map.get("text") != null || map.get("literal") != null) {
            Object text = map.get("text") != null ? map.get("text") : map.get("literal");
            return new DerivedExpression.Text(text.toString());
        }
        Object reference = map.get("reference") == null ? map.get("variableCode") : map.get("reference");
        if (reference != null) {
            if (reference.toString().isBlank()) {
                throw new VariableResolutionException("派生引用变量不能为空 位置: " + position);
            }
            return new DerivedExpression.Reference(reference.toString());
        }
        Object operator = map.get("operator");
        if (operator != null) {
            DerivedExpression.Operator binary;
            try {
                binary = DerivedExpression.Operator.valueOf(operator.toString().trim().toUpperCase());
            } catch (IllegalArgumentException exception) {
                throw new VariableResolutionException("派生表达式非法运算符: " + operator + " 位置: " + position + ".operator");
            }
            if (!map.containsKey("left") || !map.containsKey("right")) {
                throw new VariableResolutionException("二元派生表达式缺少左右操作数 位置: " + position);
            }
            return new DerivedExpression.Binary(binary, parse(map.get("left"), position + ".left"),
                parse(map.get("right"), position + ".right"));
        }
        throw new VariableResolutionException("派生表达式节点非法 位置: " + position);
    }

    private static BigDecimal decimal(Number number, String position) {
        if (number instanceof BigDecimal decimal) {
            return decimal;
        }
        try {
            return new BigDecimal(number.toString());
        } catch (NumberFormatException exception) {
            throw new VariableResolutionException("派生常量不是有效数值 位置: " + position, exception);
        }
    }
}
