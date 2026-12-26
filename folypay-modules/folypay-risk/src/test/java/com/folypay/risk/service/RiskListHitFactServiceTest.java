package com.folypay.risk.service;

import com.folypay.common.core.exception.ServiceException;
import com.folypay.risk.domain.RiskListHitFact;
import com.folypay.risk.mapper.RiskListHitFactMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DisplayName("名单原始命中事实：幂等、当前逾期与正常结清分离、时点查询")
class RiskListHitFactServiceTest {

    private final Map<String, RiskListHitFact> store = new LinkedHashMap<>();
    private RiskListHitFactMapper mapper;
    private RiskListHitFactService service;

    @BeforeEach
    void setUp() {
        mapper = mock(RiskListHitFactMapper.class);
        when(mapper.selectByIdempotencyKey(anyString())).thenAnswer(invocation ->
            store.get(invocation.getArgument(0)));
        when(mapper.insert(any(RiskListHitFact.class))).thenAnswer(invocation -> {
            RiskListHitFact fact = invocation.getArgument(0);
            store.put(fact.getIdempotencyKey(), fact);
            return 1;
        });
        when(mapper.selectBySubjectUntil(anyString(), anyString(), any(LocalDateTime.class)))
            .thenAnswer(invocation -> store.values().stream()
                .filter(fact -> fact.getSubjectType().equals(invocation.getArgument(0))
                    && fact.getSubjectHash().equals(invocation.getArgument(1)))
                .toList());
        service = new RiskListHitFactService(mapper);
    }

    @Test
    @DisplayName("相同幂等键重复写入只保存一次")
    void shouldBeIdempotentByKey() {
        LocalDateTime hitTime = LocalDateTime.of(2026, 10, 1, 10, 0);
        RiskListHitFact first = fact("CUSTOMER", "cust-hash", "QUERY", "ACTIVE", hitTime,
            "EXT-1", "inst-a", "raw-hash-1", "idem-1");
        RiskListHitFact duplicate = fact("CUSTOMER", "cust-hash", "QUERY", "ACTIVE", hitTime,
            "EXT-1", "inst-a", "raw-hash-1", "idem-1");

        RiskListHitFact saved = service.record(first);
        RiskListHitFact second = service.record(duplicate);

        verify(mapper, times(1)).insert(any(RiskListHitFact.class));
        assertAll(
            () -> assertNotNull(saved.getHitFactId()),
            () -> assertEquals("ACTIVE", saved.getHitStatus()),
            () -> assertEquals("MXN", saved.getCurrency()),
            () -> assertEquals(hitTime, saved.getAvailableTime()),
            () -> assertEquals(saved, second),
            () -> assertEquals(1, store.size())
        );
    }

    @Test
    @DisplayName("当前逾期与正常结清分别保留，负面查询排除正常结清")
    void shouldSeparateCurrentOverdueFromNormalSettled() {
        LocalDateTime hitTime = LocalDateTime.of(2026, 9, 1, 0, 0);
        service.record(fact("CUSTOMER", "cust-hash", "CURRENT_OVERDUE", "ACTIVE", hitTime,
            "BUREAU", "inst-a", "raw-a", "idem-overdue"));
        RiskListHitFact settled = fact("CUSTOMER", "cust-hash", "OVERDUE", "NORMAL_SETTLED", hitTime,
            "BUREAU", "inst-b", "raw-b", "idem-settled");
        settled.setOverdueDays(0);
        service.record(settled);

        List<RiskListHitFact> all = service.queryBySubject("CUSTOMER", "cust-hash", hitTime.plusDays(1));
        List<RiskListHitFact> negative = service.queryNegativeActive("CUSTOMER", "cust-hash",
            hitTime.plusDays(1));

        assertAll(
            () -> assertEquals(2, all.size()),
            () -> assertEquals(1, negative.size()),
            () -> assertEquals("CURRENT_OVERDUE", negative.getFirst().getHitType()),
            () -> assertEquals("inst-a", negative.getFirst().getInstitutionCode()),
            () -> assertEquals("raw-a", negative.getFirst().getRawIdentifierHash()),
            () -> assertEquals("NORMAL_SETTLED", all.get(1).getHitStatus())
        );
    }

    @Test
    @DisplayName("时点查询排除未来命中与未来可用事实并按时点截断")
    void shouldTruncateHitsAtDecisionTime() {
        LocalDateTime asOf = LocalDateTime.of(2026, 10, 15, 12, 0);
        RiskListHitFact old = fact("CUSTOMER", "cust-hash", "APPLICATION", "ACTIVE", asOf.minusDays(10),
            "SRC", "inst-a", "raw-1", "idem-old");
        old.setAvailableTime(asOf.minusDays(9));
        RiskListHitFact lateAvailable = fact("CUSTOMER", "cust-hash", "QUERY", "ACTIVE", asOf.minusDays(1),
            "SRC", "inst-b", "raw-2", "idem-late-avail");
        lateAvailable.setAvailableTime(asOf.plusHours(1));
        RiskListHitFact future = fact("CUSTOMER", "cust-hash", "OVERDUE", "ACTIVE", asOf.plusDays(1),
            "SRC", "inst-c", "raw-3", "idem-future");
        store.put(old.getIdempotencyKey(), old);
        store.put(lateAvailable.getIdempotencyKey(), lateAvailable);
        store.put(future.getIdempotencyKey(), future);

        List<RiskListHitFact> rows = service.queryBySubject("CUSTOMER", "cust-hash", asOf);

        assertAll(
            () -> assertEquals(1, rows.size()),
            () -> assertEquals("idem-old", rows.getFirst().getIdempotencyKey()),
            () -> assertEquals("inst-a", rows.getFirst().getInstitutionCode()),
            () -> assertEquals("raw-1", rows.getFirst().getRawIdentifierHash())
        );
    }

    @Test
    @DisplayName("非法命中类型、状态与缺失主体被拒绝")
    void shouldRejectInvalidHitFact() {
        LocalDateTime time = LocalDateTime.of(2026, 10, 1, 0, 0);
        assertThrows(ServiceException.class, () -> service.record(
            fact("CUSTOMER", "hash", "UNKNOWN_TYPE", "ACTIVE", time, "SRC", "i", "r", "k1")));
        assertThrows(ServiceException.class, () -> service.record(
            fact("CUSTOMER", "hash", "QUERY", "BROKEN", time, "SRC", "i", "r", "k2")));
        RiskListHitFact missingSubject = fact("CUSTOMER", "", "QUERY", "ACTIVE", time, "SRC", "i", "r", "k3");
        assertThrows(ServiceException.class, () -> service.record(missingSubject));
        RiskListHitFact badAvailable = fact("CUSTOMER", "hash", "QUERY", "ACTIVE", time, "SRC", "i", "r", "k4");
        badAvailable.setAvailableTime(time.minusSeconds(1));
        assertThrows(ServiceException.class, () -> service.record(badAvailable));
    }

    private RiskListHitFact fact(String subjectType, String subjectHash, String hitType, String status,
                                 LocalDateTime hitTime, String sourceType, String institutionCode,
                                 String rawIdentifierHash, String idempotencyKey) {
        RiskListHitFact fact = new RiskListHitFact();
        fact.setSubjectType(subjectType);
        fact.setSubjectHash(subjectHash);
        fact.setHitType(hitType);
        fact.setHitStatus(status);
        fact.setHitTime(hitTime);
        fact.setSourceType(sourceType);
        fact.setSourceRef("REF-" + idempotencyKey);
        fact.setInstitutionCode(institutionCode);
        fact.setRawIdentifierHash(rawIdentifierHash);
        fact.setIdempotencyKey(idempotencyKey);
        fact.setSeverity("HIGH");
        return fact;
    }
}
