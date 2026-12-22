//package com.folypay.mall.service.impl;
//
//import cn.hutool.crypto.digest.DigestUtil;
//import com.baomidou.mybatisplus.annotation.TableField;
//import com.baomidou.mybatisplus.annotation.TableId;
//import com.baomidou.mybatisplus.annotation.TableName;
//import com.baomidou.mybatisplus.core.MybatisConfiguration;
//import com.baomidou.mybatisplus.core.config.GlobalConfig;
//import com.baomidou.mybatisplus.core.injector.DefaultSqlInjector;
//import com.baomidou.mybatisplus.core.toolkit.GlobalConfigUtils;
//import com.baomidou.mybatisplus.extension.plugins.MybatisPlusInterceptor;
//import com.baomidou.mybatisplus.extension.plugins.inner.OptimisticLockerInnerInterceptor;
//import com.baomidou.mybatisplus.spring.MybatisSqlSessionFactoryBean;
//import com.folypay.common.core.exception.ServiceException;
//import com.folypay.credit.api.RemoteCreditService;
//import com.folypay.credit.api.domain.RemoteCreditActionVo;
//import com.folypay.credit.api.domain.RemoteIdentityVerificationBo;
//import com.folypay.credit.api.domain.RemoteIdentityVerificationVo;
//import com.folypay.credit.api.domain.apply.ApplyHeader;
//import com.folypay.credit.api.domain.apply.ApplyInfo;
//import com.folypay.credit.api.domain.apply.BankInfo;
//import com.folypay.credit.api.domain.apply.ConsentInfo;
//import com.folypay.credit.api.domain.apply.ContactInfo;
//import com.folypay.credit.api.domain.apply.CustomerBasicInfo;
//import com.folypay.credit.api.domain.apply.DocumentInfo;
//import com.folypay.credit.api.domain.apply.RemoteApplyMessage;
//import com.folypay.credit.api.domain.apply.RemoteApplyResult;
//import com.folypay.credit.config.properties.CreditBehaviorProperties;
//import com.folypay.credit.config.properties.CreditIdentityProperties;
//import com.folypay.credit.core.RepayPlanEngine;
//import com.folypay.credit.core.RiskResult;
//import com.folypay.credit.core.RiskService;
//import com.folypay.credit.core.RiskSuggestionValidator;
//import com.folypay.credit.core.identity.IdentityEvidenceStorage;
//import com.folypay.credit.core.identity.IdentityProviderResult;
//import com.folypay.credit.core.identity.IdentityVerificationProvider;
//import com.folypay.credit.domain.CreditApply;
//import com.folypay.credit.domain.CreditApplyPayload;
//import com.folypay.credit.domain.CreditContract;
//import com.folypay.credit.domain.CreditCustomer;
//import com.folypay.credit.domain.CreditCustomerAddress;
//import com.folypay.credit.domain.CreditCustomerBank;
//import com.folypay.credit.domain.CreditCustomerBuro;
//import com.folypay.credit.domain.CreditCustomerConsent;
//import com.folypay.credit.domain.CreditCustomerDevice;
//import com.folypay.credit.domain.CreditCustomerDocument;
//import com.folypay.credit.domain.CreditCustomerEmployment;
//import com.folypay.credit.domain.CreditIdentityVerification;
//import com.folypay.credit.domain.CreditIdentityVerificationResult;
//import com.folypay.credit.domain.CreditInstallmentCommand;
//import com.folypay.credit.domain.CreditInstallmentIntake;
//import com.folypay.credit.domain.CreditInstallmentSupplement;
//import com.folypay.credit.domain.CreditLine;
//import com.folypay.credit.domain.CreditOutboxEvent;
//import com.folypay.credit.domain.CreditProduct;
//import com.folypay.credit.domain.LoanApply;
//import com.folypay.credit.domain.LoanContract;
//import com.folypay.credit.domain.RepaySchedule;
//import com.folypay.credit.dubbo.RemoteCreditServiceImpl;
//import com.folypay.credit.liteflow.CreditFlowChainExecutor;
//import com.folypay.credit.mapper.CreditApplyMapper;
//import com.folypay.credit.mapper.CreditApplyPayloadMapper;
//import com.folypay.credit.mapper.CreditContractMapper;
//import com.folypay.credit.mapper.CreditCustomerAddressMapper;
//import com.folypay.credit.mapper.CreditCustomerBankMapper;
//import com.folypay.credit.mapper.CreditCustomerBuroMapper;
//import com.folypay.credit.mapper.CreditCustomerConsentMapper;
//import com.folypay.credit.mapper.CreditCustomerDeviceMapper;
//import com.folypay.credit.mapper.CreditCustomerDocumentMapper;
//import com.folypay.credit.mapper.CreditCustomerEmploymentMapper;
//import com.folypay.credit.mapper.CreditCustomerMapper;
//import com.folypay.credit.mapper.CreditIdentityVerificationMapper;
//import com.folypay.credit.mapper.CreditIdentityVerificationResultMapper;
//import com.folypay.credit.mapper.CreditInstallmentCommandMapper;
//import com.folypay.credit.mapper.CreditInstallmentIntakeMapper;
//import com.folypay.credit.mapper.CreditInstallmentSupplementMapper;
//import com.folypay.credit.mapper.CreditLineMapper;
//import com.folypay.credit.mapper.CreditOutboxEventMapper;
//import com.folypay.credit.mapper.CreditProductMapper;
//import com.folypay.credit.mapper.LoanApplyMapper;
//import com.folypay.credit.mapper.LoanContractMapper;
//import com.folypay.credit.mapper.RepayScheduleMapper;
//import com.folypay.credit.notify.MallNotifyService;
//import com.folypay.credit.service.IApproveLogService;
//import com.folypay.credit.service.IBizStatusLogService;
//import com.folypay.credit.service.ICreditIntakeExtraService;
//import com.folypay.credit.service.ICreditIntakeService;
//import com.folypay.credit.service.ICreditLineService;
//import com.folypay.credit.service.ICreditOutboxEventService;
//import com.folypay.credit.service.ICreditRiskActionService;
//import com.folypay.credit.service.ICustomerInfoService;
//import com.folypay.credit.service.ILoanApplyService;
//import com.folypay.credit.service.ILoanContractService;
//import com.folypay.credit.service.impl.CreditApplyServiceImpl;
//import com.folypay.credit.service.impl.CreditConsentServiceImpl;
//import com.folypay.credit.service.impl.CreditIntakeServiceImpl;
//import com.folypay.credit.service.impl.CreditRiskDecisionService;
//import com.folypay.credit.service.impl.IdentityVerificationServiceImpl;
//import com.folypay.credit.service.impl.InstallmentJourneyServiceImpl;
//import com.folypay.mall.api.domain.RemoteInstallmentCreditResultBo;
//import com.folypay.mall.config.properties.MallInstallmentProperties;
//import com.folypay.mall.core.MallTime;
//import com.folypay.mall.credit.MallCreditService;
//import com.folypay.mall.domain.MallGoods;
//import com.folypay.mall.domain.MallInstallmentDraft;
//import com.folypay.mall.domain.MallInstallmentSubmission;
//import com.folypay.mall.domain.MallOrder;
//import com.folypay.mall.domain.MallOrderItem;
//import com.folypay.mall.domain.bo.AppIdentityVerificationStartBo;
//import com.folypay.mall.domain.bo.AppInstallmentContractReviseBo;
//import com.folypay.mall.domain.bo.AppInstallmentContractSignBo;
//import com.folypay.mall.domain.bo.AppInstallmentDraftSaveBo;
//import com.folypay.mall.domain.bo.AppInstallmentPlanConfirmBo;
//import com.folypay.mall.domain.bo.AppInstallmentSubmitBo;
//import com.folypay.mall.domain.vo.AppInstallmentSubmissionVo;
//import com.folypay.mall.domain.vo.AppRepayPlanVo;
//import com.folypay.mall.dubbo.RemoteMallServiceImpl;
//import com.folypay.mall.enums.OrderStatusEnum;
//import com.folypay.mall.enums.PayTypeEnum;
//import com.folypay.mall.mapper.MallGoodsMapper;
//import com.folypay.mall.mapper.MallInstallmentDraftMapper;
//import com.folypay.mall.mapper.MallInstallmentSubmissionMapper;
//import com.folypay.mall.mapper.MallOrderItemMapper;
//import com.folypay.mall.mapper.MallOrderMapper;
//import com.folypay.mall.service.IMallOrderService;
//import com.folypay.resource.api.domain.RemoteInstallmentFile;
//import com.folypay.resource.service.AppInstallmentFileService;
//import org.apache.ibatis.session.SqlSessionFactory;
//import org.junit.jupiter.api.AfterEach;
//import org.junit.jupiter.api.BeforeEach;
//import org.junit.jupiter.api.Test;
//import org.mockito.Mockito;
//import org.mybatis.spring.annotation.MapperScan;
//import org.springframework.context.annotation.AnnotationConfigApplicationContext;
//import org.springframework.context.annotation.Bean;
//import org.springframework.context.annotation.Configuration;
//import org.springframework.jdbc.core.JdbcTemplate;
//import org.springframework.jdbc.datasource.DataSourceTransactionManager;
//import org.springframework.jdbc.datasource.DriverManagerDataSource;
//import org.springframework.mock.web.MockMultipartFile;
//import org.springframework.test.util.ReflectionTestUtils;
//import org.springframework.transaction.PlatformTransactionManager;
//import tools.jackson.databind.json.JsonMapper;
//
//import javax.sql.DataSource;
//import java.lang.reflect.Field;
//import java.lang.reflect.InvocationTargetException;
//import java.lang.reflect.Modifier;
//import java.lang.reflect.Proxy;
//import java.math.BigDecimal;
//import java.time.Duration;
//import java.time.LocalDate;
//import java.time.LocalDateTime;
//import java.util.ArrayList;
//import java.util.List;
//import java.util.concurrent.atomic.AtomicBoolean;
//import java.util.concurrent.atomic.AtomicInteger;
//
//import static org.junit.jupiter.api.Assertions.assertEquals;
//import static org.junit.jupiter.api.Assertions.assertFalse;
//import static org.junit.jupiter.api.Assertions.assertNotNull;
//import static org.junit.jupiter.api.Assertions.assertNull;
//import static org.junit.jupiter.api.Assertions.assertThrows;
//import static org.junit.jupiter.api.Assertions.assertTrue;
//import static org.mockito.ArgumentMatchers.any;
//import static org.mockito.Mockito.never;
//import static org.mockito.Mockito.times;
//import static org.mockito.Mockito.verify;
//
///** H5后端跨模块故障注入：真实mall/credit/resource服务与H2，外部副作用均为显式Stub。 */
//class InstallmentH5OfflineFaultIntegrationTest {
//
//    private static final String JDBC_URL = "jdbc:h2:mem:h5_cross_module;MODE=MySQL;"
//        + "DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1;LOCK_TIMEOUT=10000";
//    private static final long CUSTOMER_ID = 100L;
//    private static final String IMAGE_HASH = DigestUtil.sha256Hex("offline-image");
//
//    private AnnotationConfigApplicationContext context;
//    private CreditApplyMapper applyMapper;
//    private CreditCustomerMapper customerMapper;
//    private CreditCustomerConsentMapper consentMapper;
//    private CreditContractMapper contractMapper;
//    private CreditLineMapper lineMapper;
//    private CreditProductMapper productMapper;
//    private CreditInstallmentIntakeMapper intakeMapper;
//    private CreditOutboxEventMapper outboxMapper;
//    private CreditIdentityVerificationMapper verificationMapper;
//    private CreditIdentityVerificationResultMapper verificationResultMapper;
//    private CreditInstallmentCommandMapper commandMapper;
//    private MallOrderMapper orderMapper;
//    private MallInstallmentSubmissionMapper submissionMapper;
//    private MallInstallmentDraftMapper draftMapper;
//    private LoanApplyMapper loanApplyMapper;
//    private LoanContractMapper loanContractMapper;
//    private RepayScheduleMapper scheduleMapper;
//    private MallInstallmentProperties mallProperties;
//    private CreditIdentityProperties identityProperties;
//    private StubIdentityProvider provider;
//    private RecoverableIdentityService identityService;
//    private InstallmentJourneyServiceImpl creditJourneyService;
//    private CreditApplyServiceImpl creditApplyService;
//    private RemoteCreditServiceImpl remoteCreditService;
//    private MallCreditService mallCreditService;
//    private TestSubmissionService submissionService;
//    private TestDraftService draftService;
//    private TestJourneyService mallJourneyService;
//    private TestFileService fileService;
//    private ICustomerInfoService customerInfoService;
//    private MallNotifyService mallNotifyService;
//    private RiskService riskService;
//    private final AtomicBoolean timeoutAfterSubmit = new AtomicBoolean();
//    private final AtomicBoolean processingAfterSubmit = new AtomicBoolean();
//    private final AtomicInteger remoteSubmitCalls = new AtomicInteger();
//
//    @BeforeEach
//    void setUp() {
//        DataSource dataSource = new DriverManagerDataSource(JDBC_URL, "sa", "");
//        createSchema(dataSource);
//        context = new AnnotationConfigApplicationContext(MybatisConfig.class);
//        applyMapper = context.getBean(CreditApplyMapper.class);
//        customerMapper = context.getBean(CreditCustomerMapper.class);
//        consentMapper = context.getBean(CreditCustomerConsentMapper.class);
//        contractMapper = context.getBean(CreditContractMapper.class);
//        lineMapper = context.getBean(CreditLineMapper.class);
//        productMapper = context.getBean(CreditProductMapper.class);
//        intakeMapper = context.getBean(CreditInstallmentIntakeMapper.class);
//        outboxMapper = context.getBean(CreditOutboxEventMapper.class);
//        verificationMapper = context.getBean(CreditIdentityVerificationMapper.class);
//        verificationResultMapper = context.getBean(CreditIdentityVerificationResultMapper.class);
//        commandMapper = context.getBean(CreditInstallmentCommandMapper.class);
//        orderMapper = context.getBean(MallOrderMapper.class);
//        submissionMapper = context.getBean(MallInstallmentSubmissionMapper.class);
//        draftMapper = context.getBean(MallInstallmentDraftMapper.class);
//        loanApplyMapper = context.getBean(LoanApplyMapper.class);
//        loanContractMapper = context.getBean(LoanContractMapper.class);
//        scheduleMapper = context.getBean(RepayScheduleMapper.class);
//        JsonMapper jsonMapper = new JsonMapper();
//        PlatformTransactionManager transactionManager = context.getBean(PlatformTransactionManager.class);
//        customerInfoService = Mockito.mock(ICustomerInfoService.class);
//        ICreditIntakeExtraService extraService = Mockito.mock(ICreditIntakeExtraService.class);
//        ICreditOutboxEventService outboxService = Mockito.mock(ICreditOutboxEventService.class);
//        IBizStatusLogService statusLogService = Mockito.mock(IBizStatusLogService.class);
//        CreditIntakeServiceImpl intakeService = new CreditIntakeServiceImpl(customerInfoService, applyMapper,
//            customerMapper, context.getBean(CreditApplyPayloadMapper.class), intakeMapper,
//            context.getBean(CreditCustomerEmploymentMapper.class), context.getBean(CreditCustomerAddressMapper.class),
//            context.getBean(CreditCustomerBankMapper.class), context.getBean(CreditCustomerDocumentMapper.class),
//            context.getBean(CreditCustomerDeviceMapper.class), context.getBean(CreditCustomerBuroMapper.class),
//            jsonMapper, extraService, outboxService, Mockito.mock(CreditRiskDecisionService.class),
//            Mockito.mock(CreditFlowChainExecutor.class), statusLogService);
//
//        identityProperties = new CreditIdentityProperties();
//        identityProperties.setProvider("stub");
//        identityProperties.setRequiredVerificationTypes(List.of("OCR"));
//        identityProperties.setFaceThreshold(new BigDecimal("0.80"));
//        identityProperties.setLivenessThreshold(new BigDecimal("0.80"));
//        identityProperties.setThresholdVersion("offline-threshold-v1");
//        identityProperties.setEvidenceRetention(Duration.ofDays(30));
//        identityProperties.setEvidenceUrlTtl(Duration.ofMinutes(5));
//        provider = new StubIdentityProvider();
//        IdentityEvidenceStorage evidenceStorage = (ref, ttl) -> "https://oss.example/" + ref.substring(6)
//            + "?expires=" + ttl.toSeconds();
//        identityService = new RecoverableIdentityService(applyMapper, customerMapper, consentMapper, verificationMapper,
//            verificationResultMapper, identityProperties, List.of(provider), evidenceStorage, jsonMapper,
//            transactionManager);
//        riskService = Mockito.mock(RiskService.class);
//        creditJourneyService = new InstallmentJourneyServiceImpl(applyMapper, contractMapper, verificationMapper,
//            commandMapper, productMapper, consentMapper, loanApplyMapper, loanContractMapper, scheduleMapper,
//            identityService, new CreditConsentServiceImpl(consentMapper, new CreditBehaviorProperties()),
//            identityProperties, new RepayPlanEngine(), evidenceStorage,
//            context.getBean(CreditInstallmentSupplementMapper.class), jsonMapper, riskService, transactionManager);
//        mallNotifyService = Mockito.mock(MallNotifyService.class);
//        creditApplyService = new CreditApplyServiceImpl(applyMapper, contractMapper, lineMapper, productMapper,
//            Mockito.mock(IApproveLogService.class), new RiskSuggestionValidator(), mallNotifyService,
//            Mockito.mock(ILoanContractService.class), Mockito.mock(CreditFlowChainExecutor.class), statusLogService);
//        remoteCreditService = new RemoteCreditServiceImpl(Mockito.mock(ICreditLineService.class),
//            Mockito.mock(ILoanContractService.class), creditApplyService, intakeService,
//            Mockito.mock(ICreditRiskActionService.class), Mockito.mock(ILoanApplyService.class), identityService,
//            creditJourneyService);
//        RemoteCreditService faultProxy = faultProxy(remoteCreditService);
//        mallProperties = new MallInstallmentProperties();
//        mallProperties.setProductId(1L);
//        mallProperties.getJourney().setEnabled(true);
//        mallCreditService = new MallCreditService(mallProperties);
//        ReflectionTestUtils.setField(mallCreditService, "remoteCreditService", faultProxy);
//        AppInstallmentOrderAccess orderAccess = new AppInstallmentOrderAccess(orderMapper);
//        submissionService = new TestSubmissionService(orderAccess, submissionMapper,
//            context.getBean(MallOrderItemMapper.class), context.getBean(MallGoodsMapper.class), mallCreditService,
//            mallProperties, new InstallmentProfileValidator(), jsonMapper);
//        draftService = new TestDraftService(orderAccess, draftMapper, submissionMapper, mallCreditService,
//            mallProperties, jsonMapper);
//        mallJourneyService = new TestJourneyService(orderAccess, submissionMapper, draftMapper, orderMapper,
//            mallCreditService, mallProperties);
//        fileService = new TestFileService();
//        ReflectionTestUtils.setField(fileService, "remoteCreditService", faultProxy);
//        ReflectionTestUtils.setField(fileService, "encryptionKey", "0123456789abcdef");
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
//    void intakeTimeoutAndProcessingRecoverWhenNewJourneyDisabledWithoutSecondFacts() {
//        seedOrderAndApply("MO1", 1L);
//        seedOrderAndApply("MO2", 2L);
//        seedOrderAndApply("MO3", 3L);
//        AppInstallmentDraftSaveBo draft = new AppInstallmentDraftSaveBo();
//        draft.setVersion(0);
//        draft.setContent("{\"step\":1}");
//        draftService.save("MO3", "PERSONAL", draft);
//
//        RemoteInstallmentFile file1 = upload("MO1");
//        AppInstallmentSubmitBo first = submitBo("REQ-TIMEOUT-1", file1);
//        timeoutAfterSubmit.set(true);
//        AppInstallmentSubmissionVo unknown = submissionService.submit("MO1", first);
//        assertEquals("UNKNOWN", unknown.getStatus());
//        assertEquals(1, intakeMapper.selectCount(null));
//        RemoteInstallmentFile file2 = upload("MO2");
//        AppInstallmentSubmitBo second = submitBo("REQ-PROCESSING-2", file2);
//        processingAfterSubmit.set(true);
//        assertEquals("PROCESSING", submissionService.submit("MO2", second).getStatus());
//        assertEquals(2, intakeMapper.selectCount(null));
//        long applyCount = applyMapper.selectCount(null);
//        long customerCount = customerMapper.selectCount(null);
//        assertEquals(0, outboxMapper.selectCount(null));
//
//        mallProperties.getJourney().setEnabled(false);
//        assertEquals("ACCEPTED", submissionService.submit("MO1", first).getStatus());
//        assertEquals("ACCEPTED", submissionService.submit("MO2", second).getStatus());
//        assertEquals(2, intakeMapper.selectCount(null));
//        assertEquals(applyCount, applyMapper.selectCount(null));
//        assertEquals(customerCount, customerMapper.selectCount(null));
//        assertEquals(0, outboxMapper.selectCount(null));
//        assertEquals(2, remoteSubmitCalls.get());
//        verify(customerInfoService, never()).reuseOrCreate(any());
//
//        AppInstallmentSubmitBo rejectedNew = submitBo("REQ-NEW-3", upload("MO3"));
//        assertThrows(ServiceException.class, () -> submissionService.submit("MO3", rejectedNew));
//        assertEquals(2, intakeMapper.selectCount(null));
//        AppInstallmentDraftSaveBo existingDraft = new AppInstallmentDraftSaveBo();
//        existingDraft.setVersion(1);
//        existingDraft.setContent("{\"step\":2}");
//        assertEquals(2, draftService.save("MO3", "PERSONAL", existingDraft).getVersion());
//        assertEquals(applyCount, applyMapper.selectCount(null));
//        assertEquals(customerCount, customerMapper.selectCount(null));
//        assertEquals(0, outboxMapper.selectCount(null));
//    }
//
//    @Test
//    void identityLocalFailureRecoversThroughMallBeforeEvidenceCompleteKycPass() {
//        seedOrderAndApply("MO1", 1L);
//        RemoteInstallmentFile file = upload("MO1");
//        provider.result = providerResult("PASS", true);
//        identityService.failKycAtCall(2);
//        AppIdentityVerificationStartBo start = new AppIdentityVerificationStartBo();
//        start.setVerificationRequestId("VERIFY-RECOVER-1");
//        start.setVerificationType("OCR");
//        start.setEvidenceResourceRef(file.getEvidenceResourceRef());
//        start.setEvidenceSha256(file.getEvidenceSha256());
//        start.setDocumentHash(file.getDocumentHash());
//        assertThrows(ServiceException.class, () -> mallJourneyService.startIdentity("MO1", start));
//        assertEquals(1, provider.starts.get());
//        CreditIdentityVerification pending = verificationMapper.lambda()
//            .eq(CreditIdentityVerification::getVerificationRequestId, "VERIFY-RECOVER-1").one();
//        assertEquals("PROCESSING", pending.getStatus());
//        assertEquals(0, verificationResultMapper.selectCount(null));
//        assertEquals("PROCESSING", mallJourneyService.getIdentity("MO1", "VERIFY-RECOVER-1").getStatus());
//
//        assertEquals("PENDING_REVIEW", mallJourneyService.recoverIdentity("MO1", "VERIFY-RECOVER-1").getStatus());
//        assertEquals(1, provider.starts.get());
//        assertEquals(1, provider.queries.get());
//        assertFalse("PASS".equals(identityService.currentKycStatus(1L)));
//        RemoteIdentityVerificationVo recovered = identityService.query("MO1", "CA1", CUSTOMER_ID, "VERIFY-RECOVER-1");
//        assertNotNull(recovered.getProviderRequestId());
//        assertNotNull(recovered.getProviderVersion());
//        assertFalse(recovered.getOcrFields().isEmpty());
//        CreditIdentityVerification evidence = verificationMapper.lambda()
//            .eq(CreditIdentityVerification::getVerificationRequestId, "VERIFY-RECOVER-1").one();
//        assertNotNull(evidence.getRawResponseRef());
//        assertNotNull(evidence.getRawResponseSha256());
//        RemoteIdentityVerificationVo reviewed = identityService.reviewOcr("MO1", "CA1", CUSTOMER_ID,
//            "VERIFY-RECOVER-1", true, "offline-reviewer", "fields-match");
//        assertEquals("PASS", reviewed.getStatus());
//        assertEquals("PASS", reviewed.getKycStatus());
//        assertNotNull(customerMapper.lambda().eq(CreditCustomer::getApplyId, 1L).one().getKycCompletedTime());
//        assertEquals(1, provider.starts.get());
//        assertEquals(1, provider.queries.get());
//    }
//
//    @Test
//    void riskSupplementLateResultsAndNotificationsHaveSingleForwardSideEffect() {
//        seedOrderAndApply("MO1", 1L);
//        seedProduct(true);
//        CreditApply apply = applyMapper.selectById(1L);
//        apply.setApplyAmount(new BigDecimal("8000"));
//        apply.setApplyTerm(12);
//        apply.setCurrency("MXN");
//        apply.setProductId(1L);
//        applyMapper.updateById(apply);
//        creditApplyService.applyRiskResult(1L, risk(100L, "SUPPLEMENT", false, "EVENT-SUPPLEMENT"));
//        assertEquals("SUPPLEMENT", applyMapper.selectById(1L).getRiskResult());
//        assertThrows(ServiceException.class,
//            () -> creditApplyService.applyRiskResult(1L, risk(99L, "PASS", true, "EVENT-OLD-DECISION")));
//        assertEquals("SUPPLEMENT", applyMapper.selectById(1L).getRiskResult());
//        assertEquals(0, contractMapper.selectCount(null));
//
//        creditApplyService.applyRiskResult(1L, risk(100L, "PASS", true, "EVENT-PASS"));
//        creditApplyService.applyRiskResult(1L, risk(100L, "PASS", true, "EVENT-PASS-DUPLICATE"));
//        creditApplyService.applyRiskResult(1L, risk(100L, "SUPPLEMENT", false, "EVENT-LATE-SUPPLEMENT"));
//        assertEquals(1, contractMapper.selectCount(null));
//        assertEquals(1, lineMapper.selectCount(null));
//        assertEquals("EFFECTIVE", applyMapper.selectById(1L).getBizStatus());
//        verify(mallNotifyService, times(1)).notifyCreditResult(any(), any(), any(), any());
//
//        RemoteMallServiceImpl mallReceiver = new RemoteMallServiceImpl(orderMapper, Mockito.mock(IMallOrderService.class));
//        RemoteInstallmentCreditResultBo approved = new RemoteInstallmentCreditResultBo();
//        approved.setOrderNo("MO1");
//        approved.setApplyNo("CA1");
//        approved.setCreditContractNo(contractMapper.lambda().eq(CreditContract::getApplyId, 1L).one().getContractNo());
//        approved.setResult("APPROVED");
//        mallReceiver.notifyCreditResult(approved);
//        mallReceiver.notifyCreditResult(approved);
//        RemoteInstallmentCreditResultBo lateReject = new RemoteInstallmentCreditResultBo();
//        lateReject.setOrderNo("MO1");
//        lateReject.setApplyNo("CA1");
//        lateReject.setResult("REJECTED");
//        mallReceiver.notifyCreditResult(lateReject);
//        MallOrder order = orderMapper.lambda().eq(MallOrder::getOrderNo, "MO1").one();
//        assertEquals(OrderStatusEnum.CREDIT_APPROVED.getCode(), order.getStatus());
//        assertEquals(approved.getCreditContractNo(), order.getCreditContractNo());
//        assertEquals(1, contractMapper.selectCount(null));
//        assertEquals(1, lineMapper.selectCount(null));
//    }
//
//    @Test
//    void supplementDeadlineFlowsFromRiskThroughCreditToMallWithoutOldDecisionLeak() {
//        seedOrderAndApply("MO1", 1L);
//        CreditApply apply = applyMapper.selectById(1L);
//        apply.setRiskDecisionId(100L);
//        apply.setRiskResult("SUPPLEMENT");
//        apply.setRiskFinalFlag("N");
//        apply.setRiskProcessStatus("SUCCESS");
//        applyMapper.updateById(apply);
//        LocalDateTime dueTime = MallTime.now().plusHours(3);
//        RiskResult decision = risk(100L, "SUPPLEMENT", false, "SUPPLEMENT-ACTION-1");
//        decision.setSupplementItems(List.of("INCOME"));
//        decision.setSupplementDeadline(MallTime.now().plusDays(1));
//        decision.setDueTime(dueTime);
//        decision.setReviewStatus("WAITING_SUPPLEMENT");
//        Mockito.when(riskService.getDecision("CREDIT", "CA1")).thenReturn(decision);
//
//        var journey = mallJourneyService.getJourney("MO1");
//        assertEquals(1, journey.getRequiredSupplements().size());
//        assertEquals("INCOME", journey.getRequiredSupplements().getFirst().getItemCode());
//        assertEquals(dueTime, journey.getRequiredSupplements().getFirst().getDueTime());
//        assertEquals("WAITING_SUPPLEMENT", journey.getRequiredSupplements().getFirst().getStatus());
//        assertFalse(journey.getRequiredSupplements().getFirst().getExpired());
//        decision.setDecisionId(99L);
//        assertTrue(mallJourneyService.getJourney("MO1").getRequiredSupplements().isEmpty());
//        decision.setDecisionId(100L);
//        decision.setDueTime(MallTime.now().minusMinutes(1));
//        assertTrue(mallJourneyService.getJourney("MO1").getRequiredSupplements().getFirst().getExpired());
//        assertEquals(100L, applyMapper.selectById(1L).getRiskDecisionId());
//        assertEquals("SUPPLEMENT", applyMapper.selectById(1L).getRiskResult());
//    }
//
//    @Test
//    void duplicateSignRevisionRequiresNewPlanAndDisabledJourneyKeepsReadOnlyFacts() {
//        seedOrderAndApply("MO1", 1L);
//        seedProduct(false);
//        passOycKyc();
//        CreditApply apply = applyMapper.selectById(1L);
//        apply.setRiskFinalFlag("Y");
//        apply.setRiskResult("PASS");
//        apply.setApproveAmount(new BigDecimal("8000"));
//        apply.setApproveTerm(12);
//        apply.setApproveRate(new BigDecimal("0.12"));
//        applyMapper.updateById(apply);
//        CreditContract contract = new CreditContract();
//        contract.setContractId(99L);
//        contract.setContractNo("CC99");
//        contract.setApplyId(1L);
//        contract.setCustomerId(CUSTOMER_ID);
//        contract.setFileUrl("oss://credit/contract/100/MO1/content.enc");
//        contract.setProcessStatus("SIGNED");
//        contractMapper.insert(contract);
//        confirmPlan("PLAN-1");
//        sign("SIGN-1", 1);
//        sign("SIGN-1", 1);
//        assertEquals(2, commandMapper.selectCount(null));
//        CreditInstallmentCommand originalSign = commandMapper.lambda()
//            .eq(CreditInstallmentCommand::getRequestId, "SIGN-1").one();
//
//        AppInstallmentContractReviseBo revise = new AppInstallmentContractReviseBo();
//        revise.setRevisionRequestId("REVISE-1");
//        revise.setContractId(99L);
//        revise.setContractVersion(1);
//        revise.setReason("offline-controlled-revision");
//        assertEquals(2, mallJourneyService.reviseContract("MO1", revise).getContractVersion());
//        assertEquals(2, mallJourneyService.reviseContract("MO1", revise).getContractVersion());
//        assertThrows(ServiceException.class, () -> sign("SIGN-2", 2));
//        confirmPlan("PLAN-2");
//        sign("SIGN-2", 2);
//        sign("SIGN-2", 2);
//        assertEquals(5, commandMapper.selectCount(null));
//        CreditInstallmentCommand originalAfter = commandMapper.lambda()
//            .eq(CreditInstallmentCommand::getRequestId, "SIGN-1").one();
//        assertEquals(originalSign.getRequestHash(), originalAfter.getRequestHash());
//        assertEquals(originalSign.getEvidenceSha256(), originalAfter.getEvidenceSha256());
//        assertEquals("oss://credit/contract/100/MO1/content.enc", contractMapper.selectById(99L).getFileUrl());
//
//        seedRepaymentFacts();
//        MallOrder order = orderMapper.lambda().eq(MallOrder::getOrderNo, "MO1").one();
//        order.setStatus(OrderStatusEnum.REPAYING.getCode());
//        order.setBillNo("BILL-1");
//        orderMapper.updateById(order);
//        mallProperties.getJourney().setEnabled(false);
//        assertNotNull(mallJourneyService.getJourney("MO1").getContractId());
//        assertEquals("https", mallJourneyService.getContractContent("MO1", 99L, 2, true)
//            .getDownloadUrl().substring(0, 5));
//        AppRepayPlanVo repayment = mallJourneyService.getRepaymentPlan("MO1");
//        assertEquals("BILL-1", repayment.getBillNo());
//        assertEquals(1, repayment.getSchedules().size());
//        assertEquals(0, new BigDecimal("612.96").compareTo(repayment.getSchedules().getFirst().getRemainAmount()));
//        assertEquals(5, commandMapper.selectCount(null));
//    }
//
//    private void passOycKyc() {
//        RemoteInstallmentFile file = upload("MO1");
//        provider.result = providerResult("PASS", true);
//        RemoteIdentityVerificationBo request = new RemoteIdentityVerificationBo();
//        request.setVerificationRequestId("KYC-CONTRACT-1");
//        request.setMallOrderNo("MO1");
//        request.setCreditApplyNo("CA1");
//        request.setCustomerId(CUSTOMER_ID);
//        request.setVerificationType("OCR");
//        request.setEvidenceResourceRef(file.getEvidenceResourceRef());
//        request.setEvidenceSha256(file.getEvidenceSha256());
//        request.setDocumentHash(file.getDocumentHash());
//        remoteCreditService.startIdentityVerification(request);
//        identityService.reviewOcr("MO1", "CA1", CUSTOMER_ID, "KYC-CONTRACT-1", true,
//            "offline-reviewer", "match");
//        assertEquals("PASS", identityService.currentKycStatus(1L));
//    }
//
//    private void confirmPlan(String requestId) {
//        AppInstallmentPlanConfirmBo plan = new AppInstallmentPlanConfirmBo();
//        plan.setConfirmationRequestId(requestId);
//        plan.setPlanId("PLAN-CA1");
//        plan.setPlanVersion(1);
//        RemoteCreditActionVo result = mallCreditService.confirmInstallmentPlan(new com.folypay.credit.api.domain.RemoteInstallmentPlanConfirmBo() {{
//            setConfirmationRequestId(plan.getConfirmationRequestId());
//            setMallOrderNo("MO1");
//            setCreditApplyNo("CA1");
//            setCustomerId(CUSTOMER_ID);
//            setPlanId(plan.getPlanId());
//            setPlanVersion(plan.getPlanVersion());
//        }});
//        assertNotNull(result.getReceiptNo());
//    }
//
//    private void sign(String requestId, int version) {
//        AppInstallmentContractSignBo sign = new AppInstallmentContractSignBo();
//        sign.setSignRequestId(requestId);
//        sign.setContractId(99L);
//        sign.setContractVersion(version);
//        sign.setEvidenceResourceRef("oss://credit/contract/100/MO1/sign-v" + version + ".enc");
//        sign.setEvidenceSha256(IMAGE_HASH);
//        mallJourneyService.signContract("MO1", sign);
//    }
//
//    private RemoteInstallmentFile upload(String orderNo) {
//        byte[] png = new byte[] {(byte) 0x89, 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a, 1, 2, 3};
//        return fileService.upload(new MockMultipartFile("file", "ine.png", "image/png", png), orderNo,
//            CUSTOMER_ID, "DOCUMENT_FRONT", null);
//    }
//
//    private AppInstallmentSubmitBo submitBo(String requestId, RemoteInstallmentFile file) {
//        AppInstallmentSubmitBo bo = new AppInstallmentSubmitBo();
//        bo.setRequestId(requestId);
//        RemoteApplyMessage message = new RemoteApplyMessage();
//        message.setHeader(new ApplyHeader());
//        message.setApplyInfo(new ApplyInfo());
//        CustomerBasicInfo customer = new CustomerBasicInfo();
//        customer.setCustomerName("Juan Perez");
//        customer.setDocumentType("INE");
//        customer.setDocumentNumber("INE1234567890");
//        customer.setMobile("+525512345678");
//        customer.setCurp("GODE561231HDFRRR09");
//        customer.setRfc("GODE561231AB1");
//        customer.setIne("INE1234567890");
//        message.setCustomerInfo(customer);
//        BankInfo bank = new BankInfo();
//        bank.setClabe(validClabe());
//        message.setBanks(List.of(bank));
//        ContactInfo contact = new ContactInfo();
//        contact.setContactRole("PERSONAL_REFERENCE");
//        contact.setFirstName("Maria");
//        contact.setMobile("+525598765432");
//        contact.setInformed(true);
//        message.setContacts(List.of(contact));
//        DocumentInfo front = new DocumentInfo();
//        front.setDocType("INE_FRONT");
//        front.setFileUrl(file.getEvidenceResourceRef());
//        DocumentInfo back = new DocumentInfo();
//        back.setDocType("INE_BACK");
//        back.setFileUrl(file.getEvidenceResourceRef());
//        message.setDocuments(List.of(front, back));
//        ConsentInfo consent = new ConsentInfo();
//        consent.setConsentType("IDENTITY_VERIFICATION");
//        consent.setNoticeVersion("v1");
//        consent.setConsentMethod("EXPRESS_WRITTEN");
//        consent.setEvidence("oss://credit/identity/100/consent.enc");
//        consent.setConsentTime(MallTime.now());
//        message.setConsents(List.of(consent));
//        bo.setApplication(message);
//        return bo;
//    }
//
//    private String validClabe() {
//        String first17 = "01234567890123456";
//        int[] weights = {3, 7, 1};
//        int sum = 0;
//        for (int i = 0; i < 17; i++) {
//            sum += Character.digit(first17.charAt(i), 10) * weights[i % 3];
//        }
//        return first17 + ((10 - sum % 10) % 10);
//    }
//
//    private RiskResult risk(Long decisionId, String result, boolean finalFlag, String eventId) {
//        RiskResult risk = new RiskResult();
//        risk.setDecisionId(decisionId);
//        risk.setRequestId("CA1");
//        risk.setEventId(eventId);
//        risk.setProcessStatus("SUCCESS");
//        risk.setRiskResult(result);
//        risk.setFinalFlag(finalFlag);
//        risk.setReasons(List.of(eventId));
//        risk.setSuggestAmount(new BigDecimal("8000"));
//        risk.setRate(new BigDecimal("0.12"));
//        return risk;
//    }
//
//    private void seedOrderAndApply(String orderNo, Long id) {
//        CreditApply apply = new CreditApply();
//        apply.setApplyId(id);
//        apply.setApplyNo("CA" + id);
//        apply.setMallOrderNo(orderNo);
//        apply.setCustomerId(CUSTOMER_ID);
//        apply.setProductId(1L);
//        apply.setApplyAmount(new BigDecimal("8000"));
//        apply.setApplyTerm(12);
//        apply.setCurrency("MXN");
//        apply.setProcessStatus("PENDING");
//        apply.setBizStatus("APPLYING");
//        applyMapper.insert(apply);
//        CreditCustomer customer = new CreditCustomer();
//        customer.setId(id + 1000);
//        customer.setApplyId(id);
//        customer.setCustomerId(CUSTOMER_ID);
//        customer.setProcessStatus("PENDING");
//        customerMapper.insert(customer);
//        CreditCustomerConsent consent = new CreditCustomerConsent();
//        consent.setId(id + 5000);
//        consent.setApplyId(id);
//        consent.setCustomerId(CUSTOMER_ID);
//        consent.setConsentType("IDENTITY_VERIFICATION");
//        consent.setConsentMethod("EXPRESS");
//        consent.setEvidence("oss://credit/identity/100/consent.enc");
//        consentMapper.insert(consent);
//        MallOrder order = new MallOrder();
//        order.setOrderId(id);
//        order.setOrderNo(orderNo);
//        order.setUserId(CUSTOMER_ID);
//        order.setCreditApplyNo("CA" + id);
//        order.setPayType(PayTypeEnum.INSTALLMENT.getCode());
//        order.setStatus(OrderStatusEnum.PENDING_CREDIT.getCode());
//        order.setInstallmentAmount(new BigDecimal("8000"));
//        order.setDownPayment(new BigDecimal("2000"));
//        order.setTotalAmount(new BigDecimal("10000"));
//        order.setInstallmentTerm(12);
//        order.setCurrency("MXN");
//        orderMapper.insert(order);
//    }
//
//    private void seedProduct(boolean autoGrant) {
//        CreditProduct product = new CreditProduct();
//        product.setProductId(1L);
//        product.setCurrency("MXN");
//        product.setInterestRate(new BigDecimal("0.12"));
//        product.setFeeRate(new BigDecimal("0.01"));
//        product.setTaxRate(new BigDecimal("0.16"));
//        product.setRepayMethod("EQUAL_PRINCIPAL");
//        product.setMinAmount(new BigDecimal("1000"));
//        product.setMaxAmount(new BigDecimal("20000"));
//        product.setMinTerm(1);
//        product.setMaxTerm(24);
//        product.setBizStatus("ON_SHELF");
//        product.setRiskAutoGrant(autoGrant ? "Y" : "N");
//        productMapper.insert(product);
//    }
//
//    private void seedRepaymentFacts() {
//        LoanApply apply = new LoanApply();
//        apply.setLoanApplyId(11L);
//        apply.setPartnerReqNo("MO1");
//        apply.setCustomerId(CUSTOMER_ID);
//        apply.setProcessStatus("SUCCESS");
//        apply.setCurrency("MXN");
//        loanApplyMapper.insert(apply);
//        LoanContract contract = new LoanContract();
//        contract.setLoanContractId(21L);
//        contract.setLoanApplyId(11L);
//        contract.setCustomerId(CUSTOMER_ID);
//        contract.setBillNo("BILL-1");
//        contract.setCurrency("MXN");
//        contract.setBizStatus("REPAYING");
//        loanContractMapper.insert(contract);
//        RepaySchedule schedule = new RepaySchedule();
//        schedule.setScheduleId(31L);
//        schedule.setLoanContractId(21L);
//        schedule.setPeriod(1);
//        schedule.setPrincipal(new BigDecimal("600"));
//        schedule.setInterest(new BigDecimal("6"));
//        schedule.setFee(new BigDecimal("6"));
//        schedule.setTax(new BigDecimal("0.96"));
//        schedule.setPaidPrincipal(BigDecimal.ZERO);
//        schedule.setRemainAmount(new BigDecimal("612.96"));
//        schedule.setBizStatus("NOT_DUE");
//        scheduleMapper.insert(schedule);
//    }
//
//    private IdentityProviderResult providerResult(String status, boolean fields) {
//        IdentityProviderResult result = new IdentityProviderResult();
//        result.setStatus(status);
//        result.setScore(new BigDecimal("0.91"));
//        result.setProviderRequestId("STUB-PROVIDER-REQUEST");
//        result.setRawResponseRef("oss://credit/identity/100/provider-response.enc");
//        result.setRawResponseSha256(DigestUtil.sha256Hex("encrypted-provider-response"));
//        if (fields) {
//            com.folypay.credit.api.domain.RemoteIdentityOcrFieldVo field =
//                new com.folypay.credit.api.domain.RemoteIdentityOcrFieldVo();
//            field.setFieldName("documentNumber");
//            field.setFieldValue("INE1234567890");
//            field.setConfidence(new BigDecimal("0.91"));
//            result.setOcrFields(List.of(field));
//        }
//        return result;
//    }
//
//    private RemoteCreditService faultProxy(RemoteCreditService delegate) {
//        return (RemoteCreditService) Proxy.newProxyInstance(RemoteCreditService.class.getClassLoader(),
//            new Class<?>[] {RemoteCreditService.class}, (proxy, method, args) -> {
//                Object result;
//                try {
//                    result = method.invoke(delegate, args);
//                } catch (InvocationTargetException exception) {
//                    throw exception.getCause();
//                }
//                if ("submitInstallmentIntake".equals(method.getName())) {
//                    remoteSubmitCalls.incrementAndGet();
//                    if (timeoutAfterSubmit.compareAndSet(true, false)) {
//                        throw new RuntimeException("offline-timeout-after-credit-commit");
//                    }
//                    if (processingAfterSubmit.compareAndSet(true, false)) {
//                        RemoteApplyResult processing = (RemoteApplyResult) result;
//                        processing.setStatus("PROCESSING");
//                        return processing;
//                    }
//                }
//                return result;
//            });
//    }
//
//    private static void createSchema(DataSource dataSource) {
//        JdbcTemplate jdbc = new JdbcTemplate(dataSource);
//        jdbc.execute("DROP ALL OBJECTS");
//        List<Class<?>> entities = List.of(CreditApply.class, CreditCustomer.class, CreditCustomerConsent.class,
//            CreditApplyPayload.class, CreditCustomerEmployment.class, CreditCustomerAddress.class,
//            CreditCustomerBank.class, CreditCustomerDocument.class, CreditCustomerDevice.class, CreditCustomerBuro.class,
//            CreditContract.class, CreditProduct.class, CreditLine.class, CreditOutboxEvent.class,
//            CreditIdentityVerification.class, CreditIdentityVerificationResult.class, CreditInstallmentCommand.class,
//            CreditInstallmentIntake.class, CreditInstallmentSupplement.class, LoanApply.class, LoanContract.class, RepaySchedule.class,
//            MallOrder.class, MallOrderItem.class, MallGoods.class, MallInstallmentDraft.class,
//            MallInstallmentSubmission.class);
//        entities.forEach(type -> createTable(jdbc, type));
//        jdbc.execute("ALTER TABLE mall_order ADD CONSTRAINT uk_h5_order UNIQUE (order_no)");
//        jdbc.execute("ALTER TABLE credit_identity_verification ADD CONSTRAINT uk_h5_verify_request UNIQUE (verification_request_id)");
//        jdbc.execute("ALTER TABLE credit_identity_verification ADD CONSTRAINT uk_h5_verify_active UNIQUE (active_key)");
//        jdbc.execute("ALTER TABLE credit_installment_intake ADD CONSTRAINT uk_h5_intake_request UNIQUE (request_id)");
//        jdbc.execute("ALTER TABLE credit_installment_command ADD CONSTRAINT uk_h5_command_request UNIQUE (request_id)");
//        jdbc.execute("ALTER TABLE credit_installment_command ADD CONSTRAINT uk_h5_command_plan UNIQUE (apply_id, command_type, plan_id, plan_version, contract_version)");
//        jdbc.execute("ALTER TABLE credit_installment_command ADD CONSTRAINT uk_h5_command_contract UNIQUE (command_type, contract_id, contract_version)");
//        jdbc.execute("ALTER TABLE credit_installment_supplement ADD CONSTRAINT uk_h5_supplement_request UNIQUE (request_id)");
//        jdbc.execute("ALTER TABLE credit_installment_supplement ADD CONSTRAINT uk_h5_supplement_item UNIQUE (risk_decision_id, item_code)");
//        jdbc.execute("ALTER TABLE mall_installment_submission ADD CONSTRAINT uk_h5_submission UNIQUE (order_id, request_id)");
//        jdbc.execute("ALTER TABLE mall_installment_draft ADD CONSTRAINT uk_h5_draft UNIQUE (order_id, section)");
//    }
//
//    private static void createTable(JdbcTemplate jdbc, Class<?> entityType) {
//        List<Field> fields = new ArrayList<>();
//        for (Class<?> type = entityType; type != null && type != Object.class; type = type.getSuperclass()) {
//            for (Field field : type.getDeclaredFields()) {
//                if (Modifier.isStatic(field.getModifiers()) || Modifier.isTransient(field.getModifiers())) {
//                    continue;
//                }
//                TableField tableField = field.getAnnotation(TableField.class);
//                if (tableField != null && !tableField.exist()) {
//                    continue;
//                }
//                fields.add(field);
//            }
//        }
//        List<String> columns = fields.stream().map(InstallmentH5OfflineFaultIntegrationTest::column).toList();
//        jdbc.execute("CREATE TABLE " + entityType.getAnnotation(TableName.class).value()
//            + " (" + String.join(", ", columns) + ")");
//    }
//
//    private static String column(Field field) {
//        TableId id = field.getAnnotation(TableId.class);
//        TableField tableField = field.getAnnotation(TableField.class);
//        String name = id != null && !id.value().isBlank() ? id.value()
//            : tableField != null && !tableField.value().isBlank() ? tableField.value() : underscore(field.getName());
//        StringBuilder definition = new StringBuilder(name).append(' ').append(sqlType(field.getType(), field.getName()));
//        if (id != null) {
//            definition.append(" PRIMARY KEY");
//        }
//        if ("delFlag".equals(field.getName())) {
//            definition.append(" DEFAULT '0'");
//        } else if ("version".equals(field.getName())) {
//            definition.append(" DEFAULT 0");
//        }
//        return definition.toString();
//    }
//
//    private static String sqlType(Class<?> type, String fieldName) {
//        if (type == Long.class || type == long.class) {
//            return "BIGINT";
//        }
//        if (type == Integer.class || type == int.class) {
//            return "INT";
//        }
//        if (type == Boolean.class || type == boolean.class) {
//            return "BOOLEAN";
//        }
//        if (type == BigDecimal.class) {
//            return "DECIMAL(38,10)";
//        }
//        if (type == LocalDateTime.class || type == LocalDate.class) {
//            return "TIMESTAMP";
//        }
//        if (type == String.class) {
//            return "delFlag".equals(fieldName) ? "CHAR(1)" : "VARCHAR(10000)";
//        }
//        throw new IllegalArgumentException("Unsupported H2 field: " + type);
//    }
//
//    private static String underscore(String value) {
//        return value.replaceAll("([a-z])([A-Z])", "$1_$2").toLowerCase();
//    }
//
//    @Configuration(proxyBeanMethods = false)
//    @MapperScan({"com.folypay.credit.mapper", "com.folypay.mall.mapper"})
//    static class MybatisConfig {
//        @Bean
//        DataSource dataSource() {
//            return new DriverManagerDataSource(JDBC_URL, "sa", "");
//        }
//
//        @Bean
//        SqlSessionFactory sqlSessionFactory(DataSource dataSource) throws Exception {
//            MybatisConfiguration configuration = new MybatisConfiguration();
//            configuration.setMapUnderscoreToCamelCase(true);
//            GlobalConfigUtils.setGlobalConfig(configuration, new GlobalConfig().setDbConfig(new GlobalConfig.DbConfig())
//                .setSqlInjector(new DefaultSqlInjector()));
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
//    }
//
//    static class RecoverableIdentityService extends IdentityVerificationServiceImpl {
//        private final AtomicInteger kycCalls = new AtomicInteger();
//        private int failAt = -1;
//
//        RecoverableIdentityService(CreditApplyMapper applyMapper, CreditCustomerMapper customerMapper,
//                                   CreditCustomerConsentMapper consentMapper,
//                                   CreditIdentityVerificationMapper verificationMapper,
//                                   CreditIdentityVerificationResultMapper resultMapper,
//                                   CreditIdentityProperties properties, List<IdentityVerificationProvider> providers,
//                                   IdentityEvidenceStorage storage, JsonMapper jsonMapper,
//                                   PlatformTransactionManager transactionManager) {
//            super(applyMapper, customerMapper, consentMapper, verificationMapper, resultMapper, properties,
//                providers, storage, jsonMapper, transactionManager);
//        }
//
//        void failKycAtCall(int call) {
//            failAt = call;
//        }
//
//        @Override
//        protected void updateKycStatus(Long applyId) {
//            if (kycCalls.incrementAndGet() == failAt) {
//                throw new ServiceException("offline-local-kyc-failure");
//            }
//            super.updateKycStatus(applyId);
//        }
//    }
//
//    static class StubIdentityProvider implements IdentityVerificationProvider {
//        private final AtomicInteger starts = new AtomicInteger();
//        private final AtomicInteger queries = new AtomicInteger();
//        private IdentityProviderResult result;
//
//        @Override
//        public String providerCode() {
//            return "STUB";
//        }
//
//        @Override
//        public String providerVersion() {
//            return "offline-stub-v1";
//        }
//
//        @Override
//        public IdentityProviderResult start(RemoteIdentityVerificationBo request) {
//            starts.incrementAndGet();
//            return copy(result, request.getVerificationRequestId());
//        }
//
//        @Override
//        public IdentityProviderResult query(CreditIdentityVerification verification) {
//            queries.incrementAndGet();
//            return copy(result, verification.getVerificationRequestId());
//        }
//
//        private IdentityProviderResult copy(IdentityProviderResult source, String requestId) {
//            IdentityProviderResult result = new IdentityProviderResult();
//            result.setStatus(source.getStatus());
//            result.setScore(source.getScore());
//            result.setProviderRequestId("STUB-" + requestId);
//            result.setRawResponseRef(source.getRawResponseRef());
//            result.setRawResponseSha256(source.getRawResponseSha256());
//            result.setOcrFields(new ArrayList<>(source.getOcrFields()));
//            return result;
//        }
//    }
//
//    static class TestFileService extends AppInstallmentFileService {
//        private final AtomicInteger stores = new AtomicInteger();
//
//        @Override
//        protected void store(String key, byte[] encrypted) {
//            assertTrue(encrypted.length > 0);
//            stores.incrementAndGet();
//        }
//    }
//
//    static class TestSubmissionService extends AppInstallmentSubmissionServiceImpl {
//        TestSubmissionService(AppInstallmentOrderAccess orderAccess, MallInstallmentSubmissionMapper submissionMapper,
//                              MallOrderItemMapper orderItemMapper, MallGoodsMapper goodsMapper,
//                              MallCreditService mallCreditService, MallInstallmentProperties properties,
//                              InstallmentProfileValidator validator, JsonMapper jsonMapper) {
//            super(orderAccess, submissionMapper, orderItemMapper, goodsMapper, mallCreditService, properties,
//                validator, jsonMapper);
//        }
//
//        @Override
//        Long currentUserId() {
//            return CUSTOMER_ID;
//        }
//    }
//
//    static class TestDraftService extends AppInstallmentDraftServiceImpl {
//        TestDraftService(AppInstallmentOrderAccess orderAccess, MallInstallmentDraftMapper draftMapper,
//                         MallInstallmentSubmissionMapper submissionMapper, MallCreditService mallCreditService,
//                         MallInstallmentProperties properties, JsonMapper jsonMapper) {
//            super(orderAccess, draftMapper, submissionMapper, mallCreditService, properties, jsonMapper);
//        }
//
//        @Override
//        Long currentUserId() {
//            return CUSTOMER_ID;
//        }
//    }
//
//    static class TestJourneyService extends AppInstallmentJourneyServiceImpl {
//        TestJourneyService(AppInstallmentOrderAccess orderAccess, MallInstallmentSubmissionMapper submissionMapper,
//                           MallInstallmentDraftMapper draftMapper, MallOrderMapper orderMapper,
//                           MallCreditService mallCreditService, MallInstallmentProperties properties) {
//            super(orderAccess, submissionMapper, draftMapper, orderMapper, mallCreditService, properties);
//        }
//
//        @Override
//        Long currentUserId() {
//            return CUSTOMER_ID;
//        }
//    }
//}
