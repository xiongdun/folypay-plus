package com.folypay.risk.core.variable;

import java.time.Instant;
import java.util.Map;

/**
 * 单次执行固定的变量上下文，执行期间不读取新的数据版本指针。
 *
 * @param decisionTime 决策时点
 * @param subjectKey 主体键
 * @param dataVersion 固定离线及近线数据版本
 * @param contextValues 请求上下文快照
 */
public record VariableResolutionContext(
    Instant decisionTime,
    String subjectKey,
    String dataVersion,
    Map<String, VariableSnapshot> contextValues
) {
    public VariableResolutionContext {
        if (decisionTime == null || subjectKey == null || subjectKey.isBlank()
            || dataVersion == null || dataVersion.isBlank()) {
            throw new IllegalArgumentException("决策时点、主体键和固定数据版本不能为空");
        }
        contextValues = contextValues == null ? Map.of() : Map.copyOf(contextValues);
    }
}
