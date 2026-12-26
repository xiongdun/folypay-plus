package com.folypay.risk.service;

import com.folypay.risk.domain.RiskListLabelSample;
import com.folypay.risk.mapper.RiskListLabelSampleMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DisplayName("名单样本标签：成熟度、坏/灰样本、短贷/分期口径与时点穿越")
class RiskListLabelSampleServiceTest {

    private final Map<String, RiskListLabelSample> store = new LinkedHashMap<>();
    private RiskListLabelSampleMapper mapper;
    private RiskListLabelSampleService service;
    private final LocalDateTime observation = LocalDateTime.of(2026, 1, 1, 0, 0);

    @BeforeEach
    void setUp() {
        mapper = mock(RiskListLabelSampleMapper.class);
        when(mapper.selectByUnique(any(), anyString(), any(LocalDateTime.class))).thenAnswer(invocation -> {
            RiskListLabelSample sample = store.get(key(invocation.getArgument(0), invocation.getArgument(1),
                invocation.getArgument(2)));
            return sample;
        });
        when(mapper.insert(any(RiskListLabelSample.class))).thenAnswer(invocation -> {
            RiskListLabelSample sample = invocation.getArgument(0);
            store.put(key(sample.getHitFactId(), sample.getSampleType(), sample.getObservationTime()), sample);
            return 1;
        });
        when(mapper.updateById(any(RiskListLabelSample.class))).thenAnswer(invocation -> {
            RiskListLabelSample sample = invocation.getArgument(0);
            store.put(key(sample.getHitFactId(), sample.getSampleType(), sample.getObservationTime()), sample);
            return 1;
        });
        service = new RiskListLabelSampleService(mapper);
    }

    @Test
    @DisplayName("短贷与分期使用不同表现期和坏样本定义")
    void shouldUseDifferentCalibersForShortLoanAndInstallment() {
        RiskListLabelSample shortLoan = service.evaluate(sample("SHORT_LOAN", 1L), observation.plusDays(45), 10,
            false);
        RiskListLabelSample installmentEarly = service.evaluate(sample("INSTALLMENT", 2L), observation.plusDays(45),
            10, false);
        RiskListLabelSample installmentMature = service.evaluate(sample("INSTALLMENT", 3L),
            observation.plusDays(100), 10, false);

        assertAll(
            () -> assertEquals(30, service.caliberFor("SHORT_LOAN").performanceDays()),
            () -> assertEquals(7, service.caliberFor("SHORT_LOAN").badOverdueDays()),
            () -> assertEquals(90, service.caliberFor("INSTALLMENT").performanceDays()),
            () -> assertEquals(30, service.caliberFor("INSTALLMENT").badOverdueDays()),
            () -> assertEquals("MATURE", shortLoan.getLabelStatus()),
            () -> assertEquals("BAD", shortLoan.getGoodBadFlag()),
            () -> assertEquals(10, shortLoan.getMaxOverdueDays()),
            () -> assertEquals(observation.plusDays(30), shortLoan.getMaturedTime()),
            () -> assertEquals("IMMATURE", installmentEarly.getLabelStatus()),
            () -> assertEquals("", installmentEarly.getGoodBadFlag()),
            () -> assertNull(installmentEarly.getMaturedTime()),
            () -> assertEquals("MATURE", installmentMature.getLabelStatus()),
            () -> assertEquals("GOOD", installmentMature.getGoodBadFlag()),
            () -> assertEquals(observation.plusDays(90), installmentMature.getMaturedTime())
        );
        assertThrows(RuntimeException.class, () -> service.caliberFor("CASH"));
    }

    @Test
    @DisplayName("未成熟、灰样本与时点穿越样本不计入成熟指标")
    void shouldExcludeImmatureGreyAndLeakageSamplesFromMetrics() {
        LocalDateTime asOf = observation.plusDays(100);
        RiskListLabelSample bad = service.evaluate(sample("SHORT_LOAN", 11L), observation.plusDays(40), 10, false);
        RiskListLabelSample good = service.evaluate(sample("INSTALLMENT", 12L), asOf, 0, false);
        RiskListLabelSample immature = service.evaluate(sample("INSTALLMENT", 13L), observation.plusDays(40), 0,
            false);
        RiskListLabelSample grey = service.evaluate(sample("SHORT_LOAN", 14L), asOf, 0, true);
        RiskListLabelSample leakage = sample("SHORT_LOAN", 15L);
        leakage.setObservationTime(asOf.plusDays(1));
        service.evaluate(leakage, asOf, 0, false);

        ListLabelMetrics metrics = service.matureMetrics(List.of(bad, good, immature, grey, leakage), asOf);

        assertAll(
            () -> assertEquals(5, metrics.total()),
            () -> assertEquals(2, metrics.matureCount()),
            () -> assertEquals(1, metrics.immatureCount()),
            () -> assertEquals(1, metrics.greyCount()),
            () -> assertEquals(1, metrics.excludedForLeakageCount()),
            () -> assertEquals(1, metrics.badCount()),
            () -> assertEquals(1, metrics.goodCount()),
            () -> assertEquals(0, new BigDecimal("0.5000").compareTo(metrics.badRate())),
            () -> assertEquals("GREY", grey.getLabelStatus()),
            () -> assertEquals("GREY", grey.getGoodBadFlag()),
            () -> assertEquals("FAILED", leakage.getPointInTimeStatus()),
            () -> assertEquals("INVALID", leakage.getLabelStatus())
        );
    }

    @Test
    @DisplayName("同一命中事实与口径重复评估幂等更新成熟状态")
    void shouldRecordIdempotentlyAndUpdateMaturity() {
        RiskListLabelSample first = service.evaluateAndRecord(sample("INSTALLMENT", 21L), observation.plusDays(40),
            0, false);
        RiskListLabelSample second = service.evaluateAndRecord(sample("INSTALLMENT", 21L), observation.plusDays(100),
            0, false);

        ArgumentCaptor<RiskListLabelSample> captor = ArgumentCaptor.forClass(RiskListLabelSample.class);
        verify(mapper, times(1)).insert(captor.capture());
        verify(mapper, times(1)).updateById(captor.capture());
        assertAll(
            () -> assertEquals("IMMATURE", first.getLabelStatus()),
            () -> assertEquals("MATURE", second.getLabelStatus()),
            () -> assertEquals(first.getLabelSampleId(), second.getLabelSampleId()),
            () -> assertEquals(1, store.size())
        );
    }

    private String key(Long hitFactId, String sampleType, LocalDateTime observationTime) {
        return hitFactId + "|" + sampleType + "|" + observationTime;
    }

    private RiskListLabelSample sample(String sampleType, Long hitFactId) {
        RiskListLabelSample sample = new RiskListLabelSample();
        sample.setHitFactId(hitFactId);
        sample.setSubjectType("CUSTOMER");
        sample.setSubjectHash("cust-" + hitFactId);
        sample.setSampleType(sampleType);
        sample.setObservationTime(observation);
        sample.setSourceEventId("EVT-" + hitFactId);
        sample.setDelFlag("0");
        return sample;
    }
}
