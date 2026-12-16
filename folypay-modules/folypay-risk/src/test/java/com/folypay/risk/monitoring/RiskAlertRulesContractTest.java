package com.folypay.risk.monitoring;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Prometheus 告警规则覆盖全量分位和各运营域。 */
class RiskAlertRulesContractTest {

    @Test
    void alertRulesUseFullDecisionHistogramAndCoverRequiredFamilies() throws IOException {
        String rules;
        try (InputStream input = getClass().getResourceAsStream("/monitoring/risk-alert-rules.yml")) {
            assertNotNull(input);
            rules = new String(input.readAllBytes(), StandardCharsets.UTF_8);
        }
        assertTrue(rules.contains("histogram_quantile(0.99, sum by (le) (rate(risk_decision_duration_seconds_bucket[5m])))"));
        assertFalse(rules.lines().filter(line -> line.contains("histogram_quantile"))
            .anyMatch(line -> line.contains("process_status=\"SUCCESS\"")), "P99不得只统计成功请求");
        for (String signal : new String[]{"RiskDecisionFailureRateHigh", "RiskDecisionWaitingRateHigh",
            "RiskDecisionDegradeRateHigh", "RiskDataSourceFailures", "RiskStrategyShadowDifference",
            "RiskVariableQualityAlert", "RiskModelMonitoringAlert", "RiskOutboxBacklogHigh",
            "RiskActionFailureOrMismatch", "RiskReviewQueueBacklogHigh", "RiskReviewQueueOldestHigh"}) {
            assertTrue(rules.contains("alert: " + signal), signal + "告警缺失");
        }
    }
}
