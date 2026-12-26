package com.folypay.risk.service;

import com.folypay.common.core.exception.ServiceException;
import com.folypay.risk.core.variable.FeatureWindowCalculator;
import com.folypay.risk.core.variable.FeatureWindowResult;
import com.folypay.risk.core.variable.FeatureWindowSpec;
import com.folypay.risk.domain.RiskDecision;
import com.folypay.risk.domain.RiskFeatureFact;
import com.folypay.risk.domain.RiskFeatureValue;
import com.folypay.risk.mapper.RiskFeatureFactMapper;
import com.folypay.risk.mapper.RiskFeatureValueMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.dao.DuplicateKeyException;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DisplayName("特征事实幂等、时点截断与共享窗口聚合")
class FeatureWindowAggregationTest {

    private final FeatureWindowCalculator calculator = new FeatureWindowCalculator();
    private final JsonMapper jsonMapper = JsonMapper.builder().build();
    private final LocalDateTime observation = LocalDateTime.of(2026, 12, 31, 0, 0);

    @Test
    @DisplayName("事实写入按幂等键去重，重复与并发冲突均返回既有事实")
    void shouldRecordFactIdempotently() {
        RiskFeatureFactMapper mapper = mock(RiskFeatureFactMapper.class);
        FeatureFactService service = new FeatureFactService(mapper, jsonMapper);
        RiskFeatureFact existing = fact("CUSTOMER", "hash-1", "APPLICATION", observation.minusDays(1), "DECISION:1:1");
        when(mapper.selectByIdempotencyKey("DECISION:1:1")).thenReturn(existing);

        RiskFeatureFact duplicate = service.record(fact("CUSTOMER", "hash-1", "APPLICATION",
            observation.minusDays(1), "DECISION:1:1"));
        verify(mapper, never()).insert(any(RiskFeatureFact.class));
        assertEquals(existing.getFactId(), duplicate.getFactId());

        RiskFeatureFact fresh = fact("CUSTOMER", "hash-2", "APPLICATION", observation.minusDays(2), "EVENT:2");
        fresh.setFactId(null);
        when(mapper.selectByIdempotencyKey("EVENT:2")).thenReturn(null, existing);
        when(mapper.insert(any(RiskFeatureFact.class))).thenThrow(new DuplicateKeyException("dup"));
        RiskFeatureFact concurrent = service.record(fresh);
        assertEquals(existing.getFactId(), concurrent.getFactId());

        RiskDecision decision = new RiskDecision();
        decision.setDecisionId(9L);
        decision.setAttemptNo(1);
        decision.setCustomerId(1001L);
        decision.setDecisionTime(observation.minusMinutes(5));
        decision.setEndTime(observation.minusMinutes(4));
        decision.setRiskResult("PASS");
        decision.setSceneCode("CREDIT");
        when(mapper.selectByIdempotencyKey("DECISION:9:1")).thenReturn(null);
        when(mapper.insert(any(RiskFeatureFact.class))).thenAnswer(invocation -> {
            RiskFeatureFact inserted = invocation.getArgument(0);
            inserted.setFactId(99L);
            return 1;
        });
        RiskFeatureFact fromDecision = service.recordDecision(decision);
        assertAll(
            () -> assertEquals(99L, fromDecision.getFactId()),
            () -> assertEquals("CUSTOMER", fromDecision.getSubjectType()),
            () -> assertEquals("APPLICATION", fromDecision.getFactType()),
            () -> assertEquals(1001L, fromDecision.getCustomerId()),
            () -> assertTrue(fromDecision.getSubjectHash().length() >= 32)
        );
    }

    @Test
    @DisplayName("特征值快照按唯一观察时点幂等写入并保留可用时点")
    void shouldUpsertFeatureValueIdempotently() {
        RiskFeatureValueMapper mapper = mock(RiskFeatureValueMapper.class);
        FeatureValueService service = new FeatureValueService(mapper);
        RiskFeatureValue existing = new RiskFeatureValue();
        existing.setValueId(7L);
        existing.setVariableCode("recent_apply_count_30d");
        existing.setVariableVersion("V1");
        existing.setSubjectType("CUSTOMER");
        existing.setSubjectHash("hash-1");
        existing.setObservationTime(observation);
        existing.setAvailableTime(observation);
        when(mapper.selectUnique("recent_apply_count_30d", "V1", "CUSTOMER", "hash-1", observation))
            .thenReturn(existing);
        when(mapper.updateById(any(RiskFeatureValue.class))).thenReturn(1);
        RiskFeatureValue update = new RiskFeatureValue();
        update.setVariableCode("recent_apply_count_30d");
        update.setVariableVersion("V1");
        update.setSubjectType("CUSTOMER");
        update.setSubjectHash("hash-1");
        update.setObservationTime(observation);
        update.setAvailableTime(observation);
        update.setDataType("NUMBER");
        update.setValueNumber(new BigDecimal("7"));
        service.upsert(update);
        verify(mapper).updateById(any(RiskFeatureValue.class));
        verify(mapper, never()).insert(any(RiskFeatureValue.class));

        assertThrows(ServiceException.class, () -> service.upsert(invalidValueBeforeObservation()));
    }

    @Test
    @DisplayName("窗口聚合区分数量/趋势/稳定性，按事件与可用时点截断并使用潮汐归一化基线")
    void shouldAggregateWithPointInTimeAndTidalNormalization() {
        List<RiskFeatureFact> facts = new ArrayList<>();
        // 当前7天：前3天每日5笔，后4天每日10笔（趋势向上，频次稳定）
        for (int day = 0; day < 7; day++) {
            int count = day < 3 ? 5 : 10;
            for (int index = 0; index < count; index++) {
                facts.add(fact("APPLICATION", observation.minusDays(7 - day).plusMinutes(index)));
            }
        }
        // 基线30天：每日10笔，累计300笔，按日均归一化后与当前10笔/日一致
        for (int day = 1; day <= 30; day++) {
            for (int index = 0; index < 10; index++) {
                facts.add(fact("APPLICATION", observation.minusDays(7 + day).plusMinutes(index)));
            }
        }
        // 决策时点之后发生的事件不得入窗
        facts.add(fact("APPLICATION", observation.plusMinutes(1)));
        // 事件发生在窗口内但数据在决策后才可用（如事后逾期结果）也不得入窗
        RiskFeatureFact lateAvailable = fact("APPLICATION", observation.minusDays(1));
        lateAvailable.setAvailableTime(observation.plusHours(1));
        facts.add(lateAvailable);
        FeatureWindowSpec sevenDays = new FeatureWindowSpec("apply_7d", "V1", "APPLICATION",
            FeatureWindowSpec.Statistic.COUNT, Duration.ofDays(7), Duration.ofDays(30), 2);
        FeatureWindowSpec thirtyDays = new FeatureWindowSpec("apply_30d", "V1", "APPLICATION",
            FeatureWindowSpec.Statistic.COUNT, Duration.ofDays(30), Duration.ofDays(30), 2);

        FeatureWindowResult result = calculator.calculate(sevenDays, facts, observation);
        FeatureWindowResult otherWindow = calculator.calculate(thirtyDays, facts, observation);

        assertAll(
            () -> assertEquals(55L, result.count()),
            () -> assertEquals(0, new BigDecimal("55").compareTo(result.value())),
            () -> assertEquals(0, new BigDecimal("7.857143").compareTo(result.avgPerDay())),
            () -> assertEquals(0, new BigDecimal("10.000000").compareTo(result.baselineValue())),
            () -> assertNotNull(result.deviationRate()),
            () -> assertTrue(result.trend().signum() > 0, "后段增量高于前段应呈现正趋势"),
            () -> assertTrue(result.stability().signum() >= 0),
            () -> assertTrue(result.facts().stream().allMatch(fact -> !fact.getEventTime().isAfter(observation)
                && !fact.getAvailableTime().isAfter(observation))),
            () -> assertEquals(23L * 10 + 55, otherWindow.count()),
            () -> assertEquals(observation.minusDays(7), result.windowStart()),
            () -> assertEquals(observation, result.windowEnd())
        );
    }

    @Test
    @DisplayName("潮汐归一化：不同窗口长度但相同日均活动得到零偏离")
    void shouldNormalizeDailyActivityAcrossDifferentWindowLengths() {
        List<RiskFeatureFact> facts = new ArrayList<>();
        for (int day = 0; day < 10; day++) {
            for (int index = 0; index < 10; index++) {
                facts.add(fact("APPLICATION", observation.minusDays(10 - day).plusMinutes(index)));
            }
        }
        for (int day = 1; day <= 30; day++) {
            for (int index = 0; index < 10; index++) {
                facts.add(fact("APPLICATION", observation.minusDays(10 + day).plusMinutes(index)));
            }
        }
        FeatureWindowSpec tenDays = new FeatureWindowSpec("apply_10d", "V1", "APPLICATION",
            FeatureWindowSpec.Statistic.COUNT, Duration.ofDays(10), Duration.ofDays(30), 4);

        FeatureWindowResult result = calculator.calculate(tenDays, facts, observation);

        assertAll(
            () -> assertEquals(100L, result.count()),
            () -> assertEquals(0, new BigDecimal("10.000000").compareTo(result.avgPerDay())),
            () -> assertEquals(0, new BigDecimal("10.000000").compareTo(result.baselineValue())),
            () -> assertEquals(0, BigDecimal.ZERO.compareTo(result.deviationRate()))
        );
    }

    @Test
    @DisplayName("晚到事件只重算可用时点之后的观察快照，不改变历史时点结果")
    void shouldRecalculateOnlyObservationsAfterLateEventAvailableTime() {
        RiskFeatureFactMapper factMapper = mock(RiskFeatureFactMapper.class);
        FeatureValueService valueService = mock(FeatureValueService.class);
        when(valueService.upsert(any(RiskFeatureValue.class))).thenAnswer(invocation -> invocation.getArgument(0));
        FeatureWindowService service = new FeatureWindowService(factMapper, valueService, calculator, jsonMapper);
        FeatureWindowSpec spec = new FeatureWindowSpec("recent_apply_count_30d", "V1", "APPLICATION",
            FeatureWindowSpec.Statistic.COUNT, Duration.ofDays(30), Duration.ofDays(30), 4);
        LocalDateTime obs1 = LocalDateTime.of(2026, 12, 20, 0, 0);
        LocalDateTime obs2 = LocalDateTime.of(2026, 12, 25, 0, 0);
        LocalDateTime lateAvailable = LocalDateTime.of(2026, 12, 22, 0, 0);
        List<RiskFeatureFact> facts = List.of(
            fact("APPLICATION", obs1.minusDays(2).withHour(1), obs1.minusDays(2).withHour(2)),
            fact("APPLICATION", obs1.minusDays(1).withHour(1), lateAvailable));
        when(factMapper.selectWindow(anyString(), anyString(), anyString(), any(), any())).thenAnswer(invocation ->
            facts.stream().filter(fact -> !fact.getAvailableTime().isAfter(invocation.getArgument(4, LocalDateTime.class))
                && !fact.getEventTime().isBefore(invocation.getArgument(3, LocalDateTime.class))).toList());

        int recalculated = service.recalculateFrom(spec, "CUSTOMER", "hash-late", facts, List.of(obs1, obs2),
            lateAvailable, "FUNC-1", "OFF-V1");

        ArgumentCaptor<RiskFeatureValue> captor = ArgumentCaptor.forClass(RiskFeatureValue.class);
        verify(valueService, times(1)).upsert(captor.capture());
        RiskFeatureValue written = captor.getValue();
        assertAll(
            () -> assertEquals(1, recalculated),
            () -> assertEquals(obs2, written.getObservationTime()),
            () -> assertEquals(2L, written.getCountValue()),
            () -> assertEquals(0, new BigDecimal("2").compareTo(written.getValueNumber()))
        );

        // 在线与离线共享同一计算实现，相同快照在相同观察时点结果一致
        FeatureWindowResult online = service.calculate(spec, facts, obs2);
        FeatureWindowResult offline = service.calculate(spec, facts, obs2);
        assertEquals(online, offline);
        verify(valueService, never()).queryAsOf(anyString(), anyString(), anyString(), anyString(), any());
    }

    private RiskFeatureFact fact(String factType, LocalDateTime eventTime) {
        return fact(factType, eventTime, eventTime);
    }

    private RiskFeatureFact fact(String factType, LocalDateTime eventTime, LocalDateTime availableTime) {
        RiskFeatureFact fact = new RiskFeatureFact();
        fact.setFactId((long) Math.abs(eventTime.hashCode() % 100000) + 1);
        fact.setSubjectType("CUSTOMER");
        fact.setSubjectHash("hash-1");
        fact.setFactType(factType);
        fact.setFactCode("APPLICATION");
        fact.setEventTime(eventTime);
        fact.setAvailableTime(availableTime);
        fact.setCountValue(BigDecimal.ONE);
        return fact;
    }

    private RiskFeatureFact fact(String subjectType, String subjectHash, String factType, LocalDateTime eventTime,
                                 String idempotencyKey) {
        RiskFeatureFact fact = new RiskFeatureFact();
        fact.setFactId(1L);
        fact.setSubjectType(subjectType);
        fact.setSubjectHash(subjectHash);
        fact.setFactType(factType);
        fact.setEventTime(eventTime);
        fact.setAvailableTime(eventTime.plusMinutes(1));
        fact.setIdempotencyKey(idempotencyKey);
        return fact;
    }

    private RiskFeatureValue invalidValueBeforeObservation() {
        RiskFeatureValue value = new RiskFeatureValue();
        value.setVariableCode("v");
        value.setVariableVersion("V1");
        value.setSubjectType("CUSTOMER");
        value.setSubjectHash("h");
        value.setDataType("NUMBER");
        value.setObservationTime(observation);
        value.setAvailableTime(observation.minusMinutes(1));
        return value;
    }
}
