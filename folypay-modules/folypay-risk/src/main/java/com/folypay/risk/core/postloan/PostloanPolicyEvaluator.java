package com.folypay.risk.core.postloan;

import com.folypay.common.core.utils.StringUtils;
import com.folypay.risk.event.PostloanStrategy;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** 线上路由、差异记录和只读试算共用的纯贷后策略评估器。 */
public final class PostloanPolicyEvaluator {

    /** 计算风险等级、动作与评分缺失降级证据。 */
    public Result evaluate(Map<String, Object> definition, String eventType, boolean lostContact,
                           BigDecimal behaviorScore) {
        Map<String, Object> config = definition == null ? Map.of() : definition;
        String missingPath = upper(text(config.get("missingBehaviorScorePath")));
        if (behaviorScore == null) {
            String path = SetDefaults.MISSING_PATHS.contains(missingPath) ? missingPath : "MANUAL_CHECK";
            if ("SKIP".equals(path)) {
                return new Result(false, null, List.of(), true, path, "行为评分缺失，策略按批准路径跳过");
            }
            String level = "OBSERVE".equals(path) ? "LOW" : "HIGH";
            String reason = "行为评分缺失，策略降级为" + ("OBSERVE".equals(path) ? "持续观察" : "人工核查");
            PostloanStrategy.Assessment assessment = new PostloanStrategy.Assessment(level, null, null, reason);
            List<String> actions = "OBSERVE".equals(path) ? List.of("OBSERVE") : List.of("MANUAL_CHECK");
            return new Result(true, assessment, actions, true, path, reason);
        }
        BigDecimal score = behaviorScore.setScale(2, RoundingMode.HALF_UP);
        int risk = BigDecimal.valueOf(1000).subtract(score).intValue();
        if ("OVERDUE".equals(eventType)) {
            risk += intValue(config.get("overdueRiskDelta"), 50);
        }
        if (lostContact) {
            risk = Math.max(risk, intValue(config.get("lostContactRisk"), 650));
        }
        risk = Math.max(0, Math.min(1000, risk));
        int critical = intValue(config.get("criticalThreshold"), 600);
        int high = intValue(config.get("highThreshold"), 300);
        int medium = intValue(config.get("mediumThreshold"), 100);
        String level = risk >= critical ? "CRITICAL" : risk >= high ? "HIGH" : risk >= medium ? "MEDIUM" : "LOW";
        String configuredReason = text(config.get("reason"));
        String reason = lostContact ? "催收失联命中" : (StringUtils.isBlank(configuredReason)
            ? StringUtils.blankToDefault(eventType, "贷后事件") + "命中" : configuredReason);
        PostloanStrategy.Assessment assessment = new PostloanStrategy.Assessment(level, score,
            BigDecimal.valueOf(risk).setScale(2, RoundingMode.HALF_UP), reason);
        return new Result(true, assessment, actions(config.get("actions"), eventType, lostContact, level),
            false, null, null);
    }

    private List<String> actions(Object configured, String eventType, boolean lostContact, String level) {
        List<String> actions = new ArrayList<>();
        if (configured instanceof List<?> list) {
            for (Object item : list) {
                if (item instanceof Map<?, ?> map) {
                    String type = text(map.get("type") == null ? map.get("actionType") : map.get("type"));
                    if (StringUtils.isBlank(type)) {
                        continue;
                    }
                    String minLevel = upper(text(map.get("minLevel")));
                    String maxLevel = upper(text(map.get("maxLevel")));
                    String requiredEvent = upper(text(map.get("eventType")));
                    if (!StringUtils.isBlank(minLevel) && rank(level) < rank(minLevel)) {
                        continue;
                    }
                    if (!StringUtils.isBlank(maxLevel) && rank(level) > rank(maxLevel)) {
                        continue;
                    }
                    if (!StringUtils.isBlank(requiredEvent) && !requiredEvent.equalsIgnoreCase(eventType)) {
                        continue;
                    }
                    actions.add(type.toUpperCase(Locale.ROOT));
                } else if (item != null && StringUtils.isNotBlank(item.toString())) {
                    actions.add(item.toString().trim().toUpperCase(Locale.ROOT));
                }
            }
            return actions.stream().distinct().toList();
        }
        if ("OVERDUE".equals(eventType)) {
            actions.add("COLLECTION");
            if (rank(level) >= rank("HIGH")) {
                actions.add("FREEZE");
            }
        } else if (lostContact || "LOST_CONTACT".equals(eventType) || "PROMISE_BROKEN".equals(eventType)) {
            actions.add("COLLECTION");
        }
        return actions;
    }

    private int rank(String value) {
        String normalized = upper(value);
        return switch (normalized) {
            case "MEDIUM" -> 2;
            case "HIGH" -> 3;
            case "CRITICAL" -> 4;
            default -> 1;
        };
    }

    private int intValue(Object value, int fallback) {
        if (value instanceof Number number) {
            return number.intValue();
        }
        if (value instanceof String text && StringUtils.isNotBlank(text)) {
            try {
                return new BigDecimal(text.trim()).intValue();
            } catch (NumberFormatException ignored) {
                return fallback;
            }
        }
        return fallback;
    }

    private String text(Object value) {
        return value == null ? null : String.valueOf(value);
    }

    private String upper(String value) {
        return StringUtils.isBlank(value) ? "" : value.trim().toUpperCase(Locale.ROOT);
    }

    private static final class SetDefaults {
        private static final java.util.Set<String> MISSING_PATHS = java.util.Set.of("OBSERVE", "MANUAL_CHECK", "SKIP");
    }

    /** 评估结果；riskScore为空表示评分缺失后的显式降级，不是满分。 */
    public record Result(boolean eligible, PostloanStrategy.Assessment assessment, List<String> actions,
                         boolean missingBehaviorScore, String missingPath, String degradationReason) {
        public Result {
            actions = actions == null ? List.of() : List.copyOf(actions);
        }
    }
}
