package com.folypay.risk.core.datasource;

import com.folypay.risk.config.properties.RiskExternalDataProperties;
import tools.jackson.databind.json.JsonMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.Set;
import java.util.function.Function;

/**
 * 多头借贷查询适配器。
 */
@Component
public class MultiBorrowingQueryAdapter extends AbstractExternalDataQueryAdapter {

    public static final String CODE = "MULTI_BORROWING_QUERY";

    @Autowired
    public MultiBorrowingQueryAdapter(JsonMapper jsonMapper) {
        super(jsonMapper, null, aliasMap(
            "multi_institution_count", "institutionCount", "multiInstitutionCount", "institutionCount",
            "multi_loan_count", "loanCount", "multi_credit_line_count", "creditLines",
            "multi_overdue_count", "overdueCount"));
    }

    public MultiBorrowingQueryAdapter(JsonMapper jsonMapper,
                                      Function<RiskExternalDataProperties.Provider, DataSourceClient> clientFactory) {
        super(jsonMapper, clientFactory, aliasMap(
            "multi_institution_count", "institutionCount", "multiInstitutionCount", "institutionCount",
            "multi_loan_count", "loanCount", "multi_credit_line_count", "creditLines",
            "multi_overdue_count", "overdueCount"));
    }

    @Override
    public String dataSourceCode() {
        return CODE;
    }

    @Override
    public Set<String> aliases() {
        return Set.of("MULTI_BORROWING");
    }

    @Override
    public String providerCode() {
        return CODE + "_PROVIDER";
    }

    @Override
    public Set<String> defaultRequiredScopes() {
        return Set.of("MULTI_BORROWING");
    }

    @Override
    protected Map<String, FieldType> requiredFields() {
        return Map.of("institutionCount", FieldType.NUMBER);
    }

    @Override
    protected Map<String, FieldType> optionalFields() {
        return Map.of("loanCount", FieldType.NUMBER, "creditLines", FieldType.NUMBER,
            "overdueCount", FieldType.NUMBER, "queryTime", FieldType.STRING, "institutions", FieldType.LIST);
    }

    @Override
    protected String relativePath() {
        return "/multi-borrowing/query";
    }

    @Override
    protected Map<String, Object> mockResponse() {
        return Map.of("institutionCount", 1, "loanCount", 1, "creditLines", 1, "overdueCount", 0,
            "queryTime", java.time.Instant.now().toString());
    }
}
