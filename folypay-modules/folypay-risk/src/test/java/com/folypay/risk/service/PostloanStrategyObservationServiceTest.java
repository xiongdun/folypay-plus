package com.folypay.risk.service;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.folypay.risk.config.properties.RiskPostloanProperties;
import com.folypay.risk.domain.RiskCollectionOutcome;
import com.folypay.risk.domain.RiskPostloanStrategyDiff;
import com.folypay.risk.domain.RiskPostloanStrategyVersion;
import com.folypay.risk.mapper.RiskCollectionOutcomeMapper;
import com.folypay.risk.mapper.RiskPostloanStrategyDiffMapper;
import com.folypay.risk.mapper.RiskPostloanStrategyVersionMapper;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.junit.jupiter.api.Assertions.assertThrows;

class PostloanStrategyObservationServiceTest {

    private final RiskPostloanStrategyVersionMapper versionMapper = mock(RiskPostloanStrategyVersionMapper.class);
    private final RiskPostloanStrategyDiffMapper diffMapper = mock(RiskPostloanStrategyDiffMapper.class);
    private final RiskCollectionOutcomeMapper outcomeMapper = mock(RiskCollectionOutcomeMapper.class);
    private final RiskPostloanProperties properties = new RiskPostloanProperties();
    private final PostloanStrategyObservationService service = new PostloanStrategyObservationService(
        versionMapper, diffMapper, outcomeMapper, properties);

    @Test
    @SuppressWarnings("unchecked")
    void shouldAggregateDiffAndNeverDeclareImmatureCandidateReady() {
        RiskPostloanStrategyVersion version = new RiskPostloanStrategyVersion();
        version.setVersionId(1L);
        version.setVersionNo("V2-SHADOW");
        version.setEffectiveTime(LocalDateTime.now().minusDays(2));
        when(versionMapper.selectById(1L)).thenReturn(version);
        RiskPostloanStrategyDiff row = new RiskPostloanStrategyDiff();
        row.setDiffId(2L);
        row.setEventId("E1");
        row.setOccurredTime(LocalDateTime.now().minusHours(1));
        row.setDiffJson("{\"changed\":true,\"championLevel\":\"MEDIUM\",\"candidateLevel\":\"HIGH\",\"championActions\":[\"OBSERVE\"],\"candidateActions\":[\"MANUAL_CHECK\"]}");
        when(diffMapper.selectCount(any(Wrapper.class))).thenReturn(1L);
        when(diffMapper.selectList(any(Wrapper.class))).thenReturn(List.of(row));
        when(outcomeMapper.selectList(any(Wrapper.class))).thenReturn(List.of());

        var result = service.observe(1L, LocalDateTime.now().minusDays(3), LocalDateTime.now(), 200);

        assertEquals(1L, result.summary().get("hitCount"));
        assertEquals(1L, result.summary().get("differentCount"));
        assertEquals(1L, result.summary().get("escalatedCount"));
        assertEquals(1L, result.summary().get("actionChangedCount"));
        assertEquals("OBSERVATION_IMMATURE", result.summary().get("maturityStatus"));
        assertEquals(false, result.summary().get("promotionConclusionAllowed"));
        assertEquals(1, result.samples().size());
        assertEquals(200, 200);
        assertTrue(result.samples().size() <= 100);
        assertFalse(result.summary().containsKey("promotionApproved"));
    }

    @Test
    void shouldRejectUnboundedObservationRange() {
        RiskPostloanStrategyVersion version = new RiskPostloanStrategyVersion();
        version.setVersionId(1L); version.setVersionNo("V1");
        when(versionMapper.selectById(1L)).thenReturn(version);
        LocalDateTime now = LocalDateTime.now();

        assertThrows(RuntimeException.class, () -> service.observe(1L, now.minusDays(367), now, 20));
    }
}
