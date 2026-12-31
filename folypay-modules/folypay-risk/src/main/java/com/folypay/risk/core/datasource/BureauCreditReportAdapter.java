package com.folypay.risk.core.datasource;

import com.folypay.risk.config.properties.RiskExternalDataProperties;
import tools.jackson.databind.json.JsonMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.Set;
import java.util.function.Function;

/**
 * Buró de Crédito 信用报告查询适配器。
 */
@Component
public class BureauCreditReportAdapter extends AbstractExternalDataQueryAdapter {

    public static final String CODE = "BUREAU_CREDIT_REPORT";

    @Autowired
    public BureauCreditReportAdapter(JsonMapper jsonMapper) {
        super(jsonMapper, null, aliasMap(
            "bureau_score", "score", "bureauScore", "score",
            "bureau_overdue_count", "delinquencies", "bureau_account_count", "accounts",
            "bureau_recent_inquiry_count", "recentInquiries"));
    }

    public BureauCreditReportAdapter(JsonMapper jsonMapper,
                                     Function<RiskExternalDataProperties.Provider, DataSourceClient> clientFactory) {
        super(jsonMapper, clientFactory, aliasMap(
            "bureau_score", "score", "bureauScore", "score",
            "bureau_overdue_count", "delinquencies", "bureau_account_count", "accounts",
            "bureau_recent_inquiry_count", "recentInquiries"));
    }

    @Override
    public String dataSourceCode() {
        return CODE;
    }

    @Override
    public Set<String> aliases() {
        return Set.of("CREDIT_REPORT", "BUREAU", "BUREAU_CREDIT");
    }

    @Override
    public String providerCode() {
        return CODE + "_PROVIDER";
    }

    @Override
    public Set<String> defaultRequiredScopes() {
        return Set.of("BUREAU_CREDIT", "BASIC");
    }

    @Override
    protected Map<String, FieldType> requiredFields() {
        return Map.of("score", FieldType.NUMBER, "reportId", FieldType.STRING);
    }

    @Override
    protected Map<String, FieldType> optionalFields() {
        return Map.of("delinquencies", FieldType.NUMBER, "accounts", FieldType.NUMBER,
            "recentInquiries", FieldType.NUMBER, "reportTime", FieldType.STRING, "summary", FieldType.OBJECT);
    }

    @Override
    protected String relativePath() {
        return "/credit-report/query";
    }

    @Override
    protected Map<String, Object> mockResponse() {
        return Map.of("score", 720, "reportId", "MOCK-BUREAU-REPORT", "delinquencies", 0,
            "accounts", 2, "recentInquiries", 0, "reportTime", java.time.Instant.now().toString());
    }
}
