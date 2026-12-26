package com.folypay.risk.core.model;

import java.math.BigDecimal;
import java.util.Set;

/**
 * 模型输入变量契约：编码、类型、必填与取值范围。
 */
public record InputVariableSpec(
    String code,
    String type,
    boolean required,
    BigDecimal min,
    BigDecimal max,
    Set<String> allowedValues
) {

    public InputVariableSpec {
        allowedValues = allowedValues == null ? Set.of() : Set.copyOf(allowedValues);
    }
}
