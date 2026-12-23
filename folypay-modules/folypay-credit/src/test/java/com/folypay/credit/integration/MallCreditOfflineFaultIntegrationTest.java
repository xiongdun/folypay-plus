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
//import com.folypay.common.mybatis.core.query.QueryBuilder;
//import com.folypay.credit.api.RemoteCreditService;
//import com.folypay.credit.api.domain.RemoteCreditActionBo;
//import com.folypay.credit.api.domain.RemoteCreditActionVo;
//import com.folypay.credit.api.domain.RemoteCreditCancelBo;
//import com.folypay.credit.api.domain.RemoteCreditLine;
//import com.folypay.credit.api.domain.RemoteLoanApplyBo;
//import com.folypay.credit.api.domain.RemoteLoanApplyVo;
//import com.folypay.credit.api.domain.RemoteLoanContract;
//import com.folypay.credit.api.domain.apply.RemoteApplyMessage;
//import com.folypay.credit.api.domain.apply.RemoteApplyResult;
//import com.folypay.credit.core.RepayPlanEngine;
//import com.folypay.credit.config.properties.CreditPaymentProperties;
//import com.folypay.credit.core.payment.MockPaymentChannelGateway;
//import com.folypay.credit.core.RiskDecisionRequestFactory;
//import com.folypay.credit.core.RiskResult;
//import com.folypay.credit.core.RiskService;
//import com.folypay.credit.core.RiskSuggestionValidator;
//import com.folypay.credit.domain.ApproveLog;
//import com.folypay.credit.domain.CreditApply;
//import com.folypay.credit.domain.CreditContract;
//import com.folypay.credit.domain.CreditLine;
//import com.folypay.credit.domain.CreditLineLog;
//import com.folypay.credit.domain.CreditOutboxEvent;
//import com.folypay.credit.domain.CreditProduct;
//import com.folypay.credit.domain.LoanApply;
//import com.folypay.credit.domain.LoanContract;
//import com.folypay.credit.dubbo.RemoteCreditServiceImpl;
//import com.folypay.credit.liteflow.CreditFlowChainExecutor;
//import com.folypay.credit.liteflow.CreditFlowContext;
//import com.folypay.credit.mapper.ApproveLogMapper;
//import com.folypay.credit.mapper.CreditApplyMapper;
//import com.folypay.credit.mapper.CreditContractMapper;
//import com.folypay.credit.mapper.CreditLineLogMapper;
//import com.folypay.credit.mapper.CreditLineMapper;
//import com.folypay.credit.mapper.CreditProductMapper;
//import com.folypay.credit.mapper.LoanApplyMapper;
//import com.folypay.credit.mapper.LoanContractMapper;
//import com.folypay.credit.mapper.RepayScheduleMapper;
//import com.folypay.credit.mapper.RepayApplyMapper;
//import com.folypay.credit.mapper.CreditCustomerBankMapper;
//import com.folypay.credit.mapper.CreditPaymentAttemptMapper;
//import com.folypay.credit.mapper.CreditPaymentEventMapper;
//import com.folypay.credit.mapper.CreditPaymentOrderMapper;
//import com.folypay.credit.notify.MallNotifyService;
//import com.folypay.credit.service.IBizStatusLogService;
//import com.folypay.credit.service.ICreditIntakeService;
//import com.folypay.credit.service.ICreditOutboxEventService;
//import com.folypay.credit.service.IPaymentPostingService;
//import com.folypay.credit.service.ICreditRiskActionService;
//import com.folypay.credit.service.IIdentityVerificationService;
//import com.folypay.credit.service.IInstallmentJourneyService;
//import com.folypay.credit.service.impl.ApproveLogServiceImpl;
//import com.folypay.credit.service.impl.CreditApplyServiceImpl;
//import com.folypay.credit.service.impl.CreditLineServiceImpl;
//import com.folypay.credit.service.impl.LoanApplyServiceImpl;
//import com.folypay.credit.service.impl.PaymentApplicationServiceImpl;
//import com.folypay.credit.service.impl.PaymentPostingServiceImpl;
//import com.folypay.credit.service.impl.RepaymentPostingService;
//import com.folypay.credit.service.impl.LoanContractServiceImpl;
//import com.folypay.mall.api.domain.RemoteInstallmentCreditResultBo;
//import com.folypay.mall.api.domain.RemoteInstallmentDownPaymentResultBo;
//import com.folypay.mall.api.domain.RemoteInstallmentLoanResultBo;
//import com.folypay.mall.config.properties.MallInstallmentProperties;
//import com.folypay.mall.credit.MallCreditService;
//import com.folypay.mall.domain.MallGoods;
//import com.folypay.mall.domain.MallOrder;
//import com.folypay.mall.domain.MallOrderItem;
//import com.folypay.mall.dubbo.RemoteMallServiceImpl;
//import com.folypay.mall.enums.OrderStatusEnum;
//import com.folypay.mall.mapper.MallGoodsMapper;
//import com.folypay.mall.mapper.MallOrderItemMapper;
//import com.folypay.mall.mapper.MallOrderMapper;
//import com.folypay.mall.service.IMallOrderService;
//import com.folypay.mall.service.impl.MallOrderServiceImpl;
//import com.folypay.risk.api.domain.RemoteRiskDecisionBo;
//import com.folypay.risk.api.domain.RemoteRiskEventBo;
//import com.folypay.risk.api.domain.RemoteRiskEventReceipt;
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
//import org.springframework.test.util.ReflectionTestUtils;
//import org.springframework.transaction.PlatformTransactionManager;
//import org.springframework.transaction.annotation.EnableTransactionManagement;
//
//import javax.sql.DataSource;
//import java.math.BigDecimal;
//import java.time.LocalDateTime;
//import java.util.List;
//import java.util.concurrent.ConcurrentLinkedQueue;
//import java.util.concurrent.CountDownLatch;
//import java.util.concurrent.ExecutorService;
//import java.util.concurrent.Executors;
//import java.util.concurrent.Future;
//import java.util.concurrent.TimeUnit;
//import java.util.concurrent.atomic.AtomicBoolean;
//import java.util.concurrent.atomic.AtomicInteger;
//
//import static org.junit.jupiter.api.Assertions.assertEquals;
//import static org.junit.jupiter.api.Assertions.assertInstanceOf;
//import static org.junit.jupiter.api.Assertions.assertNotNull;
//import static org.junit.jupiter.api.Assertions.assertNull;
//import static org.junit.jupiter.api.Assertions.assertThrows;
//import static org.junit.jupiter.api.Assertions.assertTrue;
//
///** 真实 mall/credit 服务、MyBatis Mapper 与 H2 的跨模块离线故障验收。 */
//class MallCreditOfflineFaultIntegrationTest {
//
//    private static final String JDBC_URL = "jdbc:h2:mem:mall_credit_offline;MODE=MySQL;"
//        + "DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1;LOCK_TIMEOUT=10000";
//    private static final BigDecimal AMOUNT = new BigDecimal("8000");
//
//    private AnnotationConfigApplicationContext creditContext;
//    private AnnotationConfigApplicationContext mallContext;
//    private ControlledRemoteCreditService remoteCreditService;
//    private RecordingOutboxService outboxService;
//    private CreditApplyServiceImpl creditApplyService;
//    private MallOrderServiceImpl orderService;
//    private RemoteMallServiceImpl remoteMallService;
//    private CreditApplyMapper applyMapper;
//    private CreditContractMapper contractMapper;
//    private CreditLineMapper lineMapper;
//    private CreditLineLogMapper lineLogMapper;
//    private ApproveLogMapper approveLogMapper;
//    private LoanApplyMapper loanApplyMapper;
//    private LoanContractMapper loanContractMapper;
//    private RepayScheduleMapper scheduleMapper;
//    private MallOrderMapper orderMapper;
//    private MallGoodsMapper goodsMapper;
//
//    @BeforeEach
//    void setUp() {
//        MallCreditH2Schema.reset(new DriverManagerDataSource(JDBC_URL, "sa", ""));
//        creditContext = new AnnotationConfigApplicationContext(CreditConfig.class);
//        outboxService = creditContext.getBean(RecordingOutboxService.class);
//        creditApplyService = creditContext.getBean(CreditApplyServiceImpl.class);
//        applyMapper = creditContext.getBean(CreditApplyMapper.class);
//        contractMapper = creditContext.getBean(CreditContractMapper.class);
//        lineMapper = creditContext.getBean(CreditLineMapper.class);
//        lineLogMapper = creditContext.getBean(CreditLineLogMapper.class);
//        approveLogMapper = creditContext.getBean(ApproveLogMapper.class);
//        loanApplyMapper = creditContext.getBean(LoanApplyMapper.class);
//        loanContractMapper = creditContext.getBean(LoanContractMapper.class);
//        scheduleMapper = creditContext.getBean(RepayScheduleMapper.class);
//        remoteCreditService = new ControlledRemoteCreditService(creditContext.getBean(RemoteCreditServiceImpl.class));
//
//        mallContext = new AnnotationConfigApplicationContext();
//        mallContext.register(MallConfig.class);
//        mallContext.registerBean(RemoteCreditService.class, () -> remoteCreditService);
//        mallContext.refresh();
//        orderService = mallContext.getBean(MallOrderServiceImpl.class);
//        remoteMallService = mallContext.getBean(RemoteMallServiceImpl.class);
//        orderMapper = mallContext.getBean(MallOrderMapper.class);
//        goodsMapper = mallContext.getBean(MallGoodsMapper.class);
//    }
//
//    @AfterEach
//    void tearDown() {
//        if (mallContext != null) {
//            mallContext.close();
//        }
//        if (creditContext != null) {
//            creditContext.close();
//        }
//    }
//
//    @Test
//    void rejectedCreditThenRepeatedCancelRestoresStockOnceWithoutLoanFacts() {
//        seedProduct();
//        seedOrder(OrderStatusEnum.PENDING_CREDIT.getCode());
//        seedCreditApply();
//
//        creditApplyService.applyRiskResult(1L, riskResult("REJECT"));
//        RemoteInstallmentCreditResultBo rejected = nextCreditNotification();
//        assertEquals("REJECTED", rejected.getResult());
//        remoteMallService.notifyCreditResult(rejected);
//
//        MallOrder rejectedOrder = orderMapper.selectById(1L);
//        assertEquals(OrderStatusEnum.CREDIT_REJECTED.getCode(), rejectedOrder.getStatus());
//        assertEquals("R001", rejectedOrder.getCancelReason());
//        assertEquals("REJECTED", applyMapper.selectById(1L).getBizStatus());
//
//        assertTrue(orderService.cancel(1L, null));
//        assertTrue(orderService.cancel(1L, "重复取消"));
//
//        MallOrder cancelled = orderMapper.selectById(1L);
//        assertEquals(OrderStatusEnum.CANCELLED.getCode(), cancelled.getStatus());
//        assertEquals("CRMO1", cancelled.getCreditCancelRequestId());
//        assertEquals("SUCCESS", cancelled.getCreditCancelStatus());
//        assertEquals(10, goodsMapper.selectById(201L).getStockQuantity());
//        assertEquals(1, remoteCreditService.cancelCalls());
//        assertEquals("INVALID", applyMapper.selectById(1L).getBizStatus());
//        assertEquals("CANCELED", applyMapper.selectById(1L).getProcessStatus());
//        assertEquals(1, cancelAuditCount());
//        assertEquals(0, loanApplyMapper.selectCount(null));
//        assertEquals(0, loanContractMapper.selectCount(null));
//        assertEquals(0, scheduleMapper.selectCount(null));
//    }
//
//    @Test
//    void approvedCreditCancelledBeforeDeliveryBlocksLateRiskAndDelivery() {
//        CreditContract contract = approvedCredit();
//
//        assertTrue(orderService.cancel(1L, "交付前取消"));
//        CreditApply cancelled = applyMapper.selectById(1L);
//        LocalDateTime firstCancelTime = cancelled.getCancelTime();
//        assertNotNull(firstCancelTime);
//        assertTrue(orderService.cancel(1L, "重复取消"));
//        creditApplyService.applyRiskResult(1L, riskResult("PASS"));
//        assertThrows(ServiceException.class, () -> orderService.deliver(1L));
//
//        RemoteInstallmentLoanResultBo lateLoan = new RemoteInstallmentLoanResultBo();
//        lateLoan.setOrderNo("MO1");
//        lateLoan.setLoanRequestId("LRMO1");
//        lateLoan.setResult("SUCCESS");
//        lateLoan.setBillNo("LN-LATE");
//        remoteMallService.notifyLoanResult(lateLoan);
//
//        CreditApply currentApply = applyMapper.selectById(1L);
//        assertEquals("INVALID", currentApply.getBizStatus());
//        assertEquals("CANCELED", currentApply.getProcessStatus());
//        assertEquals(firstCancelTime, currentApply.getCancelTime());
//        assertEquals("TERMINATED", contractMapper.selectById(contract.getContractId()).getBizStatus());
//        CreditLine line = lineByContract(contract.getContractId());
//        assertEquals("CLOSED", line.getBizStatus());
//        assertEquals(0, line.getUsedAmount().compareTo(BigDecimal.ZERO));
//        assertEquals(1, contractMapper.selectCount(null));
//        assertEquals(1, lineMapper.selectCount(null));
//        assertEquals(1, cancelAuditCount());
//        assertEquals(1, remoteCreditService.cancelCalls());
//        assertEquals(0, remoteCreditService.loanCalls());
//        assertEquals(0, loanContractMapper.selectCount(null));
//        assertEquals(0, scheduleMapper.selectCount(null));
//        assertEquals(0, lineLogMapper.selectCount(null));
//        MallOrder order = orderMapper.selectById(1L);
//        assertEquals(OrderStatusEnum.CANCELLED.getCode(), order.getStatus());
//        assertNull(order.getBillNo());
//    }
//
//    @Test
//    void lostDeliverResponseIsRecoveredByReconcileWithSameBillAndNoDuplicates() {
//        approvedCredit();
//        remoteCreditService.dropNextLoanResponse();
//
//        assertTrue(orderService.deliver(1L));
//
//        MallOrder unknown = orderMapper.selectById(1L);
//        assertEquals(OrderStatusEnum.DISBURSING.getCode(), unknown.getStatus());
//        assertEquals("LRMO1", unknown.getLoanRequestId());
//        assertNull(unknown.getBillNo());
//        LoanContract actual = loanContractMapper.selectList(null).getFirst();
//        assertSingleDisbursedFacts(actual.getBillNo());
//
//        assertTrue(orderService.reconcileLoan(1L));
//        assertTrue(orderService.reconcileLoan(1L));
//
//        MallOrder recovered = orderMapper.selectById(1L);
//        assertEquals(OrderStatusEnum.REPAYING.getCode(), recovered.getStatus());
//        assertEquals(actual.getBillNo(), recovered.getBillNo());
//        assertEquals("LRMO1", recovered.getLoanRequestId());
//        assertEquals(1, remoteCreditService.loanCalls());
//        assertSingleDisbursedFacts(actual.getBillNo());
//    }
//
//    @Test
//    void concurrentDeliveryUsesOneRequestAndCreatesOneLoanFact() throws Exception {
//        approvedCredit();
//        ExecutorService executor = Executors.newFixedThreadPool(2);
//        CountDownLatch ready = new CountDownLatch(2);
//        CountDownLatch start = new CountDownLatch(1);
//        try {
//            Future<Boolean> first = executor.submit(() -> deliverAfterSignal(ready, start));
//            Future<Boolean> second = executor.submit(() -> deliverAfterSignal(ready, start));
//            assertTrue(ready.await(10, TimeUnit.SECONDS));
//            start.countDown();
//            assertTrue(first.get(30, TimeUnit.SECONDS));
//            assertTrue(second.get(30, TimeUnit.SECONDS));
//        } finally {
//            start.countDown();
//            executor.shutdownNow();
//        }
//
//        assertTrue(orderService.deliver(1L));
//        // 交付提交后首次响应只拿到受理态，随后确认交付的调用复用同一请求号读取成功事实。
//        assertTrue(remoteCreditService.loanRequestIds().size() >= 2);
//        assertTrue(remoteCreditService.loanRequestIds().stream().allMatch("LRMO1"::equals));
//        LoanContract actual = loanContractMapper.selectList(null).getFirst();
//        assertSingleDisbursedFacts(actual.getBillNo());
//        MallOrder order = orderMapper.selectById(1L);
//        assertEquals(OrderStatusEnum.REPAYING.getCode(), order.getStatus());
//        assertEquals(actual.getBillNo(), order.getBillNo());
//        assertEquals("LRMO1", order.getLoanRequestId());
//    }
//
//    @Test
//    void h2ConditionalDeliveryUpdateRejectsStaleState() {
//        seedOrder(OrderStatusEnum.CREDIT_APPROVED.getCode());
//
//        int first = conditionalDeliveryUpdate();
//        int stale = conditionalDeliveryUpdate();
//
//        assertEquals(1, first);
//        assertEquals(0, stale);
//        MallOrder stored = orderMapper.selectById(1L);
//        assertEquals(OrderStatusEnum.DISBURSING.getCode(), stored.getStatus());
//        assertEquals("LRMO1", stored.getLoanRequestId());
//    }
//
//    @Test
//    void h2LoanRequestUniqueConstraintRejectsDuplicate() {
//        LoanApply first = new LoanApply();
//        first.setLoanApplyId(101L);
//        first.setApplyNo("LA101");
//        first.setLoanRequestId("LR-UNIQUE");
//        loanApplyMapper.insert(first);
//        LoanApply duplicate = new LoanApply();
//        duplicate.setLoanApplyId(102L);
//        duplicate.setApplyNo("LA102");
//        duplicate.setLoanRequestId("LR-UNIQUE");
//
//        assertThrows(RuntimeException.class, () -> loanApplyMapper.insert(duplicate));
//        assertEquals(1, loanApplyMapper.selectCount(null));
//    }
//
//    @Test
//    void downPaymentMustBeFinallyConfirmedBeforeDeliveryAndLateResultsCannotOverwrite() {
//        approvedCredit();
//        MallOrder waitingOrder = orderMapper.selectById(1L);
//        assertEquals(OrderStatusEnum.CREDIT_APPROVED.getCode(), waitingOrder.getStatus());
//        waitingOrder.setDownPaymentStatus("WAIT_PAY");
//        waitingOrder.setDownPaymentPaymentNo("DP-1");
//        orderMapper.updateById(waitingOrder);
//
//        // 首付只处于受理/处理中、金额不一致或归属不一致时，交付首付门禁必须阻断。
//        RemoteInstallmentDownPaymentResultBo waiting = downPaymentResult("DP-1", "PROCESSING",
//            new BigDecimal("2000"), "MXN");
//        remoteMallService.notifyDownPaymentResult(waiting);
//        assertThrows(ServiceException.class, () -> orderService.deliver(1L));
//        assertEquals("PROCESSING", orderMapper.selectById(1L).getDownPaymentStatus());
//        RemoteInstallmentDownPaymentResultBo wrongAmount = downPaymentResult("DP-1", "SUCCESS",
//            new BigDecimal("1999"), "MXN");
//        remoteMallService.notifyDownPaymentResult(wrongAmount);
//        assertEquals("PROCESSING", orderMapper.selectById(1L).getDownPaymentStatus());
//        assertThrows(ServiceException.class, () -> orderService.deliver(1L));
//        RemoteInstallmentDownPaymentResultBo wrongCurrency = downPaymentResult("DP-1", "SUCCESS",
//            new BigDecimal("2000"), "USD");
//        remoteMallService.notifyDownPaymentResult(wrongCurrency);
//        assertEquals("PROCESSING", orderMapper.selectById(1L).getDownPaymentStatus());
//        assertThrows(ServiceException.class, () -> orderService.deliver(1L));
//
//        RemoteInstallmentDownPaymentResultBo success = downPaymentResult("DP-1", "SUCCESS",
//            new BigDecimal("2000"), "MXN");
//        remoteMallService.notifyDownPaymentResult(success);
//        MallOrder paid = orderMapper.selectById(1L);
//        assertEquals("SUCCESS", paid.getDownPaymentStatus());
//        assertEquals("DP-1", paid.getDownPaymentPaymentNo());
//        assertEquals(0, new BigDecimal("2000").compareTo(paid.getDownPaymentReceiptAmount()));
//        assertNotNull(paid.getDownPaymentPaidTime());
//        // 首付成功只更新首付事实；交付仍由门店动作和产品规则推进。
//        assertEquals(OrderStatusEnum.CREDIT_APPROVED.getCode(), paid.getStatus());
//        assertEquals(0, loanContractMapper.selectCount(null));
//
//        remoteMallService.notifyDownPaymentResult(downPaymentResult("DP-1", "SUCCESS",
//            new BigDecimal("2000"), "MXN"));
//        remoteMallService.notifyDownPaymentResult(downPaymentResult("DP-1", "FAILED",
//            new BigDecimal("2000"), "MXN"));
//        remoteMallService.notifyDownPaymentResult(downPaymentResult("DP-2", "SUCCESS",
//            new BigDecimal("2000"), "MXN"));
//        MallOrder stillPaid = orderMapper.selectById(1L);
//        assertEquals("SUCCESS", stillPaid.getDownPaymentStatus());
//        assertEquals("DP-1", stillPaid.getDownPaymentPaymentNo());
//
//        assertTrue(orderService.deliver(1L));
//        assertEquals(OrderStatusEnum.DISBURSING.getCode(), orderMapper.selectById(1L).getStatus());
//        assertTrue(orderService.reconcileLoan(1L));
//        assertEquals(OrderStatusEnum.REPAYING.getCode(), orderMapper.selectById(1L).getStatus());
//        assertSingleDisbursedFacts(loanContractMapper.selectList(null).getFirst().getBillNo());
//    }
//
//    private RemoteInstallmentDownPaymentResultBo downPaymentResult(String paymentNo, String result,
//                                                                   BigDecimal amount, String currency) {
//        RemoteInstallmentDownPaymentResultBo bo = new RemoteInstallmentDownPaymentResultBo();
//        bo.setOrderNo("MO1");
//        bo.setCustomerId(9L);
//        bo.setPaymentNo(paymentNo);
//        bo.setBusinessRequestNo("DP-" + paymentNo);
//        bo.setResult(result);
//        bo.setFinalFlag("SUCCESS".equals(result) || "FAILED".equals(result) ? "Y" : "N");
//        bo.setAmount(amount);
//        bo.setCurrency(currency);
//        bo.setReceivedAmount("SUCCESS".equals(result) ? amount : null);
//        bo.setChannel("SPEI");
//        bo.setChannelTradeNo("DP-TRADE-" + paymentNo);
//        bo.setPaidTime("SUCCESS".equals(result) ? LocalDateTime.now() : null);
//        return bo;
//    }
//
//    private boolean deliverAfterSignal(CountDownLatch ready, CountDownLatch start) throws InterruptedException {
//        ready.countDown();
//        start.await();
//        return orderService.deliver(1L);
//    }
//
//    private int conditionalDeliveryUpdate() {
//        return orderMapper.update(null, Wrappers.<MallOrder>lambdaUpdate()
//            .set(MallOrder::getStatus, OrderStatusEnum.DISBURSING.getCode())
//            .set(MallOrder::getLoanRequestId, "LRMO1")
//            .eq(MallOrder::getOrderId, 1L)
//            .eq(MallOrder::getStatus, OrderStatusEnum.CREDIT_APPROVED.getCode()));
//    }
//
//    private CreditContract approvedCredit() {
//        seedProduct();
//        seedOrder(OrderStatusEnum.PENDING_CREDIT.getCode());
//        seedCreditApply();
//        creditApplyService.applyRiskResult(1L, riskResult("PASS"));
//        RemoteInstallmentCreditResultBo approved = nextCreditNotification();
//        assertEquals("APPROVED", approved.getResult());
//        assertNotNull(approved.getCreditContractNo());
//        remoteMallService.notifyCreditResult(approved);
//        assertEquals(OrderStatusEnum.CREDIT_APPROVED.getCode(), orderMapper.selectById(1L).getStatus());
//        return contractMapper.lambda().eq(CreditContract::getApplyId, 1L).one();
//    }
//
//    private RemoteInstallmentCreditResultBo nextCreditNotification() {
//        Object payload = outboxService.mallNotifications.poll();
//        assertNotNull(payload);
//        return assertInstanceOf(RemoteInstallmentCreditResultBo.class, payload);
//    }
//
//    private void assertSingleDisbursedFacts(String billNo) {
//        assertNotNull(billNo);
//        assertEquals(1, loanApplyMapper.selectCount(null));
//        assertEquals(1, loanContractMapper.selectCount(null));
//        assertEquals(2, scheduleMapper.selectCount(null));
//        assertEquals(1, lineLogMapper.selectCount(null));
//        LoanApply loanApply = loanApplyMapper.selectList(null).getFirst();
//        assertEquals("LRMO1", loanApply.getLoanRequestId());
//        assertEquals("DISBURSED", loanApply.getBizStatus());
//        CreditLine line = lineMapper.selectById(loanApply.getLineId());
//        assertEquals(0, line.getUsedAmount().compareTo(AMOUNT));
//        assertEquals(0, line.getAvailableAmount().compareTo(BigDecimal.ZERO));
//        assertEquals("NORMAL", line.getBizStatus());
//    }
//
//    private long cancelAuditCount() {
//        return approveLogMapper.selectCount(QueryBuilder.lambda(ApproveLog.class)
//            .eq(ApproveLog::getBizId, 1L)
//            .eq(ApproveLog::getNode, "CREDIT_CANCEL")
//            .eq(ApproveLog::getAction, "CANCEL")
//            .build());
//    }
//
//    private CreditLine lineByContract(Long contractId) {
//        return lineMapper.lambda().eq(CreditLine::getCreditContractId, contractId).one();
//    }
//
//    private void seedProduct() {
//        CreditProduct product = new CreditProduct();
//        product.setProductId(22L);
//        product.setProductCode("INSTALLMENT-OFFLINE");
//        product.setBizStatus("ON_SHELF");
//        product.setCurrency("MXN");
//        product.setMinAmount(new BigDecimal("1000"));
//        product.setMaxAmount(new BigDecimal("20000"));
//        product.setMinTerm(1);
//        product.setMaxTerm(24);
//        product.setInterestRate(new BigDecimal("0.12"));
//        product.setCatRate(new BigDecimal("0.20"));
//        product.setTaxRate(BigDecimal.ZERO);
//        product.setFeeRate(BigDecimal.ZERO);
//        product.setRepayMethod("EQUAL_INSTALLMENT");
//        product.setRiskAutoGrant("Y");
//        creditContext.getBean(CreditProductMapper.class).insert(product);
//    }
//
//    private void seedOrder(String status) {
//        MallOrder order = new MallOrder();
//        order.setOrderId(1L);
//        order.setOrderNo("MO1");
//        order.setUserId(9L);
//        order.setStatus(status);
//        order.setPayType("INSTALLMENT");
//        order.setTotalAmount(new BigDecimal("10000"));
//        order.setDownPayment(new BigDecimal("2000"));
//        order.setDownPaymentStatus("SUCCESS");
//        order.setInstallmentAmount(AMOUNT);
//        order.setInstallmentTerm(2);
//        order.setCurrency("MXN");
//        orderMapper.insert(order);
//        MallOrderItem item = new MallOrderItem();
//        item.setOrderItemId(101L);
//        item.setOrderId(1L);
//        item.setGoodsId(201L);
//        item.setQuantity(2);
//        mallContext.getBean(MallOrderItemMapper.class).insert(item);
//        MallGoods goods = new MallGoods();
//        goods.setGoodsId(201L);
//        goods.setStockQuantity(8);
//        goods.setPrice(new BigDecimal("5000"));
//        goodsMapper.insert(goods);
//    }
//
//    private void seedCreditApply() {
//        CreditApply apply = new CreditApply();
//        apply.setApplyId(1L);
//        apply.setApplyNo("CA-MO1");
//        apply.setCustomerId(11L);
//        apply.setProductId(22L);
//        apply.setApplyAmount(AMOUNT);
//        apply.setApplyTerm(2);
//        apply.setCurrency("MXN");
//        apply.setMallOrderNo("MO1");
//        apply.setPartnerReqNo("MO1");
//        apply.setApplyChannel("MALL");
//        apply.setRiskScore(700);
//        apply.setProcessStatus("PENDING");
//        apply.setBizStatus("APPLYING");
//        apply.setExpireDate(LocalDateTime.now().plusDays(30));
//        applyMapper.insert(apply);
//    }
//
//    private RiskResult riskResult(String route) {
//        RiskResult result = new RiskResult(700, route);
//        result.setDecisionId(9001L);
//        result.setRequestId("CA-MO1");
//        result.setReasons(List.of("R001"));
//        result.setSuggestAmount(AMOUNT);
//        result.setRate(new BigDecimal("0.12"));
//        return result;
//    }
//
//    private static SqlSessionFactory sqlSessionFactory(DataSource dataSource) throws Exception {
//        MybatisConfiguration configuration = new MybatisConfiguration();
//        configuration.setMapUnderscoreToCamelCase(true);
//        GlobalConfigUtils.setGlobalConfig(configuration, new GlobalConfig()
//            .setDbConfig(new GlobalConfig.DbConfig())
//            .setSqlInjector(new DefaultSqlInjector()));
//        MybatisSqlSessionFactoryBean factory = new MybatisSqlSessionFactoryBean();
//        factory.setDataSource(dataSource);
//        factory.setConfiguration(configuration);
//        MybatisPlusInterceptor interceptor = new MybatisPlusInterceptor();
//        interceptor.addInnerInterceptor(new OptimisticLockerInnerInterceptor());
//        factory.setPlugins(interceptor);
//        return factory.getObject();
//    }
//
//    @Configuration(proxyBeanMethods = false)
//    @EnableTransactionManagement(proxyTargetClass = true)
//    @MapperScan("com.folypay.credit.mapper")
//    static class CreditConfig {
//
//        @Bean
//        DataSource dataSource() {
//            return new DriverManagerDataSource(JDBC_URL, "sa", "");
//        }
//
//        @Bean
//        SqlSessionFactory sqlSessionFactory(DataSource dataSource) throws Exception {
//            return MallCreditOfflineFaultIntegrationTest.sqlSessionFactory(dataSource);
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
//        RiskService riskService() {
//            return new PassingRiskService();
//        }
//
//        @Bean
//        RecordingOutboxService outboxService() {
//            return new RecordingOutboxService();
//        }
//
//        @Bean
//        MallNotifyService mallNotifyService(ICreditOutboxEventService outboxService) {
//            return new MallNotifyService(outboxService);
//        }
//
//        @Bean
//        IBizStatusLogService bizStatusLogService() {
//            return Mockito.mock(IBizStatusLogService.class);
//        }
//
//        @Bean
//        CreditPaymentProperties creditPaymentProperties() {
//            CreditPaymentProperties properties = new CreditPaymentProperties();
//            properties.setEnabled(true);
//            properties.setProvider("mock");
//            properties.setPayloadKey("0123456789abcdef0123456789abcdef");
//            properties.getMock().setEnabled(true);
//            properties.getMock().setResult("SUCCESS");
//            CreditPaymentProperties.Channel route = new CreditPaymentProperties.Channel();
//            route.setCode("SPEI");
//            route.setProvider("mock");
//            route.setMerchantId("MOCK-MERCHANT");
//            route.setCountry("MX");
//            route.setEnabled(true);
//            route.setPaymentTypes(List.of("DISBURSEMENT", "REPAYMENT", "DOWN_PAYMENT"));
//            properties.getChannels().add(route);
//            return properties;
//        }
//
//        @Bean
//        MockPaymentChannelGateway mockPaymentChannelGateway(CreditPaymentProperties properties) {
//            return new MockPaymentChannelGateway(properties);
//        }
//
//        @Bean
//        IPaymentPostingService paymentPostingService(CreditPaymentOrderMapper orderMapper,
//                                                     LoanApplyMapper loanApplyMapper,
//                                                     LoanContractMapper loanContractMapper,
//                                                     RepayScheduleMapper scheduleMapper,
//                                                     CreditProductMapper productMapper,
//                                                     CreditLineMapper lineMapper,
//                                                     CreditContractMapper creditContractMapper,
//                                                     RepayApplyMapper repayApplyMapper,
//                                                     CreditFlowChainExecutor flowChainExecutor,
//                                                     ICreditOutboxEventService outboxService,
//                                                     MallNotifyService mallNotifyService,
//                                                     IBizStatusLogService bizStatusLogService,
//                                                     ApproveLogServiceImpl approveLogService,
//                                                     CreditPaymentProperties properties) {
//            return new PaymentPostingServiceImpl(orderMapper, loanApplyMapper, loanContractMapper, scheduleMapper,
//                productMapper, lineMapper, creditContractMapper, repayApplyMapper, flowChainExecutor, outboxService,
//                mallNotifyService, bizStatusLogService, approveLogService,
//                Mockito.mock(RepaymentPostingService.class), properties);
//        }
//
//        @Bean
//        PaymentApplicationServiceImpl paymentApplicationService(CreditPaymentOrderMapper orderMapper,
//                                                               CreditPaymentAttemptMapper attemptMapper,
//                                                               CreditPaymentEventMapper eventMapper,
//                                                               CreditCustomerBankMapper bankMapper,
//                                                               CreditPaymentProperties properties,
//                                                               MockPaymentChannelGateway gateway,
//                                                               IPaymentPostingService postingService,
//                                                               ApproveLogServiceImpl approveLogService,
//                                                               MallNotifyService mallNotifyService,
//                                                               PlatformTransactionManager transactionManager) {
//            return new PaymentApplicationServiceImpl(orderMapper, attemptMapper, eventMapper, bankMapper, properties,
//                List.of(gateway), postingService, approveLogService, mallNotifyService, transactionManager);
//        }
//
//        @Bean
//        CreditLineServiceImpl creditLineService(CreditLineMapper lineMapper, CreditLineLogMapper lineLogMapper,
//                                                IBizStatusLogService bizStatusLogService) {
//            return new CreditLineServiceImpl(lineMapper, lineLogMapper, bizStatusLogService);
//        }
//
//        @Bean
//        CreditFlowChainExecutor creditFlowChainExecutor(CreditLineServiceImpl lineService) {
//            CreditFlowChainExecutor executor = Mockito.mock(CreditFlowChainExecutor.class);
//            Mockito.lenient().when(executor.execute(Mockito.anyString(), Mockito.any(CreditFlowContext.class)))
//                .thenAnswer(invocation -> {
//                    CreditFlowContext context = invocation.getArgument(1);
//                    if (CreditFlowChainExecutor.DISBURSE_CHAIN.equals(invocation.getArgument(0))) {
//                        lineService.occupy(context.getLoanApply().getLineId(), context.getLoanApply().getLoanAmount(),
//                            "用信放款", "LOAN", context.getLoanApply().getApplyNo());
//                        context.getLoanContract().setDisburseTransNo("OFFLINE-TEST");
//                        context.setResult(new RepayPlanEngine().generate(context.getLoanContract(),
//                            context.getProduct().getTaxRate(), context.getProduct().getFeeRate()));
//                    }
//                    return context;
//                });
//            return executor;
//        }
//
//        @Bean
//        ApproveLogServiceImpl approveLogService(ApproveLogMapper approveLogMapper) {
//            return new ApproveLogServiceImpl(approveLogMapper);
//        }
//
//        @Bean
//        LoanContractServiceImpl loanContractService(LoanContractMapper loanContractMapper) {
//            return new LoanContractServiceImpl(loanContractMapper);
//        }
//
//        @Bean
//        RiskDecisionRequestFactory riskDecisionRequestFactory(CreditContractMapper contractMapper,
//                                                               CreditLineMapper lineMapper,
//                                                               CreditProductMapper productMapper,
//                                                               CreditApplyMapper applyMapper) {
//            return new RiskDecisionRequestFactory(contractMapper, lineMapper, productMapper, applyMapper);
//        }
//
//        @Bean
//        CreditApplyServiceImpl creditApplyService(CreditApplyMapper applyMapper, CreditContractMapper contractMapper,
//                                                  CreditLineMapper lineMapper, CreditProductMapper productMapper,
//                                                  ApproveLogServiceImpl approveLogService,
//                                                  MallNotifyService mallNotifyService,
//                                                  LoanContractServiceImpl loanContractService,
//                                                  CreditFlowChainExecutor flowChainExecutor,
//                                                  IBizStatusLogService bizStatusLogService) {
//            return new CreditApplyServiceImpl(applyMapper, contractMapper, lineMapper, productMapper,
//                approveLogService, new RiskSuggestionValidator(), mallNotifyService, loanContractService,
//                flowChainExecutor, bizStatusLogService);
//        }
//
//        @Bean
//        LoanApplyServiceImpl loanApplyService(LoanApplyMapper applyMapper, LoanContractMapper loanContractMapper,
//                                              RepayScheduleMapper scheduleMapper, CreditProductMapper productMapper,
//                                              CreditLineServiceImpl lineService, RiskService riskService,
//                                              RiskDecisionRequestFactory requestFactory, CreditLineMapper lineMapper,
//                                              CreditContractMapper creditContractMapper,
//                                              ApproveLogServiceImpl approveLogService,
//                                              ICreditOutboxEventService outboxService,
//                                              MallNotifyService mallNotifyService,
//                                              CreditFlowChainExecutor flowChainExecutor,
//                                              IBizStatusLogService bizStatusLogService,
//                                              PaymentApplicationServiceImpl paymentApplicationService) {
//            return new LoanApplyServiceImpl(applyMapper, loanContractMapper, scheduleMapper, productMapper,
//                lineService, new RepayPlanEngine(), riskService, requestFactory, lineMapper, creditContractMapper,
//                approveLogService, outboxService, mallNotifyService, flowChainExecutor, bizStatusLogService,
//                paymentApplicationService);
//        }
//
//        @Bean
//        RemoteCreditServiceImpl remoteCreditService(CreditLineServiceImpl creditLineService,
//                                                     LoanContractServiceImpl loanContractService,
//                                                     CreditApplyServiceImpl creditApplyService,
//                                                     LoanApplyServiceImpl loanApplyService) {
//            return new RemoteCreditServiceImpl(creditLineService, loanContractService, creditApplyService,
//                Mockito.mock(ICreditIntakeService.class), Mockito.mock(ICreditRiskActionService.class), loanApplyService,
//                Mockito.mock(IIdentityVerificationService.class), Mockito.mock(IInstallmentJourneyService.class));
//        }
//    }
//
//    @Configuration(proxyBeanMethods = false)
//    @EnableTransactionManagement(proxyTargetClass = true)
//    @MapperScan("com.folypay.mall.mapper")
//    static class MallConfig {
//
//        @Bean
//        DataSource dataSource() {
//            return new DriverManagerDataSource(JDBC_URL, "sa", "");
//        }
//
//        @Bean
//        SqlSessionFactory sqlSessionFactory(DataSource dataSource) throws Exception {
//            return MallCreditOfflineFaultIntegrationTest.sqlSessionFactory(dataSource);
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
//        MallInstallmentProperties installmentProperties() {
//            MallInstallmentProperties properties = new MallInstallmentProperties();
//            properties.setProductId(22L);
//            return properties;
//        }
//
//        @Bean
//        MallCreditService mallCreditService(MallInstallmentProperties properties,
//                                            RemoteCreditService remoteCreditService) {
//            MallCreditService service = new MallCreditService(properties);
//            ReflectionTestUtils.setField(service, "remoteCreditService", remoteCreditService);
//            return service;
//        }
//
//        @Bean
//        MallOrderServiceImpl orderService(MallOrderMapper orderMapper, MallOrderItemMapper orderItemMapper,
//                                          MallGoodsMapper goodsMapper, MallCreditService mallCreditService) {
//            return new MallOrderServiceImpl(orderMapper, orderItemMapper, goodsMapper, mallCreditService);
//        }
//
//        @Bean
//        RemoteMallServiceImpl remoteMallService(MallOrderMapper orderMapper, IMallOrderService orderService) {
//            return new RemoteMallServiceImpl(orderMapper, orderService);
//        }
//    }
//
//    /** 外部风险决策进程内替身，仅返回确定结果，不代替任何 credit 业务写入。 */
//    static class PassingRiskService implements RiskService {
//
//        @Override
//        public RiskResult creditDecision(CreditApply apply) {
//            return RiskResult.pass(700);
//        }
//
//        @Override
//        public RiskResult loanDecision(LoanApply apply) {
//            return RiskResult.pass(700);
//        }
//
//        @Override
//        public RiskResult evaluate(RemoteRiskDecisionBo request) {
//            RiskResult result = RiskResult.pass(700);
//            result.setDecisionId(9101L);
//            result.setRequestId(request.getRequestId());
//            result.setRate(new BigDecimal("0.12"));
//            return result;
//        }
//
//        @Override
//        public RiskResult getDecision(String sceneCode, String requestId) {
//            return null;
//        }
//
//        @Override
//        public List<RemoteRiskEventReceipt> ingestEventBatch(List<RemoteRiskEventBo> events) {
//            return List.of();
//        }
//    }
//
//    /** 记录真实 MallNotifyService 生成的报文，由测试通过真实 RemoteMallServiceImpl 投递。 */
//    static class RecordingOutboxService implements ICreditOutboxEventService {
//        private final ConcurrentLinkedQueue<Object> mallNotifications = new ConcurrentLinkedQueue<>();
//
//        @Override
//        public CreditOutboxEvent enqueueCreditDecision(CreditApply apply, RemoteApplyMessage message) {
//            return null;
//        }
//
//        @Override
//        public CreditOutboxEvent enqueuePostloanEvent(RemoteRiskEventBo event) {
//            return null;
//        }
//
//        @Override
//        public CreditOutboxEvent enqueueMallNotify(String eventType, String orderNo, String eventKey, Object payload) {
//            mallNotifications.add(payload);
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
//    /** 只在真实 credit 已提交后丢失一次响应，用于验证主动对账恢复。 */
//    static class ControlledRemoteCreditService implements RemoteCreditService {
//        private final RemoteCreditService delegate;
//        private final AtomicBoolean dropNextLoanResponse = new AtomicBoolean();
//        private final AtomicInteger loanCalls = new AtomicInteger();
//        private final AtomicInteger cancelCalls = new AtomicInteger();
//        private final ConcurrentLinkedQueue<String> loanRequestIds = new ConcurrentLinkedQueue<>();
//
//        ControlledRemoteCreditService(RemoteCreditService delegate) {
//            this.delegate = delegate;
//        }
//
//        void dropNextLoanResponse() {
//            dropNextLoanResponse.set(true);
//        }
//
//        int loanCalls() {
//            return loanCalls.get();
//        }
//
//        int cancelCalls() {
//            return cancelCalls.get();
//        }
//
//        ConcurrentLinkedQueue<String> loanRequestIds() {
//            return loanRequestIds;
//        }
//
//        @Override
//        public String ping() {
//            return delegate.ping();
//        }
//
//        @Override
//        public RemoteCreditLine getLineByContractId(Long creditContractId) {
//            return delegate.getLineByContractId(creditContractId);
//        }
//
//        @Override
//        public RemoteLoanContract getLoanByBillNo(String billNo) {
//            return delegate.getLoanByBillNo(billNo);
//        }
//
//        @Override
//        public RemoteApplyResult applyCredit(RemoteApplyMessage message) {
//            return delegate.applyCredit(message);
//        }
//
//        @Override
//        public RemoteCreditActionVo executeRiskAction(RemoteCreditActionBo command) {
//            return delegate.executeRiskAction(command);
//        }
//
//        @Override
//        public RemoteCreditActionVo getRiskAction(String actionRequestId) {
//            return delegate.getRiskAction(actionRequestId);
//        }
//
//        @Override
//        public RemoteCreditActionVo cancelInstallmentCredit(RemoteCreditCancelBo request) {
//            cancelCalls.incrementAndGet();
//            return delegate.cancelInstallmentCredit(request);
//        }
//
//        @Override
//        public RemoteLoanApplyVo applyLoan(RemoteLoanApplyBo request) {
//            loanCalls.incrementAndGet();
//            loanRequestIds.add(request.getLoanRequestId());
//            RemoteLoanApplyVo actual = delegate.applyLoan(request);
//            if (dropNextLoanResponse.compareAndSet(true, false)) {
//                throw new ServiceException("模拟交付响应丢失");
//            }
//            return actual;
//        }
//
//        @Override
//        public RemoteLoanApplyVo getLoanApply(String mallOrderNo, String loanRequestId) {
//            return delegate.getLoanApply(mallOrderNo, loanRequestId);
//        }
//    }
//}
