package com.folypay.risk.core.model;

import com.folypay.common.core.utils.StringUtils;

import java.math.BigDecimal;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * 模型输入契约校验：缺失必填、类型不符、越界、枚举不匹配与未声明变量均拒绝执行，不以默认分数继续。
 */
public final class ModelInputContractValidator {

    private static final Set<String> NUMERIC_TYPES = Set.of("NUMBER", "DECIMAL", "DOUBLE", "FLOAT", "INTEGER", "INT");
    private static final Set<String> STRING_TYPES = Set.of("STRING", "CATEGORY", "ENUM");
    private static final Set<String> BOOLEAN_TYPES = Set.of("BOOLEAN", "BOOL");

    private ModelInputContractValidator() {
    }

    public static void validate(Map<String, ?> inputs, List<InputVariableSpec> specs) {
        List<InputVariableSpec> contract = specs == null ? List.of() : specs;
        if (contract.isEmpty()) {
            throw new ModelConfigurationException("模型输入契约不能为空");
        }
        Map<String, ?> values = inputs == null ? Map.of() : inputs;
        Set<String> declared = new HashSet<>();
        for (InputVariableSpec spec : contract) {
            if (spec == null || StringUtils.isBlank(spec.code())) {
                throw new ModelConfigurationException("模型输入契约变量编码不能为空");
            }
            if (!declared.add(spec.code())) {
                throw new ModelConfigurationException("模型输入契约变量编码重复: " + spec.code());
            }
            Object value = values.get(spec.code());
            if (value == null) {
                if (spec.required()) {
                    throw new ModelExecutionException("模型输入契约不满足: 缺少必填变量 " + spec.code());
                }
                continue;
            }
            validateValue(spec, value);
        }
        for (String key : values.keySet()) {
            if (!declared.contains(key)) {
                throw new ModelExecutionException("模型输入契约不满足: 未声明变量 " + key);
            }
        }
    }

    private static void validateValue(InputVariableSpec spec, Object value) {
        String type = StringUtils.blankToDefault(spec.type(), "NUMBER").trim().toUpperCase(Locale.ROOT);
        if (NUMERIC_TYPES.contains(type)) {
            BigDecimal number = decimal(spec.code(), value);
            boolean integer = "INTEGER".equals(type) || "INT".equals(type);
            if (integer && number.stripTrailingZeros().scale() > 0) {
                throw new ModelExecutionException("模型输入契约类型不符: " + spec.code() + " 需要整数, 实际=" + value);
            }
            if (spec.min() != null && number.compareTo(spec.min()) < 0) {
                throw new ModelExecutionException("模型输入契约越界: " + spec.code() + "=" + number
                    + " 小于下限 " + spec.min());
            }
            if (spec.max() != null && number.compareTo(spec.max()) > 0) {
                throw new ModelExecutionException("模型输入契约越界: " + spec.code() + "=" + number
                    + " 大于上限 " + spec.max());
            }
        } else if (STRING_TYPES.contains(type)) {
            if (!(value instanceof CharSequence)) {
                throw new ModelExecutionException("模型输入契约类型不符: " + spec.code() + " 需要字符串, 实际=" + value);
            }
            String text = value.toString();
            if (!spec.allowedValues().isEmpty() && !spec.allowedValues().contains(text)) {
                throw new ModelExecutionException("模型输入契约枚举不合法: " + spec.code() + "=" + text);
            }
        } else if (BOOLEAN_TYPES.contains(type)) {
            if (!(value instanceof Boolean)
                && !(value instanceof CharSequence text && ("true".equalsIgnoreCase(text.toString())
                || "false".equalsIgnoreCase(text.toString())))) {
                throw new ModelExecutionException("模型输入契约类型不符: " + spec.code() + " 需要布尔值, 实际=" + value);
            }
        } else {
            throw new ModelConfigurationException("不支持的模型输入契约类型: " + spec.type());
        }
    }

    private static BigDecimal decimal(String code, Object value) {
        if (value instanceof BigDecimal decimal) {
            return decimal;
        }
        if (value instanceof Number number) {
            return new BigDecimal(number.toString());
        }
        if (value instanceof CharSequence text) {
            try {
                return new BigDecimal(text.toString().trim());
            } catch (NumberFormatException exception) {
                throw new ModelExecutionException("模型输入契约类型不符: " + code + " 需要数值, 实际=" + value,
                    exception);
            }
        }
        throw new ModelExecutionException("模型输入契约类型不符: " + code + " 需要数值, 实际=" + value);
    }
}
