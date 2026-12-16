package com.folypay.risk.core.decision;

import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 从请求时点快照准备本次策略变量，不回查当前信贷资料。
 */
@Component
public class DecisionVariablePreparer {

    /**
     * 复制上下文快照，避免策略执行读取调用方后续修改。
     *
     * @param snapshot 请求快照
     * @return 本次执行独立变量集合
     */
    public Map<String, Object> prepare(Map<String, Object> snapshot) {
        return new LinkedHashMap<>(snapshot);
    }
}
