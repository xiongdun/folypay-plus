package com.folypay.risk.service;

import com.folypay.risk.config.properties.RiskPostloanProperties;
import com.folypay.risk.core.postloan.PostloanPolicyDefinitionCodec;
import com.folypay.risk.domain.RiskPostloanStrategy;
import com.folypay.risk.domain.RiskPostloanStrategyLifecycle;
import com.folypay.risk.domain.RiskPostloanStrategyVersion;
import com.folypay.risk.mapper.RiskPostloanStrategyDiffMapper;
import com.folypay.risk.mapper.RiskPostloanStrategyMapper;
import com.folypay.risk.mapper.RiskPostloanStrategyVersionMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import tools.jackson.databind.json.JsonMapper;

import java.lang.reflect.Field;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class PostloanStrategyControlledServiceTest {

    private final RiskPostloanStrategyMapper strategyMapper = mock(RiskPostloanStrategyMapper.class);
    private final RiskPostloanStrategyVersionMapper versionMapper = mock(RiskPostloanStrategyVersionMapper.class);
    private final RiskPostloanStrategyDiffMapper diffMapper = mock(RiskPostloanStrategyDiffMapper.class);
    private final PostloanStrategyLifecycleService lifecycle = mock(PostloanStrategyLifecycleService.class);
    private PostloanStrategyService service;

    @BeforeEach
    void setUp() throws Exception {
        RiskPostloanProperties properties = new RiskPostloanProperties();
        properties.setConfigurableStrategyEnabled(true);
        service = new PostloanStrategyService(strategyMapper, versionMapper, diffMapper, JsonMapper.builder().build(), properties);
        Field field = PostloanStrategyService.class.getDeclaredField("lifecycleService");
        field.setAccessible(true);
        field.set(service, lifecycle);
        when(versionMapper.updateById(any(RiskPostloanStrategyVersion.class))).thenReturn(1);
    }

    @Test
    void shadowActivationRequiresEffectiveChampionCoverage() {
        RiskPostloanStrategy strategy = strategy(1L);
        RiskPostloanStrategyVersion shadow = version(2L, "S1", "SHADOW", "APPROVED");
        when(strategyMapper.selectById(1L)).thenReturn(strategy);
        when(versionMapper.selectById(2L)).thenReturn(shadow);
        when(versionMapper.selectList(any())).thenReturn(List.of());
        when(versionMapper.selectPublished()).thenReturn(List.of());

        RuntimeException error = assertThrows(RuntimeException.class, () -> service.activateControlled(2L,
            LocalDateTime.now(), "ops", "影子验证", null, true));

        assertEquals(true, error.getMessage().contains("缺少覆盖"));
    }

    @Test
    void shadowActivationMayDependOnCoveringChampionFromAnotherStrategy() {
        RiskPostloanStrategy strategy = strategy(1L);
        RiskPostloanStrategyVersion shadow = version(2L, "S1", "SHADOW", "APPROVED");
        RiskPostloanStrategyVersion champion = version(9L, "C1", "CHAMPION", "PUBLISHED");
        champion.setStrategyId(99L);
        champion.setOverdueStage("ALL");
        when(strategyMapper.selectById(1L)).thenReturn(strategy);
        when(versionMapper.selectById(2L)).thenReturn(shadow);
        when(versionMapper.selectList(any())).thenReturn(List.of());
        when(versionMapper.selectPublished()).thenReturn(List.of(champion));

        service.activateControlled(2L, LocalDateTime.now(), "ops", "影子验证", null, true);

        assertEquals("PUBLISHED", shadow.getVersionStatus());
        ArgumentCaptor<RiskPostloanStrategyLifecycle> captor = ArgumentCaptor.forClass(RiskPostloanStrategyLifecycle.class);
        verify(lifecycle).append(captor.capture());
        assertEquals("ACTIVATE", captor.getValue().getAction());
    }

    @Test
    void staleExpectedChampionIsRejectedAndRecordedInIndependentLifecycleTransaction() {
        RiskPostloanStrategy strategy = strategy(1L);
        strategy.setCurrentVersionId(9L);
        RiskPostloanStrategyVersion candidate = version(2L, "C2", "CHAMPION", "APPROVED");
        when(strategyMapper.selectById(1L)).thenReturn(strategy);
        when(versionMapper.selectById(2L)).thenReturn(candidate);

        assertThrows(RuntimeException.class, () -> service.activateControlled(2L, LocalDateTime.now(),
            "publisher", "发布冠军", 8L, true));

        ArgumentCaptor<RiskPostloanStrategyLifecycle> captor = ArgumentCaptor.forClass(RiskPostloanStrategyLifecycle.class);
        verify(lifecycle).append(captor.capture());
        assertEquals("ACTIVATE_CONFLICT", captor.getValue().getAction());
        assertEquals("publisher", captor.getValue().getActor());
    }

    @Test
    void concurrentPublisherLosesDatabaseCompareAndSwitchAndIsRecorded() {
        RiskPostloanStrategy strategy = strategy(1L);
        RiskPostloanStrategyVersion candidate = version(2L, "C2", "CHAMPION", "APPROVED");
        when(strategyMapper.selectById(1L)).thenReturn(strategy);
        when(versionMapper.selectById(2L)).thenReturn(candidate);
        when(versionMapper.selectList(any())).thenReturn(List.of());
        when(strategyMapper.compareAndSwitchChampion(1L, null, 2L)).thenReturn(0);

        assertThrows(RuntimeException.class, () -> service.activateControlled(2L, LocalDateTime.now(),
            "publisher-b", "并发发布", null, true));

        ArgumentCaptor<RiskPostloanStrategyLifecycle> captor = ArgumentCaptor.forClass(RiskPostloanStrategyLifecycle.class);
        verify(lifecycle).append(captor.capture());
        assertEquals("ACTIVATE_CONFLICT", captor.getValue().getAction());
    }

    @Test
    void pauseAndStopAreControlledAuditedTransitions() {
        RiskPostloanStrategy strategy = strategy(1L);
        RiskPostloanStrategyVersion version = version(2L, "S1", "SHADOW", "PUBLISHED");
        when(versionMapper.selectById(2L)).thenReturn(version);
        when(strategyMapper.selectById(1L)).thenReturn(strategy);

        service.pause(2L, "ops", "观察异常");
        assertEquals("PAUSED", version.getVersionStatus());
        service.stop(2L, "ops", "策略下线");
        assertEquals("STOPPED", version.getVersionStatus());
        ArgumentCaptor<RiskPostloanStrategyLifecycle> captor = ArgumentCaptor.forClass(RiskPostloanStrategyLifecycle.class);
        verify(lifecycle, org.mockito.Mockito.times(2)).append(captor.capture());
        assertEquals(List.of("PAUSE", "STOP"), captor.getAllValues().stream().map(RiskPostloanStrategyLifecycle::getAction).toList());
    }

    @Test
    void runtimeFiltersFutureExpiredAndPausedAtEventOccurrenceTime() {
        LocalDateTime occurred = LocalDateTime.of(2026, 12, 20, 12, 0);
        RiskPostloanStrategy strategy = strategy(1L);
        RiskPostloanStrategyVersion expired = version(1L, "OLD", "CHAMPION", "PUBLISHED");
        expired.setEffectiveTime(occurred.minusDays(30));
        expired.setExpireTime(occurred.minusSeconds(1));
        RiskPostloanStrategyVersion future = version(2L, "FUTURE", "CHAMPION", "PUBLISHED");
        future.setEffectiveTime(occurred.plusSeconds(1));
        RiskPostloanStrategyVersion paused = version(3L, "PAUSED", "CHAMPION", "PAUSED");
        RiskPostloanStrategyVersion active = version(4L, "ACTIVE", "CHAMPION", "PUBLISHED");
        active.setEffectiveTime(occurred);
        active.setPriority(20);
        when(versionMapper.selectPublished()).thenReturn(List.of(expired, future, paused, active));
        when(strategyMapper.selectById(1L)).thenReturn(strategy);
        var event = new com.folypay.risk.domain.RiskEvent();
        event.setEventId("LATE-1"); event.setEventType("PROMISE_BROKEN"); event.setOccurredTime(occurred);
        event.setPayloadData("{\"contextSnapshot\":{\"productCode\":\"INSTALLMENT_MX_STD\",\"customerGroup\":\"*\",\"overdueDays\":10}}");
        var result = service.assess(event, null);

        assertEquals("ACTIVE", result.versionNo());
        assertEquals(4L, result.versionId());
    }

    private RiskPostloanStrategy strategy(Long id) {
        RiskPostloanStrategy strategy = new RiskPostloanStrategy();
        strategy.setStrategyId(id); strategy.setStrategyCode("POSTLOAN_TEST"); strategy.setCurrentVersionId(null);
        return strategy;
    }

    private RiskPostloanStrategyVersion version(Long id, String no, String mode, String status) {
        RiskPostloanStrategyVersion version = new RiskPostloanStrategyVersion();
        version.setVersionId(id); version.setStrategyId(1L); version.setVersionNo(no); version.setReleaseMode(mode);
        version.setVersionStatus(status); version.setProductCode("INSTALLMENT_MX_STD"); version.setOverdueStage("M1");
        version.setCustomerGroup("*"); version.setPriority(100); version.setEffectiveTime(LocalDateTime.now().minusDays(1));
        version.setDefinitionJson(new PostloanPolicyDefinitionCodec().encode(new com.folypay.risk.core.postloan.PostloanPolicyDefinition(
            1, 100, 300, 600, 50, 650, "MANUAL_CHECK", "test", List.of(new com.folypay.risk.core.postloan.PostloanPolicyDefinition.ActionRule(
            "OBSERVE", "LOW", "CRITICAL", null)))));
        return version;
    }
}
