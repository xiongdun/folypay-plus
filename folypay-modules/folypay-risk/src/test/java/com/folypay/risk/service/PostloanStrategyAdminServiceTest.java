package com.folypay.risk.service;

import com.folypay.risk.domain.RiskPostloanStrategyVersion;
import com.folypay.risk.core.postloan.PostloanPolicyDefinition;
import com.folypay.risk.domain.bo.PostloanStrategyPreviewBo;
import com.folypay.risk.domain.RiskPostloanStrategy;
import com.folypay.risk.domain.vo.PostloanStrategyVersionVo;
import com.folypay.common.mybatis.core.page.PageQuery;
import com.folypay.risk.mapper.RiskPostloanStrategyLifecycleMapper;
import com.folypay.risk.mapper.RiskPostloanStrategyMapper;
import com.folypay.risk.mapper.RiskPostloanStrategyVersionMapper;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class PostloanStrategyAdminServiceTest {

    private final PostloanStrategyService service = mock(PostloanStrategyService.class);
    private final RiskPostloanStrategyMapper strategyMapper = mock(RiskPostloanStrategyMapper.class);
    private final RiskPostloanStrategyVersionMapper versionMapper = mock(RiskPostloanStrategyVersionMapper.class);
    private final RiskPostloanStrategyLifecycleMapper lifecycleMapper = mock(RiskPostloanStrategyLifecycleMapper.class);
    private final PostloanStrategyAdminService admin = new PostloanStrategyAdminService(service, strategyMapper,
        versionMapper, lifecycleMapper);

    @Test
    void previewShouldUseSharedEvaluatorAndHaveNoWrites() {
        when(versionMapper.selectPublished()).thenReturn(List.of());
        PostloanStrategyPreviewBo event = new PostloanStrategyPreviewBo();
        event.setEventType("OVERDUE");
        event.setOverdueDays(10);
        event.setEventProductCode("INSTALLMENT_MX_STD");
        event.setEventCustomerGroup("*");
        event.setProductCode("INSTALLMENT_MX_STD");
        event.setDefinition(new PostloanPolicyDefinition(1, 100, 300, 600, 50, 650, "MANUAL_CHECK",
            "试算", List.of(new PostloanPolicyDefinition.ActionRule("OBSERVE", "LOW", "CRITICAL", null))));

        var result = admin.preview(event);

        assertTrue(result.behaviorScoreMissing());
        assertEquals("HIGH", result.candidate().level());
        assertEquals(List.of("MANUAL_CHECK"), result.candidate().actions());
        assertNull(result.candidate().riskScore());
        assertFalse(result.candidate().missingBehaviorScore() == false);
        verify(versionMapper, never()).insert(any(RiskPostloanStrategyVersion.class));
        verify(versionMapper, never()).updateById(any(RiskPostloanStrategyVersion.class));
        verify(lifecycleMapper, never()).insert(any(com.folypay.risk.domain.RiskPostloanStrategyLifecycle.class));
        verify(service, never()).createStructuredVersion(any(), any());
    }

    @Test
    void queryShouldReturnChampionContextAndReadableDefinition() {
        RiskPostloanStrategy strategy = new RiskPostloanStrategy();
        strategy.setStrategyId(1L); strategy.setStrategyCode("POSTLOAN_M1"); strategy.setCurrentVersionId(10L);
        RiskPostloanStrategyVersion version = new RiskPostloanStrategyVersion();
        version.setVersionId(10L); version.setStrategyId(1L); version.setVersionNo("V1"); version.setReleaseMode("CHAMPION");
        version.setVersionStatus("PUBLISHED"); version.setProductCode("INSTALLMENT_MX_STD"); version.setOverdueStage("M1");
        version.setCustomerGroup("*"); version.setPriority(100);
        version.setDefinitionJson("{\"schemaVersion\":1,\"mediumThreshold\":100,\"highThreshold\":300,\"criticalThreshold\":600,\"overdueRiskDelta\":50,\"lostContactRisk\":650,\"missingBehaviorScorePath\":\"MANUAL_CHECK\",\"reason\":\"test\",\"actions\":[{\"type\":\"OBSERVE\",\"minLevel\":\"LOW\",\"maxLevel\":\"CRITICAL\"}]}");
        PostloanStrategyVersionVo vo = new PostloanStrategyVersionVo(); vo.setVersionId(10L); vo.setStrategyId(1L); vo.setStrategyCode("POSTLOAN_M1"); vo.setVersionNo("V1"); vo.setReleaseMode("CHAMPION"); vo.setVersionStatus("PUBLISHED");
        when(strategyMapper.selectByCode("POSTLOAN_M1")).thenReturn(strategy);
        when(strategyMapper.selectById(1L)).thenReturn(strategy);
        when(versionMapper.selectList(any())).thenReturn(List.of(version));
        when(versionMapper.selectPublished()).thenReturn(List.of(version));
        when(versionMapper.selectById(10L)).thenReturn(version);
        when(lifecycleMapper.selectList(any())).thenReturn(List.of());
        when(service.toVo(any(), any())).thenReturn(vo);

        var page = admin.queryPage("POSTLOAN_M1", "PUBLISHED", "CHAMPION", "INSTALLMENT_MX_STD", "M1", new PageQuery());
        var detail = admin.detail(10L);

        assertEquals(1L, page.getTotal());
        assertTrue(detail.getCurrentChampion());
        assertTrue(detail.getStructuredDefinition());
        assertEquals("MANUAL_CHECK", detail.getDecodedDefinition().missingBehaviorScorePath());
        assertEquals(0, detail.getLifecycle().size());
    }
}
