package com.folypay.risk.core.decision;

import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/** 在线证据与历史回放共用的快照规范化，消除数值精度和 Map 顺序差异。 */
public final class DecisionSnapshotCanonicalizer {

    private DecisionSnapshotCanonicalizer() {
    }

    /** 将快照转换为稳定键序和十进制数值表示。 */
    public static Map<String, Object> canonicalize(Map<String, ?> snapshot) {
        Map<String, Object> result = new TreeMap<>();
        snapshot.forEach((key, value) -> result.put(key, canonicalValue(value)));
        return result;
    }

    /** 使用与在线快照相同的规范化 JSON 计算哈希。 */
    public static String toJson(JsonMapper jsonMapper, Map<String, ?> snapshot) {
        return jsonMapper.writeValueAsString(canonicalize(snapshot));
    }

    private static Object canonicalValue(Object value) {
        if (value instanceof Number number) {
            return decimal(number);
        }
        if (value instanceof Map<?, ?> map) {
            Map<String, Object> result = new TreeMap<>();
            map.forEach((key, nested) -> result.put(key.toString(), canonicalValue(nested)));
            return result;
        }
        if (value instanceof Iterable<?> iterable) {
            List<Object> result = new ArrayList<>();
            iterable.forEach(item -> result.add(canonicalValue(item)));
            return result;
        }
        return value;
    }

    private static BigDecimal decimal(Number value) {
        BigDecimal decimal = value instanceof Float || value instanceof Double
            ? BigDecimal.valueOf(value.doubleValue()) : new BigDecimal(value.toString());
        decimal = decimal.stripTrailingZeros();
        return decimal.scale() < 0 ? decimal.setScale(0) : decimal;
    }
}
