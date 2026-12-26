package com.folypay.risk.core.datasource;

import com.folypay.risk.config.properties.RiskExternalDataProperties;
import tools.jackson.databind.json.JsonMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.Set;
import java.util.function.Function;

/**
 * 外部行为采集查询适配器。
 */
@Component
public class BehaviorQueryAdapter extends AbstractExternalDataQueryAdapter {

    public static final String CODE = "BEHAVIOR_QUERY";

    @Autowired
    public BehaviorQueryAdapter(JsonMapper jsonMapper) {
        super(jsonMapper, null, aliasMap(
            "behavior_event_count", "eventCount", "behaviorEventCount", "eventCount",
            "behavior_recent_event_count", "recentEventCount", "behavior_login_count", "loginCount",
            "behavior_apply_count", "applyCount"));
    }

    public BehaviorQueryAdapter(JsonMapper jsonMapper,
                                Function<RiskExternalDataProperties.Provider, DataSourceClient> clientFactory) {
        super(jsonMapper, clientFactory, aliasMap(
            "behavior_event_count", "eventCount", "behaviorEventCount", "eventCount",
            "behavior_recent_event_count", "recentEventCount", "behavior_login_count", "loginCount",
            "behavior_apply_count", "applyCount"));
    }

    @Override
    public String dataSourceCode() {
        return CODE;
    }

    @Override
    public Set<String> aliases() {
        return Set.of("BEHAVIOR");
    }

    @Override
    public String providerCode() {
        return CODE + "_PROVIDER";
    }

    @Override
    public Set<String> defaultRequiredScopes() {
        return Set.of("BEHAVIOR");
    }

    @Override
    protected Map<String, FieldType> requiredFields() {
        return Map.of("eventCount", FieldType.NUMBER);
    }

    @Override
    protected Map<String, FieldType> optionalFields() {
        return Map.of("recentEventCount", FieldType.NUMBER, "loginCount", FieldType.NUMBER,
            "applyCount", FieldType.NUMBER, "applyTime", FieldType.STRING, "deviceCount", FieldType.NUMBER);
    }

    @Override
    protected String relativePath() {
        return "/behavior/query";
    }
}
