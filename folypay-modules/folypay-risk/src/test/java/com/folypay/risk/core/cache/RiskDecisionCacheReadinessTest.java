package com.folypay.risk.core.cache;

import com.folypay.common.core.exception.ServiceException;
import com.folypay.risk.config.properties.RiskDecisionCacheProperties;
import com.folypay.risk.core.decision.DecisionVariablePreparer;
import com.folypay.risk.domain.RiskStrategyRelease;
import com.folypay.risk.domain.RiskStrategyVersion;
import com.folypay.risk.mapper.RiskModelMapper;
import com.folypay.risk.mapper.RiskModelVersionMapper;
import com.folypay.risk.mapper.RiskStrategyReleaseMapper;
import com.folypay.risk.mapper.RiskStrategyVersionMapper;
import com.folypay.risk.service.IRiskModelVersionService;
import com.folypay.risk.service.IRiskStrategyVersionService;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** 启动预热与 ready 门禁测试。 */
class RiskDecisionCacheReadinessTest {

    private final RiskDecisionCacheProperties properties = new RiskDecisionCacheProperties();
    private final RiskStrategyReleaseMapper releaseMapper = mock(RiskStrategyReleaseMapper.class);
    private final RiskStrategyVersionMapper versionMapper = mock(RiskStrategyVersionMapper.class);
    private final RiskModelVersionMapper modelVersionMapper = mock(RiskModelVersionMapper.class);
    private final RiskModelMapper modelMapper = mock(RiskModelMapper.class);
    private final IRiskStrategyVersionService strategyVersionService = mock(IRiskStrategyVersionService.class);
    private final IRiskModelVersionService modelVersionService = mock(IRiskModelVersionService.class);
    private final DecisionVariablePreparer variablePreparer = mock(DecisionVariablePreparer.class);

    @Test
    void trafficIsRejectedUntilCurrentAssetsAreWarmed() {
        RiskStrategyRelease release = new RiskStrategyRelease();
        release.setReleaseId(1L);
        release.setStrategyVersionId(2L);
        RiskStrategyVersion version = new RiskStrategyVersion();
        version.setStrategyVersionId(2L);
        version.setVariableSetId(3L);
        version.setVariableSetVersion("VS1");
        when(releaseMapper.selectList(any())).thenReturn(List.of(release));
        when(versionMapper.selectByIds(any())).thenReturn(List.of(version));
        when(modelVersionMapper.selectList(any())).thenReturn(List.of());
        RiskDecisionCacheReadiness readiness = readiness();

        assertEquals(RiskDecisionCacheReadiness.State.WARMING, readiness.state());
        assertThrows(ServiceException.class, readiness::assertReady);

        readiness.run(null);

        assertEquals(RiskDecisionCacheReadiness.State.READY, readiness.state());
        assertDoesNotThrow(readiness::assertReady);
        verify(strategyVersionService).getCompiledStrategy(2L);
        verify(variablePreparer).warm(3L, "VS1");
    }

    @Test
    void warmFailureKeepsInstanceOutOfTraffic() {
        when(releaseMapper.selectList(any())).thenThrow(new IllegalStateException("database unavailable"));
        RiskDecisionCacheReadiness readiness = readiness();

        readiness.run(null);

        assertEquals(RiskDecisionCacheReadiness.State.NOT_READY, readiness.state());
        assertThrows(ServiceException.class, readiness::assertReady);
    }

    private RiskDecisionCacheReadiness readiness() {
        return new RiskDecisionCacheReadiness(properties, releaseMapper, versionMapper, modelVersionMapper,
            modelMapper, strategyVersionService, modelVersionService, variablePreparer);
    }
}
