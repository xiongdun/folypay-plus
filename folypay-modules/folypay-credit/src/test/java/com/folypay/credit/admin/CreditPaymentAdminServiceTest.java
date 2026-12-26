package com.folypay.credit.admin;

import com.folypay.common.core.exception.ServiceException;
import com.folypay.credit.admin.domain.bo.CreditAdminCommandBo;
import com.folypay.credit.admin.domain.vo.CreditCommandReceiptVo;
import com.folypay.credit.admin.service.CreditAdminCommandExecutor;
import com.folypay.credit.admin.service.CreditPaymentAdminService;
import com.folypay.credit.domain.CreditPaymentOrder;
import com.folypay.credit.mapper.CreditPaymentOrderMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.Map;
import java.util.function.Supplier;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** 人工核对与本地联动并发时的状态保护。 */
@ExtendWith(MockitoExtension.class)
class CreditPaymentAdminServiceTest {

    @Mock private CreditPaymentOrderMapper orderMapper;
    @Mock private CreditAdminCommandExecutor commandExecutor;

    private CreditPaymentAdminService service;

    @BeforeEach
    void setUp() {
        com.baomidou.mybatisplus.core.metadata.TableInfoHelper.initTableInfo(
            new org.apache.ibatis.builder.MapperBuilderAssistant(
                new com.baomidou.mybatisplus.core.MybatisConfiguration(), ""), CreditPaymentOrder.class);
        service = new CreditPaymentAdminService(orderMapper, commandExecutor);
    }

    private void stubCommandExecutor() {
        when(commandExecutor.execute(anyString(), anyString(), anyLong(), anyString(), any(), any()))
            .thenAnswer(invocation -> {
                Supplier<?> action = invocation.getArgument(5);
                CreditCommandReceiptVo receipt = new CreditCommandReceiptVo();
                receipt.setStatus("SUCCESS");
                receipt.setResult(action.get());
                return receipt;
            });
    }

    @Test
    void concurrentPostingCompletionIsRejectedWithoutRecordingManualReview() {
        stubCommandExecutor();
        when(orderMapper.selectById(7L)).thenReturn(
            eligibleOrder(7L, "FAILED", 3, "NONE"), postedOrder(7L, 4));
        when(orderMapper.update(isNull(), any())).thenReturn(0);

        ServiceException error = assertThrows(ServiceException.class,
            () -> service.manualReview(7L, command("MR-CONC-POSTED", "3", "并发核对"), "alice"));

        assertTrue(error.getMessage().contains("已完成本地入账"), error.getMessage());
        verify(orderMapper).update(isNull(), any());
    }

    @Test
    void concurrentVersionAdvanceIsRejectedBeforeOverwritingAnotherWrite() {
        stubCommandExecutor();
        when(orderMapper.selectById(7L)).thenReturn(
            eligibleOrder(7L, "FAILED", 3, "NONE"), eligibleOrder(7L, "FAILED", 4, "NONE"));
        when(orderMapper.update(isNull(), any())).thenReturn(0);

        ServiceException error = assertThrows(ServiceException.class,
            () -> service.manualReview(7L, command("MR-CONC-VER", "3", "并发核对"), "alice"));

        assertTrue(error.getMessage().contains("版本已变化"), error.getMessage());
        verify(orderMapper).update(isNull(), any());
    }

    @Test
    void concurrentResolvedCommandReturnsFirstAuditWithoutOverwriting() {
        stubCommandExecutor();
        CreditPaymentOrder resolved = eligibleOrder(7L, "FAILED", 4, "RESOLVED");
        resolved.setManualReviewedBy("bob");
        resolved.setManualReviewReason("首次人工核对");
        resolved.setManualReviewedTime(LocalDateTime.of(2026, 12, 25, 10, 0));
        when(orderMapper.selectById(7L)).thenReturn(eligibleOrder(7L, "FAILED", 3, "NONE"), resolved);
        when(orderMapper.update(isNull(), any())).thenReturn(0);

        CreditCommandReceiptVo receipt = service.manualReview(7L,
            command("MR-CONC-RESOLVED", "3", "第二次核对"), "alice");

        Map<?, ?> result = (Map<?, ?>) receipt.getResult();
        assertEquals("RESOLVED", result.get("manualReviewStatus"));
        assertEquals("bob", result.get("manualReviewedBy"));
        assertEquals("首次人工核对", result.get("manualReviewReason"));
        assertEquals(4, result.get("version"));
        verify(orderMapper).update(isNull(), any());
    }

    @Test
    void blankReasonIsRejectedBeforeCommandExecution() {
        ServiceException error = assertThrows(ServiceException.class,
            () -> service.manualReview(7L, command("MR-BLANK", "3", "   "), "alice"));

        assertTrue(error.getMessage().contains("原因不能为空"), error.getMessage());
        verify(orderMapper, never()).selectById(any());
        verify(orderMapper, never()).update(any(), any());
    }

    private static CreditPaymentOrder eligibleOrder(Long id, String localPostingStatus, int version,
                                                    String manualReviewStatus) {
        CreditPaymentOrder order = new CreditPaymentOrder();
        order.setPaymentOrderId(id);
        order.setPaymentNo("P" + id);
        order.setPaymentType("REPAYMENT");
        order.setStatus("SUCCESS");
        order.setFinalFlag("Y");
        order.setLocalPostingStatus(localPostingStatus);
        order.setPostingError("POSTING_FAILED: 待核销还款计划不足");
        order.setManualReviewStatus(manualReviewStatus);
        order.setVersion(version);
        return order;
    }

    private static CreditPaymentOrder postedOrder(Long id, int version) {
        CreditPaymentOrder order = eligibleOrder(id, "POSTED", version, "NONE");
        order.setPostingError(null);
        return order;
    }

    private static CreditAdminCommandBo command(String requestId, String expectedVersion, String reason) {
        CreditAdminCommandBo bo = new CreditAdminCommandBo();
        bo.setRequestId(requestId);
        bo.setExpectedVersion(expectedVersion);
        bo.setReason(reason);
        return bo;
    }
}
