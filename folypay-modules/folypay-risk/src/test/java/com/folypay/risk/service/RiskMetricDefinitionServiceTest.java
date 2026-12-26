package com.folypay.risk.service;

import com.folypay.common.core.exception.ServiceException;
import com.folypay.risk.domain.RiskMetricDefinition;
import com.folypay.risk.domain.bo.MetricDefinitionBo;
import com.folypay.risk.domain.vo.MetricDefinitionVo;
import com.folypay.risk.mapper.RiskMetricDefinitionMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Spy;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import tools.jackson.databind.json.JsonMapper;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class RiskMetricDefinitionServiceTest {

    @Mock
    private RiskMetricDefinitionMapper definitionMapper;
    @Spy
    private JsonMapper jsonMapper = JsonMapper.builder().build();
    @InjectMocks
    private RiskMetricDefinitionService service;

    @Test
    void shouldCreateNewVersionArchiveOldAndKeepHashAndWindow() {
        RiskMetricDefinition v1 = definition(1L, "FPD7", 1, "ACTIVE", "old");
        when(definitionMapper.selectLatestByCode("FPD7")).thenReturn(null, v1);
        when(definitionMapper.selectByCodeAndVersion("FPD7", 1)).thenReturn(null);
        when(definitionMapper.selectByCodeAndVersion("FPD7", 2)).thenReturn(null);
        when(definitionMapper.selectList(any())).thenReturn(List.of(), List.of(v1));
        when(definitionMapper.insert(any(RiskMetricDefinition.class))).thenReturn(1);
        ArgumentCaptor<RiskMetricDefinition> captor = ArgumentCaptor.forClass(RiskMetricDefinition.class);

        MetricDefinitionBo first = new MetricDefinitionBo();
        first.setMetricCode("FPD7");
        first.setMetricName("首逾7天率");
        first.setWindowType("DAY");
        first.setWindowDays(7);
        first.setDefinitionJson("{\"numerator\":\"dpd7_plus\",\"denominator\":\"disbursed\"}");
        MetricDefinitionVo v1Created = service.createVersion(first);

        MetricDefinitionBo second = new MetricDefinitionBo();
        second.setMetricCode("FPD7");
        second.setMetricName("首逾7天率");
        second.setWindowType("WEEK");
        second.setWindowDays(14);
        second.setDefinitionJson("{\"numerator\":\"dpd7_plus\",\"denominator\":\"disbursed\",\"exclude\":\"extension\"}");
        second.setChangeNote("排除展期灰样本");
        MetricDefinitionVo v2Created = service.createVersion(second);

        verify(definitionMapper, times(2)).insert(captor.capture());
        assertAll(
            () -> assertEquals(1, v1Created.getVersionNo()),
            () -> assertEquals("ACTIVE", v1Created.getStatus()),
            () -> assertEquals(64, v1Created.getDefinitionHash().length()),
            () -> assertEquals("ARCHIVED", v1.getStatus()),
            () -> assertEquals(2, v2Created.getVersionNo()),
            () -> assertEquals("WEEK", v2Created.getWindowType()),
            () -> assertEquals(14, v2Created.getWindowDays()),
            () -> assertTrue(v2Created.getDefinitionHash().length() == 64),
            () -> assertNotEquals(v1Created.getDefinitionHash(), v2Created.getDefinitionHash()),
            () -> verify(definitionMapper).updateById(v1)
        );
    }

    @Test
    void shouldRejectInvalidMetricDefinition() {
        MetricDefinitionBo invalidJson = new MetricDefinitionBo();
        invalidJson.setMetricCode("FPD7");
        invalidJson.setMetricName("首逾");
        invalidJson.setDefinitionJson("not-json");
        assertThrows(ServiceException.class, () -> service.createVersion(invalidJson));

        MetricDefinitionBo invalidWindow = new MetricDefinitionBo();
        invalidWindow.setMetricCode("FPD7");
        invalidWindow.setMetricName("首逾");
        invalidWindow.setWindowType("YEAR");
        invalidWindow.setDefinitionJson("{\"numerator\":\"a\"}");
        assertThrows(ServiceException.class, () -> service.createVersion(invalidWindow));
    }

    private RiskMetricDefinition definition(Long id, String code, int version, String status, String json) {
        RiskMetricDefinition d = new RiskMetricDefinition();
        d.setDefinitionId(id);
        d.setMetricCode(code);
        d.setMetricName("首逾7天率");
        d.setVersionNo(version);
        d.setWindowType("DAY");
        d.setWindowDays(7);
        d.setDefinitionJson(json);
        d.setStatus(status);
        return d;
    }
}
