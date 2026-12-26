package com.folypay.risk.service;

import com.folypay.common.core.exception.ServiceException;
import com.folypay.risk.domain.RiskListEntry;
import com.folypay.risk.domain.vo.RiskListEntryVo;
import com.folypay.risk.mapper.RiskListEntryMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DisplayName("名单分级与生命周期：观察到期、挑战加验、永久审批与申诉纠正")
class RiskListLifecycleServiceTest {

    private final Map<Long, RiskListEntry> entries = new LinkedHashMap<>();
    private RiskListEntryMapper mapper;
    private RiskListLifecycleService service;

    @BeforeEach
    void setUp() {
        mapper = mock(RiskListEntryMapper.class);
        when(mapper.selectById(any())).thenAnswer(invocation -> entries.get(invocation.getArgument(0)));
        when(mapper.updateById(any(RiskListEntry.class))).thenAnswer(invocation -> {
            RiskListEntry entry = invocation.getArgument(0);
            entries.put(entry.getEntryId(), entry);
            return 1;
        });
        service = new RiskListLifecycleService(mapper);
    }

    @Test
    @DisplayName("观察名单到达失效时间自动过期并停止作为当前命中依据")
    void shouldAutoExpireObservationEntry() {
        LocalDateTime now = LocalDateTime.of(2026, 12, 26, 12, 0);
        RiskListEntry observation = entry(1L, "BLACK", "OBSERVATION", "ACTIVE",
            now.minusDays(30), now.minusMinutes(1));
        entries.put(1L, observation);
        when(mapper.selectExpired(now)).thenReturn(List.of(observation));

        int expired = service.expireOverdue(now);

        assertAll(
            () -> assertEquals(1, expired),
            () -> assertEquals("EXPIRED", entries.get(1L).getEntryStatus()),
            () -> assertTrue(entries.get(1L).getRemark().contains("EXPIRED:")),
            () -> assertEquals(now, entries.get(1L).getUpdateTime())
        );
        verify(mapper, never()).deleteById(any());
    }

    @Test
    @DisplayName("挑战名单命中要求加验而不是直接拒绝")
    void shouldRequireStepUpForChallengeEntry() {
        RiskListEntry challenge = entry(2L, "BLACK", "CHALLENGE", "ACTIVE",
            LocalDateTime.now().minusDays(1), null);
        RiskListEntryVo vo = new RiskListEntryVo();
        vo.setEntryId(2L);
        vo.setListType("BLACK");
        vo.setListCategory("CHALLENGE");
        vo.setEntryStatus("ACTIVE");

        String action = service.resolveCategoryAction(challenge);
        String combined = service.requiredActionForEntries(List.of(vo));

        assertAll(
            () -> assertEquals("STEP_UP", action),
            () -> assertEquals("STEP_UP", combined),
            () -> assertTrue(!"REJECT".equals(combined))
        );
    }

    @Test
    @DisplayName("永久名单须审批且审批人与创建人分离")
    void shouldApprovePermanentEntryWithSeparatedReviewer() {
        RiskListEntry permanent = entry(3L, "BLACK", "PERMANENT", "INACTIVE",
            LocalDateTime.now().minusDays(1), null);
        permanent.setReviewRequiredFlag("Y");
        permanent.setCreateBy(100L);
        entries.put(3L, permanent);

        assertThrows(ServiceException.class, () -> service.approvePermanent(3L, "100", true, "ok"));

        RiskListEntry approved = service.approvePermanent(3L, "approver-1", true, "证据充分");
        assertAll(
            () -> assertEquals("ACTIVE", approved.getEntryStatus()),
            () -> assertEquals("N", approved.getReviewRequiredFlag()),
            () -> assertTrue(approved.getRemark().contains("APPROVED:approver-1")),
            () -> assertTrue(approved.getRemark().contains("证据充分"))
        );

        RiskListEntry rejected = entry(4L, "BLACK", "PERMANENT", "INACTIVE",
            LocalDateTime.now().minusDays(1), null);
        rejected.setReviewRequiredFlag("Y");
        rejected.setCreateBy(100L);
        entries.put(4L, rejected);
        RiskListEntry notApproved = service.approvePermanent(4L, "approver-2", false, "证据不足");
        assertAll(
            () -> assertEquals("INACTIVE", notApproved.getEntryStatus()),
            () -> assertTrue(notApproved.getRemark().contains("APPROVAL_REJECTED:approver-2"))
        );
    }

    @Test
    @DisplayName("永久名单误判申诉复核后停止命中并保留原记录与纠正轨迹")
    void shouldCorrectPermanentEntryAppealWithoutDeletingHistory() {
        RiskListEntry permanent = entry(5L, "BLACK", "PERMANENT", "ACTIVE",
            LocalDateTime.now().minusDays(5), null);
        permanent.setAppealStatus("NONE");
        entries.put(5L, permanent);

        RiskListEntry pending = service.submitAppeal(5L, "新证据-身份被冒用", "customer-service");
        assertAll(
            () -> assertEquals("PENDING", pending.getAppealStatus()),
            () -> assertTrue(pending.getRemark().contains("APPEAL:customer-service"))
        );

        RiskListEntry corrected = service.reviewAppeal(5L, true, "risk-reviewer", "确认冒用误判");
        assertAll(
            () -> assertEquals("APPROVED", corrected.getAppealStatus()),
            () -> assertEquals("INACTIVE", corrected.getEntryStatus()),
            () -> assertNotNull(corrected.getExpireTime()),
            () -> assertTrue(corrected.getRemark().contains("APPEAL_APPROVED:risk-reviewer")),
            () -> assertTrue(entries.containsKey(5L))
        );
        verify(mapper, never()).deleteById(any());
        assertThrows(ServiceException.class, () -> service.submitAppeal(5L, "重复申诉", "customer"));
        assertThrows(ServiceException.class, () -> service.submitAppeal(5L, "", "customer"));
    }

    private RiskListEntry entry(Long id, String listType, String category, String status,
                                LocalDateTime effectiveTime, LocalDateTime expireTime) {
        RiskListEntry entry = new RiskListEntry();
        entry.setEntryId(id);
        entry.setListType(listType);
        entry.setListCategory(category);
        entry.setSubjectType("CUSTOMER");
        entry.setSubjectHash("hash-" + id);
        entry.setSourceType("MANUAL");
        entry.setReasonCode("REASON");
        entry.setListVersion("V1");
        entry.setStrategyAction("MANUAL");
        entry.setEffectiveTime(effectiveTime);
        entry.setExpireTime(expireTime);
        entry.setEntryStatus(status);
        entry.setAppealStatus("NONE");
        entry.setReviewRequiredFlag("N");
        entry.setDelFlag("0");
        return entry;
    }
}
