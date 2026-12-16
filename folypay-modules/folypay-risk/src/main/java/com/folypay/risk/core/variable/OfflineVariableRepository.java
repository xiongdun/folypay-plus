package com.folypay.risk.core.variable;

/**
 * 固定版本离线变量读取端口。
 */
@FunctionalInterface
public interface OfflineVariableRepository {

    VariableSnapshot find(String variableCode, String calculationVersion, String subjectKey, String dataVersion);
}
