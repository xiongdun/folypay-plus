package com.folypay.risk.service;

import com.folypay.risk.config.properties.RiskPostloanProperties;
import com.folypay.risk.core.postloan.PostloanPolicyDefinition;
import com.folypay.risk.domain.RiskPostloanStrategy;
import com.folypay.risk.domain.RiskPostloanStrategyDiff;
import com.folypay.risk.domain.RiskPostloanStrategyVersion;
import com.folypay.risk.domain.bo.PostloanStrategyActionBo;
import com.folypay.risk.domain.bo.PostloanStrategyCreateBo;
import com.folypay.risk.domain.bo.PostloanStrategyPreviewBo;
import com.folypay.risk.mapper.RiskPostloanStrategyDiffMapper;
import com.folypay.risk.mapper.RiskPostloanStrategyLifecycleMapper;
import com.folypay.risk.mapper.RiskPostloanStrategyMapper;
import com.folypay.risk.mapper.RiskPostloanStrategyVersionMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** 贷后策略后管到事件路由的真实服务编排验收；仓储用内存 Mapper 替身。 */
class PostloanStrategyAdminLifecycleAcceptanceTest {

    private final RiskPostloanStrategyMapper strategyMapper = mock(RiskPostloanStrategyMapper.class);
    private final RiskPostloanStrategyVersionMapper versionMapper = mock(RiskPostloanStrategyVersionMapper.class);
    private final RiskPostloanStrategyDiffMapper diffMapper = mock(RiskPostloanStrategyDiffMapper.class);
    private final RiskPostloanStrategyLifecycleMapper lifecycleMapper = mock(RiskPostloanStrategyLifecycleMapper.class);
    private final Map<Long, RiskPostloanStrategyVersion> versions = new LinkedHashMap<>();
    private RiskPostloanStrategy strategy;
    private PostloanStrategyService service;
    private PostloanStrategyAdminService admin;

    @BeforeEach
    void setUp() {
        RiskPostloanProperties properties = new RiskPostloanProperties();
        properties.setEnabled(true); properties.setConfigurableStrategyEnabled(true); properties.setObservationDays(30);
        strategy = new RiskPostloanStrategy(); strategy.setStrategyId(1L); strategy.setStrategyCode("POSTLOAN_M1");
        strategy.setStrategyName("M1"); strategy.setStatus("ACTIVE"); strategy.setDelFlag("0");
        service = new PostloanStrategyService(strategyMapper, versionMapper, diffMapper, JsonMapper.builder().build(), properties);
        admin = new PostloanStrategyAdminService(service, strategyMapper, versionMapper, lifecycleMapper);
        when(strategyMapper.selectByCode(any())).thenReturn(strategy);
        when(strategyMapper.selectById(anyLong())).thenReturn(strategy);
        when(strategyMapper.insert(any(RiskPostloanStrategy.class))).thenReturn(1);
        when(strategyMapper.updateById(any(RiskPostloanStrategy.class))).thenReturn(1);
        when(versionMapper.selectByStrategyAndVersion(anyLong(), any())).thenReturn(null);
        when(versionMapper.insert(any(RiskPostloanStrategyVersion.class))).thenAnswer(invocation -> {
            RiskPostloanStrategyVersion value = invocation.getArgument(0); versions.put(value.getVersionId(), value); return 1;
        });
        when(versionMapper.updateById(any(RiskPostloanStrategyVersion.class))).thenReturn(1);
        when(versionMapper.selectById(anyLong())).thenAnswer(invocation -> versions.get(invocation.getArgument(0)));
        when(versionMapper.selectList(any())).thenAnswer(invocation -> List.copyOf(versions.values()));
        when(versionMapper.selectPublished()).thenAnswer(invocation -> versions.values().stream()
            .filter(value -> "PUBLISHED".equals(value.getVersionStatus())).toList());
        when(diffMapper.insert(any(RiskPostloanStrategyDiff.class))).thenReturn(1);
        when(lifecycleMapper.insert(any(com.folypay.risk.domain.RiskPostloanStrategyLifecycle.class))).thenReturn(1);
        when(lifecycleMapper.selectList(any())).thenReturn(List.of());
        when(diffMapper.selectCount(any())).thenReturn(0L);
        when(diffMapper.selectList(any())).thenReturn(List.of());
        when(strategyMapper.compareAndSwitchChampion(anyLong(), any(), anyLong())).thenAnswer(invocation -> {
            Long expected = invocation.getArgument(1); Long next = invocation.getArgument(2);
            if (!java.util.Objects.equals(strategy.getCurrentVersionId(), expected)) return 0;
            strategy.setCurrentVersionId(next); return 1;
        });
        RiskPostloanStrategyVersion champion = version(100L, "V1", "CHAMPION", "PUBLISHED");
        champion.setEffectiveTime(LocalDateTime.now().minusDays(10)); versions.put(100L, champion); strategy.setCurrentVersionId(100L);
    }

    @Test
    void shouldCompleteStructuredAdminShadowChampionPauseAndRollbackFlow() {
        PostloanStrategyCreateBo shadowRequest = request("V2-SHADOW", "SHADOW", null);
        var shadow = admin.create(shadowRequest, "alice");
        assertEquals("PENDING_APPROVAL", shadow.getVersionStatus());
        assertEquals("alice", shadow.getSubmittedBy());

        PostloanStrategyPreviewBo preview = new PostloanStrategyPreviewBo();
        preview.setVersionId(shadow.getVersionId()); preview.setEventType("OVERDUE"); preview.setOverdueDays(10);
        preview.setEventProductCode("INSTALLMENT_MX_STD"); preview.setEventCustomerGroup("*"); preview.setOccurredTime(LocalDateTime.now());
        var result = admin.preview(preview);
        assertTrue(result.behaviorScoreMissing());
        assertEquals("MANUAL_CHECK", result.candidate().missingPath());
        assertEquals("V1", result.champion().versionNo());

        assertThrows(RuntimeException.class, () -> admin.approve(shadow.getVersionId(), "alice", "self"));
        admin.approve(shadow.getVersionId(), "bob", "shadow approved");
        admin.activate(shadow.getVersionId(), action("影子验证", 100L), "publisher");
        assertEquals("PUBLISHED", versions.get(shadow.getVersionId()).getVersionStatus());
        assertEquals(100L, strategy.getCurrentVersionId());

        PostloanStrategyCreateBo championRequest = request("V3", "CHAMPION", null);
        var candidate = admin.create(championRequest, "alice");
        admin.approve(candidate.getVersionId(), "bob", "approved");
        admin.activate(candidate.getVersionId(), action("冠军发布", 100L), "publisher");
        assertEquals(candidate.getVersionId(), strategy.getCurrentVersionId());
        assertEquals("ARCHIVED", versions.get(100L).getVersionStatus());

        var event = new com.folypay.risk.domain.RiskEvent(); event.setEventId("FLOW-OVERDUE"); event.setEventType("OVERDUE");
        event.setOccurredTime(LocalDateTime.now()); event.setCustomerId(11L); event.setPayloadData("{\"contextSnapshot\":{\"productCode\":\"INSTALLMENT_MX_STD\",\"customerGroup\":\"*\",\"overdueDays\":10}}");
        var decision = service.assess(event, null);
        assertEquals("V3", decision.versionNo()); assertEquals(List.of("MANUAL_CHECK"), decision.actionTypes());
        event.setPayloadData("{\"contextSnapshot\":{\"productCode\":\"CASH\",\"customerGroup\":\"*\",\"overdueDays\":10}}");
        assertThrows(RuntimeException.class, () -> service.assess(event, null));

        admin.pause(candidate.getVersionId(), action("异常暂停", null), "publisher");
        assertEquals("PAUSED", versions.get(candidate.getVersionId()).getVersionStatus());
        var rollback = admin.requestRollback(100L, action("恢复稳定版本", null), "publisher");
        assertEquals("PENDING_APPROVAL", rollback.getVersionStatus());
        assertTrue(rollback.getVersionNo().startsWith("RB-"));
        assertNotNull(rollback.getArtifactHash());
        assertEquals("ARCHIVED", versions.get(100L).getVersionStatus());
    }

    private PostloanStrategyCreateBo request(String versionNo, String mode, LocalDateTime expire) {
        PostloanStrategyCreateBo bo = new PostloanStrategyCreateBo();
        bo.setStrategyCode("POSTLOAN_M1"); bo.setStrategyName("M1贷后策略"); bo.setVersionNo(versionNo); bo.setReleaseMode(mode);
        if ("SHADOW".equals(mode)) bo.setGrayPercentage(java.math.BigDecimal.valueOf(100));
        if ("GRAY".equals(mode)) bo.setGrayPercentage(java.math.BigDecimal.TEN);
        bo.setProductCode("INSTALLMENT_MX_STD"); bo.setOverdueStage("M1"); bo.setCustomerGroup("*"); bo.setPriority(100);
        bo.setEffectiveTime(LocalDateTime.now().minusMinutes(1)); bo.setExpireTime(expire);
        bo.setDefinition(new PostloanPolicyDefinition(1, 100, 300, 600, 50, 650, "MANUAL_CHECK", "墨西哥消费分期M1观察",
            List.of(new PostloanPolicyDefinition.ActionRule("MANUAL_CHECK", "LOW", "CRITICAL", null))));
        return bo;
    }

    private PostloanStrategyActionBo action(String reason, Long expected) {
        PostloanStrategyActionBo bo = new PostloanStrategyActionBo(); bo.setReason(reason); bo.setExpectedChampionVersionId(expected); return bo;
    }

    private RiskPostloanStrategyVersion version(Long id, String no, String mode, String status) {
        RiskPostloanStrategyVersion value = new RiskPostloanStrategyVersion(); value.setVersionId(id); value.setStrategyId(1L);
        value.setVersionNo(no); value.setReleaseMode(mode); value.setVersionStatus(status); value.setProductCode("INSTALLMENT_MX_STD");
        value.setOverdueStage("M1"); value.setCustomerGroup("*"); value.setPriority(100); value.setDefinitionJson(new com.folypay.risk.core.postloan.PostloanPolicyDefinitionCodec()
            .encode(new PostloanPolicyDefinition(1, 100, 300, 600, 50, 650, "MANUAL_CHECK", "冠军", List.of(new PostloanPolicyDefinition.ActionRule("OBSERVE", "LOW", "CRITICAL", null)))));
        return value;
    }
}
