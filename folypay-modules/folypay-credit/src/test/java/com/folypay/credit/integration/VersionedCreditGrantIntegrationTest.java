//package com.folypay.credit.integration;
//
//import com.baomidou.mybatisplus.core.MybatisConfiguration;
//import com.baomidou.mybatisplus.core.config.GlobalConfig;
//import com.baomidou.mybatisplus.core.injector.DefaultSqlInjector;
//import com.baomidou.mybatisplus.core.toolkit.GlobalConfigUtils;
//import com.baomidou.mybatisplus.core.toolkit.IdWorker;
//import com.baomidou.mybatisplus.extension.plugins.MybatisPlusInterceptor;
//import com.baomidou.mybatisplus.extension.plugins.inner.OptimisticLockerInnerInterceptor;
//import com.baomidou.mybatisplus.spring.MybatisSqlSessionFactoryBean;
//import com.folypay.common.core.exception.ServiceException;
//import com.folypay.credit.api.domain.RemoteCreditActionVo;
//import com.folypay.credit.api.domain.RemoteCreditDraftCreateBo;
//import com.folypay.credit.api.domain.RemoteCreditDraftSaveBo;
//import com.folypay.credit.api.domain.RemoteCreditFormalSubmitBo;
//import com.folypay.credit.api.domain.RemoteCreditGrantStateVo;
//import com.folypay.credit.api.domain.RemoteCreditCancelBo;
//import com.folypay.credit.api.domain.RemoteCreditOfferConfirmBo;
//import com.folypay.credit.api.domain.RemoteCreditOfferSignBo;
//import com.folypay.credit.api.domain.RemoteCreditVersionVo;
//import com.folypay.credit.api.domain.RemoteInstallmentPaymentBo;
//import com.folypay.credit.api.domain.apply.ApplyHeader;
//import com.folypay.credit.api.domain.apply.ApplyInfo;
//import com.folypay.credit.api.domain.apply.CustomerBasicInfo;
//import com.folypay.credit.api.domain.apply.RemoteApplyMessage;
//import com.folypay.credit.config.properties.CreditIdentityProperties;
//import com.folypay.credit.core.RepayPlanEngine;
//import com.folypay.credit.core.RiskDecisionRequestFactory;
//import com.folypay.credit.core.RiskResult;
//import com.folypay.credit.core.RiskSuggestionValidator;
//import com.folypay.credit.domain.CreditApply;
//import com.folypay.credit.domain.CreditApplyVersion;
//import com.folypay.credit.domain.CreditApprovedOffer;
//import com.folypay.credit.domain.CreditContract;
//import com.folypay.credit.domain.CreditCustomerConsent;
//import com.folypay.credit.domain.CreditInstallmentCommand;
//import com.folypay.credit.domain.CreditLine;
//import com.folypay.credit.domain.CreditOutboxEvent;
//import com.folypay.credit.domain.CreditProduct;
//import com.folypay.credit.domain.CustomerInfo;
//import com.folypay.credit.domain.bo.PaymentCreateBo;
//import com.folypay.credit.domain.vo.CreditPaymentOrderVo;
//import com.folypay.credit.enums.ConsentMethodEnum;
//import com.folypay.credit.enums.GrantBizStatusEnum;
//import com.folypay.credit.enums.ProductStatusEnum;
//import com.folypay.credit.mapper.CreditApplyMapper;
//import com.folypay.credit.mapper.CreditApplyVersionMapper;
//import com.folypay.credit.mapper.CreditApprovedOfferMapper;
//import com.folypay.credit.mapper.CreditContractMapper;
//import com.folypay.credit.mapper.CreditCustomerConsentMapper;
//import com.folypay.credit.mapper.CreditInstallmentCommandMapper;
//import com.folypay.credit.mapper.CreditLineMapper;
//import com.folypay.credit.mapper.CreditOutboxEventMapper;
//import com.folypay.credit.mapper.CreditProductMapper;
//import com.folypay.credit.mapper.CreditPaymentOrderMapper;
//import com.folypay.credit.mapper.LoanApplyMapper;
//import com.folypay.credit.mapper.LoanContractMapper;
//import com.folypay.credit.mapper.RepayApplyMapper;
//import com.folypay.credit.mapper.RepayScheduleMapper;
//import com.folypay.credit.service.IBizStatusLogService;
//import com.folypay.credit.service.ICreditIntakeService;
//import com.folypay.credit.service.ICustomerInfoService;
//import com.folypay.credit.service.IIdentityVerificationService;
//import com.folypay.credit.service.IPaymentApplicationService;
//import com.folypay.credit.service.impl.CreditRiskDecisionService;
//import com.folypay.credit.service.impl.InstallmentPaymentServiceImpl;
//import com.folypay.credit.service.impl.VersionedCreditGrantServiceImpl;
//import org.apache.ibatis.session.SqlSessionFactory;
//import org.h2.api.Trigger;
//import org.junit.jupiter.api.AfterEach;
//import org.junit.jupiter.api.BeforeEach;
//import org.junit.jupiter.api.Test;
//import org.mockito.Mockito;
//import org.mockito.ArgumentCaptor;
//import org.mybatis.spring.annotation.MapperScan;
//import org.springframework.beans.factory.ObjectProvider;
//import org.springframework.context.annotation.AnnotationConfigApplicationContext;
//import org.springframework.context.annotation.Bean;
//import org.springframework.context.annotation.Configuration;
//import org.springframework.jdbc.core.JdbcTemplate;
//import org.springframework.jdbc.datasource.DataSourceTransactionManager;
//import org.springframework.jdbc.datasource.DriverManagerDataSource;
//import org.springframework.transaction.PlatformTransactionManager;
//import org.springframework.transaction.annotation.EnableTransactionManagement;
//import org.springframework.test.util.ReflectionTestUtils;
//import tools.jackson.databind.json.JsonMapper;
//
//import javax.sql.DataSource;
//import java.math.BigDecimal;
//import java.sql.Connection;
//import java.sql.SQLException;
//import java.time.LocalDateTime;
//import java.util.UUID;
//
//import static org.junit.jupiter.api.Assertions.*;
//import static org.mockito.ArgumentMatchers.any;
//import static org.mockito.ArgumentMatchers.anyLong;
//import static org.mockito.Mockito.*;
//
///**
// * 版本化授信真实 SQL/事务验收：草稿不触发风控、正式冻结幂等、旧版本迟到隔离、
// * 方案版本/过期/员工代办拒绝、签署事务回滚与额度激活、首付前置条件。
// */
//class VersionedCreditGrantIntegrationTest {
//    private static final String JDBC_URL = "jdbc:h2:mem:versioned_grant;MODE=MySQL;"
//        + "DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1;LOCK_TIMEOUT=10000";
//    private static final long PRODUCT_ID = 101L;
//    private static final long USER_ID = 9001L;
//
//    private AnnotationConfigApplicationContext context;
//    private VersionedCreditGrantServiceImpl service;
//    private CreditApplyMapper applyMapper;
//    private CreditApplyVersionMapper versionMapper;
//    private CreditApprovedOfferMapper offerMapper;
//    private CreditContractMapper contractMapper;
//    private CreditLineMapper lineMapper;
//    private CreditProductMapper productMapper;
//    private CreditInstallmentCommandMapper commandMapper;
//    private CreditCustomerConsentMapper consentMapper;
//    private CreditOutboxEventMapper outboxMapper;
//    private IIdentityVerificationService identityService;
//    private JdbcTemplate jdbc;
//
//    @BeforeEach
//    void setUp() {
//        context = new AnnotationConfigApplicationContext(TestConfig.class);
//        service = context.getBean(VersionedCreditGrantServiceImpl.class);
//        applyMapper = context.getBean(CreditApplyMapper.class);
//        versionMapper = context.getBean(CreditApplyVersionMapper.class);
//        offerMapper = context.getBean(CreditApprovedOfferMapper.class);
//        contractMapper = context.getBean(CreditContractMapper.class);
//        lineMapper = context.getBean(CreditLineMapper.class);
//        productMapper = context.getBean(CreditProductMapper.class);
//        commandMapper = context.getBean(CreditInstallmentCommandMapper.class);
//        consentMapper = context.getBean(CreditCustomerConsentMapper.class);
//        outboxMapper = context.getBean(CreditOutboxEventMapper.class);
//        identityService = context.getBean(IIdentityVerificationService.class);
//        jdbc = new JdbcTemplate(context.getBean(DataSource.class));
//        MallCreditH2Schema.reset(context.getBean(DataSource.class));
//        reset(identityService);
//        when(identityService.currentKycStatus(anyLong())).thenReturn("PASS");
//        when(context.getBean(ICustomerInfoService.class).reuseOrCreate(any())).thenAnswer(invocation -> {
//            CustomerInfo customer = new CustomerInfo();
//            customer.setCustomerId(777L);
//            return customer;
//        });
//    }
//
//    @AfterEach
//    void tearDown() {
//        context.close();
//    }
//
//    @Test
//    void draftDoesNotTriggerRiskAndFormalFreezeIsIdempotentAndRejectsDifferentContent() {
//        seedProduct(20000);
//        String order = orderNo();
//        RemoteCreditVersionVo draft = createDraft(order, "DRAFT-" + order);
//        assertEquals("DRAFT", draft.getStatus());
//        assertEquals(1, draft.getVersion());
//        assertEquals(0, outboxMapper.selectCount(null));
//        assertEquals(GrantBizStatusEnum.APPLYING.getCode(), applyMapper.selectById(draft.getApplyId()).getBizStatus());
//
//        insertConsent(draft);
//        RemoteCreditFormalSubmitBo submit = formal(order, draft, "SUBMIT-" + order + "-V1");
//        RemoteCreditVersionVo frozen = service.submitVersion(submit);
//        assertEquals("FROZEN", frozen.getStatus());
//        assertEquals(1, outboxMapper.selectCount(null));
//        CreditApplyVersion version = versionMapper.selectById(
//            versionMapper.lambda().eq(CreditApplyVersion::getApplyId, draft.getApplyId()).one().getVersionId());
//        assertEquals("FROZEN", version.getStatus());
//        assertNotNull(version.getFrozenAt());
//        assertEquals(version.getRiskRequestId(), outboxMapper.selectList(null).getFirst().getRequestId());
//
//        RemoteCreditVersionVo duplicated = service.submitVersion(submit);
//        assertTrue(duplicated.getDuplicated());
//        assertEquals(1, outboxMapper.selectCount(null));
//
//        RemoteCreditFormalSubmitBo conflict = formal(order, draft, "SUBMIT-" + order + "-V1");
//        conflict.getApplication().getCustomerInfo().setCustomerName("Different Name");
//        ServiceException error = assertThrows(ServiceException.class, () -> service.submitVersion(conflict));
//        assertTrue(error.getMessage().contains("不能提交不同内容"));
//        assertEquals(1, outboxMapper.selectCount(null));
//    }
//
//    @Test
//    void formalSubmitRequiresIdentityAndActiveConsent() {
//        seedProduct(20000);
//        String order = orderNo();
//        RemoteCreditVersionVo draft = createDraft(order, "DRAFT-" + order);
//        RemoteCreditFormalSubmitBo submit = formal(order, draft, "SUBMIT-" + order + "-V1");
//        assertThrows(ServiceException.class, () -> service.submitVersion(submit));
//        assertEquals("DRAFT", versionMapper.lambda().eq(CreditApplyVersion::getApplyId, draft.getApplyId()).one().getStatus());
//
//        insertConsent(draft);
//        when(identityService.currentKycStatus(draft.getApplyId())).thenReturn("PENDING");
//        assertThrows(ServiceException.class, () -> service.submitVersion(submit));
//        assertEquals(0, outboxMapper.selectCount(null));
//        assertEquals("DRAFT", versionMapper.lambda().eq(CreditApplyVersion::getApplyId, draft.getApplyId()).one().getStatus());
//    }
//
//    @Test
//    void lateResultFromSupersededVersionCannotCreateOfferOrChangeCurrentVersion() {
//        seedProduct(20000);
//        String order = orderNo();
//        RemoteCreditVersionVo v1 = createDraft(order, "DRAFT-" + order + "-1");
//        insertConsent(v1);
//        RemoteCreditVersionVo frozen1 = service.submitVersion(formal(order, v1, "SUBMIT-" + order + "-V1"));
//        CreditOutboxEvent outbox1 = outboxMapper.selectList(null).getFirst();
//
//        RemoteCreditDraftSaveBo save = new RemoteCreditDraftSaveBo();
//        save.setRequestId("DRAFT-" + order + "-2");
//        save.setCustomerUserId(USER_ID);
//        save.setMallOrderNo(order);
//        save.setCreditApplyNo(v1.getApplyNo());
//        RemoteApplyMessage changedApp = copyApplication(order);
//        changedApp.getCustomerInfo().setCustomerName("Updated Draft Name");
//        save.setApplication(changedApp);
//        RemoteCreditVersionVo draft2 = service.saveDraft(save);
//        assertEquals(2, draft2.getVersion());
//        assertEquals("DRAFT", draft2.getStatus());
//        assertEquals(1, outboxMapper.selectCount(null));
//
//        RemoteCreditVersionVo frozen2 = service.submitVersion(formal(order, draft2, "SUBMIT-" + order + "-V2"));
//        assertEquals(2, frozen2.getVersion());
//        assertEquals(2, outboxMapper.selectCount(null));
//        CreditOutboxEvent outbox2 = outboxMapper.lambda()
//            .eq(CreditOutboxEvent::getRequestId, "CA" + v1.getApplyId() + "-V2").one();
//
//        RiskResult latePass = pass(outbox1.getRequestId(), new BigDecimal("10000.00"));
//        service.applyRiskResult(v1.getApplyId(), latePass);
//        assertNull(offerMapper.lambda().eq(CreditApprovedOffer::getApplyId, v1.getApplyId()).one());
//        CreditApplyVersion oldVersion = versionMapper.lambda().eq(CreditApplyVersion::getApplyId, v1.getApplyId())
//            .eq(CreditApplyVersion::getVersionNo, 1).one();
//        assertEquals("SUPERSEDED", oldVersion.getStatus());
//        assertEquals("PASS", oldVersion.getRiskResult());
//        assertEquals(GrantBizStatusEnum.APPLYING.getCode(), applyMapper.selectById(v1.getApplyId()).getBizStatus());
//
//        service.applyRiskResult(v1.getApplyId(), pass(outbox2.getRequestId(), new BigDecimal("10000.00")));
//        CreditApprovedOffer offer = offerMapper.lambda().eq(CreditApprovedOffer::getApplyId, v1.getApplyId()).one();
//        assertNotNull(offer);
//        assertEquals(2, offer.getOfferVersion());
//        assertEquals("ACTIVE", offer.getStatus());
//        assertEquals(frozen2.getVersion(), offer.getVersionNo());
//
//        service.applyRiskResult(v1.getApplyId(), reject(outbox1.getRequestId()));
//        CreditApprovedOffer afterLate = offerMapper.selectById(offer.getOfferId());
//        assertEquals("ACTIVE", afterLate.getStatus());
//        assertEquals(GrantBizStatusEnum.APPROVED_PENDING.getCode(),
//            applyMapper.selectById(v1.getApplyId()).getBizStatus());
//    }
//
//    @Test
//    void confirmRequiresCurrentUnexpiredOfferAndCustomerNotStaff() {
//        RemoteCreditGrantStateVo state = offeredState(orderNo());
//        RemoteCreditOfferConfirmBo staff = confirmBo(state, "CONFIRM-STAFF-" + UUID.randomUUID());
//        staff.setActorType("STAFF");
//        assertThrows(ServiceException.class, () -> service.confirmOffer(staff));
//        assertEquals("ACTIVE", offerMapper.selectById(state.getOfferId()).getStatus());
//
//        when(identityService.currentKycStatus(state.getApplyId())).thenReturn("PENDING");
//        assertThrows(ServiceException.class, () -> service.confirmOffer(
//            confirmBo(state, "CONFIRM-NO-KYC-" + UUID.randomUUID())));
//        when(identityService.currentKycStatus(state.getApplyId())).thenReturn("PASS");
//
//        RemoteCreditOfferConfirmBo confirm = confirmBo(state, "CONFIRM-" + UUID.randomUUID());
//        RemoteCreditActionVo accepted = service.confirmOffer(confirm);
//        assertEquals("SUCCESS", accepted.getStatus());
//        assertEquals("CONFIRMED", offerMapper.selectById(state.getOfferId()).getStatus());
//        assertNull(contractMapper.selectById(state.getContractId()).getEffectiveDate());
//        assertNull(lineMapper.lambda().eq(CreditLine::getCreditContractId, state.getContractId()).one());
//
//        RemoteCreditActionVo duplicate = service.confirmOffer(confirm);
//        assertEquals(accepted.getReceiptNo(), duplicate.getReceiptNo());
//        assertEquals(1, commandMapper.selectCount(null));
//    }
//
//    @Test
//    void oldOfferIsRejectedAfterNewVersionFormalSubmitAndExpiredOfferCannotConfirm() {
//        String order = orderNo();
//        RemoteCreditGrantStateVo state = offeredState(order);
//        RemoteCreditOfferConfirmBo oldConfirm = confirmBo(state, "CONFIRM-OLD-" + UUID.randomUUID());
//
//        RemoteCreditDraftSaveBo save = new RemoteCreditDraftSaveBo();
//        save.setRequestId("DRAFT-NEXT-" + order);
//        save.setCustomerUserId(USER_ID);
//        save.setMallOrderNo(order);
//        save.setCreditApplyNo(state.getApplyNo());
//        RemoteApplyMessage changed = copyApplication(order);
//        changed.getCustomerInfo().setCustomerName("Second Version");
//        save.setApplication(changed);
//        RemoteCreditVersionVo next = service.saveDraft(save);
//        service.submitVersion(formal(order, next, "SUBMIT-NEXT-" + order));
//        assertEquals("REPLACED", offerMapper.selectById(state.getOfferId()).getStatus());
//        assertThrows(ServiceException.class, () -> service.confirmOffer(oldConfirm));
//
//        String expiringOrder = orderNo();
//        RemoteCreditGrantStateVo expiring = offeredState(expiringOrder);
//        offerMapper.update(null, com.baomidou.mybatisplus.core.toolkit.Wrappers
//            .<CreditApprovedOffer>lambdaUpdate()
//            .set(CreditApprovedOffer::getValidUntil, LocalDateTime.now().minusSeconds(1))
//            .eq(CreditApprovedOffer::getOfferId, expiring.getOfferId()));
//        assertThrows(ServiceException.class, () -> service.confirmOffer(
//            confirmBo(expiring, "CONFIRM-EXPIRED-" + UUID.randomUUID())));
//        assertEquals("ACTIVE", offerMapper.selectById(expiring.getOfferId()).getStatus());
//    }
//
//    @Test
//    void signRequiresAcceptedOfferAndRollsBackContractAndOfferWhenLineActivationFails() {
//        RemoteCreditGrantStateVo state = offeredState(orderNo());
//        RemoteCreditOfferSignBo sign = signBo(state, "SIGN-" + UUID.randomUUID());
//        assertThrows(ServiceException.class, () -> service.signOfferContract(sign));
//        assertEquals("ACTIVE", offerMapper.selectById(state.getOfferId()).getStatus());
//        CreditApply apply = applyMapper.selectById(state.getApplyId());
//        CreditContract contract = contractMapper.selectById(state.getContractId());
//        RemoteInstallmentPaymentBo payment = new RemoteInstallmentPaymentBo();
//        payment.setAmount(new BigDecimal("2000.00"));
//        payment.setCurrency("MXN");
//        payment.setCustomerId(USER_ID);
//        assertThrows(ServiceException.class, () -> service.assertDownPaymentAllowed(apply, contract, payment));
//
//        service.confirmOffer(confirmBo(state, "CONFIRM-" + UUID.randomUUID()));
//        assertNull(lineMapper.lambda().eq(CreditLine::getCreditContractId, state.getContractId()).one());
//        jdbc.execute("CREATE TRIGGER fail_credit_line BEFORE INSERT ON credit_line FOR EACH ROW CALL \""
//            + FailLineInsertTrigger.class.getName() + "\"");
//        assertThrows(RuntimeException.class, () -> service.signOfferContract(sign));
//        assertEquals("CONFIRMED", offerMapper.selectById(state.getOfferId()).getStatus());
//        CreditContract afterFailure = contractMapper.selectById(state.getContractId());
//        assertEquals("SIGNING", afterFailure.getProcessStatus());
//        assertEquals("PENDING", afterFailure.getBizStatus());
//        assertNull(lineMapper.lambda().eq(CreditLine::getCreditContractId, state.getContractId()).one());
//        assertEquals(0, commandMapper.lambda().eq(CreditInstallmentCommand::getRequestId, sign.getRequestId()).list().size());
//
//        jdbc.execute("DROP TRIGGER fail_credit_line");
//        RemoteCreditActionVo activated = service.signOfferContract(sign);
//        assertEquals("SUCCESS", activated.getStatus());
//        RemoteCreditGrantStateVo signed = service.getGrantState(state.getMallOrderNo(), USER_ID);
//        assertTrue(signed.getSigned());
//        assertEquals("SIGNED", signed.getOfferStatus());
//        assertTrue(signed.getContractEffective());
//        assertEquals("NORMAL", signed.getLineStatus());
//        assertEquals(0, new BigDecimal("10000.00").compareTo(signed.getLineAvailableAmount()));
//        assertEquals(0, new BigDecimal("10000.00").compareTo(signed.getLineTotalAmount()));
//        RemoteCreditActionVo repeated = service.signOfferContract(sign);
//        assertEquals(activated.getReceiptNo(), repeated.getReceiptNo());
//        assertEquals(1, lineMapper.selectCount(null));
//
//        CreditApply signedApply = applyMapper.selectById(state.getApplyId());
//        CreditContract signedContract = contractMapper.selectById(state.getContractId());
//        service.assertDownPaymentAllowed(signedApply, signedContract, payment);
//        payment.setAmount(new BigDecimal("1999.00"));
//        assertThrows(ServiceException.class, () -> service.assertDownPaymentAllowed(signedApply, signedContract, payment));
//    }
//
//    @Test
//    void productConstraintFailureCreatesNoAcceptableOffer() {
//        seedProduct(5000);
//        String order = orderNo();
//        RemoteCreditVersionVo draft = createDraft(order, "DRAFT-" + order);
//        insertConsent(draft);
//        service.submitVersion(formal(order, draft, "SUBMIT-" + order));
//        String requestId = latestRiskRequestId(draft.getApplyId());
//        service.applyRiskResult(draft.getApplyId(), pass(requestId, new BigDecimal("10000.00")));
//        assertNull(offerMapper.lambda().eq(CreditApprovedOffer::getApplyId, draft.getApplyId()).one());
//        CreditApplyVersion version = versionMapper.lambda()
//            .eq(CreditApplyVersion::getApplyId, draft.getApplyId()).one();
//        assertEquals("BLOCKED", version.getStatus());
//        assertEquals(0, lineMapper.selectCount(null));
//        assertEquals(GrantBizStatusEnum.APPLYING.getCode(), applyMapper.selectById(draft.getApplyId()).getBizStatus());
//    }
//
//    @Test
//    void paymentEntryResolvesVersionedOwnerByMallUserIdAndUsesInternalCustomerForContractAndPayment() {
//        String order = orderNo();
//        RemoteCreditGrantStateVo state = offeredState(order);
//        IPaymentApplicationService paymentApplicationService = mock(IPaymentApplicationService.class);
//        when(paymentApplicationService.create(any(PaymentCreateBo.class))).thenReturn(new CreditPaymentOrderVo());
//        InstallmentPaymentServiceImpl payments = new InstallmentPaymentServiceImpl(
//            paymentApplicationService, applyMapper, contractMapper, context.getBean(LoanContractMapper.class),
//            context.getBean(LoanApplyMapper.class), context.getBean(RepayApplyMapper.class),
//            context.getBean(RepayScheduleMapper.class), context.getBean(CreditPaymentOrderMapper.class),
//            context.getBean(IBizStatusLogService.class));
//        ReflectionTestUtils.setField(payments, "versionedCreditGrantService", service);
//
//        RemoteInstallmentPaymentBo request = new RemoteInstallmentPaymentBo();
//        request.setPaymentType("DOWN_PAYMENT");
//        request.setRequestId("PAY-" + order);
//        request.setCustomerId(USER_ID);
//        request.setMallOrderNo(order);
//        request.setAmount(new BigDecimal("2000.00"));
//        request.setCurrency("MXN");
//        request.setChannel("CARD");
//        assertThrows(ServiceException.class, () -> payments.start(request));
//        verify(paymentApplicationService, never()).create(any(PaymentCreateBo.class));
//
//        service.confirmOffer(confirmBo(state, "CONFIRM-" + UUID.randomUUID()));
//        service.signOfferContract(signBo(state, "SIGN-" + UUID.randomUUID()));
//        payments.start(request);
//        ArgumentCaptor<PaymentCreateBo> captor = ArgumentCaptor.forClass(PaymentCreateBo.class);
//        verify(paymentApplicationService).create(captor.capture());
//        PaymentCreateBo payment = captor.getValue();
//        assertEquals(777L, payment.getCustomerId());
//        assertEquals(USER_ID, service.getGrantState(order, USER_ID).getCustomerUserId());
//        assertEquals(777L, service.getGrantState(order, USER_ID).getCreditCustomerId());
//        assertNull(service.getGrantState(order, 99999L));
//        assertThrows(ServiceException.class, () -> service.confirmOffer(
//            foreignConfirm(state, "FOREIGN-" + UUID.randomUUID())));
//
//        RemoteCreditCancelBo cancel = new RemoteCreditCancelBo();
//        cancel.setMallOrderNo(order);
//        cancel.setRequestId("CANCEL-" + order);
//        cancel.setReason("integration cancel");
//        RemoteCreditActionVo cancelled = service.cancelGrant(applyMapper.selectById(state.getApplyId()), cancel);
//        assertEquals("SUCCESS", cancelled.getStatus());
//        assertEquals("CANCELLED", offerMapper.selectById(state.getOfferId()).getStatus());
//        assertEquals("TERMINATED", contractMapper.selectById(state.getContractId()).getBizStatus());
//        assertEquals("CLOSED", lineMapper.lambda()
//            .eq(CreditLine::getCreditContractId, state.getContractId()).one().getBizStatus());
//    }
//
//    private RemoteCreditGrantStateVo offeredState(String order) {
//        seedProduct(20000);
//        RemoteCreditVersionVo draft = createDraft(order, "DRAFT-" + order);
//        insertConsent(draft);
//        service.submitVersion(formal(order, draft, "SUBMIT-" + order));
//        service.applyRiskResult(draft.getApplyId(),
//            pass(latestRiskRequestId(draft.getApplyId()), new BigDecimal("10000.00")));
//        RemoteCreditGrantStateVo state = service.getGrantState(order, USER_ID);
//        assertNotNull(state.getOfferId());
//        assertEquals("ACTIVE", state.getOfferStatus());
//        assertEquals("CONFIRM", state.getNextStep());
//        assertEquals("PENDING", state.getContractStatus());
//        assertEquals("SIGNING", state.getContractProcessStatus());
//        assertFalse(state.getSigned());
//        assertNull(state.getLineId());
//        return state;
//    }
//
//    private String latestRiskRequestId(Long applyId) {
//        CreditApplyVersion version = versionMapper.lambda().eq(CreditApplyVersion::getApplyId, applyId)
//            .orderByDesc(CreditApplyVersion::getVersionNo).last("limit 1").one();
//        return version.getRiskRequestId();
//    }
//
//    private RemoteCreditVersionVo createDraft(String order, String requestId) {
//        RemoteCreditDraftCreateBo bo = new RemoteCreditDraftCreateBo();
//        bo.setRequestId(requestId);
//        bo.setCustomerUserId(USER_ID);
//        bo.setMallOrderNo(order);
//        bo.setApplication(copyApplication(order));
//        return service.createDraft(bo);
//    }
//
//    private RemoteCreditFormalSubmitBo formal(String order, RemoteCreditVersionVo version, String requestId) {
//        RemoteCreditFormalSubmitBo bo = new RemoteCreditFormalSubmitBo();
//        bo.setRequestId(requestId);
//        bo.setCustomerUserId(USER_ID);
//        bo.setMallOrderNo(order);
//        bo.setCreditApplyNo(version.getApplyNo());
//        bo.setVersion(version.getVersion());
//        bo.setApplication(copyApplication(order));
//        return bo;
//    }
//
//    private RemoteCreditOfferConfirmBo confirmBo(RemoteCreditGrantStateVo state, String requestId) {
//        RemoteCreditOfferConfirmBo bo = new RemoteCreditOfferConfirmBo();
//        bo.setRequestId(requestId);
//        bo.setActorType("CUSTOMER");
//        bo.setCustomerUserId(USER_ID);
//        bo.setMallOrderNo(state.getMallOrderNo());
//        bo.setCreditApplyNo(state.getApplyNo());
//        bo.setOfferId(state.getOfferId());
//        bo.setOfferVersion(state.getPlan().getPlanVersion());
//        return bo;
//    }
//
//    private RemoteCreditOfferConfirmBo foreignConfirm(RemoteCreditGrantStateVo state, String requestId) {
//        RemoteCreditOfferConfirmBo bo = confirmBo(state, requestId);
//        bo.setCustomerUserId(99999L);
//        return bo;
//    }
//
//    private RemoteCreditOfferSignBo signBo(RemoteCreditGrantStateVo state, String requestId) {
//        RemoteCreditOfferSignBo bo = new RemoteCreditOfferSignBo();
//        bo.setRequestId(requestId);
//        bo.setActorType("CUSTOMER");
//        bo.setCustomerUserId(USER_ID);
//        bo.setMallOrderNo(state.getMallOrderNo());
//        bo.setCreditApplyNo(state.getApplyNo());
//        bo.setOfferId(state.getOfferId());
//        bo.setOfferVersion(state.getPlan().getPlanVersion());
//        bo.setContractId(state.getContractId());
//        bo.setContractVersion(state.getContractVersion());
//        bo.setEvidenceResourceRef("oss://signed/" + state.getMallOrderNo());
//        bo.setEvidenceSha256("a".repeat(64));
//        return bo;
//    }
//
//    private RemoteApplyMessage copyApplication(String order) {
//        RemoteApplyMessage message = new RemoteApplyMessage();
//        ApplyHeader header = new ApplyHeader();
//        header.setSeqNo("SEQ-" + order);
//        header.setPartnerReqNo(order);
//        header.setChannel("MALL_H5");
//        message.setHeader(header);
//        ApplyInfo info = new ApplyInfo();
//        info.setProductId(PRODUCT_ID);
//        info.setGoodsPrice(new BigDecimal("12000.00"));
//        info.setDownPayment(new BigDecimal("2000.00"));
//        info.setApplyAmount(new BigDecimal("10000.00"));
//        info.setApplyTerm(12);
//        info.setCurrency("MXN");
//        info.setPurpose("分期购买");
//        info.setGoodsId(501L);
//        info.setGoodsName("Phone");
//        info.setMallOrderNo(order);
//        message.setApplyInfo(info);
//        CustomerBasicInfo customer = new CustomerBasicInfo();
//        customer.setDocumentType("INE");
//        customer.setDocumentNumber("DOC-" + order);
//        customer.setCustomerName("Customer " + order);
//        customer.setMobile("+525512345678");
//        customer.setLang("es");
//        message.setCustomerInfo(customer);
//        return message;
//    }
//
//    private void insertConsent(RemoteCreditVersionVo version) {
//        CreditCustomerConsent consent = new CreditCustomerConsent();
//        consent.setId(IdWorker.getId());
//        consent.setApplyId(version.getApplyId());
//        consent.setCustomerId(version.getCreditCustomerId());
//        consent.setConsentType("IDENTITY_VERIFICATION");
//        consent.setConsentMethod(ConsentMethodEnum.EXPRESS.getCode());
//        consent.setEvidence("signed-consent");
//        consent.setConsentTime(LocalDateTime.now());
//        consent.setDelFlag("0");
//        consentMapper.insert(consent);
//    }
//
//    private void seedProduct(long maxAmount) {
//        if (productMapper.selectById(PRODUCT_ID) != null) {
//            return;
//        }
//        CreditProduct product = new CreditProduct();
//        product.setProductId(PRODUCT_ID);
//        product.setProductCode("PHONE_" + maxAmount);
//        product.setProductName("Phone installment");
//        product.setCurrency("MXN");
//        product.setMinAmount(new BigDecimal("1000.00"));
//        product.setMaxAmount(new BigDecimal(maxAmount));
//        product.setMinTerm(1);
//        product.setMaxTerm(24);
//        product.setInterestRate(new BigDecimal("0.12"));
//        product.setCatRate(new BigDecimal("0.18"));
//        product.setTaxRate(new BigDecimal("0.16"));
//        product.setFeeRate(BigDecimal.ZERO);
//        product.setRepayMethod("EQUAL_INSTALLMENT");
//        product.setRiskAutoGrant("Y");
//        product.setEffectiveDate(LocalDateTime.now().minusDays(1));
//        product.setExpireDate(LocalDateTime.now().plusDays(30));
//        product.setBizStatus(ProductStatusEnum.ON_SHELF.getCode());
//        product.setDelFlag("0");
//        productMapper.insert(product);
//    }
//
//    private RiskResult pass(String requestId, BigDecimal amount) {
//        RiskResult result = RiskResult.pass(720);
//        result.setRequestId(requestId);
//        result.setDecisionId(Math.abs(requestId.hashCode()) + 1000L);
//        result.setSuggestAmount(amount);
//        result.setRate(new BigDecimal("0.12"));
//        result.setProcessStatus("SUCCESS");
//        result.setFinalFlag(Boolean.TRUE);
//        return result;
//    }
//
//    private RiskResult reject(String requestId) {
//        RiskResult result = RiskResult.reject(300);
//        result.setRequestId(requestId);
//        result.setDecisionId(Math.abs(requestId.hashCode()) + 2000L);
//        result.setProcessStatus("SUCCESS");
//        result.setFinalFlag(Boolean.TRUE);
//        return result;
//    }
//
//    private String orderNo() {
//        return "MO" + UUID.randomUUID().toString().replace("-", "").substring(0, 16);
//    }
//
//    /** H2 触发器：模拟额度激活写库失败，以验证同一事务整体回滚。 */
//    public static class FailLineInsertTrigger implements Trigger {
//        @Override
//        public void init(Connection conn, String schemaName, String triggerName, String tableName,
//                         boolean before, int type) {
//        }
//
//        @Override
//        public void fire(Connection conn, Object[] oldRow, Object[] newRow) throws SQLException {
//            throw new SQLException("forced credit line insert failure");
//        }
//
//        @Override
//        public void close() {
//        }
//
//        @Override
//        public void remove() {
//        }
//    }
//
//    @Configuration(proxyBeanMethods = false)
//    @EnableTransactionManagement(proxyTargetClass = true)
//    @MapperScan("com.folypay.credit.mapper")
//    static class TestConfig {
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
//        JsonMapper jsonMapper() {
//            return new JsonMapper();
//        }
//
//        @Bean
//        CreditIdentityProperties identityProperties() {
//            return new CreditIdentityProperties();
//        }
//
//        @Bean
//        RepayPlanEngine repayPlanEngine() {
//            return new RepayPlanEngine();
//        }
//
//        @Bean
//        RiskSuggestionValidator suggestionValidator() {
//            return new RiskSuggestionValidator();
//        }
//
//        @Bean
//        RiskDecisionRequestFactory requestFactory(CreditContractMapper contractMapper, CreditLineMapper lineMapper,
//                                                  CreditProductMapper productMapper, CreditApplyMapper applyMapper) {
//            return new RiskDecisionRequestFactory(contractMapper, lineMapper, productMapper, applyMapper);
//        }
//
//        @Bean
//        ICustomerInfoService customerInfoService() {
//            return Mockito.mock(ICustomerInfoService.class);
//        }
//
//        @Bean
//        ICreditIntakeService intakeService() {
//            return Mockito.mock(ICreditIntakeService.class);
//        }
//
//        @Bean
//        IIdentityVerificationService identityService() {
//            return Mockito.mock(IIdentityVerificationService.class);
//        }
//
//        @Bean
//        IBizStatusLogService bizStatusLogService() {
//            return Mockito.mock(IBizStatusLogService.class);
//        }
//
//        @Bean
//        CreditRiskDecisionService riskDecisionService() {
//            return Mockito.mock(CreditRiskDecisionService.class);
//        }
//
//        @Bean
//        @SuppressWarnings("unchecked")
//        ObjectProvider<CreditRiskDecisionService> riskDecisionProvider(CreditRiskDecisionService riskService) {
//            ObjectProvider<CreditRiskDecisionService> provider = Mockito.mock(ObjectProvider.class);
//            when(provider.getObject()).thenReturn(riskService);
//            return provider;
//        }
//
//        @Bean
//        VersionedCreditGrantServiceImpl versionedCreditGrantService(
//            CreditApplyMapper applyMapper, CreditApplyVersionMapper versionMapper,
//            CreditApprovedOfferMapper offerMapper, CreditContractMapper contractMapper, CreditLineMapper lineMapper,
//            CreditProductMapper productMapper, CreditInstallmentCommandMapper commandMapper,
//            CreditCustomerConsentMapper consentMapper, CreditOutboxEventMapper outboxMapper,
//            ICustomerInfoService customerInfoService, ICreditIntakeService intakeService,
//            IIdentityVerificationService identityService, CreditIdentityProperties identityProperties,
//            RiskSuggestionValidator suggestionValidator, RepayPlanEngine repayPlanEngine,
//            RiskDecisionRequestFactory requestFactory,
//            ObjectProvider<CreditRiskDecisionService> riskDecisionProvider,
//            IBizStatusLogService bizStatusLogService, JsonMapper jsonMapper) {
//            return new VersionedCreditGrantServiceImpl(applyMapper, versionMapper, offerMapper, contractMapper,
//                lineMapper, productMapper, commandMapper, consentMapper, outboxMapper, customerInfoService,
//                intakeService, identityService, identityProperties, suggestionValidator, repayPlanEngine,
//                requestFactory, riskDecisionProvider, bizStatusLogService, jsonMapper);
//        }
//    }
//
//    private static void reset(IIdentityVerificationService service) {
//        Mockito.reset(service);
//    }
//}
