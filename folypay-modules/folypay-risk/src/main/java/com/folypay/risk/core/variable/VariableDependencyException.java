package com.folypay.risk.core.variable;

import lombok.Getter;

import java.util.List;

/**
 * 变量或模型依赖循环异常，包含可定位的完整循环路径。
 */
@Getter
public class VariableDependencyException extends RuntimeException {

    public static final String ERROR_CODE = "VARIABLE_DEPENDENCY_CYCLE";

    private final String errorCode = ERROR_CODE;
    private final List<String> cyclePath;

    public VariableDependencyException(List<String> cyclePath) {
        super("变量或模型依赖存在循环: " + String.join(" -> ", cyclePath));
        this.cyclePath = List.copyOf(cyclePath);
    }
}
