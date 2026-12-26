package com.folypay.risk.service;

import com.folypay.common.core.exception.ServiceException;
import com.folypay.risk.core.variable.RelatedSubjectFeatureResult;
import com.folypay.risk.domain.RiskDecision;
import com.folypay.risk.domain.RiskFeatureFact;
import com.folypay.risk.mapper.RiskFeatureFactMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import tools.jackson.databind.json.JsonMapper;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DisplayName("跨申请与关联主体特征")
class RelatedSubjectFeatureTest {

    private final JsonMapper jsonMapper = JsonMapper.builder().build();
    private final LocalDateTime decisionTime = LocalDateTime.of(2026, 12, 20, 10, 0);

    @Test
    @DisplayName("同设备多客户申请输出关联申请数、客户数、风险结果并按时点截断")
    void shouldCalculateSharedDeviceFeatureWithPointInTimeTruncation() {
        RiskFeatureFactMapper mapper = mock(RiskFeatureFactMapper.class);
        RelatedSubjectFeatureService service = new RelatedSubjectFeatureService(mapper, jsonMapper);
        List<RiskFeatureFact> facts = new ArrayList<>(List.of(
            application("DEVICE", "dev-hash", 1L, 101L, decisionTime.minusDays(3), "PASS"),
            application("DEVICE", "dev-hash", 2L, 102L, decisionTime.minusDays(2), "REJECT"),
            application("DEVICE", "dev-hash", 3L, 103L, decisionTime.minusDays(1), "PASS"),
            application("DEVICE", "dev-hash", 4L, 104L, decisionTime.plusMinutes(1), "PASS"),
            withAvailableAfter(application("DEVICE", "dev-hash", 5L, 105L, decisionTime.minusHours(2), "PASS")),
            overdue("DEVICE", "dev-hash", 1L, 101L, decisionTime.minusDays(1)),
            fraud("DEVICE", "dev-hash", 2L, 102L, decisionTime.minusHours(5),
                "{\"riskResult\":\"FRAUD\"}")
        ));
        // 同一事实重复投递与同一申请的重复事实均不得重复计数
        facts.add(application("DEVICE", "dev-hash", 3L, 103L, decisionTime.minusDays(1), "PASS"));
        RiskFeatureFact duplicateId = application("DEVICE", "dev-hash", 6L, 106L, decisionTime.minusDays(5), "PASS");
        duplicateId.setIdempotencyKey("DUP:1");
        RiskFeatureFact duplicateIdCopy = application("DEVICE", "dev-hash", 6L, 106L,
            decisionTime.minusDays(5), "PASS");
        duplicateIdCopy.setIdempotencyKey("DUP:1");
        facts.add(duplicateId);
        facts.add(duplicateIdCopy);
        when(mapper.selectBySubjectUntil("DEVICE", "dev-hash", decisionTime)).thenReturn(facts);

        RelatedSubjectFeatureResult result = service.calculate("DEVICE", "dev-hash", decisionTime);

        assertAll(
            () -> assertTrue(result.known()),
            () -> assertEquals("NORMAL", result.qualityStatus()),
            () -> assertEquals("NONE", result.missingReason()),
            () -> assertEquals(4, result.applicationCount()),
            () -> assertEquals(4, result.customerCount()),
            () -> assertEquals(decisionTime.minusDays(5), result.firstApplicationTime()),
            () -> assertEquals(decisionTime.minusDays(1), result.lastApplicationTime()),
            () -> assertEquals(3, result.passCount()),
            () -> assertEquals(1, result.rejectCount()),
            () -> assertEquals(1, result.overdueCount()),
            () -> assertEquals(1, result.fraudCount())
        );
    }

    @Test
    @DisplayName("联系人手机号重复度返回涉及客户与关联风险结果")
    void shouldCalculateRepeatedContactFeature() {
        RiskFeatureFactMapper mapper = mock(RiskFeatureFactMapper.class);
        RelatedSubjectFeatureService service = new RelatedSubjectFeatureService(mapper, jsonMapper);
        RiskFeatureFact contactA1 = application("CONTACT", "phone-hash", 10L, 201L, decisionTime.minusDays(4), "PASS");
        contactA1.setFactCode("CONTACT");
        RiskFeatureFact contactA2 = application("CONTACT", "phone-hash", 11L, 201L, decisionTime.minusDays(3), "REJECT");
        contactA2.setFactCode("CONTACT");
        RiskFeatureFact contactB = application("CONTACT", "phone-hash", 12L, 202L, decisionTime.minusDays(1), "REJECT");
        contactB.setFactCode("CONTACT");
        when(mapper.selectBySubjectUntil("CONTACT", "phone-hash", decisionTime))
            .thenReturn(List.of(contactA1, contactA2, contactB));

        RelatedSubjectFeatureResult result = service.calculate("CONTACT", "phone-hash", decisionTime);

        assertAll(
            () -> assertEquals(3, result.applicationCount()),
            () -> assertEquals(2, result.customerCount()),
            () -> assertEquals(1, result.passCount()),
            () -> assertEquals(2, result.rejectCount()),
            () -> assertEquals(decisionTime.minusDays(4), result.firstApplicationTime()),
            () -> assertEquals(decisionTime.minusDays(1), result.lastApplicationTime())
        );
    }

    @Test
    @DisplayName("新主体无历史返回缺失语义，已有非申请事实的主体返回真实零值")
    void shouldDistinguishMissingFromTrueZero() {
        RiskFeatureFactMapper mapper = mock(RiskFeatureFactMapper.class);
        RelatedSubjectFeatureService service = new RelatedSubjectFeatureService(mapper, jsonMapper);
        when(mapper.selectBySubjectUntil("STORE", "new-store", decisionTime)).thenReturn(List.of());
        RelatedSubjectFeatureResult missing = service.calculate("STORE", "new-store", decisionTime);
        assertAll(
            () -> assertFalse(missing.known()),
            () -> assertEquals("MISSING", missing.qualityStatus()),
            () -> assertEquals("NO_HISTORY", missing.missingReason()),
            () -> assertEquals(0, missing.applicationCount()),
            () -> assertNull(missing.firstApplicationTime()),
            () -> assertNull(missing.lastApplicationTime())
        );

        RiskFeatureFact behavior = new RiskFeatureFact();
        behavior.setFactId(1L);
        behavior.setSubjectType("STORE");
        behavior.setSubjectHash("known-store");
        behavior.setFactType("BEHAVIOR");
        behavior.setFactCode("VISIT");
        behavior.setEventTime(decisionTime.minusHours(1));
        behavior.setAvailableTime(decisionTime.minusHours(1));
        when(mapper.selectBySubjectUntil("STORE", "known-store", decisionTime)).thenReturn(List.of(behavior));
        RelatedSubjectFeatureResult known = service.calculate("STORE", "known-store", decisionTime);
        assertAll(
            () -> assertTrue(known.known()),
            () -> assertEquals("NORMAL", known.qualityStatus()),
            () -> assertEquals("NONE", known.missingReason()),
            () -> assertEquals(0, known.applicationCount()),
            () -> assertEquals(0, known.passCount())
        );
    }

    @Test
    @DisplayName("关联主体类型与决策时点缺失时拒绝计算")
    void shouldValidateSubjectAndDecisionTime() {
        RiskFeatureFactMapper mapper = mock(RiskFeatureFactMapper.class);
        RelatedSubjectFeatureService service = new RelatedSubjectFeatureService(mapper, jsonMapper);
        assertThrows(ServiceException.class, () -> service.calculate("UNKNOWN", "h", decisionTime));
        assertThrows(ServiceException.class, () -> service.calculate("DEVICE", " ", decisionTime));
        assertThrows(ServiceException.class, () -> service.calculate("DEVICE", "h", null));
        verify(mapper, never()).selectBySubjectUntil(any(), any(), any());
    }

    @Test
    @DisplayName("从决策幂等写入多类关联主体事实，跳过重复决策与无变化主体")
    void shouldRecordRelatedSubjectsIdempotently() {
        RiskFeatureFactMapper mapper = mock(RiskFeatureFactMapper.class);
        FeatureFactService service = new FeatureFactService(mapper, jsonMapper);
        RiskDecision decision = new RiskDecision();
        decision.setDecisionId(88L);
        decision.setAttemptNo(2);
        decision.setCustomerId(1001L);
        decision.setBizId(7001L);
        decision.setSceneCode("CASH_LOAN");
        decision.setRiskResult("PASS");
        decision.setDecisionTime(decisionTime.minusMinutes(5));
        decision.setEndTime(decisionTime.minusMinutes(4));
        when(mapper.selectByIdempotencyKey("DECISION:88:2:DEVICE:dev-hash")).thenReturn(existing(1L));
        when(mapper.selectByIdempotencyKey("DECISION:88:2:PHONE:phone-hash")).thenReturn(null);
        when(mapper.insert(any(RiskFeatureFact.class))).thenReturn(1);

        List<RiskFeatureFact> result = service.recordRelatedSubjects(decision,
            Map.of("DEVICE", "dev-hash", "phone", "phone-hash", "CUSTOMER", "ignored-customer"));

        ArgumentCaptor<RiskFeatureFact> captor = ArgumentCaptor.forClass(RiskFeatureFact.class);
        verify(mapper, times(1)).insert(captor.capture());
        RiskFeatureFact inserted = captor.getValue();
        assertAll(
            () -> assertEquals(2, result.size()),
            () -> assertEquals("PHONE", inserted.getSubjectType()),
            () -> assertEquals("phone-hash", inserted.getSubjectHash()),
            () -> assertEquals("APPLICATION", inserted.getFactType()),
            () -> assertEquals(7001L, inserted.getBizApplyId()),
            () -> assertEquals(1001L, inserted.getCustomerId()),
            () -> assertEquals(decisionTime.minusMinutes(5), inserted.getEventTime()),
            () -> assertEquals(decisionTime.minusMinutes(4), inserted.getAvailableTime()),
            () -> assertTrue(inserted.getValueJson().contains("PASS"))
        );
        assertThrows(ServiceException.class, () -> service.recordRelatedSubjects(decision,
            Map.of("CAMERA", "cam-hash")));
    }

    private RiskFeatureFact existing(Long id) {
        RiskFeatureFact fact = new RiskFeatureFact();
        fact.setFactId(id);
        return fact;
    }

    private RiskFeatureFact application(String subjectType, String subjectHash, Long bizApplyId, Long customerId,
                                        LocalDateTime eventTime, String riskResult) {
        RiskFeatureFact fact = base(subjectType, subjectHash, "APPLICATION", eventTime);
        fact.setBizApplyId(bizApplyId);
        fact.setCustomerId(customerId);
        fact.setValueJson("{\"riskResult\":\"" + riskResult + "\"}");
        return fact;
    }

    private RiskFeatureFact overdue(String subjectType, String subjectHash, Long bizApplyId, Long customerId,
                                    LocalDateTime eventTime) {
        RiskFeatureFact fact = base(subjectType, subjectHash, "OVERDUE", eventTime);
        fact.setBizApplyId(bizApplyId);
        fact.setCustomerId(customerId);
        fact.setFactCode("OVERDUE");
        fact.setSourceType("REPAYMENT");
        fact.setSourceId("repay-" + bizApplyId);
        return fact;
    }

    private RiskFeatureFact fraud(String subjectType, String subjectHash, Long bizApplyId, Long customerId,
                                  LocalDateTime eventTime, String valueJson) {
        RiskFeatureFact fact = base(subjectType, subjectHash, "BLACKLIST", eventTime);
        fact.setBizApplyId(bizApplyId);
        fact.setCustomerId(customerId);
        fact.setFactCode("FRAUD");
        fact.setValueJson(valueJson);
        return fact;
    }

    private RiskFeatureFact base(String subjectType, String subjectHash, String factType, LocalDateTime eventTime) {
        RiskFeatureFact fact = new RiskFeatureFact();
        fact.setSubjectType(subjectType);
        fact.setSubjectHash(subjectHash);
        fact.setFactType(factType);
        fact.setFactCode("APPLICATION");
        fact.setEventTime(eventTime);
        fact.setAvailableTime(eventTime.plusMinutes(1));
        fact.setCountValue(java.math.BigDecimal.ONE);
        fact.setDelFlag("0");
        return fact;
    }

    private RiskFeatureFact withAvailableAfter(RiskFeatureFact fact) {
        fact.setAvailableTime(decisionTime.plusMinutes(1));
        return fact;
    }
}
