package com.folypay.risk.core.datasource;

import com.folypay.risk.config.properties.RiskExternalDataProperties;
import tools.jackson.databind.json.JsonMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.Set;
import java.util.function.Function;

/**
 * 外部黑名单/名单命中查询适配器。
 */
@Component
public class BlacklistQueryAdapter extends AbstractExternalDataQueryAdapter {

    public static final String CODE = "BLACKLIST_QUERY";

    @Autowired
    public BlacklistQueryAdapter(JsonMapper jsonMapper) {
        super(jsonMapper, null, aliasMap(
            "blacklist_hit", "hit", "blacklistHit", "hit",
            "blacklist_code", "listCode", "blacklist_reason", "reason"));
    }

    public BlacklistQueryAdapter(JsonMapper jsonMapper,
                                 Function<RiskExternalDataProperties.Provider, DataSourceClient> clientFactory) {
        super(jsonMapper, clientFactory, aliasMap(
            "blacklist_hit", "hit", "blacklistHit", "hit",
            "blacklist_code", "listCode", "blacklist_reason", "reason"));
    }

    @Override
    public String dataSourceCode() {
        return CODE;
    }

    @Override
    public Set<String> aliases() {
        return Set.of("BLACKLIST");
    }

    @Override
    public String providerCode() {
        return CODE + "_PROVIDER";
    }

    @Override
    public Set<String> defaultRequiredScopes() {
        return Set.of("BLACKLIST");
    }

    @Override
    protected Map<String, FieldType> requiredFields() {
        return Map.of("hit", FieldType.BOOLEAN);
    }

    @Override
    protected Map<String, FieldType> optionalFields() {
        return Map.of("listCode", FieldType.STRING, "reason", FieldType.STRING,
            "hitTime", FieldType.STRING, "matchedCount", FieldType.NUMBER);
    }

    @Override
    protected String relativePath() {
        return "/blacklist/query";
    }

    @Override
    protected Map<String, Object> mockResponse() {
        return Map.of("hit", false, "listCode", "MOCK-CLEAR", "matchedCount", 0,
            "hitTime", java.time.Instant.now().toString());
    }
}
