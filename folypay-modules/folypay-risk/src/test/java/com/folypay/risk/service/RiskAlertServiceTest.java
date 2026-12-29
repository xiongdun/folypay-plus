package com.folypay.risk.service;

import com.folypay.risk.domain.RiskAlert;
import com.folypay.risk.domain.bo.RiskAlertStatusBo;
import com.folypay.risk.event.RiskActionApplicationService;
import com.folypay.risk.mapper.RiskActionMapper;
import com.folypay.risk.mapper.RiskAlertMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import tools.jackson.databind.json.JsonMapper;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("风险预警状态流转")
class RiskAlertServiceTest {

    @Mock
    private RiskAlertMapper alertMapper;

    @Mock
    private RiskActionMapper actionMapper;

    @Mock
    private RiskActionApplicationService actionService;

    @Spy
    private JsonMapper jsonMapper = JsonMapper.builder().build();

    @InjectMocks
    private RiskAlertService service;

    @Test
    @DisplayName("历史轨迹为空时初始化为空数组后追加记录")
    void shouldAppendStatusHistoryWhenHistoryIsNull() {
        RiskAlert alert = new RiskAlert();
        alert.setAlertId(910000000000007609L);
        alert.setAlertLevel("HIGH");
        alert.setAlertStatus("OPEN");
        when(alertMapper.selectById(alert.getAlertId())).thenReturn(alert);
        RiskAlertStatusBo bo = new RiskAlertStatusBo();
        bo.setStatus("ESCALATED");
        bo.setReason("升级测试");

        service.changeStatus(alert.getAlertId(), bo);

        assertTrue(alert.getLevelHistory().contains("\"level\":\"HIGH\""));
        assertTrue(alert.getStatusHistory().contains("\"status\":\"ESCALATED\""));
        assertTrue(alert.getStatusHistory().contains("升级测试"));
        verify(alertMapper).updateById(alert);
    }
}
