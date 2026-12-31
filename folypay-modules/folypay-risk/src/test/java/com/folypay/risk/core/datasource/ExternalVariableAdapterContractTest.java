package com.folypay.risk.core.datasource;

import com.folypay.risk.config.properties.RiskExternalDataProperties;
import com.folypay.risk.core.variable.VariableDefinition;
import com.folypay.risk.core.variable.VariableResolutionContext;
import com.folypay.risk.core.variable.VariableSnapshot;
import com.folypay.risk.domain.RiskDatasourceLog;
import com.folypay.risk.enums.MissingReason;
import com.folypay.risk.mapper.RiskExternalBudgetMapper;
import com.folypay.risk.mapper.RiskExternalCacheMapper;
import com.folypay.risk.service.ExternalBudgetService;
import com.folypay.risk.service.ExternalCacheService;
import tools.jackson.databind.json.JsonMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

@DisplayName("外部变量生产适配器契约")
class ExternalVariableAdapterContractTest {

    private static final Instant NOW = Instant.parse("2026-12-20T10:00:00Z");
    private static final String PURPOSE = "CREDIT_RISK";
    private static final Set<String> ALL_SCOPES = Set.of("BUREAU_CREDIT", "BASIC", "BLACKLIST",
        "MULTI_BORROWING", "DEVICE_FINGERPRINT", "BEHAVIOR");

    private final JsonMapper jsonMapper = JsonMapper.builder().build();
    private final List<RiskDatasourceLog> logs = new ArrayList<>();
    private final List<ExternalDataAlert> alerts = new ArrayList<>();
    private ExecutorService executor;
    private DataSourceGateway gateway;

    @BeforeEach
    void setUp() {
        executor = Executors.newVirtualThreadPerTaskExecutor();
        gateway = new DataSourceGateway(logs::add, executor, Clock.fixed(NOW, ZoneOffset.UTC), 10,
            Duration.ofMinutes(1));
    }

    @AfterEach
    void tearDown() {
        gateway.close();
    }

    @Test
    @DisplayName("首批信用报告、名单、多头、设备指纹与行为适配器完成字段映射与证据记录")
    void shouldMapAllFirstBatchAdaptersAndKeepCallEvidence() {
        Map<String, ExternalDataQueryAdapter> adapters = new LinkedHashMap<>();
        adapters.put(BureauCreditReportAdapter.CODE, new BureauCreditReportAdapter(jsonMapper,
            config -> request -> response(Map.of("score", 720, "reportId", "rpt-1", "delinquencies", 1,
                "summary", Map.of("totalDebt", 1200)))));
        adapters.put(BlacklistQueryAdapter.CODE, new BlacklistQueryAdapter(jsonMapper,
            config -> request -> response(Map.of("hit", true, "listCode", "L1"))));
        adapters.put(MultiBorrowingQueryAdapter.CODE, new MultiBorrowingQueryAdapter(jsonMapper,
            config -> request -> response(Map.of("institutionCount", 5, "loanCount", 7))));
        adapters.put(DeviceFingerprintQueryAdapter.CODE, new DeviceFingerprintQueryAdapter(jsonMapper,
            config -> request -> response(Map.of("deviceId", "dev-hash", "riskScore", 0.73,
                "emulator", false, "rooted", true))));
        adapters.put(BehaviorQueryAdapter.CODE, new BehaviorQueryAdapter(jsonMapper,
            config -> request -> response(Map.of("eventCount", 18, "loginCount", 4))));
        RiskExternalDataProperties properties = enabledProperties();
        ExternalDataVariableProvider provider = provider(properties, List.copyOf(adapters.values()));

        VariableSnapshot bureau = provider.fetch(definition("bureauScore", "NUMBER", "BUREAU",
            "bureau_score", "V1"), context(authorization("BUREAU_CREDIT_REPORT", ALL_SCOPES)));
        VariableSnapshot nested = provider.fetch(definition("bureauDebt", "NUMBER", "BUREAU",
            "summary.totalDebt", "V1"), context(authorization("BUREAU_CREDIT_REPORT", ALL_SCOPES)));
        VariableSnapshot blacklist = provider.fetch(definition("blacklistHit", "BOOLEAN", "BLACKLIST_QUERY",
            "blacklist_hit", "V1"), context(authorization("BLACKLIST_QUERY", ALL_SCOPES)));
        VariableSnapshot multi = provider.fetch(definition("multiInstitutions", "NUMBER", "MULTI_BORROWING",
            "institutionCount", "V1"), context(authorization("MULTI_BORROWING_QUERY", ALL_SCOPES)));
        VariableSnapshot device = provider.fetch(definition("deviceRisk", "NUMBER", "DEVICE_FINGERPRINT",
            "device_risk_score", "V1"), context(authorization("DEVICE_FINGERPRINT_QUERY", ALL_SCOPES)));
        VariableSnapshot behavior = provider.fetch(definition("behaviorEvents", "NUMBER", "BEHAVIOR",
            "eventCount", "V1"), context(authorization("BEHAVIOR_QUERY", ALL_SCOPES)));

        assertAll(
            () -> assertEquals(0, new BigDecimal("720").compareTo(decimal(bureau.value()))),
            () -> assertEquals(MissingReason.NONE, bureau.missingReason()),
            () -> assertTrue(bureau.availableTime().isBefore(NOW)),
            () -> assertEquals(0, new BigDecimal("1200").compareTo(decimal(nested.value()))),
            () -> assertEquals(Boolean.TRUE, blacklist.value()),
            () -> assertEquals(0, new BigDecimal("5").compareTo(decimal(multi.value()))),
            () -> assertEquals(0, new BigDecimal("0.73").compareTo(decimal(device.value()))),
            () -> assertEquals(0, new BigDecimal("18").compareTo(decimal(behavior.value()))),
            () -> assertEquals(6, logs.size()),
            () -> assertTrue(logs.stream().allMatch(log -> "SUCCESS".equals(log.getResponseStatus()))),
            () -> assertTrue(logs.stream().allMatch(log -> PURPOSE.equals(log.getAuthPurpose()))),
            () -> assertTrue(logs.stream().allMatch(log -> "{\"subject\":\"***\"".equals(log.getRequestSummary())
                || log.getRequestSummary().contains("\"subject\":\"***\""))),
            () -> assertFalse(logs.getFirst().getRequestSummary().contains("customer-1")),
            () -> assertEquals(0, new BigDecimal("1.25").compareTo(logs.getFirst().getFeeAmount())),
            () -> assertTrue(alerts.isEmpty())
        );
    }

    @Test
    @DisplayName("缺少授权或授权范围不足时不发起外部调用，返回缺失原因而非风险拒绝")
    void shouldNotCallWithoutValidAuthorization() {
        AtomicInteger calls = new AtomicInteger();
        BureauCreditReportAdapter adapter = new BureauCreditReportAdapter(jsonMapper, config -> request -> {
            calls.incrementAndGet();
            return response(Map.of("score", 700, "reportId", "rpt"));
        });
        ExternalDataVariableProvider provider = provider(enabledProperties(), List.of(adapter));
        VariableDefinition definition = definition("bureauScore", "NUMBER", "BUREAU", "score", "V1");

        VariableSnapshot missing = provider.fetch(definition, context(null));
        VariableSnapshot wrongScope = provider.fetch(definition,
            context(authorization("BUREAU_CREDIT_REPORT", Set.of("BASIC"))));

        assertAll(
            () -> assertEquals(MissingReason.NO_AUTH, missing.missingReason()),
            () -> assertEquals(MissingReason.NO_AUTH, wrongScope.missingReason()),
            () -> assertNull(missing.value()),
            () -> assertEquals(0, calls.get()),
            () -> assertEquals(List.of("MISSING", "INSUFFICIENT"),
                logs.stream().map(RiskDatasourceLog::getAuthStatus).toList()),
            () -> assertTrue(logs.stream().allMatch(log -> "N".equals(log.getCalledFlag())
                && "BLOCKED".equals(log.getResponseStatus())))
        );
    }

    @Test
    @DisplayName("外部数据源超时形成明确缺失并保留调用证据，不形成技术拒绝")
    void shouldDegradeTimeoutAsMissingData() {
        BureauCreditReportAdapter adapter = new BureauCreditReportAdapter(jsonMapper, config -> request -> {
            Thread.sleep(500);
            return response(Map.of("score", 700, "reportId", "rpt"));
        });
        ExternalDataVariableProvider provider = provider(enabledProperties(), List.of(adapter));
        VariableSnapshot snapshot = provider.fetch(definition("bureauScore", "NUMBER", "BUREAU", "score", "V1"),
            context(authorization("BUREAU_CREDIT_REPORT", ALL_SCOPES)));

        assertAll(
            () -> assertEquals(MissingReason.TIMEOUT, snapshot.missingReason()),
            () -> assertNull(snapshot.value()),
            () -> assertEquals(1, logs.size()),
            () -> assertEquals("TIMEOUT", logs.getFirst().getResponseStatus()),
            () -> assertEquals("Y", logs.getFirst().getCalledFlag()),
            () -> assertEquals(0, new BigDecimal("1.25").compareTo(logs.getFirst().getFeeAmount()))
        );
    }

    @Test
    @DisplayName("连续失败打开熔断后不再调用供应商")
    void shouldOpenCircuitAfterFailures() {
        gateway.close();
        executor = Executors.newVirtualThreadPerTaskExecutor();
        gateway = new DataSourceGateway(logs::add, executor, Clock.fixed(NOW, ZoneOffset.UTC), 1,
            Duration.ofMinutes(1));
        AtomicInteger calls = new AtomicInteger();
        BureauCreditReportAdapter adapter = new BureauCreditReportAdapter(jsonMapper, config -> request -> {
            calls.incrementAndGet();
            throw new IllegalStateException("vendor down");
        });
        ExternalDataVariableProvider provider = provider(enabledProperties(), List.of(adapter));
        VariableDefinition definition = definition("bureauScore", "NUMBER", "BUREAU", "score", "V1");
        VariableResolutionContext context = context(authorization("BUREAU_CREDIT_REPORT", ALL_SCOPES));

        VariableSnapshot first = provider.fetch(definition, context);
        VariableSnapshot second = provider.fetch(definition, context);

        assertAll(
            () -> assertEquals(MissingReason.FETCH_ERROR, first.missingReason()),
            () -> assertEquals(MissingReason.SOURCE_UNAVAILABLE, second.missingReason()),
            () -> assertEquals(1, calls.get()),
            () -> assertEquals("CIRCUIT_OPEN", logs.getLast().getResponseStatus()),
            () -> assertEquals("N", logs.getLast().getCalledFlag()),
            () -> assertTrue(alerts.isEmpty())
        );
    }

    @Test
    @DisplayName("响应字段缺失、越界、类型不符或映射失败时告警并拒绝写入特征")
    void shouldRejectMalformedResponsesWithAlerts() {
        assertEquals("EXTERNAL_RESPONSE_MISSING_FIELD", fetchAnomaly(Map.of("reportId", "rpt")).anomalyCode());
        assertEquals("EXTERNAL_RESPONSE_UNEXPECTED_FIELD",
            fetchAnomaly(Map.of("score", 700, "reportId", "rpt", "unknown", "x")).anomalyCode());
        assertEquals("EXTERNAL_RESPONSE_FIELD_TYPE_MISMATCH",
            fetchAnomaly(Map.of("score", "high", "reportId", "rpt")).anomalyCode());
        ExternalDataAlert mappingAlert = fetchAnomalyWithField("missingField", Map.of("score", 700, "reportId", "rpt"));
        assertAll(
            () -> assertEquals("EXTERNAL_RESPONSE_MAPPING_FIELD_MISSING", mappingAlert.anomalyCode()),
            () -> assertEquals("bureauScore", mappingAlert.variableCode()),
            () -> assertEquals("BUREAU_CREDIT_REPORT", mappingAlert.dataSourceCode())
        );
    }

    @Test
    @DisplayName("未启用外部数据或适配器时直接返回未采集且不调用供应商")
    void shouldSkipCallWhenDisabled() {
        AtomicInteger calls = new AtomicInteger();
        BureauCreditReportAdapter adapter = new BureauCreditReportAdapter(jsonMapper, config -> request -> {
            calls.incrementAndGet();
            return response(Map.of("score", 700, "reportId", "rpt"));
        });
        RiskExternalDataProperties disabledGlobal = new RiskExternalDataProperties();
        ExternalDataVariableProvider globalOff = provider(disabledGlobal, List.of(adapter));
        VariableResolutionContext context = context(authorization("BUREAU_CREDIT_REPORT", ALL_SCOPES));
        VariableDefinition definition = definition("bureauScore", "NUMBER", "BUREAU", "score", "V1");
        assertEquals(MissingReason.NOT_COLLECTED, globalOff.fetch(definition, context).missingReason());

        RiskExternalDataProperties enabled = enabledProperties();
        enabled.getProviders().get("BUREAU").setEnabled(false);
        ExternalDataVariableProvider providerOff = provider(enabled, List.of(adapter));
        VariableSnapshot snapshot = providerOff.fetch(definition, context);
        assertAll(
            () -> assertEquals(MissingReason.NOT_COLLECTED, snapshot.missingReason()),
            () -> assertEquals(0, calls.get()),
            () -> assertTrue(logs.isEmpty())
        );
    }

    @Test
    @DisplayName("测试环境模拟供应商返回经同一响应契约校验的确定性变量，不触发外部调用")
    void shouldReturnDeterministicMockValuesWithoutExternalCredentialsOrAuthorization() {
        RiskExternalDataProperties properties = new RiskExternalDataProperties();
        properties.setEnabled(true);
        for (String code : List.of(BureauCreditReportAdapter.CODE, BlacklistQueryAdapter.CODE,
            DeviceFingerprintQueryAdapter.CODE, MultiBorrowingQueryAdapter.CODE)) {
            RiskExternalDataProperties.Provider provider = new RiskExternalDataProperties.Provider();
            provider.setEnabled(true);
            provider.setMockEnabled(true);
            provider.setPurpose("TEST_SIMULATION");
            provider.setBaseUrl("https://mock.invalid");
            provider.setApiKey("test-only");
            properties.getProviders().put(code, provider);
        }
        ExternalDataVariableProvider provider = provider(properties, List.of(
            new BureauCreditReportAdapter(jsonMapper), new BlacklistQueryAdapter(jsonMapper),
            new DeviceFingerprintQueryAdapter(jsonMapper), new MultiBorrowingQueryAdapter(jsonMapper)));

        VariableSnapshot bureau = provider.fetch(definition("bureau_score", "NUMBER",
            BureauCreditReportAdapter.CODE, "score", "V1"), context(null));
        VariableSnapshot device = provider.fetch(definition("device_risk_score", "NUMBER",
            DeviceFingerprintQueryAdapter.CODE, "riskScore", "V1"), context(null));
        VariableSnapshot multi = provider.fetch(definition("multi_institution_count_30d", "NUMBER",
            MultiBorrowingQueryAdapter.CODE, "institutionCount", "V1"), context(null));
        VariableSnapshot blacklist = provider.fetch(definition("blacklist_hit", "BOOLEAN",
            BlacklistQueryAdapter.CODE, "hit", "V1"), context(null));

        assertAll(
            () -> assertEquals(0, new BigDecimal("720").compareTo(decimal(bureau.value()))),
            () -> assertEquals(0, new BigDecimal("8").compareTo(decimal(device.value()))),
            () -> assertEquals(0, new BigDecimal("1").compareTo(decimal(multi.value()))),
            () -> assertEquals(Boolean.FALSE, blacklist.value()),
            () -> assertEquals(NOW, bureau.availableTime()),
            () -> assertTrue(logs.isEmpty()),
            () -> assertTrue(alerts.isEmpty())
        );
    }

    private ExternalDataAlert fetchAnomaly(Map<String, Object> responseBody) {
        return fetchAnomalyWithField("score", responseBody);
    }

    private ExternalDataAlert fetchAnomalyWithField(String sourceField, Map<String, Object> responseBody) {
        int alertIndex = alerts.size();
        BureauCreditReportAdapter adapter = new BureauCreditReportAdapter(jsonMapper,
            config -> request -> response(responseBody));
        ExternalDataVariableProvider provider = provider(enabledProperties(), List.of(adapter));
        VariableSnapshot snapshot = provider.fetch(definition("bureauScore", "NUMBER", "BUREAU",
            sourceField, "V1"), context(authorization("BUREAU_CREDIT_REPORT", ALL_SCOPES)));
        assertEquals(MissingReason.FETCH_ERROR, snapshot.missingReason());
        assertNull(snapshot.value());
        assertEquals(alertIndex + 1, alerts.size());
        ExternalDataAlert alert = alerts.getLast();
        assertEquals("FAIL", logs.getLast().getResponseStatus());
        assertEquals(alert.anomalyCode(), logs.getLast().getDegradeCode());
        return alert;
    }

    private ExternalDataVariableProvider provider(RiskExternalDataProperties properties,
                                                  List<ExternalDataQueryAdapter> adapters) {
        ExternalBudgetService budgetService = new ExternalBudgetService(
            org.mockito.Mockito.mock(RiskExternalBudgetMapper.class));
        ExternalCacheService cacheService = new ExternalCacheService(
            org.mockito.Mockito.mock(RiskExternalCacheMapper.class), jsonMapper);
        return new ExternalDataVariableProvider(properties, gateway, adapters, alerts::add, jsonMapper,
            budgetService, cacheService);
    }

    private RiskExternalDataProperties enabledProperties() {
        RiskExternalDataProperties properties = new RiskExternalDataProperties();
        properties.setEnabled(true);
        for (String code : List.of("BUREAU", BlacklistQueryAdapter.CODE, MultiBorrowingQueryAdapter.CODE,
            DeviceFingerprintQueryAdapter.CODE, BehaviorQueryAdapter.CODE)) {
            RiskExternalDataProperties.Provider provider = new RiskExternalDataProperties.Provider();
            provider.setEnabled(true);
            provider.setPurpose(PURPOSE);
            provider.setBaseUrl("https://vendor.example.test");
            provider.setApiKey("from-env-only");
            provider.setRequestTimeout(Duration.ofMillis(100));
            provider.setConnectTimeout(Duration.ofMillis(100));
            provider.setFeeAmount(new BigDecimal("1.25"));
            properties.getProviders().put(code, provider);
        }
        return properties;
    }

    private VariableDefinition definition(String code, String dataType, String sourceCode, String sourceField,
                                          String version) {
        return new VariableDefinition(code, dataType, com.folypay.risk.enums.VariableSource.EXTERNAL,
            sourceCode, version, List.of(), null, null, sourceField);
    }

    private VariableResolutionContext context(Map<String, Object> authorization) {
        Map<String, VariableSnapshot> values = new LinkedHashMap<>();
        values.put("decisionId", VariableSnapshot.present(1001L, NOW, NOW));
        if (authorization != null) {
            values.put("externalAuthorization", VariableSnapshot.present(authorization, NOW, NOW));
        }
        return new VariableResolutionContext(NOW, "customer-1", "OFF-V1", values);
    }

    private Map<String, Object> authorization(String purposeSource, Set<String> scopes) {
        Map<String, Object> auth = new LinkedHashMap<>();
        auth.put("authorizationId", 9L);
        auth.put("purpose", PURPOSE);
        auth.put("scopes", scopes);
        auth.put("validFrom", NOW.minus(Duration.ofDays(1)));
        auth.put("expiresAt", NOW.plus(Duration.ofDays(1)));
        return auth;
    }

    private BigDecimal decimal(Object value) {
        return new BigDecimal(String.valueOf(value));
    }

    private DataSourceResponse response(Object value) {
        return new DataSourceResponse(value, NOW.minus(Duration.ofMinutes(5)), NOW.minus(Duration.ofMinutes(1)),
            "response-hash", "oss://external/response", 200);
    }
}
