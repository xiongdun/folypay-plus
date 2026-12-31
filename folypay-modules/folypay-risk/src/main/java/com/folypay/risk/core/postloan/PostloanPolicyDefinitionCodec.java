package com.folypay.risk.core.postloan;

import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.core.utils.StringUtils;
import com.folypay.risk.enums.ActionType;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.json.JsonMapper;

import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** 贷后策略定义严格解码、校验与规范编码；历史非结构化 JSON 只做兼容读取。 */
public final class PostloanPolicyDefinitionCodec {

    public static final int SCHEMA_VERSION = 1;
    private static final Set<String> LEVELS = Set.of("LOW", "MEDIUM", "HIGH", "CRITICAL");
    private static final Set<String> MISSING_PATHS = Set.of("OBSERVE", "MANUAL_CHECK", "SKIP");
    private static final Set<String> EVENT_TYPES = Set.of("LOAN_DISBURSED", "REPAY_VERIFIED", "OVERDUE",
        "OVERDUE_CORRECTED", "SETTLED", "WRITTEN_OFF", "COLLECTION_RESULT", "LINE_CHANGED",
        "EARLY_REPAY", "PARTIAL_REPAY", "LOAN_EXTENSION", "PROMISE_CREATED", "PROMISE_KEPT",
        "PROMISE_BROKEN", "LOST_CONTACT", "COMPLAINT", "CONTACT_CHANGED");
    private static final Set<String> ACTIONS = Arrays.stream(ActionType.values()).map(Enum::name)
        .collect(java.util.stream.Collectors.toUnmodifiableSet());

    private final JsonMapper strictMapper;

    public PostloanPolicyDefinitionCodec() {
        this.strictMapper = JsonMapper.builder().enable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES).build();
    }

    /** 严格解析并返回规范定义。 */
    public PostloanPolicyDefinition decodeStrict(String json) {
        if (StringUtils.isBlank(json)) {
            throw new ServiceException("贷后策略定义不能为空");
        }
        Map<String, Object> raw;
        try {
            raw = strictMapper.readValue(json, new TypeReference<>() {
            });
        } catch (RuntimeException exception) {
            throw new ServiceException("贷后策略定义格式非法", exception);
        }
        Set<String> rootFields = Set.of("schemaVersion", "mediumThreshold", "highThreshold", "criticalThreshold",
            "overdueRiskDelta", "lostContactRisk", "missingBehaviorScorePath", "reason", "actions");
        if (raw == null || !rootFields.containsAll(raw.keySet())) {
            throw new ServiceException("贷后策略定义包含未知字段");
        }
        if (raw.get("actions") instanceof List<?> rawActions) {
            Set<String> actionFields = Set.of("type", "minLevel", "maxLevel", "eventType");
            for (Object item : rawActions) {
                if (!(item instanceof Map<?, ?> map) || !actionFields.containsAll(map.keySet())) {
                    throw new ServiceException("贷后策略动作规则包含未知字段");
                }
            }
        }
        PostloanPolicyDefinition definition;
        try {
            definition = strictMapper.readValue(json, PostloanPolicyDefinition.class);
        } catch (RuntimeException exception) {
            throw new ServiceException("贷后策略定义格式非法或包含未知字段", exception);
        }
        return validate(definition);
    }

    /** 编码为字段顺序、动作顺序稳定的规范 JSON。 */
    public String encode(PostloanPolicyDefinition definition) {
        return strictMapper.writeValueAsString(validate(definition));
    }

    /** 返回兼容运行时所需的通用 Map；不修改原 JSON。 */
    public Map<String, Object> readMap(String json) {
        if (StringUtils.isBlank(json)) {
            return Map.of();
        }
        try {
            Map<String, Object> value = strictMapper.readValue(json, new TypeReference<>() {
            });
            return value == null ? Map.of() : value;
        } catch (RuntimeException exception) {
            throw new ServiceException("贷后策略定义JSON不合法", exception);
        }
    }

    /** 仅结构化版本可通过新的发布门禁。 */
    public boolean isStructured(String json) {
        try {
            Map<String, Object> value = readMap(json);
            return value.get("schemaVersion") instanceof Number version && version.intValue() == SCHEMA_VERSION;
        } catch (RuntimeException exception) {
            return false;
        }
    }

    private PostloanPolicyDefinition validate(PostloanPolicyDefinition input) {
        if (input == null || !Integer.valueOf(SCHEMA_VERSION).equals(input.schemaVersion())) {
            throw new ServiceException("贷后策略定义schemaVersion必须为1");
        }
        int medium = threshold(input.mediumThreshold(), "mediumThreshold", 0, 1000);
        int high = threshold(input.highThreshold(), "highThreshold", 0, 1000);
        int critical = threshold(input.criticalThreshold(), "criticalThreshold", 0, 1000);
        if (!(medium < high && high < critical)) {
            throw new ServiceException("贷后策略阈值必须满足 mediumThreshold < highThreshold < criticalThreshold");
        }
        int overdue = threshold(input.overdueRiskDelta(), "overdueRiskDelta", 0, 1000);
        int lost = threshold(input.lostContactRisk(), "lostContactRisk", 0, 1000);
        String missing = upper(input.missingBehaviorScorePath(), "missingBehaviorScorePath");
        if (!MISSING_PATHS.contains(missing)) {
            throw new ServiceException("missingBehaviorScorePath仅支持OBSERVE、MANUAL_CHECK或SKIP");
        }
        String reason = StringUtils.blankToDefault(input.reason(), "").trim();
        if (reason.length() > 200) {
            throw new ServiceException("贷后策略原因说明不能超过200个字符");
        }
        if (input.actions() == null || input.actions().isEmpty()) {
            throw new ServiceException("贷后策略至少配置一个动作");
        }
        List<PostloanPolicyDefinition.ActionRule> rules = input.actions().stream().map(this::validateAction)
            .sorted(Comparator.comparing(PostloanPolicyDefinition.ActionRule::type)
                .thenComparing(rule -> StringUtils.blankToDefault(rule.eventType(), ""))
                .thenComparing(PostloanPolicyDefinition.ActionRule::minLevel)
                .thenComparing(PostloanPolicyDefinition.ActionRule::maxLevel))
            .toList();
        return new PostloanPolicyDefinition(SCHEMA_VERSION, medium, high, critical, overdue, lost,
            missing, reason, rules);
    }

    private PostloanPolicyDefinition.ActionRule validateAction(PostloanPolicyDefinition.ActionRule input) {
        if (input == null) {
            throw new ServiceException("贷后策略动作规则不能为空");
        }
        String type = upper(input.type(), "action.type");
        if (!ACTIONS.contains(type)) {
            throw new ServiceException("不支持的贷后策略动作: " + type);
        }
        String min = upper(StringUtils.blankToDefault(input.minLevel(), "LOW"), "action.minLevel");
        String max = upper(StringUtils.blankToDefault(input.maxLevel(), "CRITICAL"), "action.maxLevel");
        if (!LEVELS.contains(min) || !LEVELS.contains(max) || rank(min) > rank(max)) {
            throw new ServiceException("动作等级范围非法: " + min + "-" + max);
        }
        String eventType = StringUtils.isBlank(input.eventType()) ? null : input.eventType().trim().toUpperCase(Locale.ROOT);
        if (eventType != null && !EVENT_TYPES.contains(eventType)) {
            throw new ServiceException("不支持的动作事件类型: " + eventType);
        }
        return new PostloanPolicyDefinition.ActionRule(type, min, max, eventType);
    }

    private int threshold(Integer value, String field, int min, int max) {
        if (value == null) {
            throw new ServiceException("贷后策略定义缺少字段: " + field);
        }
        if (value < min || value > max) {
            throw new ServiceException(field + "必须在" + min + "到" + max + "之间");
        }
        return value;
    }

    private String upper(String value, String field) {
        if (StringUtils.isBlank(value)) {
            throw new ServiceException("贷后策略字段不能为空: " + field);
        }
        return value.trim().toUpperCase(Locale.ROOT);
    }

    private int rank(String level) {
        return switch (level) {
            case "MEDIUM" -> 2;
            case "HIGH" -> 3;
            case "CRITICAL" -> 4;
            default -> 1;
        };
    }
}
