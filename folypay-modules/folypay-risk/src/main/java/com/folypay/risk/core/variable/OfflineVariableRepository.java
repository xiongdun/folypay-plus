package com.folypay.risk.core.variable;

import java.time.Instant;

/**
 * 固定版本离线变量读取端口。
 */
@FunctionalInterface
public interface OfflineVariableRepository {

    VariableSnapshot find(String variableCode, String calculationVersion, String subjectKey, String dataVersion);

    /** 按时点读取固定数据版本的离线快照；默认实现兼容既有固定版本仓库。 */
    default VariableSnapshot findAsOf(String variableCode, String calculationVersion, String subjectKey,
                                      String dataVersion, Instant asOf) {
        return find(variableCode, calculationVersion, subjectKey, dataVersion);
    }
}
