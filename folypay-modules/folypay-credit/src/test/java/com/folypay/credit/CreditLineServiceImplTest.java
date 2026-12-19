package com.folypay.credit;

import com.folypay.common.core.exception.ServiceException;
import com.folypay.credit.domain.CreditLine;
import com.folypay.credit.domain.CreditLineLog;
import com.folypay.credit.enums.CreditLineStatusEnum;
import com.folypay.credit.mapper.CreditLineLogMapper;
import com.folypay.credit.mapper.CreditLineMapper;
import com.folypay.credit.service.IBizStatusLogService;
import com.folypay.credit.service.impl.CreditLineServiceImpl;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 额度账户单元测试(占用/释放/冻结/可用额度校验)
 *
 * @author xiongdun
 * @since 2026/12/12
 */
@ExtendWith(MockitoExtension.class)
class CreditLineServiceImplTest {

    @Mock
    private CreditLineMapper lineMapper;

    @Mock
    private CreditLineLogMapper lineLogMapper;

    @Mock
    private IBizStatusLogService bizStatusLogService;

    @InjectMocks
    private CreditLineServiceImpl lineService;

    private CreditLine buildLine() {
        CreditLine line = new CreditLine();
        line.setLineId(1L);
        line.setTotalAmount(new BigDecimal("1000"));
        line.setUsedAmount(BigDecimal.ZERO);
        line.setAvailableAmount(new BigDecimal("1000"));
        line.setFrozenAmount(BigDecimal.ZERO);
        line.setBizStatus(CreditLineStatusEnum.NORMAL.getCode());
        line.setVersion(0);
        return line;
    }

    @Test
    void testOccupy_Success() {
        CreditLine line = buildLine();
        when(lineMapper.selectById(1L)).thenReturn(line);
        when(lineMapper.updateById(any(CreditLine.class))).thenReturn(1);
        lineService.occupy(1L, new BigDecimal("300"), "用信放款", "LOAN", "LN001");
        ArgumentCaptor<CreditLine> captor = ArgumentCaptor.forClass(CreditLine.class);
        verify(lineMapper).updateById(captor.capture());
        assertEquals(new BigDecimal("300"), captor.getValue().getUsedAmount());
        assertEquals(new BigDecimal("700"), captor.getValue().getAvailableAmount());
        verify(lineLogMapper).insert(any(CreditLineLog.class));
    }

    @Test
    void testOccupy_InsufficientAvailable() {
        CreditLine line = buildLine();
        line.setAvailableAmount(new BigDecimal("100"));
        when(lineMapper.selectById(1L)).thenReturn(line);
        ServiceException ex = assertThrows(ServiceException.class,
            () -> lineService.occupy(1L, new BigDecimal("1000"), "x", null, null));
        assertTrue(ex.getMessage().contains("可用额度不足"));
    }

    @Test
    void testOccupy_FrozenLine() {
        CreditLine line = buildLine();
        line.setBizStatus(CreditLineStatusEnum.FROZEN.getCode());
        when(lineMapper.selectById(1L)).thenReturn(line);
        assertThrows(ServiceException.class, () -> lineService.occupy(1L, new BigDecimal("100"), "x", null, null));
    }

    @Test
    void testRelease() {
        CreditLine line = buildLine();
        line.setUsedAmount(new BigDecimal("500"));
        line.setAvailableAmount(new BigDecimal("500"));
        when(lineMapper.selectById(1L)).thenReturn(line);
        when(lineMapper.updateById(any(CreditLine.class))).thenReturn(1);
        lineService.release(1L, new BigDecimal("200"), "还款释放", "REPAY", "R001");
        ArgumentCaptor<CreditLine> captor = ArgumentCaptor.forClass(CreditLine.class);
        verify(lineMapper).updateById(captor.capture());
        assertEquals(new BigDecimal("300"), captor.getValue().getUsedAmount());
        assertEquals(new BigDecimal("700"), captor.getValue().getAvailableAmount());
    }

    @Test
    void testFreeze() {
        CreditLine line = buildLine();
        when(lineMapper.selectById(1L)).thenReturn(line);
        when(lineMapper.updateById(any(CreditLine.class))).thenReturn(1);
        lineService.freeze(1L, "风险冻结");
        ArgumentCaptor<CreditLine> captor = ArgumentCaptor.forClass(CreditLine.class);
        verify(lineMapper).updateById(captor.capture());
        assertEquals(CreditLineStatusEnum.FROZEN.getCode(), captor.getValue().getBizStatus());
    }

    @Test
    void testAdjustTotalUsesTargetAndRecordsRiskRequest() {
        CreditLine line = buildLine();
        line.setUsedAmount(new BigDecimal("200"));
        line.setAvailableAmount(new BigDecimal("800"));
        when(lineMapper.selectById(1L)).thenReturn(line);
        when(lineMapper.updateById(any(CreditLine.class))).thenReturn(1);

        lineService.adjustTotal(1L, new BigDecimal("900"), "风险降额", "RISK_ACTION", "RA1");

        ArgumentCaptor<CreditLine> captor = ArgumentCaptor.forClass(CreditLine.class);
        verify(lineMapper).updateById(captor.capture());
        assertEquals(new BigDecimal("900"), captor.getValue().getTotalAmount());
        assertEquals(new BigDecimal("700"), captor.getValue().getAvailableAmount());
        ArgumentCaptor<CreditLineLog> logCaptor = ArgumentCaptor.forClass(CreditLineLog.class);
        verify(lineLogMapper).insert(logCaptor.capture());
        assertEquals("RA1", logCaptor.getValue().getRefNo());
        assertEquals(new BigDecimal("-100"), logCaptor.getValue().getChangeAmount());
    }

}
