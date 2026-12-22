//package com.folypay.credit.integration;
//
//import com.baomidou.mybatisplus.core.MybatisConfiguration;
//import com.baomidou.mybatisplus.core.config.GlobalConfig;
//import com.baomidou.mybatisplus.core.injector.DefaultSqlInjector;
//import com.baomidou.mybatisplus.core.toolkit.GlobalConfigUtils;
//import com.baomidou.mybatisplus.core.toolkit.Wrappers;
//import com.baomidou.mybatisplus.extension.plugins.MybatisPlusInterceptor;
//import com.baomidou.mybatisplus.extension.plugins.inner.OptimisticLockerInnerInterceptor;
//import com.baomidou.mybatisplus.spring.MybatisSqlSessionFactoryBean;
//import com.folypay.common.core.exception.ServiceException;
//import com.folypay.common.core.utils.SpringUtils;
//import com.folypay.mall.api.domain.RemoteInstallmentDownPaymentResultBo;
//import com.folypay.credit.core.RepayPlanEngine;
//import com.folypay.credit.core.RiskResult;
//import com.folypay.credit.core.RiskService;
//import com.folypay.credit.core.WriteOffEngine;
//import com.folypay.credit.core.WriteOffResult;
//import com.folypay.credit.config.properties.CreditPaymentProperties;
//import com.folypay.credit.core.payment.CashierCallbackVerifier;
//import com.folypay.credit.core.payment.CashierSignature;
//import com.folypay.credit.core.payment.PaymentCallbackOutcome;
//import com.folypay.credit.core.payment.PaymentChannelGateway;
//import com.folypay.credit.core.payment.PaymentChannelRequest;
//import com.folypay.credit.core.payment.PaymentChannelResponse;
//import com.folypay.credit.core.payment.PaymentPayloadCipher;
//import com.folypay.credit.core.payment.PaymentSettlementRecord;
//import com.folypay.credit.core.payment.PaymentSettlementRequest;
//import com.folypay.credit.core.payment.PaymentSettlementResponse;
//import com.folypay.credit.domain.CreditContract;
//import com.folypay.credit.domain.CreditLine;
//import com.folypay.credit.domain.CreditLineLog;
//import com.folypay.credit.domain.CreditOutboxEvent;
//import com.folypay.credit.domain.CreditPaymentAttempt;
//import com.folypay.credit.domain.CreditPaymentEvent;
//import com.folypay.credit.domain.CreditPaymentOrder;
//import com.folypay.credit.domain.CreditPaymentReconAction;
//import com.folypay.credit.domain.CreditPaymentReconBatch;
//import com.folypay.credit.domain.CreditPaymentReconDiff;
//import com.folypay.credit.domain.CreditProduct;
//import com.folypay.credit.domain.LoanApply;
//import com.folypay.credit.domain.LoanContract;
//import com.folypay.credit.domain.RepayApply;
//import com.folypay.credit.domain.RepayRecord;
//import com.folypay.credit.domain.RepaySchedule;
//import com.folypay.credit.domain.bo.PaymentCreateBo;
//import com.folypay.credit.domain.vo.CreditPaymentOrderVo;
//import com.folypay.credit.domain.vo.CreditPaymentReconBatchVo;
//import com.folypay.credit.domain.vo.CreditPaymentReconDiffVo;
//import com.folypay.credit.liteflow.CreditFlowChainExecutor;
//import com.folypay.credit.liteflow.CreditFlowContext;
//import com.folypay.credit.mapper.ApproveLogMapper;
//import com.folypay.credit.mapper.CreditContractMapper;
//import com.folypay.credit.mapper.CreditLineLogMapper;
//import com.folypay.credit.mapper.CreditLineMapper;
//import com.folypay.credit.mapper.CreditPaymentAttemptMapper;
//import com.folypay.credit.mapper.CreditPaymentEventMapper;
//import com.folypay.credit.mapper.CreditPaymentOrderMapper;
//import com.folypay.credit.mapper.CreditPaymentReconActionMapper;
//import com.folypay.credit.mapper.CreditPaymentReconBatchMapper;
//import com.folypay.credit.mapper.CreditPaymentReconDiffMapper;
//import com.folypay.credit.mapper.CreditProductMapper;
//import com.folypay.credit.mapper.LoanApplyMapper;
//import com.folypay.credit.mapper.LoanContractMapper;
//import com.folypay.credit.mapper.RepayApplyMapper;
//import com.folypay.credit.mapper.RepayRecordMapper;
//import com.folypay.credit.mapper.RepayScheduleMapper;
//import com.folypay.credit.notify.MallNotifyService;
//import com.folypay.credit.service.IApproveLogService;
//import com.folypay.credit.service.IBizStatusLogService;
//import com.folypay.credit.service.ICreditOutboxEventService;
//import com.folypay.credit.service.IPaymentPostingService;
//import com.folypay.credit.service.PaymentMonitoringService;
//import com.folypay.credit.service.impl.ApproveLogServiceImpl;
//import com.folypay.credit.service.impl.CreditLineServiceImpl;
//import com.folypay.credit.service.impl.CreditOutboxEventServiceImpl;
//import com.folypay.credit.service.impl.PaymentApplicationServiceImpl;
//import com.folypay.credit.service.impl.PaymentCallbackServiceImpl;
//import com.folypay.credit.service.impl.PaymentPostingServiceImpl;
//import com.folypay.credit.service.impl.PaymentReconciliationServiceImpl;
//import com.folypay.credit.service.impl.RepaymentPostingService;
//import com.folypay.credit.api.domain.apply.RemoteApplyMessage;
//import com.folypay.risk.api.domain.RemoteRiskEventBo;
//import com.folypay.risk.api.domain.RemoteRiskEventReceipt;
//import com.folypay.risk.api.domain.RemoteRiskDecisionBo;
//import com.folypay.credit.core.RiskResult;
//import com.folypay.credit.core.RiskService;
//import io.github.linpeilie.Converter;
//import org.apache.ibatis.session.SqlSessionFactory;
//import org.junit.jupiter.api.AfterEach;
//import org.junit.jupiter.api.BeforeEach;
//import org.junit.jupiter.api.Test;
//import org.mockito.Mockito;
//import org.mybatis.spring.annotation.MapperScan;
//import org.springframework.context.annotation.AnnotationConfigApplicationContext;
//import org.springframework.context.annotation.Bean;
//import org.springframework.context.annotation.Configuration;
//import org.springframework.jdbc.datasource.DataSourceTransactionManager;
//import org.springframework.jdbc.datasource.DriverManagerDataSource;
//import org.springframework.dao.DuplicateKeyException;
//import org.springframework.transaction.PlatformTransactionManager;
//import org.springframework.transaction.annotation.EnableTransactionManagement;
//import tools.jackson.databind.json.JsonMapper;
//
//import javax.sql.DataSource;
//import java.math.BigDecimal;
//import java.nio.charset.StandardCharsets;
//import java.time.Clock;
//import java.time.Instant;
//import java.time.LocalDate;
//import java.time.LocalDateTime;
//import java.time.ZoneId;
//import java.time.ZoneOffset;
//import java.util.ArrayList;
//import java.util.LinkedHashMap;
//import java.util.List;
//import java.util.Map;
//import java.util.UUID;
//import java.util.concurrent.CopyOnWriteArrayList;
//import java.util.concurrent.CountDownLatch;
//import java.util.concurrent.ExecutorService;
//import java.util.concurrent.Executors;
//import java.util.concurrent.Future;
//import java.util.concurrent.TimeUnit;
//import java.util.concurrent.atomic.AtomicBoolean;
//import java.util.concurrent.atomic.AtomicInteger;
//
//import static org.junit.jupiter.api.Assertions.assertEquals;
//import static org.junit.jupiter.api.Assertions.assertFalse;
//import static org.junit.jupiter.api.Assertions.assertNotNull;
//import static org.junit.jupiter.api.Assertions.assertNull;
//import static org.junit.jupiter.api.Assertions.assertThrows;
//import static org.junit.jupiter.api.Assertions.assertTrue;
//
///**
// * 统一支付域 H2 验收：幂等并发、未知查单、渠道成功本地失败恢复、首付/还款事实、
// * 原始报文回调、对账自动/人工恢复与监控只读。
// */
//class PaymentCoreIntegrationTest {
//
//    private static final String JDBC_URL = "jdbc:h2:mem:payment_core;MODE=MySQL;"
//        + "DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1;LOCK_TIMEOUT=10000";
//    private static final String PAYLOAD_KEY = "0123456789abcdef0123456789abcdef";
//    private static final String CALLBACK_SECRET = "callback-test-secret";
//
//    private AnnotationConfigApplicationContext context;
//    private PaymentApplicationServiceImpl payments;
//    private PaymentCallbackServiceImpl callbacks;
//    private PaymentReconciliationServiceImpl reconciliation;
//    private PaymentMonitoringService monitoring;
//    private ControllableGateway gateway;
//    private RecordingOutboxService outbox;
//    private FailureSwitch failures;
//    private CreditPaymentOrderMapper orders;
//    private CreditPaymentAttemptMapper attempts;
//    private CreditPaymentEventMapper events;
//    private CreditPaymentReconBatchMapper batches;
//    private CreditPaymentReconDiffMapper diffs;
//    private CreditPaymentReconActionMapper actions;
//    private LoanContractMapper contracts;
//    private RepayScheduleMapper schedules;
//    private CreditLineMapper lines;
//    private CreditLineLogMapper lineLogs;
//    private RepayApplyMapper repayApplies;
//    private RepayRecordMapper repayRecords;
//    private ApproveLogMapper approveLogs;
//    private CreditPaymentProperties properties;
//
//    @BeforeEach
//    void setUp() {
//        MallCreditH2Schema.reset(new DriverManagerDataSource(JDBC_URL, "sa", ""));
//        context = new AnnotationConfigApplicationContext(PaymentConfig.class);
//        payments = context.getBean(PaymentApplicationServiceImpl.class);
//        callbacks = context.getBean(PaymentCallbackServiceImpl.class);
//        reconciliation = context.getBean(PaymentReconciliationServiceImpl.class);
//        monitoring = context.getBean(PaymentMonitoringService.class);
//        gateway = context.getBean(ControllableGateway.class);
//        outbox = context.getBean(RecordingOutboxService.class);
//        failures = context.getBean(FailureSwitch.class);
//        properties = context.getBean(CreditPaymentProperties.class);
//        orders = context.getBean(CreditPaymentOrderMapper.class);
//        attempts = context.getBean(CreditPaymentAttemptMapper.class);
//        events = context.getBean(CreditPaymentEventMapper.class);
//        batches = context.getBean(CreditPaymentReconBatchMapper.class);
//        diffs = context.getBean(CreditPaymentReconDiffMapper.class);
//        actions = context.getBean(CreditPaymentReconActionMapper.class);
//        contracts = context.getBean(LoanContractMapper.class);
//        schedules = context.getBean(RepayScheduleMapper.class);
//        lines = context.getBean(CreditLineMapper.class);
//        lineLogs = context.getBean(CreditLineLogMapper.class);
//        repayApplies = context.getBean(RepayApplyMapper.class);
//        repayRecords = context.getBean(RepayRecordMapper.class);
//        approveLogs = context.getBean(ApproveLogMapper.class);
//    }
//
//    @AfterEach
//    void tearDown() {
//        if (context != null) {
//            context.close();
//        }
//    }
//
//    @Test
//    void concurrentDuplicateRequestCreatesOneChannelOrderAndConflictIsAudited() throws Exception {
//        Facility facility = seedFacility(1L);
//        gateway.createStatus.set("WAIT_PAY");
//        PaymentCreateBo request = disbursement(facility, "REQ-1");
//        ExecutorService pool = Executors.newFixedThreadPool(2);
//        CountDownLatch ready = new CountDownLatch(2);
//        CountDownLatch start = new CountDownLatch(1);
//        try {
//            Future<CreditPaymentOrderVo> first = pool.submit(() -> createAfterSignal(request, ready, start));
//            Future<CreditPaymentOrderVo> second = pool.submit(() -> createAfterSignal(request, ready, start));
//            assertTrue(ready.await(10, TimeUnit.SECONDS));
//            start.countDown();
//            CreditPaymentOrderVo a = first.get(20, TimeUnit.SECONDS);
//            CreditPaymentOrderVo b = second.get(20, TimeUnit.SECONDS);
//            assertEquals(a.getPaymentNo(), b.getPaymentNo());
//        } finally {
//            pool.shutdownNow();
//        }
//
//        assertEquals(1, gateway.createCalls.get());
//        assertEquals(1, orders.selectCount(null));
//        assertEquals(1, attempts.selectCount(Wrappers.<CreditPaymentAttempt>lambdaQuery()
//            .eq(CreditPaymentAttempt::getOperation, "CREATE")));
//        CreditPaymentOrderVo again = payments.create(request);
//        assertEquals(1, gateway.createCalls.get());
//        assertEquals(1, orders.selectCount(null));
//        assertNotNull(again.getPaymentNo());
//
//        PaymentCreateBo conflict = disbursement(facility, "REQ-1");
//        conflict.setAmount(new BigDecimal("999.00"));
//        assertThrows(ServiceException.class, () -> payments.create(conflict));
//        assertEquals(1, approveLogs.selectCount(Wrappers.<com.folypay.credit.domain.ApproveLog>lambdaQuery()
//            .eq(com.folypay.credit.domain.ApproveLog::getBizType, "PAYMENT")
//            .eq(com.folypay.credit.domain.ApproveLog::getAction, "IDEMPOTENCY_CONFLICT")));
//        PaymentCreateBo precision = disbursement(facility, "REQ-PRECISION");
//        precision.setAmount(new BigDecimal("1000.123"));
//        assertThrows(ServiceException.class, () -> payments.create(precision));
//        PaymentCreateBo currency = disbursement(facility, "REQ-CURRENCY");
//        currency.setCurrency("USD");
//        assertThrows(ServiceException.class, () -> payments.create(currency));
//    }
//
//    @Test
//    void h2UniqueConstraintsRejectDuplicatePaymentRequestTradeAttemptAndEvent() {
//        Facility facility = seedFacility(15L);
//        gateway.createStatus.set("WAIT_PAY");
//        CreditPaymentOrderVo order = payments.create(disbursement(facility, "REQ-UNIQUE"));
//        CreditPaymentOrder original = orders.selectById(order.getPaymentOrderId());
//
//        CreditPaymentOrder duplicateRequest = copyOrder(original, 990001L, "P-DUP-REQ", "TRADE-DUP-REQ");
//        duplicateRequest.setBusinessRequestNo(original.getBusinessRequestNo());
//        assertThrows(DuplicateKeyException.class, () -> orders.insert(duplicateRequest));
//        CreditPaymentOrder duplicateTrade = copyOrder(original, 990002L, "P-DUP-TRADE", original.getChannelTradeNo());
//        assertThrows(DuplicateKeyException.class, () -> orders.insert(duplicateTrade));
//        assertEquals(1, orders.selectCount(null));
//
//        CreditPaymentAttempt attempt = new CreditPaymentAttempt();
//        attempt.setAttemptId(990010L);
//        attempt.setPaymentOrderId(original.getPaymentOrderId());
//        attempt.setAttemptNo(100);
//        attempt.setOperation("QUERY");
//        attempt.setRequestNo("UNIQUE-ATTEMPT-REQ");
//        attempt.setRequestDigest("a".repeat(64));
//        attempt.setResultStatus("UNKNOWN");
//        attempt.setOccurredTime(LocalDateTime.now());
//        attempts.insert(attempt);
//        CreditPaymentAttempt duplicateAttempt = new CreditPaymentAttempt();
//        duplicateAttempt.setAttemptId(990011L);
//        duplicateAttempt.setPaymentOrderId(original.getPaymentOrderId());
//        duplicateAttempt.setAttemptNo(101);
//        duplicateAttempt.setOperation("QUERY");
//        duplicateAttempt.setRequestNo("UNIQUE-ATTEMPT-REQ");
//        duplicateAttempt.setRequestDigest("a".repeat(64));
//        duplicateAttempt.setResultStatus("UNKNOWN");
//        duplicateAttempt.setOccurredTime(LocalDateTime.now());
//        assertThrows(DuplicateKeyException.class, () -> attempts.insert(duplicateAttempt));
//
//        CreditPaymentEvent event = new CreditPaymentEvent();
//        event.setEventPk(990020L);
//        event.setEventId("UNIQUE-EVENT");
//        event.setChannel("SPEI");
//        event.setProvider("TEST");
//        event.setMerchantId("MERCH-1");
//        event.setNonce("UNIQUE-NONCE");
//        event.setEventType("PAYMENT_SUCCESS");
//        event.setPayloadData("encrypted");
//        event.setPayloadHash("b".repeat(64));
//        event.setSignatureHash("c".repeat(64));
//        event.setVerifiedFlag("Y");
//        event.setEventStatus("SUCCESS");
//        event.setEventTime(LocalDateTime.now());
//        event.setReceivedTime(LocalDateTime.now());
//        event.setStatus("PROCESSED");
//        event.setOwnership("NEW");
//        event.setVersion(0);
//        events.insert(event);
//        CreditPaymentEvent duplicateEvent = new CreditPaymentEvent();
//        duplicateEvent.setEventPk(990021L);
//        duplicateEvent.setEventId("UNIQUE-EVENT");
//        duplicateEvent.setChannel("SPEI");
//        duplicateEvent.setProvider("TEST");
//        duplicateEvent.setMerchantId("MERCH-1");
//        duplicateEvent.setNonce("UNIQUE-NONCE-2");
//        duplicateEvent.setEventType("PAYMENT_SUCCESS");
//        duplicateEvent.setPayloadData("encrypted");
//        duplicateEvent.setPayloadHash("b".repeat(64));
//        duplicateEvent.setSignatureHash("c".repeat(64));
//        duplicateEvent.setVerifiedFlag("Y");
//        duplicateEvent.setEventStatus("SUCCESS");
//        duplicateEvent.setEventTime(LocalDateTime.now());
//        duplicateEvent.setReceivedTime(LocalDateTime.now());
//        duplicateEvent.setStatus("PROCESSED");
//        duplicateEvent.setOwnership("NEW");
//        duplicateEvent.setVersion(0);
//        assertThrows(DuplicateKeyException.class, () -> events.insert(duplicateEvent));
//        assertEquals(1, events.selectCount(null));
//    }
//
//    @Test
//    void notificationAndSynchronousResponseRaceProducesSingleAccountingFact() throws Exception {
//        Facility facility = seedFacility(17L);
//        gateway.createStatus.set("WAIT_PAY");
//        CreditPaymentOrderVo order = payments.create(disbursement(facility, "REQ-RACE"));
//        PaymentChannelResponse sync = successResponse(order, new BigDecimal("1000.00"), "MXN", "RACE-TRADE");
//        PaymentChannelResponse callback = successResponse(order, new BigDecimal("1000.00"), "MXN", "RACE-TRADE");
//        ExecutorService pool = Executors.newFixedThreadPool(2);
//        CountDownLatch ready = new CountDownLatch(2);
//        CountDownLatch start = new CountDownLatch(1);
//        try {
//            Future<CreditPaymentOrderVo> first = pool.submit(() -> {
//                ready.countDown();
//                start.await();
//                return payments.recordExternalResult(order.getPaymentOrderId(), "SYNC", "RACE-SYNC",
//                    "digest-sync", sync, 1L);
//            });
//            Future<CreditPaymentOrderVo> second = pool.submit(() -> {
//                ready.countDown();
//                start.await();
//                return payments.recordExternalResult(order.getPaymentOrderId(), "CALLBACK", "RACE-CALLBACK",
//                    "digest-callback", callback, 1L);
//            });
//            assertTrue(ready.await(10, TimeUnit.SECONDS));
//            start.countDown();
//            assertNotNull(first.get(30, TimeUnit.SECONDS));
//            assertNotNull(second.get(30, TimeUnit.SECONDS));
//        } finally {
//            pool.shutdownNow();
//        }
//        CreditPaymentOrderVo stored = payments.getById(order.getPaymentOrderId());
//        assertEquals("SUCCESS", stored.getStatus());
//        assertEquals("POSTED", stored.getLocalPostingStatus());
//        assertEquals(1, contracts.selectCount(null));
//        assertEquals(2, schedules.selectCount(null));
//        assertEquals(1, outbox.postloan.size());
//        assertEquals(0, new BigDecimal("1000").compareTo(lines.selectById(facility.lineId).getUsedAmount()));
//        assertEquals(2, attempts.selectCount(Wrappers.<CreditPaymentAttempt>lambdaQuery()
//            .eq(CreditPaymentAttempt::getPaymentOrderId, order.getPaymentOrderId())
//            .in(CreditPaymentAttempt::getOperation, "SYNC", "CALLBACK")));
//    }
//
//    private CreditPaymentOrder copyOrder(CreditPaymentOrder source, long id, String paymentNo, String tradeNo) {
//        CreditPaymentOrder target = new CreditPaymentOrder();
//        org.springframework.beans.BeanUtils.copyProperties(source, target);
//        target.setPaymentOrderId(id);
//        target.setPaymentNo(paymentNo);
//        target.setBusinessRequestNo(paymentNo + "-REQ");
//        target.setChannelTradeNo(tradeNo);
//        target.setVersion(0);
//        return target;
//    }
//
//    @Test
//    void unknownAndFailureNeverPostFactsAndOnlyOriginalTransactionCanRecover() {
//        Facility unknownFacility = seedFacility(2L);
//        gateway.createStatus.set("UNKNOWN");
//        CreditPaymentOrderVo unknown = payments.create(disbursement(unknownFacility, "REQ-UNKNOWN"));
//        assertEquals("UNKNOWN", unknown.getStatus());
//        assertEquals(0, contracts.selectCount(null));
//        assertEquals(0, schedules.selectCount(null));
//        assertEquals(0, lines.selectById(unknownFacility.lineId).getUsedAmount().signum());
//
//        gateway.queryStatus.set("SUCCESS");
//        CreditPaymentOrderVo recovered = payments.recover(unknown.getPaymentOrderId());
//        assertEquals("SUCCESS", recovered.getStatus());
//        assertEquals("POSTED", recovered.getLocalPostingStatus());
//        assertEquals(1, contracts.selectCount(null));
//        assertEquals(2, schedules.selectCount(null));
//        assertEquals(0, new BigDecimal("1000").compareTo(lines.selectById(unknownFacility.lineId).getUsedAmount()));
//        assertEquals(1, outbox.postloan.size());
//        assertEquals(1, gateway.queryCalls.get());
//        int createsBefore = gateway.createCalls.get();
//        payments.recover(unknown.getPaymentOrderId());
//        payments.retryLocalPosting(unknown.getPaymentOrderId());
//        assertEquals(createsBefore, gateway.createCalls.get());
//        assertEquals(1, gateway.queryCalls.get());
//        assertEquals(1, contracts.selectCount(null));
//        assertEquals(2, schedules.selectCount(null));
//        assertEquals(1, outbox.postloan.size());
//
//        Facility failedFacility = seedFacility(3L);
//        gateway.createStatus.set("FAILED");
//        CreditPaymentOrderVo failed = payments.create(disbursement(failedFacility, "REQ-FAILED"));
//        assertEquals("FAILED", failed.getStatus());
//        assertEquals("POSTED", failed.getLocalPostingStatus());
//        assertEquals("TO_DISBURSE", context.getBean(LoanApplyMapper.class).selectById(failedFacility.loanApplyId).getBizStatus());
//        assertEquals("FAIL", context.getBean(LoanApplyMapper.class).selectById(failedFacility.loanApplyId).getProcessStatus());
//        assertEquals(1, contracts.selectCount(null));
//        assertEquals(0, new BigDecimal("0").compareTo(lines.selectById(failedFacility.lineId).getUsedAmount()));
//        gateway.createStatus.set("WAIT_PAY");
//        PaymentCreateBo retry = disbursement(failedFacility, "REQ-FAILED-R2");
//        retry.setRetryOfOrderId(failed.getPaymentOrderId());
//        CreditPaymentOrderVo replacement = payments.create(retry);
//        assertTrue(replacement.getPaymentOrderId() > failed.getPaymentOrderId());
//        assertEquals(failed.getPaymentOrderId(), replacement.getRetryOfOrderId());
//        assertEquals("WAIT_PAY", replacement.getStatus());
//    }
//
//    @Test
//    void channelSuccessLocalFailureRollsBackAndRecoversOnceWithSamePaymentOrder() {
//        Facility facility = seedFacility(4L);
//        gateway.createStatus.set("SUCCESS");
//        failures.failDisburse.set(true);
//        CreditPaymentOrderVo order = payments.create(disbursement(facility, "REQ-LOCAL-FAIL"));
//        assertEquals("SUCCESS", order.getStatus());
//        assertEquals("FAILED", order.getLocalPostingStatus());
//        assertEquals(0, contracts.selectCount(null));
//        assertEquals(0, schedules.selectCount(null));
//        assertEquals(0, lines.selectById(facility.lineId).getUsedAmount().signum());
//        assertEquals(0, lineLogs.selectCount(null));
//        assertTrue(order.getPostingError().contains("LOCAL_FAILURE"));
//
//        failures.failDisburse.set(false);
//        CreditPaymentOrderVo recovered = payments.retryLocalPosting(order.getPaymentOrderId());
//        assertEquals("POSTED", recovered.getLocalPostingStatus());
//        assertEquals(1, contracts.selectCount(null));
//        assertEquals(2, schedules.selectCount(null));
//        assertEquals(1, outbox.postloan.size());
//        payments.retryLocalPosting(order.getPaymentOrderId());
//        payments.recover(order.getPaymentOrderId());
//        assertEquals(1, contracts.selectCount(null));
//        assertEquals(2, schedules.selectCount(null));
//        assertEquals(1, outbox.postloan.size());
//        assertEquals(0, new BigDecimal("1000").compareTo(lines.selectById(facility.lineId).getUsedAmount()));
//    }
//
//    @Test
//    void downPaymentOnlyReportsSuccessAfterExactOwnershipAmountAndCurrencyValidation() {
//        PaymentCreateBo valid = downPayment("MO-DP-1", "DP-REQ-1", new BigDecimal("200.00"));
//        gateway.createStatus.set("WAIT_PAY");
//        CreditPaymentOrderVo waiting = payments.create(valid);
//        assertEquals("WAIT_PAY", waiting.getStatus());
//        assertEquals(1, outbox.mall.size());
//        assertEquals("WAIT_PAY", ((RemoteInstallmentDownPaymentResultBo) outbox.mall.getFirst()).getResult());
//
//        PaymentChannelResponse wrongAmount = successResponse(waiting, new BigDecimal("150.00"), "MXN", "DP-TRADE-WRONG");
//        CreditPaymentOrderVo mismatch = payments.recordExternalResult(waiting.getPaymentOrderId(), "CALLBACK",
//            "DP-CB-WRONG", "digest", wrongAmount, 0L);
//        assertEquals("SUCCESS", mismatch.getStatus());
//        assertEquals("FAILED", mismatch.getLocalPostingStatus());
//        assertTrue(mismatch.getPostingError().startsWith("AMOUNT_MISMATCH"));
//        assertTrue(outbox.mall.stream().map(RemoteInstallmentDownPaymentResultBo.class::cast)
//            .noneMatch(item -> "SUCCESS".equals(item.getResult())));
//
//        gateway.createStatus.set("SUCCESS");
//        CreditPaymentOrderVo paid = payments.create(downPayment("MO-DP-2", "DP-REQ-2", new BigDecimal("200.00")));
//        assertEquals("POSTED", paid.getLocalPostingStatus());
//        List<RemoteInstallmentDownPaymentResultBo> success = outbox.mall.stream()
//            .map(RemoteInstallmentDownPaymentResultBo.class::cast)
//            .filter(item -> paid.getPaymentNo().equals(item.getPaymentNo()) && "SUCCESS".equals(item.getResult()))
//            .toList();
//        assertEquals(1, success.size());
//        assertEquals(0, new BigDecimal("200.00").compareTo(success.getFirst().getReceivedAmount()));
//        payments.recordExternalResult(paid.getPaymentOrderId(), "CALLBACK", "DP-CB-DUPLICATE", "digest",
//            successResponse(paid, new BigDecimal("200.00"), "MXN", paid.getChannelTradeNo()), 0L);
//        CreditPaymentOrderVo retried = payments.retryLocalPosting(paid.getPaymentOrderId());
//        assertEquals("POSTED", retried.getLocalPostingStatus());
//        assertEquals(1, outbox.mall.stream().map(RemoteInstallmentDownPaymentResultBo.class::cast)
//            .filter(item -> paid.getPaymentNo().equals(item.getPaymentNo()) && "SUCCESS".equals(item.getResult()))
//            .count());
//
//        gateway.createStatus.set("WAIT_PAY");
//        CreditPaymentOrderVo currencyOrder = payments.create(downPayment("MO-DP-3", "DP-REQ-3", new BigDecimal("200.00")));
//        payments.recordExternalResult(currencyOrder.getPaymentOrderId(), "CALLBACK", "DP-CB-CURRENCY", "digest",
//            successResponse(currencyOrder, new BigDecimal("200.00"), "USD", "DP-TRADE-CURRENCY"), 0L);
//        CreditPaymentOrderVo currencyResult = payments.getById(currencyOrder.getPaymentOrderId());
//        assertEquals("FAILED", currencyResult.getLocalPostingStatus());
//        assertTrue(currencyResult.getPostingError().startsWith("CURRENCY_MISMATCH"));
//
//        gateway.createStatus.set("WAIT_PAY");
//        CreditPaymentOrderVo feeOrder = payments.create(downPayment("MO-DP-FEES", "DP-REQ-FEES",
//            new BigDecimal("200.00")));
//        PaymentChannelResponse withBreakdown = successResponse(feeOrder, new BigDecimal("211.60"), "MXN",
//            "DP-TRADE-FEES");
//        withBreakdown.setAmount(new BigDecimal("200.00"));
//        withBreakdown.setFeeAmount(new BigDecimal("10.00"));
//        withBreakdown.setTaxAmount(new BigDecimal("1.60"));
//        CreditPaymentOrderVo feeResult = payments.recordExternalResult(feeOrder.getPaymentOrderId(), "CALLBACK",
//            "DP-CB-FEES", "digest-fees", withBreakdown, 0L);
//        assertEquals("POSTED", feeResult.getLocalPostingStatus());
//        assertEquals(0, new BigDecimal("10.00").compareTo(feeResult.getFeeAmount()));
//        assertEquals(0, new BigDecimal("1.60").compareTo(feeResult.getTaxAmount()));
//        RemoteInstallmentDownPaymentResultBo feeOutbox = outbox.mall.stream()
//            .map(RemoteInstallmentDownPaymentResultBo.class::cast)
//            .filter(item -> feeOrder.getPaymentNo().equals(item.getPaymentNo()) && "SUCCESS".equals(item.getResult()))
//            .findFirst().orElseThrow();
//        assertEquals(0, new BigDecimal("200.00").compareTo(feeOutbox.getAmount()));
//        assertEquals(0, new BigDecimal("211.60").compareTo(feeOutbox.getReceivedAmount()));
//        assertEquals(0, new BigDecimal("10.00").compareTo(feeOutbox.getFeeAmount()));
//        assertEquals(0, new BigDecimal("1.60").compareTo(feeOutbox.getTaxAmount()));
//    }
//
//    @Test
//    void expiredOxxoReferenceCreatesIndependentNewAttemptAndOldAttemptCanNeverAdvance() {
//        PaymentCreateBo first = downPayment("MO-OXXO", "DP-OXXO-1", new BigDecimal("200.00"));
//        first.setChannel("OXXO");
//        gateway.createStatus.set("WAIT_PAY");
//        CreditPaymentOrderVo oldAttempt = payments.create(first);
//        assertEquals("WAIT_PAY", oldAttempt.getStatus());
//        assertEquals("OXXO", oldAttempt.getChannel());
//        assertNotNull(oldAttempt.getReferenceNo());
//        assertTrue(oldAttempt.getPaymentInstruction().startsWith("reference "));
//        assertNotNull(oldAttempt.getValidUntil());
//
//        gateway.queryStatus.set("EXPIRED");
//        CreditPaymentOrderVo expired = payments.recover(oldAttempt.getPaymentOrderId());
//        assertEquals("EXPIRED", expired.getStatus());
//        assertEquals("POSTED", expired.getLocalPostingStatus());
//        assertFalse(outbox.mall.stream().map(RemoteInstallmentDownPaymentResultBo.class::cast)
//            .anyMatch(item -> "SUCCESS".equals(item.getResult())));
//
//        gateway.createStatus.set("WAIT_PAY");
//        gateway.queryStatus.set("WAIT_PAY");
//        PaymentCreateBo second = downPayment("MO-OXXO", "DP-OXXO-2", new BigDecimal("200.00"));
//        second.setChannel("OXXO");
//        second.setRetryOfOrderId(oldAttempt.getPaymentOrderId());
//        CreditPaymentOrderVo newAttempt = payments.create(second);
//        assertTrue(!newAttempt.getPaymentNo().equals(oldAttempt.getPaymentNo()));
//        assertEquals(oldAttempt.getPaymentOrderId(), newAttempt.getRetryOfOrderId());
//        assertEquals("WAIT_PAY", newAttempt.getStatus());
//        assertEquals(2, orders.selectCount(null));
//
//        gateway.queryStatus.set("SUCCESS");
//        payments.recordExternalResult(oldAttempt.getPaymentOrderId(), "CALLBACK", "LATE-OLD-SUCCESS", "digest",
//            successResponse(oldAttempt, new BigDecimal("200.00"), "MXN", "OLD-LATE-TRADE"), 0L);
//        assertEquals("EXPIRED", payments.getById(oldAttempt.getPaymentOrderId()).getStatus());
//        CreditPaymentOrderVo paidNew = payments.recover(newAttempt.getPaymentOrderId());
//        assertEquals("SUCCESS", paidNew.getStatus());
//        assertFalse(outbox.mall.stream().map(RemoteInstallmentDownPaymentResultBo.class::cast)
//            .anyMatch(item -> "SUCCESS".equals(item.getResult())
//                && oldAttempt.getPaymentNo().equals(item.getPaymentNo())));
//        assertEquals(1, outbox.mall.stream().map(RemoteInstallmentDownPaymentResultBo.class::cast)
//            .filter(item -> "SUCCESS".equals(item.getResult())
//                && newAttempt.getPaymentNo().equals(item.getPaymentNo())).count());
//    }
//
//    @Test
//    void repaymentSuccessWritesOffOnceAndRiskEventsReferenceOriginalPayment() {
//        Facility facility = seedFacility(5L);
//        gateway.createStatus.set("SUCCESS");
//        CreditPaymentOrderVo disbursed = payments.create(disbursement(facility, "REQ-REPAY-BASE"));
//        LoanContract contract = contracts.selectOne(Wrappers.<LoanContract>lambdaQuery()
//            .eq(LoanContract::getLoanApplyId, facility.loanApplyId));
//        BigDecimal outstanding = schedules.selectList(Wrappers.<RepaySchedule>lambdaQuery()
//            .eq(RepaySchedule::getLoanContractId, contract.getLoanContractId())).stream()
//            .map(RepaySchedule::getRemainAmount).reduce(BigDecimal.ZERO, BigDecimal::add);
//        RepayApply repayApply = new RepayApply();
//        repayApply.setRepayApplyId(8801L);
//        repayApply.setApplyNo("RA-8801");
//        repayApply.setLoanContractId(contract.getLoanContractId());
//        repayApply.setCreditContractId(facility.creditContractId);
//        repayApply.setCustomerId(facility.customerId);
//        repayApply.setRepayAmount(outstanding);
//        repayApply.setCurrency("MXN");
//        repayApply.setPayChannel("SPEI");
//        repayApply.setPeriodNo(1);
//        repayApply.setProcessStatus("PROCESSING");
//        repayApply.setBizStatus("TO_VERIFY");
//        repayApply.setRepayTime(LocalDateTime.now());
//        repayApply.setCreateTime(LocalDateTime.now());
//        repayApplies.insert(repayApply);
//        PaymentCreateBo bo = new PaymentCreateBo();
//        bo.setPaymentType("REPAYMENT");
//        bo.setBusinessRequestNo("REQ-REPAY-1");
//        bo.setBusinessNo(repayApply.getApplyNo());
//        bo.setBusinessId(repayApply.getRepayApplyId());
//        bo.setCustomerId(repayApply.getCustomerId());
//        bo.setCreditContractId(repayApply.getCreditContractId());
//        bo.setLoanContractId(repayApply.getLoanContractId());
//        bo.setRepayApplyId(repayApply.getRepayApplyId());
//        bo.setPeriodNo(1);
//        bo.setMallOrderNo(facility.mallOrderNo);
//        bo.setAmount(outstanding);
//        bo.setCurrency("MXN");
//        bo.setChannel("SPEI");
//        CreditPaymentOrderVo repayment = payments.create(bo);
//        assertEquals("POSTED", repayment.getLocalPostingStatus());
//        assertEquals("VERIFIED", repayApplies.selectById(8801L).getBizStatus());
//        assertEquals("SETTLED", contracts.selectById(contract.getLoanContractId()).getBizStatus());
//        assertEquals(1, repayRecords.selectCount(Wrappers.<RepayRecord>lambdaQuery()
//            .eq(RepayRecord::getRepayApplyId, 8801L)));
//        RemoteRiskEventBo verified = outbox.postloan.stream().filter(item ->
//            "REPAY_VERIFIED".equals(item.getEventType())).findFirst().orElseThrow();
//        assertEquals(repayment.getPaymentOrderId(),
//            ((Number) verified.getContextSnapshot().get("paymentOrderId")).longValue());
//        assertEquals(repayment.getPaymentNo(), verified.getContextSnapshot().get("paymentNo"));
//        RemoteRiskEventBo settled = outbox.postloan.stream().filter(item ->
//            "SETTLED".equals(item.getEventType())).findFirst().orElseThrow();
//        assertEquals(repayment.getPaymentOrderId(),
//            ((Number) settled.getContextSnapshot().get("paymentOrderId")).longValue());
//        int eventsBefore = outbox.postloan.size();
//        payments.retryLocalPosting(repayment.getPaymentOrderId());
//        payments.recover(repayment.getPaymentOrderId());
//        assertEquals(eventsBefore, outbox.postloan.size());
//        assertEquals(1, repayRecords.selectCount(Wrappers.<RepayRecord>lambdaQuery()
//            .eq(RepayRecord::getRepayApplyId, 8801L)));
//        assertEquals(1, outbox.postloan.stream().filter(item -> "REPAY_VERIFIED".equals(item.getEventType())).count());
//    }
//
//    @Test
//    void repaymentLocalWriteOffFailureKeepsToVerifyFactAndRecoversWithoutSecondCharge() {
//        Facility facility = seedFacility(16L);
//        gateway.createStatus.set("SUCCESS");
//        CreditPaymentOrderVo disbursed = payments.create(disbursement(facility, "REQ-REPAY-FAIL-BASE"));
//        LoanContract contract = contracts.selectOne(Wrappers.<LoanContract>lambdaQuery()
//            .eq(LoanContract::getLoanApplyId, facility.loanApplyId));
//        BigDecimal firstPeriodAmount = schedules.selectOne(Wrappers.<RepaySchedule>lambdaQuery()
//            .eq(RepaySchedule::getLoanContractId, contract.getLoanContractId())
//            .eq(RepaySchedule::getPeriod, 1)).getRemainAmount();
//        RepayApply apply = new RepayApply();
//        apply.setRepayApplyId(9901L);
//        apply.setApplyNo("RA-9901");
//        apply.setLoanContractId(contract.getLoanContractId());
//        apply.setCreditContractId(facility.creditContractId);
//        apply.setCustomerId(facility.customerId);
//        apply.setRepayAmount(firstPeriodAmount);
//        apply.setCurrency("MXN");
//        apply.setPayChannel("SPEI");
//        apply.setPeriodNo(1);
//        apply.setProcessStatus("PROCESSING");
//        apply.setBizStatus("TO_VERIFY");
//        apply.setRepayTime(LocalDateTime.now());
//        repayApplies.insert(apply);
//        PaymentCreateBo bo = new PaymentCreateBo();
//        bo.setPaymentType("REPAYMENT");
//        bo.setBusinessRequestNo("REQ-REPAY-FAIL-1");
//        bo.setBusinessNo(apply.getApplyNo());
//        bo.setBusinessId(apply.getRepayApplyId());
//        bo.setCustomerId(apply.getCustomerId());
//        bo.setCreditContractId(apply.getCreditContractId());
//        bo.setLoanContractId(apply.getLoanContractId());
//        bo.setRepayApplyId(apply.getRepayApplyId());
//        bo.setPeriodNo(1);
//        bo.setMallOrderNo(facility.mallOrderNo);
//        bo.setAmount(firstPeriodAmount);
//        bo.setCurrency("MXN");
//        bo.setChannel("SPEI");
//        failures.failRepay.set(true);
//        CreditPaymentOrderVo channelSuccess = payments.create(bo);
//        assertEquals("SUCCESS", channelSuccess.getStatus());
//        assertEquals("FAILED", channelSuccess.getLocalPostingStatus());
//        RepayApply pending = repayApplies.selectById(9901L);
//        assertEquals("SUCCESS", pending.getProcessStatus());
//        assertEquals("TO_VERIFY", pending.getBizStatus());
//        assertEquals(channelSuccess.getChannelTradeNo(), pending.getPaymentTransNo());
//        assertEquals("NOT_DUE", schedules.selectOne(Wrappers.<RepaySchedule>lambdaQuery()
//            .eq(RepaySchedule::getLoanContractId, contract.getLoanContractId())
//            .eq(RepaySchedule::getPeriod, 1)).getBizStatus());
//        assertEquals(0, repayRecords.selectCount(null));
//
//        failures.failRepay.set(false);
//        int createsBefore = gateway.createCalls.get();
//        CreditPaymentOrderVo recovered = payments.retryLocalPosting(channelSuccess.getPaymentOrderId());
//        assertEquals("POSTED", recovered.getLocalPostingStatus());
//        assertEquals(createsBefore, gateway.createCalls.get());
//        assertEquals("VERIFIED", repayApplies.selectById(9901L).getBizStatus());
//        assertEquals(1, repayRecords.selectCount(null));
//        assertEquals(1, outbox.postloan.stream().filter(item -> "REPAY_VERIFIED".equals(item.getEventType())).count());
//    }
//
//    @Test
//    void signedCallbackIsIdempotentRejectsTamperingAndRecordsStaleOrLegacyEvents() {
//        Facility facility = seedFacility(6L);
//        gateway.createStatus.set("WAIT_PAY");
//        CreditPaymentOrderVo order = payments.create(disbursement(facility, "REQ-CALLBACK"));
//        String body = callbackBody("CB-EV-1", "CB-NONCE-1", "MERCH-1", "v1", "SPEI", order.getPaymentNo(),
//            order.getChannelTradeNo(), "SUCCESS", new BigDecimal("1000.00"), "MXN");
//        PaymentCallbackOutcome first = callbacks.acceptCashier(body.getBytes(StandardCharsets.UTF_8),
//            callbackHeaders("CB-EV-1", "CB-NONCE-1", body));
//        assertEquals(200, first.httpStatus());
//        assertEquals("PROCESSED", first.body().get("status"));
//        CreditPaymentOrderVo posted = payments.getById(order.getPaymentOrderId());
//        assertEquals("SUCCESS", posted.getStatus());
//        assertEquals("POSTED", posted.getLocalPostingStatus());
//        assertEquals(1, contracts.selectCount(null));
//        assertEquals(1, events.selectCount(null));
//        CreditPaymentEvent storedEvent = events.selectList(null).getFirst();
//        assertFalse(storedEvent.getPayloadData().contains(order.getPaymentNo()));
//        assertEquals(body, new PaymentPayloadCipher(properties).decrypt(storedEvent.getPayloadData()));
//        assertTrue(payments.getById(order.getPaymentOrderId()).getPayUrl().startsWith("https://"));
//
//        PaymentCallbackOutcome duplicate = callbacks.acceptCashier(body.getBytes(StandardCharsets.UTF_8),
//            callbackHeaders("CB-EV-1", "CB-NONCE-1", body));
//        assertEquals(200, duplicate.httpStatus());
//        assertEquals(true, duplicate.body().get("duplicate"));
//        assertEquals(1, contracts.selectCount(null));
//        assertEquals(1, events.selectCount(null));
//
//        Map<String, String> invalid = new LinkedHashMap<>(callbackHeaders("CB-EV-BAD", "CB-NONCE-BAD", body));
//        invalid.put("x-signature", "00".repeat(32));
//        PaymentCallbackOutcome rejected = callbacks.acceptCashier(body.getBytes(StandardCharsets.UTF_8), invalid);
//        assertEquals(401, rejected.httpStatus());
//        assertEquals(1, events.selectCount(null));
//
//        Facility staleFacility = seedFacility(7L);
//        gateway.createStatus.set("WAIT_PAY");
//        CreditPaymentOrderVo staleOrder = payments.create(disbursement(staleFacility, "REQ-STALE"));
//        String successBody = callbackBody("CB-EV-2", "CB-NONCE-2", "MERCH-1", "v1", "SPEI",
//            staleOrder.getPaymentNo(), staleOrder.getChannelTradeNo(), "SUCCESS", new BigDecimal("1000.00"), "MXN");
//        assertEquals(200, callbacks.acceptCashier(successBody.getBytes(StandardCharsets.UTF_8),
//            callbackHeaders("CB-EV-2", "CB-NONCE-2", successBody)).httpStatus());
//        String staleBody = callbackBody("CB-EV-3", "CB-NONCE-3", "MERCH-1", "v1", "SPEI",
//            staleOrder.getPaymentNo(), staleOrder.getChannelTradeNo(), "PROCESSING", new BigDecimal("1000.00"), "MXN");
//        assertEquals(200, callbacks.acceptCashier(staleBody.getBytes(StandardCharsets.UTF_8),
//            callbackHeaders("CB-EV-3", "CB-NONCE-3", staleBody)).httpStatus());
//        CreditPaymentEvent staleEvent = events.selectOne(Wrappers.<CreditPaymentEvent>lambdaQuery()
//            .eq(CreditPaymentEvent::getEventId, "CB-EV-3"));
//        assertEquals("IGNORED_STALE", staleEvent.getStatus());
//        assertEquals("SUCCESS", payments.getById(staleOrder.getPaymentOrderId()).getStatus());
//        assertEquals(2, contracts.selectCount(null));
//
//        String unknownBody = callbackBody("CB-EV-4", "CB-NONCE-4", "MERCH-1", "v1", "SPEI",
//            "UNKNOWN-PAY", "TRADE-UNKNOWN", "SUCCESS", new BigDecimal("1000.00"), "MXN");
//        assertEquals(200, callbacks.acceptCashier(unknownBody.getBytes(StandardCharsets.UTF_8),
//            callbackHeaders("CB-EV-4", "CB-NONCE-4", unknownBody)).httpStatus());
//        CreditPaymentEvent unknownEvent = events.selectOne(Wrappers.<CreditPaymentEvent>lambdaQuery()
//            .eq(CreditPaymentEvent::getEventId, "CB-EV-4"));
//        assertEquals("UNKNOWN", unknownEvent.getOwnership());
//        assertEquals("EXCEPTION", unknownEvent.getStatus());
//        assertEquals(2, contracts.selectCount(null));
//
//        String legacyBody = callbackBody("CB-EV-5", "CB-NONCE-5", "LEGACY-MERCH", "v1", "SPEI",
//            "LEGACY-PAY", "LEGACY-TRADE", "SUCCESS", new BigDecimal("1000.00"), "MXN");
//        assertEquals(200, callbacks.acceptCashier(legacyBody.getBytes(StandardCharsets.UTF_8),
//            callbackHeaders("CB-EV-5", "CB-NONCE-5", legacyBody)).httpStatus());
//        CreditPaymentEvent legacyEvent = events.selectOne(Wrappers.<CreditPaymentEvent>lambdaQuery()
//            .eq(CreditPaymentEvent::getEventId, "CB-EV-5"));
//        assertEquals("LEGACY", legacyEvent.getOwnership());
//        assertEquals("IGNORED_LEGACY", legacyEvent.getStatus());
//        assertEquals(2, orders.selectCount(null));
//    }
//
//    @Test
//    void reconciliationAutoRecoversOnlyCompleteEvidence() {
//        Facility facility = seedFacility(8L);
//        gateway.createStatus.set("WAIT_PAY");
//        CreditPaymentOrderVo order = payments.create(disbursement(facility, "REQ-RECON-AUTO"));
//        ZoneId zone = ZoneId.of("America/Mexico_City");
//        LocalDate businessDate = LocalDate.now(zone);
//        gateway.settlement = settlement(order, "SUCCESS", new BigDecimal("1000.00"), "MXN", "RECON-AUTO");
//        CreditPaymentReconBatchVo completed = reconciliation.reconcile("SPEI", "MERCH-1", businessDate,
//            zone.getId(), "DISBURSEMENT");
//        assertEquals("COMPLETED", completed.getStatus());
//        assertEquals(0, completed.getUnresolvedCount());
//        assertNotNull(completed.getCompletedTime());
//        CreditPaymentReconDiff auto = diffs.selectList(null).getFirst();
//        assertEquals("AUTO_RECOVERED", auto.getStatus());
//        assertEquals("POSTED", payments.getById(order.getPaymentOrderId()).getLocalPostingStatus());
//        assertEquals(1, contracts.selectCount(null));
//        CreditPaymentReconBatchVo rerun = reconciliation.reconcile("SPEI", "MERCH-1", businessDate,
//            zone.getId(), "DISBURSEMENT");
//        assertEquals(completed.getBatchId(), rerun.getBatchId());
//        assertEquals(1, diffs.selectCount(null));
//    }
//
//    @Test
//    void reconciliationAmountMismatchCannotAutoReleaseAndManualConclusionDoesNotPost() {
//        Facility facility = seedFacility(10L);
//        gateway.createStatus.set("WAIT_PAY");
//        CreditPaymentOrderVo order = payments.create(disbursement(facility, "REQ-RECON-AMOUNT"));
//        ZoneId zone = ZoneId.of("America/Mexico_City");
//        gateway.settlement = settlement(order, "SUCCESS", new BigDecimal("999.00"), "MXN", "RECON-AMOUNT");
//        CreditPaymentReconBatchVo amountBatch = reconciliation.reconcile("SPEI", "MERCH-1",
//            LocalDate.now(zone), zone.getId(), "DISBURSEMENT");
//        assertEquals("READY_FOR_REVIEW", amountBatch.getStatus());
//        assertNull(amountBatch.getCompletedTime());
//        assertTrue(amountBatch.getUnresolvedCount() > 0);
//        CreditPaymentReconDiff amountDiff = diffs.selectList(null).getFirst();
//        assertEquals("AMOUNT_MISMATCH", amountDiff.getDiffType());
//        assertThrows(ServiceException.class, () -> reconciliation.requestRecovery(amountDiff.getDiffId(),
//            "REQ-BAD-AUTO", "ops-a"));
//        CreditPaymentReconDiffVo resolved = reconciliation.resolveManually(amountDiff.getDiffId(),
//            "REQ-MANUAL-1", "ops-a", "已核对渠道样本，保留差异待财务入账");
//        assertEquals("RESOLVED", resolved.getStatus());
//        assertEquals("WAIT_PAY", payments.getById(order.getPaymentOrderId()).getStatus());
//        assertEquals(0, contracts.selectCount(null));
//        assertEquals(1, actions.selectCount(Wrappers.<CreditPaymentReconAction>lambdaQuery()
//            .eq(CreditPaymentReconAction::getDiffId, amountDiff.getDiffId())));
//        assertEquals("READY_FOR_REVIEW", batches.selectById(amountBatch.getBatchId()).getStatus());
//    }
//
//    @Test
//    void reconciliationUnclassifiedDiffKeepsBatchIncomplete() {
//        Facility facility = seedFacility(11L);
//        gateway.createStatus.set("WAIT_PAY");
//        CreditPaymentOrderVo order = payments.create(disbursement(facility, "REQ-RECON-UNCLASSIFIED"));
//        ZoneId zone = ZoneId.of("America/Mexico_City");
//        gateway.settlement = settlement(order, null, new BigDecimal("1000.00"), "MXN", "RECON-NO-STATUS");
//        CreditPaymentReconBatchVo unclassifiedBatch = reconciliation.reconcile("SPEI", "MERCH-1",
//            LocalDate.now(zone), zone.getId(), "DISBURSEMENT");
//        assertEquals("READY_FOR_REVIEW", unclassifiedBatch.getStatus());
//        assertNull(unclassifiedBatch.getCompletedTime());
//        CreditPaymentReconDiff unclassified = diffs.selectList(null).getFirst();
//        assertEquals("UNCLASSIFIED", unclassified.getDiffType());
//        assertThrows(ServiceException.class, () -> reconciliation.requestRecovery(unclassified.getDiffId(),
//            "REQ-UNCLASSIFIED-RCV", "ops-a"));
//        assertEquals("WAIT_PAY", payments.getById(order.getPaymentOrderId()).getStatus());
//        assertEquals(0, contracts.selectCount(null));
//    }
//
//    @Test
//    void reconciliationDuplicateChannelTradeIsManualAndCannotAutoRecover() {
//        Facility facility = seedFacility(14L);
//        gateway.createStatus.set("WAIT_PAY");
//        CreditPaymentOrderVo order = payments.create(disbursement(facility, "REQ-RECON-DUPLICATE"));
//        ZoneId zone = ZoneId.of("America/Mexico_City");
//        PaymentSettlementResponse snapshot = settlement(order, "SUCCESS", new BigDecimal("1000.00"), "MXN",
//            "RECON-DUP");
//        PaymentSettlementRecord duplicate = new PaymentSettlementRecord();
//        duplicate.setChannelTradeNo(order.getChannelTradeNo());
//        duplicate.setMerchantOrderNo(order.getPaymentNo());
//        duplicate.setMerchantId("MERCH-1");
//        duplicate.setChannel("SPEI");
//        duplicate.setStatus("SUCCESS");
//        duplicate.setAmount(new BigDecimal("1000.00"));
//        duplicate.setReceivedAmount(new BigDecimal("1000.00"));
//        duplicate.setCurrency("MXN");
//        snapshot.getRecords().add(duplicate);
//        gateway.settlement = snapshot;
//        CreditPaymentReconBatchVo batch = reconciliation.reconcile("SPEI", "MERCH-1", LocalDate.now(zone),
//            zone.getId(), "DISBURSEMENT");
//        assertEquals("READY_FOR_REVIEW", batch.getStatus());
//        CreditPaymentReconDiff duplicateDiff = diffs.selectList(null).getFirst();
//        assertEquals("DUPLICATE_CHANNEL_TRADE", duplicateDiff.getDiffType());
//        assertThrows(ServiceException.class, () -> reconciliation.requestRecovery(duplicateDiff.getDiffId(),
//            "REQ-DUP-RCV", "ops-a"));
//        assertEquals("WAIT_PAY", payments.getById(order.getPaymentOrderId()).getStatus());
//        assertEquals(0, contracts.selectCount(null));
//    }
//
//    @Test
//    void manualRecoveryRequiresDifferentApproverIsAuditedIdempotentAndMonitoringIsReadOnly() {
//        Facility facility = seedFacility(12L);
//        gateway.createStatus.set("WAIT_PAY");
//        CreditPaymentOrderVo order = payments.create(disbursement(facility, "REQ-MANUAL-APPROVAL"));
//        CreditPaymentReconBatch batch = new CreditPaymentReconBatch();
//        batch.setBatchId(7711L);
//        batch.setBatchNo("REC-MANUAL-7711");
//        batch.setChannel("SPEI");
//        batch.setProvider("TEST");
//        batch.setMerchantId("MERCH-1");
//        batch.setBusinessDate(LocalDate.now(ZoneId.of("America/Mexico_City")));
//        batch.setTimezone("America/Mexico_City");
//        batch.setPaymentType("DISBURSEMENT");
//        batch.setStatus("READY_FOR_REVIEW");
//        batch.setLocalCount(1);
//        batch.setChannelCount(1);
//        batch.setMatchedCount(0);
//        batch.setDiffCount(1);
//        batch.setUnresolvedCount(1);
//        batch.setStartedTime(LocalDateTime.now());
//        batch.setVersion(0);
//        batches.insert(batch);
//        CreditPaymentReconDiff diff = new CreditPaymentReconDiff();
//        diff.setDiffId(7712L);
//        diff.setBatchId(7711L);
//        diff.setPaymentOrderId(order.getPaymentOrderId());
//        diff.setChannelTradeNo(order.getChannelTradeNo());
//        diff.setChannelBusinessRequestNo(order.getPaymentNo());
//        diff.setDiffType("STATUS_MISMATCH");
//        diff.setChannelStatus("SUCCESS");
//        diff.setLocalStatus("WAIT_PAY");
//        diff.setLocalAmount(new BigDecimal("1000.00"));
//        diff.setChannelAmount(new BigDecimal("1000.00"));
//        diff.setLocalCurrency("MXN");
//        diff.setChannelCurrency("MXN");
//        diff.setLocalMerchantId("MERCH-1");
//        diff.setChannelMerchantId("MERCH-1");
//        diff.setOwnership("NEW");
//        diff.setStatus("MANUAL_REQUIRED");
//        diff.setResolution("等待受控恢复");
//        diff.setVersion(0);
//        diffs.insert(diff);
//
//        CreditPaymentReconDiffVo requested = reconciliation.requestRecovery(7712L, "REQ-MANUAL-REQ", "ops-a");
//        assertEquals("ops-a", requested.getRequestedBy());
//        assertThrows(ServiceException.class, () -> reconciliation.reviewRecovery(7712L, "REQ-SELF-APPROVAL",
//            "ops-a", true, "self"));
//        gateway.queryStatus.set("SUCCESS");
//        CreditPaymentReconDiffVo approved = reconciliation.reviewRecovery(7712L, "REQ-MANUAL-APPROVE",
//            "ops-b", true, "金额归属一致，批准按原交易恢复");
//        assertEquals("RESOLVED", approved.getStatus());
//        assertEquals("POSTED", payments.getById(order.getPaymentOrderId()).getLocalPostingStatus());
//        assertEquals(1, contracts.selectCount(null));
//        int actionCount = Math.toIntExact(actions.selectCount(Wrappers.<CreditPaymentReconAction>lambdaQuery()
//            .eq(CreditPaymentReconAction::getDiffId, 7712L)));
//        assertTrue(actionCount >= 3);
//        int contractCount = Math.toIntExact(contracts.selectCount(null));
//        CreditPaymentReconDiffVo idempotent = reconciliation.reviewRecovery(7712L, "REQ-MANUAL-APPROVE",
//            "ops-b", true, "重复批准");
//        assertEquals("RESOLVED", idempotent.getStatus());
//        assertEquals(contractCount, contracts.selectCount(null));
//        assertEquals(actionCount, actions.selectCount(Wrappers.<CreditPaymentReconAction>lambdaQuery()
//            .eq(CreditPaymentReconAction::getDiffId, 7712L)));
//
//        Facility unknownFacility = seedFacility(13L);
//        gateway.createStatus.set("UNKNOWN");
//        CreditPaymentOrderVo unknown = payments.create(disbursement(unknownFacility, "REQ-MONITOR-UNKNOWN"));
//        Map<String, Object> report = monitoring.scan();
//        assertTrue(((Number) report.get("backlog")).longValue() >= 1);
//        assertTrue(((Number) report.get("unknown")).longValue() >= 1);
//        assertEquals("UNKNOWN", payments.getById(unknown.getPaymentOrderId()).getStatus());
//    }
//
//    private CreditPaymentOrderVo createAfterSignal(PaymentCreateBo bo, CountDownLatch ready, CountDownLatch start)
//        throws InterruptedException {
//        ready.countDown();
//        start.await();
//        return payments.create(bo);
//    }
//
//    private Facility seedFacility(long suffix) {
//        long customerId = 100 + suffix;
//        long productId = 200 + suffix;
//        long creditContractId = 300 + suffix;
//        long lineId = 400 + suffix;
//        long loanApplyId = 500 + suffix;
//        LocalDateTime now = LocalDateTime.now();
//        CreditProduct product = new CreditProduct();
//        product.setProductId(productId);
//        product.setProductCode("PAYMENT-PRODUCT-" + suffix);
//        product.setBizStatus("ON_SHELF");
//        product.setCurrency("MXN");
//        product.setMinAmount(new BigDecimal("100"));
//        product.setMaxAmount(new BigDecimal("20000"));
//        product.setMinTerm(1);
//        product.setMaxTerm(24);
//        product.setInterestRate(new BigDecimal("0.12"));
//        product.setCatRate(new BigDecimal("0.20"));
//        product.setTaxRate(BigDecimal.ZERO);
//        product.setFeeRate(BigDecimal.ZERO);
//        product.setRepayMethod("EQUAL_INSTALLMENT");
//        product.setEffectiveDate(now.minusDays(1));
//        product.setExpireDate(now.plusDays(365));
//        context.getBean(CreditProductMapper.class).insert(product);
//
//        CreditContract creditContract = new CreditContract();
//        creditContract.setContractId(creditContractId);
//        creditContract.setApplyId(7000 + suffix);
//        creditContract.setContractNo("CC-" + suffix);
//        creditContract.setCustomerId(customerId);
//        creditContract.setProductId(productId);
//        creditContract.setCurrency("MXN");
//        creditContract.setInterestRate(new BigDecimal("0.12"));
//        creditContract.setBizStatus("EFFECTIVE");
//        creditContract.setEffectiveDate(now.minusDays(1));
//        creditContract.setExpireDate(now.plusDays(365));
//        context.getBean(CreditContractMapper.class).insert(creditContract);
//
//        CreditLine line = new CreditLine();
//        line.setLineId(lineId);
//        line.setCreditContractId(creditContractId);
//        line.setCustomerId(customerId);
//        line.setProductId(productId);
//        line.setTotalAmount(new BigDecimal("10000"));
//        line.setUsedAmount(BigDecimal.ZERO);
//        line.setAvailableAmount(new BigDecimal("10000"));
//        line.setFrozenAmount(BigDecimal.ZERO);
//        line.setCurrency("MXN");
//        line.setEffectiveDate(now.minusDays(1));
//        line.setExpireDate(now.plusDays(365));
//        line.setVersion(0);
//        line.setBizStatus("NORMAL");
//        lines.insert(line);
//
//        String applyNo = "LA-" + suffix;
//        LoanApply apply = new LoanApply();
//        apply.setLoanApplyId(loanApplyId);
//        apply.setApplyNo(applyNo);
//        apply.setCreditContractId(creditContractId);
//        apply.setLineId(lineId);
//        apply.setCustomerId(customerId);
//        apply.setProductId(productId);
//        apply.setLoanAmount(new BigDecimal("1000"));
//        apply.setCurrency("MXN");
//        apply.setLoanTerm(2);
//        apply.setRepayMethod("EQUAL_INSTALLMENT");
//        apply.setInterestRate(new BigDecimal("0.12"));
//        apply.setApplyChannel("MALL");
//        apply.setPartnerReqNo("MO-" + suffix);
//        apply.setLoanRequestId("LR-" + suffix);
//        apply.setRiskDecisionId(900 + suffix);
//        apply.setRiskResult("PASS");
//        apply.setRiskFinalFlag("Y");
//        apply.setRiskProcessStatus("SUCCESS");
//        apply.setProcessStatus("PROCESSING");
//        apply.setBizStatus("TO_DISBURSE");
//        context.getBean(LoanApplyMapper.class).insert(apply);
//        return new Facility(customerId, productId, creditContractId, lineId, loanApplyId, applyNo,
//            "MO-" + suffix);
//    }
//
//    private PaymentCreateBo disbursement(Facility facility, String requestNo) {
//        PaymentCreateBo bo = new PaymentCreateBo();
//        bo.setPaymentType("DISBURSEMENT");
//        bo.setBusinessRequestNo(requestNo);
//        bo.setBusinessNo(facility.applyNo);
//        bo.setBusinessId(facility.loanApplyId);
//        bo.setCustomerId(facility.customerId);
//        bo.setCreditContractId(facility.creditContractId);
//        bo.setLoanApplyId(facility.loanApplyId);
//        bo.setMallOrderNo(facility.mallOrderNo);
//        bo.setAmount(new BigDecimal("1000.00"));
//        bo.setCurrency("MXN");
//        bo.setChannel("SPEI");
//        return bo;
//    }
//
//    private PaymentCreateBo downPayment(String orderNo, String requestNo, BigDecimal amount) {
//        PaymentCreateBo bo = new PaymentCreateBo();
//        bo.setPaymentType("DOWN_PAYMENT");
//        bo.setBusinessRequestNo(requestNo);
//        bo.setBusinessNo(orderNo);
//        bo.setBusinessId(1L);
//        bo.setCustomerId(77L);
//        bo.setMallOrderNo(orderNo);
//        bo.setAmount(amount);
//        bo.setCurrency("MXN");
//        bo.setChannel("SPEI");
//        return bo;
//    }
//
//    private PaymentChannelResponse successResponse(CreditPaymentOrderVo order, BigDecimal received,
//                                                   String currency, String tradeNo) {
//        PaymentChannelResponse response = new PaymentChannelResponse();
//        response.setStatus("SUCCESS");
//        response.setChannelStatus("SUCCESS");
//        response.setChannelTradeNo(tradeNo);
//        response.setAmount(order.getAmount());
//        response.setReceivedAmount(received);
//        response.setCurrency(currency);
//        response.setFinalTime(LocalDateTime.now());
//        return response;
//    }
//
//    private PaymentSettlementResponse settlement(CreditPaymentOrderVo order, String status, BigDecimal amount,
//                                                 String currency, String version) {
//        PaymentSettlementResponse snapshot = new PaymentSettlementResponse();
//        snapshot.setSnapshotVersion(version);
//        snapshot.setFileRef("oss://payment/recon/" + version + ".json");
//        PaymentSettlementRecord record = new PaymentSettlementRecord();
//        record.setChannelTradeNo(order.getChannelTradeNo());
//        record.setMerchantOrderNo(order.getPaymentNo());
//        record.setBusinessRequestNo(order.getBusinessRequestNo());
//        record.setMerchantId("MERCH-1");
//        record.setChannel("SPEI");
//        record.setStatus(status);
//        record.setOriginalStatus(status);
//        record.setAmount(amount);
//        record.setReceivedAmount(amount);
//        record.setCurrency(currency);
//        record.setOccurredAt(LocalDateTime.now());
//        record.setFinalTime(LocalDateTime.now());
//        snapshot.getRecords().add(record);
//        return snapshot;
//    }
//
//    private String callbackBody(String eventId, String nonce, String merchantId, String version,
//                                String channel, String paymentNo, String tradeNo, String status,
//                                BigDecimal amount, String currency) {
//        return "{\"eventId\":\"" + eventId + "\",\"nonce\":\"" + nonce + "\",\"merchantId\":\"" + merchantId
//            + "\",\"version\":\"" + version + "\",\"channel\":\"" + channel + "\",\"eventType\":\"PAYMENT_"
//            + status + "\",\"paymentNo\":\"" + paymentNo + "\",\"channelTradeNo\":\"" + tradeNo
//            + "\",\"status\":\"" + status + "\",\"amount\":" + amount.toPlainString()
//            + ",\"receivedAmount\":" + amount.toPlainString() + ",\"currency\":\"" + currency
//            + "\",\"finalTime\":\"" + LocalDateTime.now() + "\"}";
//    }
//
//    private Map<String, String> callbackHeaders(String eventId, String nonce, String body) {
//        long timestamp = Clock.systemUTC().millis();
//        Map<String, String> headers = new LinkedHashMap<>();
//        headers.put("X-Platform-Code", properties.getCashier().getPlatformCode());
//        headers.put("X-Api-Key", properties.getCashier().getApiKey());
//        headers.put("X-Timestamp", String.valueOf(timestamp));
//        headers.put("X-Nonce", nonce);
//        headers.put("X-Event-Id", eventId);
//        headers.put("X-Signature", CashierSignature.sign(properties.getCashier().getPlatformCode(),
//            properties.getCashier().getApiKey(), String.valueOf(timestamp), nonce,
//            body.getBytes(StandardCharsets.UTF_8), properties.getCashier().getCallbackSecret()));
//        return headers;
//    }
//
//    private record Facility(long customerId, long productId, long creditContractId, long lineId,
//                            long loanApplyId, String applyNo, String mallOrderNo) {
//    }
//
//    static class FailureSwitch {
//        final AtomicBoolean failDisburse = new AtomicBoolean();
//        final AtomicBoolean failRepay = new AtomicBoolean();
//    }
//
//    static class ControllableGateway implements PaymentChannelGateway {
//        final AtomicInteger createCalls = new AtomicInteger();
//        final AtomicInteger queryCalls = new AtomicInteger();
//        final java.util.concurrent.atomic.AtomicReference<String> createStatus =
//            new java.util.concurrent.atomic.AtomicReference<>("WAIT_PAY");
//        final java.util.concurrent.atomic.AtomicReference<String> queryStatus =
//            new java.util.concurrent.atomic.AtomicReference<>("WAIT_PAY");
//        volatile PaymentSettlementResponse settlement;
//
//        @Override
//        public String providerCode() {
//            return "TEST";
//        }
//
//        @Override
//        public boolean supports(String channel) {
//            return "SPEI".equals(channel) || "OXXO".equals(channel)
//                || "CARD".equals(channel) || "PAY_PAGE".equals(channel);
//        }
//
//        @Override
//        public PaymentChannelResponse create(PaymentChannelRequest request) {
//            createCalls.incrementAndGet();
//            return response(request, createStatus.get());
//        }
//
//        @Override
//        public PaymentChannelResponse query(PaymentChannelRequest request) {
//            queryCalls.incrementAndGet();
//            return response(request, queryStatus.get());
//        }
//
//        @Override
//        public PaymentSettlementResponse settlement(PaymentSettlementRequest request) {
//            return settlement;
//        }
//
//        private PaymentChannelResponse response(PaymentChannelRequest request, String status) {
//            PaymentChannelResponse response = new PaymentChannelResponse();
//            response.setStatus(status);
//            response.setChannelStatus(status);
//            response.setChannelTradeNo(StringUtilsDefault.blankToDefault(request.getChannelTradeNo(),
//                "TRADE-" + request.getPaymentNo()));
//            response.setCurrency(request.getCurrency());
//            response.setAmount(request.getAmount());
//            response.setReceivedAmount(request.getAmount());
//            response.setPayUrl("https://pay.example.test/" + request.getPaymentNo());
//            response.setPaymentInstruction("reference " + request.getPaymentNo());
//            response.setReferenceNo("REF-" + request.getPaymentNo());
//            response.setValidUntil(LocalDateTime.now().plusHours(24));
//            if ("SUCCESS".equals(status) || "FAILED".equals(status) || "EXPIRED".equals(status)) {
//                response.setFinalTime(LocalDateTime.now());
//            }
//            if ("FAILED".equals(status) || "EXPIRED".equals(status)) {
//                response.setFailureCode("TEST_" + status);
//                response.setFailureMessage("provider definitive " + status);
//            }
//            return response;
//        }
//    }
//
//    static class StringUtilsDefault {
//        static String blankToDefault(String value, String defaultValue) {
//            return value == null || value.isBlank() ? defaultValue : value;
//        }
//    }
//
//    static class RecordingOutboxService implements ICreditOutboxEventService {
//        final List<RemoteRiskEventBo> postloan = new CopyOnWriteArrayList<>();
//        final List<Object> mall = new CopyOnWriteArrayList<>();
//
//        @Override
//        public CreditOutboxEvent enqueueCreditDecision(com.folypay.credit.domain.CreditApply apply,
//                                                      RemoteApplyMessage message) {
//            return null;
//        }
//
//        @Override
//        public CreditOutboxEvent enqueuePostloanEvent(RemoteRiskEventBo event) {
//            postloan.add(event);
//            return null;
//        }
//
//        @Override
//        public CreditOutboxEvent enqueueMallNotify(String eventType, String orderNo, String eventKey, Object payload) {
//            mall.add(payload);
//            return null;
//        }
//
//        @Override
//        public CreditOutboxEvent queryById(Long outboxId) {
//            return null;
//        }
//
//        @Override
//        public List<CreditOutboxEvent> listPending(int batchSize) {
//            return List.of();
//        }
//
//        @Override
//        public List<CreditOutboxEvent> listPendingPostloan(int batchSize) {
//            return List.of();
//        }
//
//        @Override
//        public List<CreditOutboxEvent> listPendingMall(int batchSize) {
//            return List.of();
//        }
//
//        @Override
//        public void markProcessing(Long outboxId) {
//        }
//
//        @Override
//        public void saveDecision(Long outboxId, RiskResult result) {
//        }
//
//        @Override
//        public void markRetry(Long outboxId, String error) {
//        }
//
//        @Override
//        public void markCompleted(Long outboxId) {
//        }
//
//        @Override
//        public void saveEventReceipt(Long outboxId, RemoteRiskEventReceipt receipt) {
//        }
//    }
//
//    @Configuration(proxyBeanMethods = false)
//    @EnableTransactionManagement(proxyTargetClass = true)
//    @MapperScan("com.folypay.credit.mapper")
//    static class PaymentConfig {
//        @Bean
//        DataSource dataSource() {
//            return new DriverManagerDataSource(JDBC_URL, "sa", "");
//        }
//
//        @Bean
//        SqlSessionFactory sqlSessionFactory(DataSource dataSource) throws Exception {
//            MybatisConfiguration configuration = new MybatisConfiguration();
//            configuration.setMapUnderscoreToCamelCase(true);
//            GlobalConfigUtils.setGlobalConfig(configuration, new GlobalConfig()
//                .setDbConfig(new GlobalConfig.DbConfig()).setSqlInjector(new DefaultSqlInjector()));
//            MybatisSqlSessionFactoryBean factory = new MybatisSqlSessionFactoryBean();
//            factory.setDataSource(dataSource);
//            factory.setConfiguration(configuration);
//            MybatisPlusInterceptor interceptor = new MybatisPlusInterceptor();
//            interceptor.addInnerInterceptor(new OptimisticLockerInnerInterceptor());
//            factory.setPlugins(interceptor);
//            return factory.getObject();
//        }
//
//        @Bean
//        PlatformTransactionManager transactionManager(DataSource dataSource) {
//            return new DataSourceTransactionManager(dataSource);
//        }
//
//        @Bean
//        Converter converter() {
//            return new Converter();
//        }
//
//        @Bean
//        SpringUtils springUtils() {
//            return new SpringUtils();
//        }
//
//        @Bean
//        JsonMapper jsonMapper() {
//            return new JsonMapper();
//        }
//
//        @Bean
//        CreditPaymentProperties properties() {
//            CreditPaymentProperties properties = new CreditPaymentProperties();
//            properties.setEnabled(true);
//            properties.setProvider("test");
//            properties.setPayloadKey(PAYLOAD_KEY);
//            properties.setLegacyMerchants(List.of("LEGACY-MERCH"));
//            properties.getReconcile().setZoneId("America/Mexico_City");
//            properties.getReconcile().setAmountTolerance(BigDecimal.ZERO);
//            CreditPaymentProperties.Channel route = new CreditPaymentProperties.Channel();
//            route.setCode("SPEI");
//            route.setProvider("test");
//            route.setMerchantId("MERCH-1");
//            route.setCountry("MX");
//            route.setEnabled(true);
//            route.setPaymentTypes(List.of("DOWN_PAYMENT", "DISBURSEMENT", "REPAYMENT"));
//            properties.getChannels().add(route);
//            CreditPaymentProperties.Channel oxxo = new CreditPaymentProperties.Channel();
//            oxxo.setCode("OXXO");
//            oxxo.setProvider("test");
//            oxxo.setMerchantId("MERCH-1");
//            oxxo.setCountry("MX");
//            oxxo.setEnabled(true);
//            oxxo.setPaymentTypes(List.of("DOWN_PAYMENT", "REPAYMENT"));
//            properties.getChannels().add(oxxo);
//            CreditPaymentProperties.Cashier cashier = properties.getCashier();
//            cashier.setEnabled(true);
//            cashier.setPlatformCode("PLAT");
//            cashier.setApiKey("KEY");
//            cashier.setApiSecret("API-SECRET");
//            cashier.setCallbackSecret(CALLBACK_SECRET);
//            cashier.setBaseUrl("https://cashier.example.test");
//            cashier.setCallbackUrl("https://api.example.test/credit/integration/payment/cashier/callback");
//            cashier.setCreatePath("/payments");
//            cashier.setQueryPath("/payments/{paymentNo}");
//            cashier.setInstructionPath("/payments/{paymentNo}/instruction");
//            cashier.setSettlementPath("/payments/settlement");
//            return properties;
//        }
//
//        @Bean
//        ControllableGateway gateway() {
//            return new ControllableGateway();
//        }
//
//        @Bean
//        FailureSwitch failureSwitch() {
//            return new FailureSwitch();
//        }
//
//        @Bean
//        RecordingOutboxService outbox() {
//            return new RecordingOutboxService();
//        }
//
//        @Bean
//        IBizStatusLogService bizStatusLogService() {
//            return Mockito.mock(IBizStatusLogService.class);
//        }
//
//        @Bean
//        IApproveLogService approveLogService(ApproveLogMapper mapper) {
//            return new ApproveLogServiceImpl(mapper);
//        }
//
//        @Bean
//        CreditLineServiceImpl lineService(CreditLineMapper lineMapper, CreditLineLogMapper lineLogMapper,
//                                          IBizStatusLogService bizStatusLogService) {
//            return new CreditLineServiceImpl(lineMapper, lineLogMapper, bizStatusLogService);
//        }
//
//        @Bean
//        CreditFlowChainExecutor flowChainExecutor(CreditLineServiceImpl lineService,
//                                                  FailureSwitch failureSwitch) {
//            CreditFlowChainExecutor executor = Mockito.mock(CreditFlowChainExecutor.class);
//            Mockito.lenient().when(executor.execute(Mockito.anyString(), Mockito.any(CreditFlowContext.class)))
//                .thenAnswer(invocation -> {
//                    String chain = invocation.getArgument(0);
//                    CreditFlowContext flow = invocation.getArgument(1);
//                    if (CreditFlowChainExecutor.DISBURSE_CHAIN.equals(chain)) {
//                        lineService.occupy(flow.getLoanApply().getLineId(), flow.getLoanApply().getLoanAmount(),
//                            "用信放款", "LOAN", flow.getLoanApply().getApplyNo());
//                        if (failureSwitch.failDisburse.get()) {
//                            throw new com.folypay.credit.core.payment.PaymentPostingException(
//                                "LOCAL_FAILURE", "injected local posting failure");
//                        }
//                        flow.setResult(new RepayPlanEngine().generate(flow.getLoanContract(),
//                            flow.getProduct().getTaxRate(), flow.getProduct().getFeeRate()));
//                    } else if (CreditFlowChainExecutor.REPAY_CHAIN.equals(chain)) {
//                        if (failureSwitch.failRepay.get()) {
//                            throw new com.folypay.credit.core.payment.PaymentPostingException(
//                                "REPAY_WRITE_OFF_FAILED", "injected local write-off failure");
//                        }
//                        WriteOffResult result = new WriteOffEngine().writeOff(flow.getRepaySchedules(),
//                            flow.getRepayApply().getRepayAmount());
//                        flow.setResult(result);
//                        if (result.getPrincipal().compareTo(BigDecimal.ZERO) > 0) {
//                            lineService.release(flow.getLoanContract().getLineId(), result.getPrincipal(),
//                                "还款释放", "REPAY", flow.getRepayApply().getApplyNo());
//                        }
//                        flow.getVariables().put("settled", flow.getRepaySchedules().stream()
//                            .allMatch(item -> "PAID".equals(item.getBizStatus())));
//                    }
//                    return flow;
//                });
//            return executor;
//        }
//
//        @Bean
//        MallNotifyService mallNotifyService(RecordingOutboxService outbox) {
//            return new MallNotifyService(outbox);
//        }
//
//        @Bean
//        RepaymentPostingService repaymentPostingService(RepayApplyMapper applyMapper,
//                                                        RepayScheduleMapper scheduleMapper,
//                                                        RepayRecordMapper recordMapper,
//                                                        LoanContractMapper loanContractMapper,
//                                                        CreditFlowChainExecutor flowChainExecutor,
//                                                        IBizStatusLogService bizStatusLogService,
//                                                        RecordingOutboxService outbox) {
//            return new RepaymentPostingService(applyMapper, scheduleMapper, recordMapper, loanContractMapper,
//                flowChainExecutor, bizStatusLogService, outbox);
//        }
//
//        @Bean
//        IPaymentPostingService postingService(CreditPaymentOrderMapper orderMapper, LoanApplyMapper loanApplyMapper,
//                                              LoanContractMapper loanContractMapper,
//                                              RepayScheduleMapper scheduleMapper,
//                                              CreditProductMapper productMapper, CreditLineMapper lineMapper,
//                                              CreditContractMapper creditContractMapper,
//                                              RepayApplyMapper repayApplyMapper,
//                                              CreditFlowChainExecutor flowChainExecutor,
//                                              RecordingOutboxService outbox,
//                                              MallNotifyService mallNotifyService,
//                                              IBizStatusLogService bizStatusLogService,
//                                              IApproveLogService approveLogService,
//                                              RepaymentPostingService repaymentPostingService,
//                                              CreditPaymentProperties properties) {
//            return new PaymentPostingServiceImpl(orderMapper, loanApplyMapper, loanContractMapper, scheduleMapper,
//                productMapper, lineMapper, creditContractMapper, repayApplyMapper, flowChainExecutor, outbox,
//                mallNotifyService, bizStatusLogService, approveLogService, repaymentPostingService, properties);
//        }
//
//        @Bean
//        PaymentApplicationServiceImpl paymentApplicationService(CreditPaymentOrderMapper orderMapper,
//                                                               CreditPaymentAttemptMapper attemptMapper,
//                                                               CreditPaymentEventMapper eventMapper,
//                                                               com.folypay.credit.mapper.CreditCustomerBankMapper bankMapper,
//                                                               CreditPaymentProperties properties,
//                                                               ControllableGateway gateway,
//                                                               IPaymentPostingService postingService,
//                                                               IApproveLogService approveLogService,
//                                                               MallNotifyService mallNotifyService,
//                                                               PlatformTransactionManager transactionManager) {
//            return new PaymentApplicationServiceImpl(orderMapper, attemptMapper, eventMapper, bankMapper, properties,
//                List.of(gateway), postingService, approveLogService, mallNotifyService, transactionManager);
//        }
//
//        @Bean
//        PaymentCallbackServiceImpl callbackService(CreditPaymentProperties properties, JsonMapper jsonMapper,
//                                                   CreditPaymentEventMapper eventMapper,
//                                                   CreditPaymentOrderMapper orderMapper,
//                                                   LoanContractMapper loanContractMapper,
//                                                   PaymentApplicationServiceImpl payments) {
//            return new PaymentCallbackServiceImpl(new CashierCallbackVerifier(properties, jsonMapper),
//                properties, new PaymentPayloadCipher(properties), eventMapper, orderMapper, loanContractMapper,
//                payments, jsonMapper);
//        }
//
//        @Bean
//        PaymentReconciliationServiceImpl reconciliationService(CreditPaymentReconBatchMapper batchMapper,
//                                                              CreditPaymentReconDiffMapper diffMapper,
//                                                              CreditPaymentReconActionMapper actionMapper,
//                                                              CreditPaymentOrderMapper orderMapper,
//                                                              ControllableGateway gateway,
//                                                              CreditPaymentProperties properties,
//                                                              PaymentApplicationServiceImpl payments,
//                                                              JsonMapper jsonMapper) {
//            return new PaymentReconciliationServiceImpl(batchMapper, diffMapper, actionMapper, orderMapper,
//                List.of(gateway), properties, payments, jsonMapper);
//        }
//
//        @Bean
//        PaymentMonitoringService monitoringService(CreditPaymentOrderMapper orderMapper,
//                                                   CreditPaymentAttemptMapper attemptMapper,
//                                                   CreditPaymentReconDiffMapper diffMapper,
//                                                   CreditPaymentProperties properties) {
//            return new PaymentMonitoringService(orderMapper, attemptMapper, diffMapper, properties);
//        }
//    }
//}
