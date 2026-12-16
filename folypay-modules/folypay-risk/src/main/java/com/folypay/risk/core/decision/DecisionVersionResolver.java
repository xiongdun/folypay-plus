package com.folypay.risk.core.decision;

import org.springframework.stereotype.Component;

import java.util.Map;

/**
 * 在单次决策开始时固定全部运行版本。
 */
@Component
public class DecisionVersionResolver {

    /**
     * 从请求快照解析版本并返回不可变对象，缺省版本仅用于当前基础技术链。
     *
     * @param snapshot 决策时点快照
     * @return 固定版本指针
     */
    public DecisionVersion resolve(Map<String, Object> snapshot) {
        return new DecisionVersion(
            text(snapshot, "strategyVersion", "STRATEGY-BASE-1"),
            longValue(snapshot.get("releaseId")),
            text(snapshot, "variableSetVersion", "VARIABLE-SET-BASE-1"),
            text(snapshot, "offlineDataVersion", "OFFLINE-BASE-1"),
            text(snapshot, "engineVersion", "ENGINE-1"),
            text(snapshot, "ruleArtifactVersion", "RULE-BASE-1")
        );
    }

    private String text(Map<String, Object> snapshot, String key, String defaultValue) {
        Object value = snapshot.get(key);
        return value == null || value.toString().isBlank() ? defaultValue : value.toString();
    }

    private Long longValue(Object value) {
        if (value == null) {
            return 1L;
        }
        if (value instanceof Number number) {
            return number.longValue();
        }
        return Long.valueOf(value.toString());
    }
}
