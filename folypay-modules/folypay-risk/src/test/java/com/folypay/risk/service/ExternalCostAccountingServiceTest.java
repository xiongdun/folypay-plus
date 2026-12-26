package com.folypay.risk.service;

import com.folypay.risk.config.properties.RiskOperationsProperties;
import com.folypay.risk.domain.RiskDecision;
import com.folypay.risk.domain.RiskExternalBudget;
import com.folypay.risk.domain.RiskExternalCostRecord;
import com.folypay.risk.domain.RiskSample;
import com.folypay.risk.domain.RiskSampleLabel;
import com.folypay.risk.domain.bo.CostAttributionQueryBo;
import com.folypay.risk.domain.bo.ExternalCostCallBo;
import com.folypay.risk.domain.vo.BudgetAlertVo;
import com.folypay.risk.domain.vo.ExternalCostItemVo;
import com.folypay.risk.domain.vo.ExternalCostPanelVo;
import com.folypay.risk.mapper.RiskDecisionMapper;
import com.folypay.risk.mapper.RiskExternalBudgetMapper;
import com.folypay.risk.mapper.RiskExternalCostRecordMapper;
import com.folypay.risk.mapper.RiskSampleLabelMapper;
import com.folypay.risk.mapper.RiskSampleMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ExternalCostAccountingServiceTest {

    @Mock
    private RiskExternalCostRecordMapper costRecordMapper;
    @Mock
    private RiskExternalBudgetMapper budgetMapper;
    @Mock
    private RiskDecisionMapper decisionMapper;
    @Mock
    private RiskSampleMapper sampleMapper;
    @Mock
    private RiskSampleLabelMapper labelMapper;

    @Test
    void shouldAttributeCostInterceptDuplicateCallsAlertBudgetAndComputeRoi() {
        List<RiskExternalCostRecord> stored = new ArrayList<>();
        Map<String, RiskExternalCostRecord> byRequestKey = new HashMap<>();
        when(costRecordMapper.selectByRequestKey(anyString())).thenAnswer(invocation ->
            byRequestKey.get(invocation.getArgument(0, String.class)));
        when(costRecordMapper.insert(any(RiskExternalCostRecord.class))).thenAnswer(invocation -> {
            RiskExternalCostRecord record = invocation.getArgument(0);
            stored.add(record);
            byRequestKey.putIfAbsent(record.getRequestKey(), record);
            return 1;
        });
        ExternalCostAccountingService service = new ExternalCostAccountingService(costRecordMapper, budgetMapper,
            decisionMapper, sampleMapper, labelMapper, new RiskOperationsProperties());
        LocalDateTime callTime = LocalDateTime.of(2026, 12, 5, 10, 0);
        ExternalCostCallBo first = call("RK1", 1L, 1L, "APP", "N1", "BUREAU", "10", false, null, callTime);
        ExternalCostCallBo duplicate = call("RK1", 1L, 1L, "APP", "N1", "BUREAU", "10", false, null, callTime);
        ExternalCostCallBo cached = call("RK2", 2L, 1L, "APP", "N1", "BUREAU", "10", true, "10", callTime);
        ExternalCostCallBo otherProduct = call("RK3", 3L, 2L, "WEB", "N2", "DEVICE", "5", false, null, callTime);
        RiskExternalCostRecord firstRecord = service.recordCall(first);
        RiskExternalCostRecord duplicateRecord = service.recordCall(duplicate);
        RiskExternalCostRecord cachedRecord = service.recordCall(cached);
        service.recordCall(otherProduct);
        assertEquals("N", firstRecord.getCacheHit());
        assertEquals(new BigDecimal("10"), firstRecord.getFeeAmount());
        assertEquals("Y", duplicateRecord.getCacheHit());
        assertEquals("Y", duplicateRecord.getDuplicateBlocked());
        assertEquals(BigDecimal.ZERO, duplicateRecord.getFeeAmount());
        assertEquals(new BigDecimal("10"), duplicateRecord.getSavedAmount());
        assertEquals("Y", cachedRecord.getCacheHit());
        assertEquals("N", cachedRecord.getDuplicateBlocked());
        assertEquals(new BigDecimal("10"), cachedRecord.getSavedAmount());

        when(costRecordMapper.selectList(any())).thenReturn(stored);
        RiskExternalBudget budget = new RiskExternalBudget();
        budget.setBudgetId(9L);
        budget.setDatasourceCode("BUREAU");
        budget.setProductId(1L);
        budget.setBudgetDate(LocalDate.of(2026, 12, 5));
        budget.setQuotaLimit(100L);
        budget.setUsedCount(95L);
        budget.setCostLimit(new BigDecimal("100"));
        budget.setCostAmount(new BigDecimal("95"));
        budget.setAlertThreshold(new BigDecimal("0.8"));
        budget.setBudgetStatus("THROTTLED");
        when(budgetMapper.selectList(any())).thenReturn(List.of(budget));
        when(decisionMapper.selectList(any())).thenReturn(List.of(
            decision(1L, 1L, "APP", "PASS", callTime),
            decision(2L, 1L, "APP", "PASS", callTime.plusDays(1)),
            decision(3L, 2L, "WEB", "PASS", callTime),
            decision(4L, 1L, "APP", "REJECT", callTime.plusDays(2)),
            decision(5L, 1L, "APP", "REJECT", callTime.plusDays(3))));
        when(sampleMapper.selectList(any())).thenReturn(List.of(
            sample(1L, 11L), sample(2L, 12L), sample(4L, 13L), sample(5L, 14L)));
        when(labelMapper.selectList(any())).thenReturn(List.of(
            label(11L, "GOOD"), label(12L, "GOOD"), label(13L, "BAD"), label(14L, "BAD")));

        CostAttributionQueryBo query = new CostAttributionQueryBo();
        query.setFromTime(LocalDateTime.of(2026, 12, 1, 0, 0));
        query.setToTime(LocalDateTime.of(2026, 12, 10, 0, 0));
        query.setAsOfTime(LocalDateTime.of(2026, 12, 26, 0, 0));
        query.setProductId(1L);
        query.setChannelCode("APP");
        ExternalCostPanelVo vo = service.queryCost(query);

        Map<String, ExternalCostItemVo> datasource = Map.of(vo.getByDatasource().getFirst().getKey(),
            vo.getByDatasource().getFirst());
        ExternalCostItemVo bureau = datasource.get("BUREAU");
        BudgetAlertVo alert = vo.getBudgetAlerts().getFirst();
        assertAll(
            () -> assertEquals(3, vo.getTotalCallCount()),
            () -> assertEquals(1, vo.getActualCallCount()),
            () -> assertEquals(2, vo.getCacheHitCount()),
            () -> assertEquals(1, vo.getDuplicateBlockedCount()),
            () -> assertEquals(2, vo.getDecisionCount()),
            () -> assertEquals(new BigDecimal("10.00"), vo.getTotalFee()),
            () -> assertEquals(new BigDecimal("20.00"), vo.getSavedFee()),
            () -> assertEquals(new BigDecimal("5.0000"), vo.getAverageCostPerDecision()),
            () -> assertEquals(1, vo.getByDatasource().size()),
            () -> assertEquals(3, bureau.getCallCount()),
            () -> assertEquals(1, bureau.getActualCallCount()),
            () -> assertEquals(2, bureau.getCacheHitCount()),
            () -> assertEquals(1, bureau.getDuplicateBlockedCount()),
            () -> assertEquals(new BigDecimal("10.00"), bureau.getFeeAmount()),
            () -> assertEquals(new BigDecimal("20.00"), bureau.getSavedAmount()),
            () -> assertEquals("PER_CALL", bureau.getBillingMode()),
            () -> assertEquals("N1", vo.getByNode().getFirst().getKey()),
            () -> assertEquals("1", vo.getByProduct().getFirst().getKey()),
            () -> assertEquals("APP", vo.getByChannel().getFirst().getKey()),
            () -> assertTrue(vo.isBudgetAlertRequired()),
            () -> assertEquals(1, vo.getBudgetAlerts().size()),
            () -> assertEquals("WARNING", alert.getAlertLevel()),
            () -> assertEquals("BUREAU", alert.getDatasourceCode()),
            () -> assertEquals(new BigDecimal("0.9500"), alert.getUsageRatio()),
            () -> assertEquals(2, vo.getWithExternalDecisionCount()),
            () -> assertEquals(2, vo.getWithoutExternalDecisionCount()),
            () -> assertEquals(new BigDecimal("1.0000"), vo.getWithExternalPassRate()),
            () -> assertEquals(new BigDecimal("0.0000"), vo.getWithoutExternalPassRate()),
            () -> assertEquals(new BigDecimal("1.0000"), vo.getPassRateLift()),
            () -> assertEquals(new BigDecimal("0.0000"), vo.getWithExternalBadRate()),
            () -> assertEquals(new BigDecimal("1.0000"), vo.getWithoutExternalBadRate()),
            () -> assertEquals(new BigDecimal("-1.0000"), vo.getBadRateChange())
        );
    }

    private ExternalCostCallBo call(String requestKey, Long decisionId, Long productId, String channel,
                                    String node, String datasource, String fee, boolean cacheHit,
                                    String saved, LocalDateTime time) {
        ExternalCostCallBo bo = new ExternalCostCallBo();
        bo.setRequestKey(requestKey);
        bo.setDecisionId(decisionId);
        bo.setProductId(productId);
        bo.setChannelCode(channel);
        bo.setNodeCode(node);
        bo.setStrategyNodeId(node);
        bo.setDatasourceCode(datasource);
        bo.setFeeAmount(new BigDecimal(fee));
        bo.setSavedAmount(saved == null ? null : new BigDecimal(saved));
        bo.setCacheHit(cacheHit);
        bo.setCallTime(time);
        return bo;
    }

    private RiskDecision decision(Long id, Long productId, String channel, String result, LocalDateTime time) {
        RiskDecision decision = new RiskDecision();
        decision.setDecisionId(id);
        decision.setProductId(productId);
        decision.setChannel(channel);
        decision.setRiskResult(result);
        decision.setDecisionTime(time);
        return decision;
    }

    private RiskSample sample(Long decisionId, Long sampleId) {
        RiskSample sample = new RiskSample();
        sample.setSampleId(sampleId);
        sample.setDecisionId(decisionId);
        sample.setPerformanceStartTime(LocalDateTime.of(2026, 10, 1, 0, 0));
        return sample;
    }

    private RiskSampleLabel label(Long sampleId, String type) {
        RiskSampleLabel label = new RiskSampleLabel();
        label.setSampleId(sampleId);
        label.setLabelVersion(1);
        label.setLabelStatus("MATURE");
        label.setLabelType(type);
        label.setNumericValue("BAD".equals(type) ? BigDecimal.ONE : BigDecimal.ZERO);
        return label;
    }
}
