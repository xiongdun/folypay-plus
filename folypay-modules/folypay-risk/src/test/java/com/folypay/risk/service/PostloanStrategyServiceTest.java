package com.folypay.risk.service;

import com.folypay.risk.api.domain.RemoteRiskEventBo;
import com.folypay.risk.config.properties.RiskPostloanProperties;
import com.folypay.risk.domain.RiskBehaviorView;
import com.folypay.risk.domain.RiskEvent;
import com.folypay.risk.domain.RiskPostloanStrategy;
import com.folypay.risk.domain.RiskPostloanStrategyDiff;
import com.folypay.risk.domain.RiskPostloanStrategyVersion;
import com.folypay.risk.domain.bo.PostloanStrategyVersionBo;
import com.folypay.risk.domain.vo.PostloanStrategyVersionVo;
import com.folypay.risk.event.PostloanStrategy;
import com.folypay.risk.event.RiskActionApplicationService;
import com.folypay.risk.event.RiskCollectionEffectService;
import com.folypay.risk.event.RiskPostloanService;
import com.folypay.risk.mapper.RiskAlertMapper;
import com.folypay.risk.mapper.RiskPostloanStrategyDiffMapper;
import com.folypay.risk.mapper.RiskPostloanStrategyMapper;
import com.folypay.risk.mapper.RiskPostloanStrategyVersionMapper;
import com.folypay.risk.domain.RiskAlert;
import com.folypay.risk.enums.ActionType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import tools.jackson.databind.json.JsonMapper;

import java.lang.reflect.Field;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DisplayName("版本化贷后策略路由、灰度与回滚")
class PostloanStrategyServiceTest {

    private final RiskPostloanStrategyMapper strategyMapper = mock(RiskPostloanStrategyMapper.class);
    private final RiskPostloanStrategyVersionMapper versionMapper = mock(RiskPostloanStrategyVersionMapper.class);
    private final RiskPostloanStrategyDiffMapper diffMapper = mock(RiskPostloanStrategyDiffMapper.class);
    private final JsonMapper jsonMapper = JsonMapper.builder().build();
    private final RiskPostloanProperties properties = new RiskPostloanProperties();
    private PostloanStrategyService service;

    @BeforeEach
    void setUp() {
        properties.setEnabled(true);
        properties.setConfigurableStrategyEnabled(true);
        service = new PostloanStrategyService(strategyMapper, versionMapper, diffMapper, jsonMapper, properties);
        lenient().when(versionMapper.insert(any(RiskPostloanStrategyVersion.class))).thenReturn(1);
        lenient().when(versionMapper.updateById(any(RiskPostloanStrategyVersion.class))).thenReturn(1);
        lenient().when(strategyMapper.insert(any(RiskPostloanStrategy.class))).thenReturn(1);
        lenient().when(strategyMapper.updateById(any(RiskPostloanStrategy.class))).thenReturn(1);
        lenient().when(diffMapper.insert(any(RiskPostloanStrategyDiff.class))).thenReturn(1);
    }

    @Test
    @DisplayName("按产品、逾期阶段、客群与行为评分路由不同已发布贷后策略并保留版本证据")
    void shouldRouteByProductStageGroupAndBehaviorScore() {
        RiskPostloanStrategy m1Strategy = strategy(1L, "POSTLOAN_M1");
        RiskPostloanStrategy m2Strategy = strategy(2L, "POSTLOAN_M2");
        RiskPostloanStrategyVersion m1 = version(101L, 1L, "V1", "CHAMPION", "P1", "M1", "*",
            new BigDecimal("700"), null, 10, "{\"actions\":[\"COLLECTION\",\"OBSERVE\"]}");
        RiskPostloanStrategyVersion m2 = version(102L, 2L, "V2", "CHAMPION", "P1", "M2", "VIP",
            null, null, 20, "{\"actions\":[\"COLLECTION\",\"FREEZE\"],\"criticalThreshold\":500}");
        RiskPostloanStrategyVersion lowScore = version(103L, 3L, "V3", "CHAMPION", "P2", "ALL", "*",
            BigDecimal.ZERO, new BigDecimal("800"), 5, "{\"actions\":[\"OBSERVE\"]}");
        RiskPostloanStrategyVersion highScore = version(104L, 4L, "V4", "CHAMPION", "P2", "ALL", "*",
            new BigDecimal("801"), new BigDecimal("1000"), 10, "{\"actions\":[\"COLLECTION\"]}");
        when(versionMapper.selectPublished()).thenReturn(List.of(m1, m2, lowScore, highScore));
        when(strategyMapper.selectById(1L)).thenReturn(m1Strategy);
        when(strategyMapper.selectById(2L)).thenReturn(m2Strategy);
        when(strategyMapper.selectById(3L)).thenReturn(strategy(3L, "POSTLOAN_LOW"));
        when(strategyMapper.selectById(4L)).thenReturn(strategy(4L, "POSTLOAN_HIGH"));

        PostloanStrategyService.PostloanStrategyDecision m1Decision =
            service.assess(event("E1", 10, "P1", "PRIME"), behavior("750"));
        PostloanStrategyService.PostloanStrategyDecision m2Decision =
            service.assess(event("E2", 45, "P1", "VIP"), behavior("700"));
        PostloanStrategyService.PostloanStrategyDecision lowDecision =
            service.assess(event("E3", 0, "P2", "SELECT"), behavior("700"));
        PostloanStrategyService.PostloanStrategyDecision highDecision =
            service.assess(event("E4", 0, "P2", "SELECT"), behavior("950"));

        assertAll(
            () -> assertEquals("V1", m1Decision.versionNo()),
            () -> assertEquals(1L, m1Decision.strategyId()),
            () -> assertEquals(101L, m1Decision.versionId()),
            () -> assertFalse(m1Decision.legacy()),
            () -> assertEquals(List.of("COLLECTION", "OBSERVE"), m1Decision.actionTypes()),
            () -> assertEquals("V2", m2Decision.versionNo()),
            () -> assertEquals(2L, m2Decision.strategyId()),
            () -> assertEquals(List.of("COLLECTION", "FREEZE"), m2Decision.actionTypes()),
            () -> assertEquals("HIGH", m2Decision.assessment().level()),
            () -> assertEquals("V3", lowDecision.versionNo()),
            () -> assertEquals("V4", highDecision.versionNo()),
            () -> assertEquals(List.of("COLLECTION"), highDecision.actionTypes())
        );
        assertTrue(assertThrows(RuntimeException.class,
            () -> service.assess(event("E5", 10, "P3", "ANY"), behavior("750"))).getMessage().contains("未找到匹配"));
    }

    @Test
    @DisplayName("影子策略仅记录差异不改变冠军结论与冠军状态")
    void shouldRecordShadowDiffWithoutChangingChampion() {
        RiskPostloanStrategy championStrategy = strategy(1L, "POSTLOAN_CHAMPION");
        RiskPostloanStrategy shadowStrategy = strategy(2L, "POSTLOAN_SHADOW");
        RiskPostloanStrategyVersion champion = version(101L, 1L, "V1", "CHAMPION", "*", "ALL", "*",
            null, null, 10, "{\"actions\":[\"COLLECTION\",\"OBSERVE\"]}");
        RiskPostloanStrategyVersion shadow = version(102L, 2L, "V2-SHADOW", "SHADOW", "*", "ALL", "*",
            null, null, 20, "{\"actions\":[\"COLLECTION\",\"FREEZE\",\"REDUCE_LIMIT\"],\"criticalThreshold\":100}");
        when(versionMapper.selectPublished()).thenReturn(List.of(champion, shadow));
        when(strategyMapper.selectById(1L)).thenReturn(championStrategy);
        when(strategyMapper.selectById(2L)).thenReturn(shadowStrategy);

        PostloanStrategyService.PostloanStrategyDecision decision = service.assess(
            event("E-SHADOW", 10, "P1", "PRIME"), behavior("750"));

        ArgumentCaptor<RiskPostloanStrategyDiff> captor = ArgumentCaptor.forClass(RiskPostloanStrategyDiff.class);
        verify(diffMapper).insert(captor.capture());
        RiskPostloanStrategyDiff diff = captor.getValue();
        assertAll(
            () -> assertEquals("V1", decision.versionNo()),
            () -> assertEquals(101L, decision.versionId()),
            () -> assertEquals(102L, decision.shadowVersionId()),
            () -> assertEquals("CHAMPION", decision.releaseMode()),
            () -> assertEquals(List.of("COLLECTION", "OBSERVE"), decision.actionTypes()),
            () -> assertEquals("SHADOW", diff.getCandidateMode()),
            () -> assertEquals("N", diff.getAppliedFlag()),
            () -> assertEquals(101L, diff.getChampionVersionId()),
            () -> assertEquals(102L, diff.getCandidateVersionId()),
            () -> assertTrue(diff.getDiffJson().contains("\"changed\":true")),
            () -> assertEquals("PUBLISHED", champion.getVersionStatus())
        );
        verify(versionMapper, never()).updateById(any(RiskPostloanStrategyVersion.class));
    }

    @Test
    @DisplayName("灰度命中使用灰度版本评估但冠军版本指针与状态保持不动")
    void shouldApplyGrayVersionWithoutChangingChampionStatus() {
        RiskPostloanStrategy championStrategy = strategy(1L, "POSTLOAN_CHAMPION");
        RiskPostloanStrategy grayStrategy = strategy(2L, "POSTLOAN_GRAY");
        RiskPostloanStrategyVersion champion = version(101L, 1L, "V1", "CHAMPION", "*", "ALL", "*",
            null, null, 10, "{\"actions\":[\"COLLECTION\"]}");
        RiskPostloanStrategyVersion gray = version(102L, 2L, "V2-GRAY", "GRAY", "*", "ALL", "*",
            null, null, 20, "{\"actions\":[\"COLLECTION\",\"OBSERVE\"]}");
        gray.setGrayPercentage(BigDecimal.valueOf(100));
        when(versionMapper.selectPublished()).thenReturn(List.of(champion, gray));
        when(strategyMapper.selectById(1L)).thenReturn(championStrategy);
        when(strategyMapper.selectById(2L)).thenReturn(grayStrategy);

        PostloanStrategyService.PostloanStrategyDecision decision = service.assess(
            event("E-GRAY", 10, "P1", "PRIME"), behavior("850"));

        ArgumentCaptor<RiskPostloanStrategyDiff> captor = ArgumentCaptor.forClass(RiskPostloanStrategyDiff.class);
        verify(diffMapper).insert(captor.capture());
        assertAll(
            () -> assertEquals("V2-GRAY", decision.versionNo()),
            () -> assertEquals(102L, decision.versionId()),
            () -> assertEquals(101L, decision.championVersionId()),
            () -> assertEquals("V1", decision.championVersionNo()),
            () -> assertEquals("GRAY", decision.releaseMode()),
            () -> assertTrue(decision.grayApplied()),
            () -> assertEquals(List.of("COLLECTION", "OBSERVE"), decision.actionTypes()),
            () -> assertEquals("Y", captor.getValue().getAppliedFlag()),
            () -> assertEquals("PUBLISHED", champion.getVersionStatus()),
            () -> assertEquals("GRAY", gray.getReleaseMode())
        );
        verify(versionMapper, never()).updateById(any(RiskPostloanStrategyVersion.class));
        verify(strategyMapper, never()).updateById(any(RiskPostloanStrategy.class));
    }

    @Test
    @DisplayName("贷后策略版本审批、激活与回滚保留历史版本与归档证据")
    void shouldApproveActivateAndRollbackWithEvidence() {
        AtomicReference<RiskPostloanStrategy> strategyRef = new AtomicReference<>();
        AtomicReference<RiskPostloanStrategyVersion> versionRef = new AtomicReference<>();
        when(strategyMapper.selectByCode("POSTLOAN_V1")).thenAnswer(invocation -> strategyRef.get());
        when(strategyMapper.insert(any(RiskPostloanStrategy.class))).thenAnswer(invocation -> {
            strategyRef.set(invocation.getArgument(0));
            return 1;
        });
        when(strategyMapper.selectById(anyLong())).thenAnswer(invocation -> strategyRef.get());
        when(versionMapper.selectByStrategyAndVersion(anyLong(), any())).thenReturn(null);
        when(versionMapper.insert(any(RiskPostloanStrategyVersion.class))).thenAnswer(invocation -> {
            versionRef.set(invocation.getArgument(0));
            return 1;
        });
        when(versionMapper.selectById(anyLong())).thenAnswer(invocation -> versionRef.get());
        when(versionMapper.selectList(any())).thenReturn(List.of());

        PostloanStrategyVersionBo bo = new PostloanStrategyVersionBo();
        bo.setStrategyCode("POSTLOAN_V1");
        bo.setStrategyName("默认贷后策略");
        bo.setVersionNo("DB-V1");
        bo.setDefinitionJson("{\"actions\":[\"COLLECTION\",\"OBSERVE\"]}");
        bo.setSubmittedBy("alice");
        bo.setEffectiveTime(LocalDateTime.now().minusMinutes(1));
        PostloanStrategyVersionVo created = service.createVersion(bo);

        assertAll(
            () -> assertEquals("PENDING_APPROVAL", created.getVersionStatus()),
            () -> assertNotNull(created.getArtifactHash()),
            () -> assertEquals("CHAMPION", created.getReleaseMode()),
            () -> assertEquals("ALL", created.getOverdueStage())
        );
        assertTrue(assertThrows(RuntimeException.class,
            () -> service.approve(created.getVersionId(), "alice", "self")).getMessage().contains("提交人不能审批"));
        PostloanStrategyVersionVo approved = service.approve(created.getVersionId(), "bob", "ok");
        assertEquals("APPROVED", approved.getVersionStatus());
        assertEquals("bob", approved.getApprovedBy());
        PostloanStrategyVersionVo activated = service.activate(created.getVersionId(), LocalDateTime.now());
        assertAll(
            () -> assertEquals("PUBLISHED", activated.getVersionStatus()),
            () -> assertEquals(created.getVersionId(), strategyRef.get().getCurrentVersionId())
        );

        RiskPostloanStrategyVersion current = versionRef.get();
        RiskPostloanStrategyVersion old = version(201L, current.getStrategyId(), "DB-V0", "ARCHIVED");
        current.setVersionStatus("PUBLISHED");
        current.setReleaseMode("CHAMPION");
        when(versionMapper.selectById(201L)).thenReturn(old);
        when(versionMapper.selectList(any())).thenReturn(List.of(current));
        PostloanStrategyVersionVo rolledBack = service.rollback(201L, "ops", "恢复稳定版本");

        assertAll(
            () -> assertTrue(rolledBack.getVersionNo().startsWith("RB-")),
            () -> assertEquals("PENDING_APPROVAL", rolledBack.getVersionStatus()),
            () -> assertEquals("CHAMPION", rolledBack.getReleaseMode()),
            () -> assertEquals("PUBLISHED", current.getVersionStatus()),
            () -> assertEquals(201L, rolledBack.getPreviousVersionId()),
            () -> assertEquals("DB-V0", targetVersion(201L).getVersionNo()),
            () -> assertEquals(current.getVersionId(), strategyRef.get().getCurrentVersionId())
        );
    }

    @Test
    @DisplayName("贷后策略服务接入事件评估后预警写入策略版本与处置动作证据")
    void shouldRecordVersionEvidenceOnAlert() throws Exception {
        RiskPostloanStrategyVersion champion = version(101L, 1L, "V2-CHAMPION", "CHAMPION", "*", "ALL", "*",
            null, null, 10, "{\"actions\":[\"COLLECTION\",\"REDUCE_LIMIT\"]}");
        when(versionMapper.selectPublished()).thenReturn(List.of(champion));
        when(strategyMapper.selectById(1L)).thenReturn(strategy(1L, "POSTLOAN_M2"));
        RiskAlertMapper alertMapper = mock(RiskAlertMapper.class);
        RiskActionApplicationService actionService = mock(RiskActionApplicationService.class);
        RiskCollectionEffectService effectService = mock(RiskCollectionEffectService.class);
        when(alertMapper.selectOne(any())).thenReturn(null);
        when(alertMapper.insert(any(RiskAlert.class))).thenReturn(1);
        when(alertMapper.updateById(any(RiskAlert.class))).thenReturn(1);
        RiskPostloanService postloanService = new RiskPostloanService(alertMapper, actionService, effectService,
            new PostloanStrategy(), jsonMapper);
        Field field = RiskPostloanService.class.getDeclaredField("postloanStrategyService");
        field.setAccessible(true);
        field.set(postloanService, service);

        RiskAlert alert = postloanService.evaluate(event("E-ALERT", 45, "P1", "PRIME"), behavior("800"));

        ArgumentCaptor<RiskAlert> alertCaptor = ArgumentCaptor.forClass(RiskAlert.class);
        verify(alertMapper, atLeastOnce()).updateById(alertCaptor.capture());
        assertAll(
            () -> assertEquals("V2-CHAMPION", alert.getStrategyVersion()),
            () -> assertEquals(1L, alert.getStrategyId()),
            () -> assertEquals(101L, alert.getStrategyVersionId()),
            () -> assertTrue(alert.getEvidenceData().contains("championVersionId")),
            () -> assertTrue(alert.getEvidenceData().contains("REDUCE_LIMIT"))
        );
        verify(actionService, atLeastOnce()).create(any(), any(),
            eq(ActionType.COLLECTION), eq("COMMAND"), eq("NOT_REQUIRED"), eq(null));
        verify(actionService, atLeastOnce()).create(any(), any(),
            eq(ActionType.REDUCE_LIMIT), eq("COMMAND"), eq("NOT_REQUIRED"), eq(null));
    }

    private RiskEvent alertEvent(RiskAlert alert) {
        RiskEvent event = event("E-ALERT", 45, "P1", "PRIME");
        return event;
    }

    private RiskPostloanStrategy strategy(Long id, String code) {
        RiskPostloanStrategy strategy = new RiskPostloanStrategy();
        strategy.setStrategyId(id);
        strategy.setStrategyCode(code);
        strategy.setStrategyName(code);
        strategy.setStatus("ACTIVE");
        strategy.setCurrentVersionId(100L + id);
        return strategy;
    }

    private RiskPostloanStrategyVersion version(Long id, Long strategyId, String versionNo, String mode,
                                                String product, String stage, String group,
                                                BigDecimal minScore, BigDecimal maxScore, int priority,
                                                String definition) {
        RiskPostloanStrategyVersion version = new RiskPostloanStrategyVersion();
        version.setVersionId(id);
        version.setStrategyId(strategyId);
        version.setVersionNo(versionNo);
        version.setReleaseMode(mode);
        version.setGrayPercentage(BigDecimal.valueOf(100));
        version.setProductCode(product);
        version.setOverdueStage(stage);
        version.setCustomerGroup(group);
        version.setMinBehaviorScore(minScore);
        version.setMaxBehaviorScore(maxScore);
        version.setDefinitionJson(definition);
        version.setVersionStatus("PUBLISHED");
        version.setPriority(priority);
        version.setEffectiveTime(LocalDateTime.of(2026, 12, 1, 0, 0));
        return version;
    }

    private RiskPostloanStrategyVersion targetVersion(Long versionId) {
        return versionMapper.selectById(versionId);
    }

    private RiskEvent event(String id, int overdueDays, String productCode, String customerGroup) {
        RemoteRiskEventBo payload = new RemoteRiskEventBo();
        payload.setEventId(id);
        payload.setEventType("OVERDUE");
        payload.setContextSnapshot(Map.of("overdueDays", overdueDays, "productCode", productCode,
            "customerGroup", customerGroup));
        RiskEvent event = new RiskEvent();
        event.setEventId(id);
        event.setEventType("OVERDUE");
        event.setCustomerId(11L);
        event.setLoanContractId(22L);
        event.setProductId(1L);
        event.setOccurredTime(LocalDateTime.of(2026, 12, 15, 12, 0));
        event.setReceivedTime(LocalDateTime.now());
        event.setLateFlag("N");
        event.setPayloadData(jsonMapper.writeValueAsString(payload));
        return event;
    }

    private RiskBehaviorView behavior(String score) {
        RiskBehaviorView behavior = new RiskBehaviorView();
        behavior.setCurrentOverdueFlag("Y");
        behavior.setBehaviorScore(new BigDecimal(score));
        behavior.setAsOfTime(LocalDateTime.of(2026, 12, 15, 12, 0));
        behavior.setSourceEventIds("E1");
        return behavior;
    }

    private RiskPostloanStrategyVersion version(Long id, Long strategyId, String versionNo, String status) {
        RiskPostloanStrategyVersion version = new RiskPostloanStrategyVersion();
        version.setVersionId(id);
        version.setStrategyId(strategyId);
        version.setVersionNo(versionNo);
        version.setVersionStatus(status);
        version.setReleaseMode("CHAMPION");
        version.setRemark("");
        return version;
    }
}
