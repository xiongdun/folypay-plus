package com.folypay.risk.core.strategy;

import com.folypay.common.core.utils.StringUtils;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/**
 * 策略级与节点级异常降级路径解析；仅允许 FAIL、MANUAL、WAITING_DATA，不提供静默通过。
 */
public final class StrategyDegradePolicy {

    public static final String FAIL = "FAIL";
    public static final String MANUAL = "MANUAL";
    public static final String WAITING_DATA = "WAITING_DATA";
    public static final Set<String> APPROVED_PATHS = Set.of(FAIL, MANUAL, WAITING_DATA);

    private StrategyDegradePolicy() {
    }

    /** 解析策略级制品异常降级路径，未配置时返回 null（由调用方按显式失败处理）。 */
    public static String artifactPath(String policyJson) {
        if (StringUtils.isBlank(policyJson)) {
            return null;
        }
        String content = policyJson.trim();
        try {
            if (content.startsWith("\"")) {
                String value = JsonMapper.builder().build().readValue(content, String.class);
                return normalize(value, "degreadePolicy");
            }
            if (content.startsWith("{")) {
                Map<String, Object> map = JsonMapper.builder().build().readValue(content, new TypeReference<>() {
                });
                Object value = firstValue(map, "degradePath", "artifactError", "artifactFailure", "strategyError",
                    "onArtifactError", "onError", "onFailure");
                return value == null ? null : normalize(value.toString(), "degradePolicy");
            }
            return normalize(content, "degradePolicy");
        } catch (StrategyValidationException exception) {
            throw exception;
        } catch (RuntimeException exception) {
            throw new StrategyValidationException("策略级降级配置JSON不合法", exception);
        }
    }

    /** 解析节点配置的降级路径，未配置时返回 null。 */
    public static String nodePath(Map<String, Object> configuration) {
        if (configuration == null) {
            return null;
        }
        Object value = firstValue(configuration, "degradePath", "onFailure", "failurePath");
        return value == null || StringUtils.isBlank(value.toString()) ? null
            : normalize(value.toString(), "node degradePath");
    }

    /** 校验并规范化降级路径。 */
    public static String normalize(String value, String field) {
        if (StringUtils.isBlank(value)) {
            return null;
        }
        String normalized = value.trim().toUpperCase(java.util.Locale.ROOT);
        if (!APPROVED_PATHS.contains(normalized)) {
            throw new StrategyValidationException(field + " 仅允许FAIL、MANUAL或WAITING_DATA: " + value);
        }
        return normalized;
    }

    private static Object firstValue(Map<String, Object> map, String... keys) {
        Map<String, Object> normalized = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        normalized.putAll(map);
        for (String key : keys) {
            Object value = normalized.get(key);
            if (value != null) {
                return value;
            }
        }
        return null;
    }
}
