package com.folypay.credit;

import com.folypay.credit.core.CreditRiskEventFactory;
import com.folypay.credit.core.WriteOffResult;
import com.folypay.credit.domain.CollectionRecord;
import com.folypay.credit.domain.CreditPaymentOrder;
import com.folypay.credit.domain.LoanContract;
import com.folypay.credit.domain.RepayApply;
import com.folypay.credit.domain.RepaySchedule;
import com.folypay.risk.api.domain.RemoteRiskEventBo;
import com.folypay.credit.service.impl.RepaymentPostingService;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** 统一贷后事件契约与本地事务边界测试。 */
class CreditRiskEventFactoryTest {

    @Test
    void shouldBuildTraceableRepaymentAndCollectionSnapshots() {
        RepayApply apply = new RepayApply();
        apply.setRepayApplyId(11L);
        apply.setApplyNo("RA11");
        apply.setCustomerId(22L);
        apply.setCreditContractId(33L);
        apply.setLoanContractId(44L);
        apply.setRepayAmount(new BigDecimal("120.00"));
        apply.setVerifyTime(LocalDateTime.of(2026, 12, 15, 12, 0));
        RepaySchedule schedule = new RepaySchedule();
        schedule.setScheduleId(55L);
        schedule.setPeriod(2);
        schedule.setRemainAmount(new BigDecimal("20.00"));
        schedule.setOverdueFee(new BigDecimal("5.00"));
        schedule.setBizStatus("OVERDUE");
        LoanContract contract = new LoanContract();
        contract.setProductId(66L);

        RemoteRiskEventBo repayment = CreditRiskEventFactory.repaymentVerified(
            apply, contract, List.of(schedule), new WriteOffResult());
        assertAll(
            () -> assertEquals("POSTLOAN", repayment.getSceneCode()),
            () -> assertEquals("1.0", repayment.getSchemaVersion()),
            () -> assertEquals(44L, repayment.getLoanContractId()),
            () -> assertNotNull(repayment.getOccurredAt()),
            () -> assertTrue(repayment.getEventId().startsWith("REPAY_VERIFIED:11:")),
            () -> assertEquals(true, repayment.getContextSnapshot().get("overdue")),
            () -> assertTrue(repayment.getTraceId().contains(repayment.getEventId()))
        );

        CollectionRecord record = new CollectionRecord();
        record.setRecordId(77L);
        record.setCustomerId(22L);
        record.setLoanContractId(44L);
        record.setCollectionResult("PROMISE_PAY");
        record.setPromiseDate(LocalDateTime.of(2026, 12, 20, 0, 0));
        record.setRiskAlertId(88L);
        RemoteRiskEventBo collection = CreditRiskEventFactory.collectionResult(record);
        assertEquals(88L, collection.getContextSnapshot().get("riskAlertId"));
        assertEquals("PROMISE_PAY", collection.getContextSnapshot().get("collectionResult"));
    }

    @Test
    void postloanWritesAreTransactionalAndOnlyWriteOffEmitsAfterVerification() throws NoSuchMethodException {
        // disburse/deduct 只创建或恢复统一支付交易，外部渠道调用和本地账务不持有外层事务；
        // 真正的本地资金/核销写入由支付后处理与核销服务各自持有事务边界。
        assertNull(com.folypay.credit.service.impl.LoanApplyServiceImpl.class
            .getMethod("disburse", Long.class).getAnnotation(Transactional.class));
        assertNotNull(com.folypay.credit.service.impl.RepayApplyServiceImpl.class
            .getMethod("verify", Long.class).getAnnotation(Transactional.class));
        assertNotNull(com.folypay.credit.service.impl.RepayScheduleServiceImpl.class
            .getMethod("overdue", Long.class, BigDecimal.class, BigDecimal.class).getAnnotation(Transactional.class));
        assertNotNull(com.folypay.credit.service.impl.CollectionRecordServiceImpl.class
            .getMethod("insertRecord", com.folypay.credit.domain.bo.CollectionRecordBo.class)
            .getAnnotation(Transactional.class));
        assertNull(com.folypay.credit.service.impl.RepayApplyServiceImpl.class
            .getMethod("deduct", Long.class).getAnnotation(Transactional.class));
        assertNotNull(RepaymentPostingService.class
            .getMethod("verify", Long.class, CreditPaymentOrder.class).getAnnotation(Transactional.class));
        assertNotNull(RepaymentPostingService.class
            .getMethod("markDeducted", CreditPaymentOrder.class).getAnnotation(Transactional.class));
    }
}
