package com.folypay.credit;

import cn.hutool.crypto.digest.DigestUtil;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.baomidou.mybatisplus.core.config.GlobalConfig;
import com.baomidou.mybatisplus.core.injector.DefaultSqlInjector;
import com.baomidou.mybatisplus.core.toolkit.GlobalConfigUtils;
import com.baomidou.mybatisplus.extension.plugins.MybatisPlusInterceptor;
import com.baomidou.mybatisplus.extension.plugins.inner.OptimisticLockerInnerInterceptor;
import com.baomidou.mybatisplus.spring.MybatisSqlSessionFactoryBean;
import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.encrypt.annotation.EncryptField;
import com.folypay.credit.api.domain.RemoteCreditActionBo;
import com.folypay.credit.api.domain.RemoteCreditActionVo;
import com.folypay.credit.api.domain.RemoteCreditJourneyVo;
import com.folypay.credit.api.domain.RemoteIdentityOcrFieldVo;
import com.folypay.credit.api.domain.RemoteIdentityVerificationBo;
import com.folypay.credit.api.domain.RemoteIdentityVerificationVo;
import com.folypay.credit.api.domain.RemoteInstallmentConsentRevokeBo;
import com.folypay.credit.api.domain.RemoteInstallmentContractSignBo;
import com.folypay.credit.api.domain.RemoteInstallmentContractRevisionBo;
import com.folypay.credit.api.domain.RemoteInstallmentPlanConfirmBo;
import com.folypay.credit.api.domain.RemoteInstallmentSupplementSubmitBo;
import com.folypay.credit.api.domain.RemoteRepayPlanVo;
import com.folypay.credit.api.domain.RemoteSupplementEvidence;
import com.folypay.credit.api.domain.apply.ConsentInfo;
import com.folypay.credit.api.domain.apply.CustomerBasicInfo;
import com.folypay.credit.config.properties.CreditBehaviorProperties;
import com.folypay.credit.config.properties.CreditIdentityProperties;
import com.folypay.credit.config.properties.CreditRiskStepUpProperties;
import com.folypay.credit.core.RepayPlanEngine;
import com.folypay.credit.core.RiskResult;
import com.folypay.credit.core.RiskService;
import com.folypay.credit.core.identity.IdentityEvidenceStorage;
import com.folypay.credit.core.identity.IdentityMockSwitch;
import com.folypay.credit.core.identity.IdentityProviderResult;
import com.folypay.credit.core.identity.IdentityVerificationProvider;
import com.folypay.credit.core.impl.MockIdentityVerificationProvider;
import com.folypay.credit.domain.CreditApply;
import com.folypay.credit.domain.CreditApplyPayload;
import com.folypay.credit.domain.CreditApplyVersion;
import com.folypay.credit.domain.CreditContract;
import com.folypay.credit.domain.CreditLine;
import com.folypay.credit.domain.CreditOutboxEvent;
import com.folypay.credit.domain.CreditRiskStepUp;
import com.folypay.credit.domain.CreditCustomer;
import com.folypay.credit.domain.CreditCustomerConsent;
import com.folypay.credit.domain.CreditIdentityVerification;
import com.folypay.credit.domain.CreditIdentityCallbackEvent;
import com.folypay.credit.domain.CreditIdentityVerificationResult;
import com.folypay.credit.domain.CreditInstallmentCommand;
import com.folypay.credit.domain.CreditInstallmentSupplement;
import com.folypay.credit.domain.CreditProduct;
import com.folypay.credit.domain.LoanApply;
import com.folypay.credit.domain.LoanContract;
import com.folypay.credit.domain.RepaySchedule;
import com.folypay.credit.mapper.CreditApplyMapper;
import com.folypay.credit.mapper.CreditApplyPayloadMapper;
import com.folypay.credit.mapper.CreditApplyVersionMapper;
import com.folypay.credit.mapper.CreditIdentityCallbackEventMapper;
import com.folypay.credit.mapper.CreditContractMapper;
import com.folypay.credit.mapper.CreditCustomerConsentMapper;
import com.folypay.credit.mapper.CreditLineMapper;
import com.folypay.credit.mapper.CreditRiskStepUpMapper;
import com.folypay.credit.mapper.CreditCustomerMapper;
import com.folypay.credit.mapper.CreditInstallmentCommandMapper;
import com.folypay.credit.mapper.CreditInstallmentSupplementMapper;
import com.folypay.credit.mapper.CreditProductMapper;
import com.folypay.credit.mapper.LoanApplyMapper;
import com.folypay.credit.mapper.LoanContractMapper;
import com.folypay.credit.mapper.RepayScheduleMapper;
import com.folypay.credit.mapper.CreditIdentityVerificationMapper;
import com.folypay.credit.mapper.CreditIdentityVerificationResultMapper;
import com.folypay.credit.service.IIdentityVerificationService;
import com.folypay.credit.service.CreditRiskStepUpService;
import com.folypay.credit.service.ICreditOutboxEventService;
import com.folypay.credit.service.impl.CreditConsentServiceImpl;
import com.folypay.credit.service.IdentityCallbackService;
import com.folypay.credit.service.impl.CreditRiskDecisionService;
import com.folypay.credit.service.impl.IdentityVerificationServiceImpl;
import com.folypay.credit.service.impl.InstallmentJourneyServiceImpl;
import com.folypay.risk.api.domain.RemoteRiskSupplementResultVo;
import com.folypay.risk.api.domain.RemoteRiskSupplementSubmitBo;
import org.apache.ibatis.session.SqlSessionFactory;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.Mockito;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.PlatformTransactionManager;
import tools.jackson.databind.json.JsonMapper;

import javax.sql.DataSource;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** 真实MyBatis Mapper与H2事务的申请级身份验证离线验收。 */
class IdentityVerificationServiceImplH2Test {

    private static final String JDBC_URL = "jdbc:h2:mem:credit_identity;MODE=MySQL;"
        + "DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1;LOCK_TIMEOUT=10000";
    private static final String DOC_HASH = DigestUtil.sha256Hex("document-v1");
    private static final String IMAGE_HASH = DigestUtil.sha256Hex("image-v1");

    private AnnotationConfigApplicationContext context;
    private CreditApplyMapper applyMapper;
    private CreditCustomerMapper customerMapper;
    private CreditCustomerConsentMapper consentMapper;
    private CreditIdentityVerificationMapper verificationMapper;
    private CreditIdentityVerificationResultMapper resultMapper;
    private CreditIdentityProperties properties;
    private IdentityMockSwitch identityMockSwitch;
    private StubProvider provider;
    private StubEvidenceStorage evidenceStorage;
    private FailingIdentityVerificationService service;
    private InstallmentJourneyServiceImpl journeyService;
    private CreditContractMapper contractMapper;
    private CreditInstallmentCommandMapper commandMapper;
    private CreditProductMapper productMapper;
    private LoanApplyMapper loanApplyMapper;
    private LoanContractMapper loanContractMapper;
    private RepayScheduleMapper repayScheduleMapper;
    private RiskService riskService;
    private CreditInstallmentSupplementMapper supplementMapper;
    private CreditRiskStepUpMapper stepUpMapper;
    private CreditApplyVersionMapper versionMapper;
    private CreditApplyPayloadMapper payloadMapper;
    private CreditLineMapper lineMapper;
    private CreditRiskStepUpProperties stepUpProperties;
    private CreditRiskStepUpService riskStepUpService;
    private ICreditOutboxEventService outboxService;
    private CreditRiskDecisionService riskDecisionService;
    private ObjectProvider<CreditRiskDecisionService> riskDecisionProvider;

    @BeforeEach
    void setUp() {
        DataSource dataSource = new DriverManagerDataSource(JDBC_URL, "sa", "");
        createSchema(dataSource);
        context = new AnnotationConfigApplicationContext(MybatisConfig.class);
        applyMapper = context.getBean(CreditApplyMapper.class);
        customerMapper = context.getBean(CreditCustomerMapper.class);
        consentMapper = context.getBean(CreditCustomerConsentMapper.class);
        verificationMapper = context.getBean(CreditIdentityVerificationMapper.class);
        resultMapper = context.getBean(CreditIdentityVerificationResultMapper.class);
        properties = new CreditIdentityProperties();
        properties.setProvider("kynect");
        properties.setFaceThreshold(new BigDecimal("0.80"));
        properties.setLivenessThreshold(new BigDecimal("0.80"));
        properties.setThresholdVersion("threshold-v1");
        properties.setEvidenceUrlTtl(Duration.ofMinutes(5));
        properties.setEvidenceRetention(Duration.ofDays(30));
        provider = new StubProvider();
        identityMockSwitch = Mockito.mock(IdentityMockSwitch.class);
        evidenceStorage = new StubEvidenceStorage();
        service = new FailingIdentityVerificationService(applyMapper, customerMapper, consentMapper, verificationMapper,
            resultMapper, properties, identityMockSwitch, List.of(provider, new MockIdentityVerificationProvider()),
            evidenceStorage, new JsonMapper(), context.getBean(PlatformTransactionManager.class));
        contractMapper = context.getBean(CreditContractMapper.class);
        commandMapper = context.getBean(CreditInstallmentCommandMapper.class);
        productMapper = context.getBean(CreditProductMapper.class);
        loanApplyMapper = context.getBean(LoanApplyMapper.class);
        loanContractMapper = context.getBean(LoanContractMapper.class);
        repayScheduleMapper = context.getBean(RepayScheduleMapper.class);
        riskService = Mockito.mock(RiskService.class);
        supplementMapper = context.getBean(CreditInstallmentSupplementMapper.class);
        journeyService = new InstallmentJourneyServiceImpl(applyMapper, contractMapper, verificationMapper, commandMapper,
            productMapper, consentMapper, loanApplyMapper, loanContractMapper, repayScheduleMapper, service,
            new CreditConsentServiceImpl(consentMapper, new CreditBehaviorProperties()), properties,
            new RepayPlanEngine(), evidenceStorage, supplementMapper, new JsonMapper(), riskService,
            context.getBean(PlatformTransactionManager.class));
        stepUpMapper = context.getBean(CreditRiskStepUpMapper.class);
        versionMapper = context.getBean(CreditApplyVersionMapper.class);
        payloadMapper = context.getBean(CreditApplyPayloadMapper.class);
        lineMapper = context.getBean(CreditLineMapper.class);
        stepUpProperties = new CreditRiskStepUpProperties();
        stepUpProperties.setCooldown(Duration.ZERO);
        outboxService = Mockito.mock(ICreditOutboxEventService.class);
        CreditOutboxEvent outbox = new CreditOutboxEvent();
        outbox.setOutboxId(901L);
        Mockito.when(outboxService.enqueueCreditReevaluation(Mockito.any(), Mockito.any(), Mockito.anyString(),
            Mockito.anyLong(), Mockito.anyMap())).thenReturn(outbox);
        riskDecisionService = Mockito.mock(CreditRiskDecisionService.class);
        riskDecisionProvider = Mockito.mock(ObjectProvider.class);
        Mockito.when(riskDecisionProvider.getObject()).thenReturn(riskDecisionService);
        riskStepUpService = new CreditRiskStepUpService(stepUpMapper, verificationMapper, applyMapper, versionMapper,
            payloadMapper, lineMapper, contractMapper, loanContractMapper, loanApplyMapper, outboxService,
            riskDecisionProvider, stepUpProperties, new JsonMapper(),
            context.getBean(PlatformTransactionManager.class));
        ReflectionTestUtils.setField(service, "riskStepUpService", riskStepUpService);
        seedApply(1L, "CA1", "MO1", 100L);
        seedApply(2L, "CA2", "MO2", 100L);
    }

    @AfterEach
    void tearDown() {
        if (context != null) {
            context.close();
        }
    }

    @Test
    void newApplicationIsolatedAndDuplicateUsesOriginalProviderRequest() {
        whenResult("OCR", "PASS", "0.91");
        RemoteIdentityVerificationVo first = service.start(request("REQ-OCR-1", "MO1", "CA1", "OCR", DOC_HASH));
        RemoteIdentityVerificationVo duplicate = service.start(request("REQ-OCR-1", "MO1", "CA1", "OCR", DOC_HASH));
        RemoteIdentityVerificationVo otherApplication = service.start(request("REQ-OCR-2", "MO2", "CA2", "OCR", DOC_HASH));

        assertEquals("PENDING_REVIEW", first.getStatus());
        assertTrue(duplicate.getDuplicated());
        assertEquals(first.getProviderRequestId(), duplicate.getProviderRequestId());
        assertEquals(2, provider.startCount.get());
        assertFalse(otherApplication.getDuplicated());
        assertEquals(1, service.listHistory("MO1", "CA1", 100L).size());
        assertEquals(1, service.listHistory("MO2", "CA2", 100L).size());
        assertNull(service.query("MO2", "CA2", 100L, "REQ-OCR-1"));
        assertThrows(ServiceException.class,
            () -> service.start(request("REQ-OCR-1", "MO2", "CA2", "OCR", DOC_HASH)));
    }

    @Test
    void kynectReturnPersistsBeforeQueryAndReplayOrUnknownOwnershipHasNoSideEffect() {
        whenResult("LIVENESS", "PROCESSING", "0.85");
        RemoteIdentityVerificationVo started = service.start(
            request("REQ-CB-1", "MO1", "CA1", "LIVENESS", DOC_HASH));
        assertEquals("PROCESSING", started.getStatus());
        assertEquals("KYNECT", started.getProvider());
        CreditIdentityVerification waiting = verificationMapper.lambda()
            .eq(CreditIdentityVerification::getVerificationRequestId, "REQ-CB-1").one();
        assertEquals(1, verificationMapper.update(null, com.baomidou.mybatisplus.core.toolkit.Wrappers
            .<CreditIdentityVerification>lambdaUpdate().eq(CreditIdentityVerification::getVerificationId,
                waiting.getVerificationId()).set(CreditIdentityVerification::getProviderRequestId, null)));
        whenResult("LIVENESS", "PASS", "0.85");
        CreditIdentityCallbackEventMapper eventMapper = context.getBean(CreditIdentityCallbackEventMapper.class);
        IdentityCallbackService callbacks = new IdentityCallbackService(eventMapper, verificationMapper, service);

        CreditIdentityCallbackEvent processed = callbacks.acceptKynectReturn("REQ-CB-1", "provider-session-1");
        assertEquals("PROCESSED", processed.getStatus(), "event error=" + processed.getErrorCode());
        assertEquals("REQ-CB-1", processed.getVerificationRequestId());
        assertEquals("provider-session-1", processed.getProviderRequestId());
        assertEquals(1, provider.queryCount.get());
        CreditIdentityVerification stored = verificationMapper.lambda()
            .eq(CreditIdentityVerification::getVerificationRequestId, "REQ-CB-1").one();
        assertEquals("PASS", stored.getStatus());
        assertEquals("provider-session-1", stored.getProviderRequestId());
        assertEquals(1, eventMapper.selectCount(null));

        CreditIdentityCallbackEvent replay = callbacks.acceptKynectReturn("REQ-CB-1", "provider-session-1");
        assertEquals(processed.getEventPk(), replay.getEventPk());
        assertEquals("PROCESSED", replay.getStatus());
        assertEquals(1, provider.queryCount.get());
        assertEquals(1, eventMapper.selectCount(null));

        CreditIdentityCallbackEvent unknown = callbacks.acceptKynectReturn("UNKNOWN-BIZ", "provider-session-2");
        assertEquals("EXCEPTION", unknown.getStatus());
        assertEquals("OWNERSHIP_UNKNOWN", unknown.getErrorCode());
        assertNull(unknown.getVerificationRequestId());
        assertEquals(1, provider.queryCount.get());
        assertEquals(2, eventMapper.selectCount(null));
        assertEquals("PASS", verificationMapper.lambda()
            .eq(CreditIdentityVerification::getVerificationRequestId, "REQ-CB-1").one().getStatus());

        CreditIdentityCallbackEvent lateSession = callbacks.acceptKynectReturn("REQ-CB-1", "provider-session-late");
        assertEquals("EXCEPTION", lateSession.getStatus());
        assertEquals("OWNERSHIP_UNKNOWN", lateSession.getErrorCode());
        assertEquals(1, provider.queryCount.get(), "已终态验证的迟到会话不得重新查单或推进KYC");
        assertEquals(3, eventMapper.selectCount(null));
        assertThrows(ServiceException.class, () -> callbacks.acceptKynectReturn("REQ-CB-1", "../invalid"));
    }

    @Test
    void persistedCallbackIsRecoveredByOriginalProviderSessionWithoutNewStart() {
        whenResult("LIVENESS", "PROCESSING", "0.85");
        service.start(request("REQ-CB-RECOVER", "MO1", "CA1", "LIVENESS", DOC_HASH));
        CreditIdentityVerification waiting = verificationMapper.lambda()
            .eq(CreditIdentityVerification::getVerificationRequestId, "REQ-CB-RECOVER").one();
        waiting.setProviderRequestId("persisted-session-1");
        assertEquals(1, verificationMapper.updateById(waiting));
        CreditIdentityCallbackEventMapper eventMapper = context.getBean(CreditIdentityCallbackEventMapper.class);
        CreditIdentityCallbackEvent pending = new CreditIdentityCallbackEvent();
        pending.setEventPk(System.nanoTime());
        pending.setProvider("KYNECT");
        pending.setEventKind("REDIRECT_CODE");
        pending.setEventKeyHash(DigestUtil.sha256Hex("test-persisted-event"));
        pending.setEventType("H5_LITE_RETURN");
        pending.setVerificationRequestId("REQ-CB-RECOVER");
        pending.setProviderRequestId("persisted-session-1");
        pending.setApplyId(waiting.getApplyId());
        pending.setMallOrderNo(waiting.getMallOrderNo());
        pending.setCustomerId(waiting.getCustomerId());
        pending.setStatus("RECEIVED");
        pending.setPayloadData("redacted-test-envelope");
        pending.setPayloadHash(DigestUtil.sha256Hex("redacted-test-envelope"));
        pending.setReceivedTime(LocalDateTime.now().minusMinutes(1));
        pending.setVersion(0);
        assertEquals(1, eventMapper.insert(pending));
        whenResult("LIVENESS", "PASS", "0.85");
        IdentityCallbackService callbacks = new IdentityCallbackService(eventMapper, verificationMapper, service);

        assertEquals(1, callbacks.recoverPending(10));
        assertEquals(1, provider.queryCount.get());
        assertEquals(1, provider.startCount.get());
        CreditIdentityCallbackEvent recovered = eventMapper.lambda()
            .eq(CreditIdentityCallbackEvent::getEventPk, pending.getEventPk()).one();
        assertEquals("PROCESSED", recovered.getStatus());
        assertEquals("PASS", verificationMapper.lambda()
            .eq(CreditIdentityVerification::getVerificationRequestId, "REQ-CB-RECOVER").one().getStatus());
    }

    @Test
    void processingDoesNotAdvanceKycAndThresholdEqualityPasses() {
        whenResult("FACE_MATCH", "PASS", "0.799999");
        RemoteIdentityVerificationVo rejected = service.start(request("REQ-FACE-1", "MO1", "CA1", "FACE_MATCH", DOC_HASH));
        assertEquals("REJECT", rejected.getStatus());
        assertEquals("threshold-v1", rejected.getThresholdVersion());

        whenResult("FACE_MATCH", "PASS", "0.800000");
        RemoteIdentityVerificationVo boundary = service.start(request("REQ-FACE-2", "MO1", "CA1", "FACE_MATCH", DOC_HASH));
        assertEquals("PASS", boundary.getStatus());
        assertEquals(0, boundary.getScore().compareTo(boundary.getThreshold()));
        assertEquals("N", service.query("MO1", "CA1", 100L, "REQ-FACE-1").getValidFlag());

        whenResult("LIVENESS", "PROCESSING", "0.80");
        RemoteIdentityVerificationVo processing = service.start(request("REQ-LIVE-1", "MO1", "CA1", "LIVENESS", DOC_HASH));
        assertEquals("PROCESSING", processing.getStatus());
        assertFalse("PASS".equals(processing.getKycStatus()));
        assertNull(processing.getCompletedTime());
    }

    @Test
    void documentChangeInvalidatesAllActiveTypesWithoutOverwritingHistory() {
        whenResult("OCR", "PASS", "0.91");
        service.start(request("REQ-OCR-OLD", "MO1", "CA1", "OCR", DOC_HASH));
        service.reviewOcr("MO1", "CA1", 100L, "REQ-OCR-OLD", true, "reviewer-1", "fields-match");
        whenResult("LIVENESS", "PASS", "0.80");
        service.start(request("REQ-LIVE-OLD", "MO1", "CA1", "LIVENESS", DOC_HASH));
        whenResult("FACE_MATCH", "PASS", "0.80");
        service.start(request("REQ-FACE-OLD", "MO1", "CA1", "FACE_MATCH", DOC_HASH));
        assertEquals("PASS", service.currentKycStatus(1L));
        CreditCustomer passedCustomer = customerMapper.lambda().eq(CreditCustomer::getApplyId, 1L).one();
        assertNotNull(passedCustomer.getKycCompletedTime());
        assertEquals("NORMAL", passedCustomer.getBizStatus());

        String newDocument = DigestUtil.sha256Hex("document-v2");
        RemoteIdentityVerificationVo replacement = service.start(request("REQ-OCR-NEW", "MO1", "CA1", "OCR", newDocument));
        assertEquals("PENDING_REVIEW", replacement.getStatus());
        assertEquals("PROCESSING", service.currentKycStatus(1L));
        assertNull(customerMapper.lambda().eq(CreditCustomer::getApplyId, 1L).one().getKycCompletedTime());
        for (String requestId : List.of("REQ-OCR-OLD", "REQ-LIVE-OLD", "REQ-FACE-OLD")) {
            CreditIdentityVerification old = verificationMapper.lambda()
                .eq(CreditIdentityVerification::getVerificationRequestId, requestId).one();
            assertEquals("N", old.getValidFlag());
            assertEquals("REQ-OCR-NEW", old.getInvalidatedBy());
            assertEquals("PASS", old.getStatus());
        }
        assertThrows(ServiceException.class,
            () -> service.reviewOcr("MO1", "CA1", 100L, "REQ-OCR-OLD", true, "reviewer-1", "late-review"));
        List<CreditIdentityVerificationResult> oldHistory = resultMapper.lambda()
            .eq(CreditIdentityVerificationResult::getVerificationRequestId, "REQ-OCR-OLD")
            .orderByAsc(CreditIdentityVerificationResult::getResultId).list();
        assertEquals(List.of("PENDING_REVIEW", "PASS", "PASS"),
            oldHistory.stream().map(CreditIdentityVerificationResult::getStatus).toList());
        assertEquals("INVALIDATED", oldHistory.get(2).getObservationType());
        assertEquals(4, service.listHistory("MO1", "CA1", 100L).size());
    }

    @Test
    void supplierSuccessLocalFailureRecoversByOriginalRequestWithoutSecondStart() {
        whenResult("OCR", "PASS", "0.95");
        service.failKycAtCall(2);
        assertThrows(ServiceException.class,
            () -> service.start(request("REQ-RECOVER-1", "MO1", "CA1", "OCR", DOC_HASH)));

        CreditIdentityVerification pending = verificationMapper.lambda()
            .eq(CreditIdentityVerification::getVerificationRequestId, "REQ-RECOVER-1").one();
        assertEquals("PROCESSING", pending.getStatus());
        assertEquals(1, provider.startCount.get());
        assertEquals(0, resultMapper.selectCount(null));

        RemoteIdentityVerificationVo recovered = service.recover("MO1", "CA1", 100L, "REQ-RECOVER-1");
        assertEquals("PENDING_REVIEW", recovered.getStatus());
        assertEquals("MOCK-REQ-RECOVER-1", recovered.getProviderRequestId());
        assertEquals(1, provider.startCount.get());
        assertEquals(1, provider.queryCount.get());
        assertEquals(1, resultMapper.selectCount(null));
    }

    @Test
    void ocrRequiresManualReviewAndEmptyFieldsCannotPass() {
        whenResult("OCR", "PASS", "0.93");
        RemoteIdentityVerificationVo pending = service.start(request("REQ-REVIEW-1", "MO1", "CA1", "OCR", DOC_HASH));
        assertEquals("PENDING_REVIEW", pending.getStatus());
        assertFalse(pending.getOcrFields().isEmpty());
        assertNotNull(pending.getOcrFields().get(0).getConfidence());
        RemoteIdentityVerificationVo reviewed = service.reviewOcr("MO1", "CA1", 100L, "REQ-REVIEW-1",
            false, "reviewer-2", "document-mismatch");
        assertEquals("REJECT", reviewed.getStatus());
        assertEquals("FAIL", reviewed.getManualReviewStatus());

        provider.emptyOcrFields = true;
        RemoteIdentityVerificationVo unrecognized = service.start(request("REQ-OCR-EMPTY", "MO1", "CA1", "OCR",
            DigestUtil.sha256Hex("document-v2")));
        assertEquals("REJECT", unrecognized.getStatus());
        assertEquals("OCR_FIELD_MISSING", unrecognized.getFailureCode());
    }

    @Test
    void technicalFailureAndExpiredKeepDistinctRecoverableSemantics() {
        provider.startFailure = true;
        RemoteIdentityVerificationVo technical = service.start(request("REQ-TECH-1", "MO1", "CA1", "FACE_MATCH", DOC_HASH));
        assertEquals("TECHNICAL_FAILURE", technical.getStatus());
        assertEquals("PROVIDER_START_FAILED", technical.getFailureCode());
        assertFalse("PASS".equals(technical.getKycStatus()));

        whenResult("FACE_MATCH", "EXPIRED", "0.90");
        RemoteIdentityVerificationVo expired = service.recover("MO1", "CA1", 100L, "REQ-TECH-1");
        assertEquals("EXPIRED", expired.getStatus());
        assertNotNull(expired.getCompletedTime());
        assertEquals("EXPIRED", expired.getKycStatus());
    }

    @Test
    void uncontrolledProviderResponseReferenceCannotPassOrEnterDatabase() {
        whenResult("FACE_MATCH", "PASS", "0.90");
        provider.results.get("FACE_MATCH").setRawResponseRef("https://provider.example/raw-response");
        provider.results.get("FACE_MATCH").setRawResponseSha256(IMAGE_HASH);
        RemoteIdentityVerificationVo result = service.start(request("REQ-RAW-URL", "MO1", "CA1", "FACE_MATCH", DOC_HASH));
        assertEquals("TECHNICAL_FAILURE", result.getStatus());
        assertEquals("PROVIDER_EVIDENCE_UNCONTROLLED", result.getFailureCode());
        CreditIdentityVerification stored = verificationMapper.lambda()
            .eq(CreditIdentityVerification::getVerificationRequestId, "REQ-RAW-URL").one();
        assertNull(stored.getRawResponseRef());
        assertFalse("PASS".equals(result.getKycStatus()));
    }

    @Test
    void evidenceUrlChecksPermissionOwnershipRetentionAndNeverReturnsStoredRawBody() {
        whenResult("LIVENESS", "PROCESSING", "0.80");
        service.start(request("REQ-EVIDENCE-1", "MO1", "CA1", "LIVENESS", DOC_HASH));
        assertThrows(ServiceException.class, () -> service.createEvidenceTemporaryUrl("MO1", "CA1", 100L,
            "REQ-EVIDENCE-1", false));
        assertThrows(ServiceException.class, () -> service.createEvidenceTemporaryUrl("MO2", "CA2", 100L,
            "REQ-EVIDENCE-1", true));

        String url = service.createEvidenceTemporaryUrl("MO1", "CA1", 100L, "REQ-EVIDENCE-1", true);
        assertEquals("signed:oss://credit/identity/customer-100/document.enc", url);
        assertTrue(evidenceStorage.ttl.compareTo(Duration.ofMinutes(5)) <= 0);
        CreditIdentityVerification stored = verificationMapper.lambda()
            .eq(CreditIdentityVerification::getVerificationRequestId, "REQ-EVIDENCE-1").one();
        assertFalse(stored.getEvidenceResourceRef().startsWith("http"));
        RemoteIdentityVerificationVo remote = service.query("MO1", "CA1", 100L, "REQ-EVIDENCE-1");
        assertFalse(remote.toString().contains("document.enc"));

        stored.setEvidenceRetainUntil(LocalDateTime.now().minusSeconds(1));
        verificationMapper.updateById(stored);
        assertThrows(ServiceException.class, () -> service.createEvidenceTemporaryUrl("MO1", "CA1", 100L,
            "REQ-EVIDENCE-1", true));
        assertTrue(hasEncryptAnnotation(CreditIdentityVerification.class, "ocrFieldsJson"));
        assertTrue(hasEncryptAnnotation(CreditIdentityVerificationResult.class, "ocrFieldsJson"));
    }

    @Test
    void journeyPlanContractAndRepaymentUsePersistedFactsAndStableReceipts() {
        passAllRequiredKyc();
        CreditApply apply = applyMapper.selectById(1L);
        apply.setProductId(1L);
        apply.setCurrency("MXN");
        apply.setApproveAmount(new BigDecimal("1200"));
        apply.setApproveTerm(2);
        apply.setApproveRate(new BigDecimal("0.12"));
        apply.setRiskFinalFlag("Y");
        apply.setRiskResult("PASS");
        applyMapper.updateById(apply);
        CreditProduct product = new CreditProduct();
        product.setProductId(1L);
        product.setCurrency("MXN");
        product.setInterestRate(new BigDecimal("0.12"));
        product.setFeeRate(new BigDecimal("0.01"));
        product.setTaxRate(new BigDecimal("0.16"));
        product.setRepayMethod("EQUAL_PRINCIPAL");
        productMapper.insert(product);
        CreditContract contract = new CreditContract();
        contract.setContractId(99L);
        contract.setContractNo("CC99");
        contract.setApplyId(1L);
        contract.setCustomerId(100L);
        contract.setFileUrl("oss://credit/contract/100/MO1/content.enc");
        contract.setProcessStatus("SIGNED");
        contractMapper.insert(contract);

        RemoteInstallmentPlanConfirmBo plan = new RemoteInstallmentPlanConfirmBo();
        plan.setConfirmationRequestId("PLAN-REQUEST-1");
        plan.setMallOrderNo("MO1");
        plan.setCreditApplyNo("CA1");
        plan.setCustomerId(100L);
        plan.setPlanId("PLAN-CA1");
        plan.setPlanVersion(1);
        RemoteCreditActionVo planReceipt = journeyService.confirmPlan(plan);
        assertEquals(planReceipt.getReceiptNo(), journeyService.confirmPlan(plan).getReceiptNo());
        RemoteInstallmentContractSignBo sign = new RemoteInstallmentContractSignBo();
        sign.setSignRequestId("SIGN-REQUEST-1");
        sign.setMallOrderNo("MO1");
        sign.setCreditApplyNo("CA1");
        sign.setCustomerId(100L);
        sign.setContractId(99L);
        sign.setContractVersion(1);
        sign.setEvidenceResourceRef("oss://credit/contract/100/MO1/signature.enc");
        sign.setEvidenceSha256(IMAGE_HASH);
        RemoteCreditActionVo signReceipt = journeyService.signContract(sign);
        assertEquals(signReceipt.getReceiptNo(), journeyService.signContract(sign).getReceiptNo());
        assertEquals(2, commandMapper.selectCount(null));

        RemoteCreditJourneyVo journey = journeyService.getJourney("MO1", 100L);
        assertEquals(1, journey.getAvailablePlans().size());
        assertEquals(2, journey.getAvailablePlans().get(0).getRepaymentPreview().size());
        assertTrue(journey.getAvailablePlans().get(0).getFeeAmount().compareTo(BigDecimal.ZERO) > 0);
        assertEquals("oss://credit/contract/100/MO1/content.enc", journey.getContentResourceRef());
        assertEquals(IMAGE_HASH, journey.getEvidenceSha256());
        assertEquals("signed:oss://credit/contract/100/MO1/content.enc",
            journeyService.getContractContent("MO1", 100L, 99L, 1, true).getDownloadUrl());
        assertNull(journeyService.getContractContent("MO2", 100L, 99L, 1, true));

        RemoteRepayPlanVo notDisbursed = journeyService.getRepaymentPlan("MO1", 100L);
        assertEquals("NOT_DISBURSED", notDisbursed.getLoanStatus());
        assertTrue(notDisbursed.getSchedules().isEmpty());
        LoanApply loanApply = new LoanApply();
        loanApply.setLoanApplyId(11L);
        loanApply.setPartnerReqNo("MO1");
        loanApply.setCustomerId(100L);
        loanApply.setProcessStatus("DISBURSING");
        loanApplyMapper.insert(loanApply);
        assertEquals("NOT_DISBURSED", journeyService.getRepaymentPlan("MO1", 100L).getLoanStatus());
        loanApply.setProcessStatus("SUCCESS");
        loanApplyMapper.updateById(loanApply);
        LoanContract loan = new LoanContract();
        loan.setLoanContractId(21L);
        loan.setLoanApplyId(11L);
        loan.setCustomerId(100L);
        loan.setBillNo("BILL-21");
        loan.setCurrency("MXN");
        loan.setBizStatus("REPAYING");
        loanContractMapper.insert(loan);
        RepaySchedule schedule = new RepaySchedule();
        schedule.setScheduleId(31L);
        schedule.setLoanContractId(21L);
        schedule.setPeriod(1);
        schedule.setPrincipal(new BigDecimal("600"));
        schedule.setInterest(new BigDecimal("6"));
        schedule.setFee(new BigDecimal("6"));
        schedule.setTax(new BigDecimal("0.96"));
        schedule.setPaidPrincipal(BigDecimal.ZERO);
        schedule.setRemainAmount(new BigDecimal("612.96"));
        schedule.setBizStatus("NOT_DUE");
        repayScheduleMapper.insert(schedule);
        RemoteRepayPlanVo repaying = journeyService.getRepaymentPlan("MO1", 100L);
        assertEquals("BILL-21", repaying.getBillNo());
        assertEquals(1, repaying.getSchedules().size());
        assertEquals(0, new BigDecimal("612.96").compareTo(repaying.getSchedules().get(0).getRemainAmount()));

        CreditInstallmentCommand originalSign = commandMapper.lambda()
            .eq(CreditInstallmentCommand::getRequestId, "SIGN-REQUEST-1").one();
        RemoteInstallmentContractRevisionBo revision = new RemoteInstallmentContractRevisionBo();
        revision.setRevisionRequestId("REVISION-REQUEST-1");
        revision.setMallOrderNo("MO1");
        revision.setCreditApplyNo("CA1");
        revision.setCustomerId(100L);
        revision.setContractId(99L);
        revision.setContractVersion(1);
        revision.setReason("customer-corrected-contract-data");
        revision.setEvidenceResourceRef("oss://credit/contract/100/MO1/revision.enc");
        revision.setEvidenceSha256(IMAGE_HASH);
        RemoteCreditActionVo revised = journeyService.requestContractRevision(revision);
        RemoteCreditActionVo revisedDuplicate = journeyService.requestContractRevision(revision);
        assertEquals("REVISION_PENDING", revised.getStatus());
        assertEquals(1, revised.getPreviousContractVersion());
        assertEquals(2, revised.getContractVersion());
        assertEquals(revised.getReceiptNo(), revisedDuplicate.getReceiptNo());
        assertEquals(revised.getContractVersion(), revisedDuplicate.getContractVersion());
        RemoteInstallmentContractRevisionBo secondRevision = new RemoteInstallmentContractRevisionBo();
        secondRevision.setRevisionRequestId("REVISION-REQUEST-CONCURRENT");
        secondRevision.setMallOrderNo("MO1");
        secondRevision.setCreditApplyNo("CA1");
        secondRevision.setCustomerId(100L);
        secondRevision.setContractId(99L);
        secondRevision.setContractVersion(1);
        secondRevision.setReason("another-revision-before-resign");
        assertThrows(ServiceException.class, () -> journeyService.requestContractRevision(secondRevision));
        assertEquals("oss://credit/contract/100/MO1/content.enc", revised.getContentResourceRef());
        assertEquals(3, commandMapper.selectCount(null));
        CreditInstallmentCommand originalSignAfterRevision = commandMapper.lambda()
            .eq(CreditInstallmentCommand::getRequestId, "SIGN-REQUEST-1").one();
        assertEquals(originalSign.getRequestHash(), originalSignAfterRevision.getRequestHash());
        assertEquals(originalSign.getEvidenceSha256(), originalSignAfterRevision.getEvidenceSha256());
        assertEquals("oss://credit/contract/100/MO1/content.enc", contractMapper.selectById(99L).getFileUrl());
        RemoteCreditJourneyVo pendingRevision = journeyService.getJourney("MO1", 100L);
        assertEquals("REVISION_PENDING", pendingRevision.getContractStatus());
        assertEquals(2, pendingRevision.getContractVersion());
        assertEquals("PLAN", pendingRevision.getCurrentStep());
        assertNull(pendingRevision.getEvidenceResourceRef());

        RemoteInstallmentContractSignBo resign = new RemoteInstallmentContractSignBo();
        resign.setSignRequestId("SIGN-REQUEST-2");
        resign.setMallOrderNo("MO1");
        resign.setCreditApplyNo("CA1");
        resign.setCustomerId(100L);
        resign.setContractId(99L);
        resign.setContractVersion(2);
        resign.setEvidenceResourceRef("oss://credit/contract/100/MO1/signature-v2.enc");
        resign.setEvidenceSha256(IMAGE_HASH);
        assertThrows(ServiceException.class, () -> journeyService.signContract(resign));
        plan.setConfirmationRequestId("PLAN-REQUEST-2");
        journeyService.confirmPlan(plan);
        RemoteCreditJourneyVo readyToResign = journeyService.getJourney("MO1", 100L);
        assertEquals("CONTRACT", readyToResign.getCurrentStep());
        journeyService.signContract(resign);
        RemoteCreditJourneyVo resignedJourney = journeyService.getJourney("MO1", 100L);
        assertEquals("COMPLETED", resignedJourney.getCurrentStep());
        assertEquals(2, resignedJourney.getContractVersion());
        assertEquals("oss://credit/contract/100/MO1/signature-v2.enc", resignedJourney.getEvidenceResourceRef());
        CreditInstallmentCommand revisionFact = commandMapper.lambda()
            .eq(CreditInstallmentCommand::getRequestId, "REVISION-REQUEST-1").one();
        assertEquals(1, revisionFact.getPreviousContractVersion());
        assertEquals("customer-corrected-contract-data", revisionFact.getRevisionReason());
        assertEquals("oss://credit/contract/100/MO1/revision.enc", revisionFact.getEvidenceResourceRef());
        assertEquals(5, commandMapper.selectCount(null));
    }

    @Test
    void versionedRepaymentPlanResolvesMallUserAndProjectsLoanSummary() {
        CreditApply apply = applyMapper.selectById(1L);
        apply.setMallUserId(7L);
        applyMapper.updateById(apply);
        LoanApply loanApply = new LoanApply();
        loanApply.setLoanApplyId(11L);
        loanApply.setPartnerReqNo("MO1");
        loanApply.setCustomerId(100L);
        loanApply.setProcessStatus("SUCCESS");
        loanApply.setCurrency("MXN");
        loanApplyMapper.insert(loanApply);
        LocalDateTime disburseTime = LocalDateTime.now().minusHours(1);
        LoanContract loan = new LoanContract();
        loan.setLoanContractId(21L);
        loan.setLoanApplyId(11L);
        loan.setCustomerId(100L);
        loan.setBillNo("BILL-21");
        loan.setCurrency("MXN");
        loan.setPrincipal(new BigDecimal("10999.00"));
        loan.setLoanTerm(12);
        loan.setInterestRate(new BigDecimal("0.12"));
        loan.setCatRate(new BigDecimal("0.15"));
        loan.setRepayMethod("EQUAL_INSTALLMENT");
        loan.setDisburseTime(disburseTime);
        loan.setTotalInterest(new BigDecimal("730.00"));
        loan.setTotalTax(new BigDecimal("116.80"));
        loan.setTotalAmount(new BigDecimal("11845.80"));
        loan.setBizStatus("REPAYING");
        loanContractMapper.insert(loan);
        RepaySchedule schedule = new RepaySchedule();
        schedule.setScheduleId(31L);
        schedule.setLoanContractId(21L);
        schedule.setPeriod(1);
        schedule.setPrincipal(new BigDecimal("916.58"));
        schedule.setRemainAmount(new BigDecimal("987.15"));
        schedule.setBizStatus("NOT_DUE");
        repayScheduleMapper.insert(schedule);

        RemoteRepayPlanVo ownerPlan = journeyService.getRepaymentPlan("MO1", 7L);

        assertEquals("BILL-21", ownerPlan.getBillNo());
        assertEquals("REPAYING", ownerPlan.getLoanStatus());
        assertEquals(0, new BigDecimal("10999.00").compareTo(ownerPlan.getPrincipal()));
        assertEquals(12, ownerPlan.getLoanTerm());
        assertEquals(0, new BigDecimal("0.12").compareTo(ownerPlan.getInterestRate()));
        assertEquals(0, new BigDecimal("0.15").compareTo(ownerPlan.getCatRate()));
        assertEquals("EQUAL_INSTALLMENT", ownerPlan.getRepayMethod());
        assertEquals(disburseTime, ownerPlan.getDisburseTime());
        assertEquals(0, new BigDecimal("730.00").compareTo(ownerPlan.getTotalInterest()));
        assertEquals(0, new BigDecimal("116.80").compareTo(ownerPlan.getTotalTax()));
        assertEquals(0, new BigDecimal("11845.80").compareTo(ownerPlan.getTotalAmount()));
        assertEquals(1, ownerPlan.getSchedules().size());

        RemoteRepayPlanVo otherCustomerPlan = journeyService.getRepaymentPlan("MO1", 8L);

        assertEquals("NOT_DISBURSED", otherCustomerPlan.getLoanStatus());
        assertNull(otherCustomerPlan.getBillNo());
        assertNull(otherCustomerPlan.getPrincipal());
        assertTrue(otherCustomerPlan.getSchedules().isEmpty());
    }

    @Test
    void contractRevisionRejectsUnsignedExpiredAndOwnershipConflicts() {
        CreditContract contract = new CreditContract();
        contract.setContractId(99L);
        contract.setApplyId(1L);
        contract.setCustomerId(100L);
        contract.setFileUrl("oss://credit/contract/100/MO1/content.enc");
        contractMapper.insert(contract);
        RemoteInstallmentContractRevisionBo revision = new RemoteInstallmentContractRevisionBo();
        revision.setRevisionRequestId("REVISION-REJECT-1");
        revision.setMallOrderNo("MO1");
        revision.setCreditApplyNo("CA1");
        revision.setCustomerId(100L);
        revision.setContractId(99L);
        revision.setContractVersion(1);
        revision.setReason("controlled-revision");
        assertThrows(ServiceException.class, () -> journeyService.requestContractRevision(revision));

        CreditInstallmentCommand signed = new CreditInstallmentCommand();
        signed.setCommandId(100L);
        signed.setRequestId("SIGNED-EXISTING-1");
        signed.setCommandType("CONTRACT_SIGN");
        signed.setApplyId(1L);
        signed.setMallOrderNo("MO1");
        signed.setCustomerId(100L);
        signed.setContractId(99L);
        signed.setContractVersion(1);
        signed.setRequestHash("signed-hash");
        signed.setReceiptNo("RC-SIGNED-1");
        signed.setStatus("SUCCESS");
        signed.setVersion(0);
        commandMapper.insert(signed);
        contract.setExpireDate(LocalDateTime.now().minusDays(1));
        contractMapper.updateById(contract);
        assertThrows(ServiceException.class, () -> journeyService.requestContractRevision(revision));
        revision.setMallOrderNo("MO2");
        revision.setCreditApplyNo("CA2");
        assertThrows(ServiceException.class, () -> journeyService.requestContractRevision(revision));
        assertEquals(1, commandMapper.selectCount(null));
        assertEquals("oss://credit/contract/100/MO1/content.enc", contractMapper.selectById(99L).getFileUrl());
    }

    @Test
    void journeyProjectsOnlyCurrentSupplementDecisionWithRealDeadline() {
        CreditApply apply = applyMapper.selectById(1L);
        apply.setRiskDecisionId(100L);
        apply.setRiskResult("SUPPLEMENT");
        apply.setRiskFinalFlag("N");
        apply.setRiskProcessStatus("SUCCESS");
        applyMapper.updateById(apply);
        LocalDateTime deadline = LocalDateTime.now().plusDays(2);
        LocalDateTime dueTime = LocalDateTime.now().plusHours(6);
        RiskResult decision = new RiskResult();
        decision.setDecisionId(100L);
        decision.setRequestId("CA1");
        decision.setProcessStatus("SUCCESS");
        decision.setRiskResult("SUPPLEMENT");
        decision.setFinalFlag(false);
        decision.setSupplementItems(List.of("INCOME", "INCOME", "IDENTITY"));
        decision.setSupplementDeadline(deadline);
        decision.setDueTime(dueTime);
        decision.setReviewStatus("WAITING_SUPPLEMENT");
        Mockito.when(riskService.getDecision("CREDIT", "CA1")).thenReturn(decision);

        RemoteCreditJourneyVo journey = journeyService.getJourney("MO1", 100L);
        assertEquals(2, journey.getRequiredSupplements().size());
        assertEquals("INCOME", journey.getRequiredSupplements().get(0).getItemCode());
        assertEquals(dueTime, journey.getRequiredSupplements().get(0).getDueTime());
        assertEquals(dueTime, journey.getRequiredSupplements().get(1).getDueTime());
        assertEquals("WAITING_SUPPLEMENT", journey.getRequiredSupplements().get(0).getStatus());
        assertEquals("SUPPLEMENT", applyMapper.selectById(1L).getRiskResult());

        decision.setDecisionId(99L);
        assertTrue(journeyService.getJourney("MO1", 100L).getRequiredSupplements().isEmpty());
        decision.setDecisionId(100L);
        decision.setRequestId("CA2");
        assertTrue(journeyService.getJourney("MO1", 100L).getRequiredSupplements().isEmpty());
        decision.setRequestId("CA1");
        decision.setRiskResult("PASS");
        decision.setFinalFlag(true);
        assertTrue(journeyService.getJourney("MO1", 100L).getRequiredSupplements().isEmpty());
        decision.setRiskResult("PROCESSING");
        decision.setFinalFlag(false);
        assertTrue(journeyService.getJourney("MO1", 100L).getRequiredSupplements().isEmpty());
        Mockito.verify(riskService, Mockito.times(5)).getDecision("CREDIT", "CA1");
    }

    @Test
    void supplementSubmitDuplicateAndTimeoutRecoverOriginalDecisionWithoutSecondReassessment() {
        RiskResult current = currentSupplementDecision();
        Mockito.when(riskService.getDecision("CREDIT", "CA1")).thenReturn(current);
        RemoteInstallmentSupplementSubmitBo request = supplementRequest("SUPPLEMENT-REQUEST-1");
        java.util.concurrent.atomic.AtomicReference<RemoteRiskSupplementSubmitBo> riskRequest =
            new java.util.concurrent.atomic.AtomicReference<>();
        Mockito.when(riskService.submitSupplement(Mockito.any())).thenAnswer(invocation -> {
            riskRequest.set(invocation.getArgument(0));
            throw new RuntimeException("offline-risk-timeout-after-accept");
        });
        RemoteCreditActionVo unknown = journeyService.submitSupplement(request);
        assertEquals("UNKNOWN", unknown.getStatus());
        assertEquals(100L, unknown.getRiskDecisionId());
        assertEquals(1, supplementMapper.selectCount(null));
        assertEquals(100L, riskRequest.get().getDecisionId());
        assertEquals(1L, riskRequest.get().getBizId());
        assertEquals("CA1", riskRequest.get().getBizNo());
        assertEquals(List.of("INCOME"), riskRequest.get().getItemCodes());
        assertEquals("INCOME", riskRequest.get().getEvidences().getFirst().getItemCode());
        assertEquals("oss://credit/supplement/100/income.enc",
            riskRequest.get().getEvidences().getFirst().getEvidenceResourceRef());

        assertEquals("UNKNOWN", journeyService.submitSupplement(request).getStatus());
        Mockito.verify(riskService, Mockito.times(1)).submitSupplement(Mockito.any());
        RemoteRiskSupplementResultVo recovered = new RemoteRiskSupplementResultVo();
        recovered.setRequestId("SUPPLEMENT-REQUEST-1");
        recovered.setDecisionId(100L);
        recovered.setReassessmentDecisionId(200L);
        recovered.setReassessmentRequestId("REASSESS-100-SUPPLEMENT-REQUEST-1");
        recovered.setProcessStatus("SUCCESS");
        recovered.setRiskResult("PASS");
        recovered.setFinalFlag(true);
        recovered.setReviewStatus("COMPLETED");
        Mockito.when(riskService.getSupplement("CREDIT", 100L, 100L, "SUPPLEMENT-REQUEST-1"))
            .thenReturn(recovered);
        RemoteCreditActionVo success = journeyService.getSupplement("MO1", "CA1", 100L, "SUPPLEMENT-REQUEST-1");
        assertEquals("SUCCESS", success.getStatus());
        assertEquals(200L, success.getReassessmentDecisionId());
        assertEquals("REASSESS-100-SUPPLEMENT-REQUEST-1", success.getReassessmentRequestId());
        assertEquals("PASS", success.getRiskResult());
        journeyService.getSupplement("MO1", "CA1", 100L, "SUPPLEMENT-REQUEST-1");
        Mockito.verify(riskService, Mockito.times(1)).getSupplement(Mockito.anyString(), Mockito.anyLong(),
            Mockito.anyLong(), Mockito.anyString());
        assertEquals(2, applyMapper.selectCount(null));
        assertEquals(2, customerMapper.selectCount(null));

        RemoteInstallmentSupplementSubmitBo second = supplementRequest("SUPPLEMENT-REQUEST-2");
        assertThrows(ServiceException.class, () -> journeyService.submitSupplement(second));
        Mockito.verify(riskService, Mockito.times(1)).submitSupplement(Mockito.any());
        assertEquals(1, supplementMapper.selectCount(null));
    }

    @Test
    void supplementSubmitReturnsCompletedReassessmentAndDuplicateKeepsFirstReceipt() {
        RiskResult current = currentSupplementDecision();
        Mockito.when(riskService.getDecision("CREDIT", "CA1")).thenReturn(current);
        RemoteInstallmentSupplementSubmitBo request = supplementRequest("SUPPLEMENT-NORMAL-1");
        RemoteRiskSupplementResultVo result = new RemoteRiskSupplementResultVo();
        result.setRequestId("SUPPLEMENT-NORMAL-1");
        result.setDecisionId(100L);
        result.setReassessmentDecisionId(201L);
        result.setReassessmentRequestId("REASSESS-NORMAL-1");
        result.setProcessStatus("SUCCESS");
        result.setRiskResult("PASS");
        result.setFinalFlag(true);
        result.setReviewStatus("COMPLETED");
        Mockito.when(riskService.submitSupplement(Mockito.any())).thenReturn(result);
        RemoteCreditActionVo first = journeyService.submitSupplement(request);
        RemoteCreditActionVo duplicate = journeyService.submitSupplement(request);
        assertEquals("SUCCESS", first.getStatus());
        assertEquals(first.getReceiptNo(), duplicate.getReceiptNo());
        assertEquals(201L, duplicate.getReassessmentDecisionId());
        assertEquals(1, supplementMapper.selectCount(null));
        Mockito.verify(riskService, Mockito.times(1)).submitSupplement(Mockito.any());
        Mockito.verify(riskService, Mockito.never()).getSupplement(Mockito.anyString(), Mockito.anyLong(),
            Mockito.anyLong(), Mockito.anyString());
    }

    @Test
    void supplementRejectsExpiredWrongItemOwnershipAndMismatchedRecovery() {
        RiskResult current = currentSupplementDecision();
        Mockito.when(riskService.getDecision("CREDIT", "CA1")).thenReturn(current);
        RemoteInstallmentSupplementSubmitBo wrongItem = supplementRequest("SUPPLEMENT-WRONG-ITEM");
        wrongItem.setItemCode("IDENTITY");
        assertThrows(ServiceException.class, () -> journeyService.submitSupplement(wrongItem));
        current.setDueTime(LocalDateTime.now().minusMinutes(1));
        RemoteInstallmentSupplementSubmitBo expired = supplementRequest("SUPPLEMENT-EXPIRED");
        assertThrows(ServiceException.class, () -> journeyService.submitSupplement(expired));
        current.setDueTime(LocalDateTime.now().plusHours(2));
        RemoteInstallmentSupplementSubmitBo wrongCustomer = supplementRequest("SUPPLEMENT-WRONG-CUSTOMER");
        wrongCustomer.setCustomerId(200L);
        assertThrows(ServiceException.class, () -> journeyService.submitSupplement(wrongCustomer));
        Mockito.verify(riskService, Mockito.never()).submitSupplement(Mockito.any());
        assertEquals(0, supplementMapper.selectCount(null));

        RemoteInstallmentSupplementSubmitBo request = supplementRequest("SUPPLEMENT-OLD-RESULT");
        Mockito.when(riskService.submitSupplement(Mockito.any())).thenReturn(null);
        assertEquals("UNKNOWN", journeyService.submitSupplement(request).getStatus());
        RemoteRiskSupplementResultVo oldResult = new RemoteRiskSupplementResultVo();
        oldResult.setRequestId("SUPPLEMENT-OLD-RESULT");
        oldResult.setDecisionId(99L);
        oldResult.setProcessStatus("SUCCESS");
        oldResult.setRiskResult("PASS");
        Mockito.when(riskService.getSupplement("CREDIT", 100L, 100L, "SUPPLEMENT-OLD-RESULT"))
            .thenReturn(oldResult);
        RemoteCreditActionVo mismatch = journeyService.getSupplement("MO1", "CA1", 100L, "SUPPLEMENT-OLD-RESULT");
        assertEquals("UNKNOWN", mismatch.getStatus());
        assertNull(mismatch.getReassessmentDecisionId());
        assertEquals(100L, applyMapper.selectById(1L).getRiskDecisionId());
        assertEquals("SUPPLEMENT", applyMapper.selectById(1L).getRiskResult());
        oldResult.setDecisionId(100L);
        oldResult.setRequestId("OTHER-REQUEST");
        assertEquals("UNKNOWN", journeyService.getSupplement("MO1", "CA1", 100L, "SUPPLEMENT-OLD-RESULT").getStatus());
        assertEquals(2, applyMapper.selectCount(null));
        assertEquals(2, customerMapper.selectCount(null));
    }

    private RiskResult currentSupplementDecision() {
        CreditApply apply = applyMapper.selectById(1L);
        apply.setRiskDecisionId(100L);
        apply.setRiskResult("SUPPLEMENT");
        apply.setRiskFinalFlag("N");
        apply.setRiskProcessStatus("SUCCESS");
        applyMapper.updateById(apply);
        RiskResult decision = new RiskResult();
        decision.setDecisionId(100L);
        decision.setRequestId("CA1");
        decision.setProcessStatus("SUCCESS");
        decision.setRiskResult("SUPPLEMENT");
        decision.setFinalFlag(false);
        decision.setSupplementItems(List.of("INCOME"));
        decision.setDueTime(LocalDateTime.now().plusHours(2));
        decision.setReviewStatus("WAITING_SUPPLEMENT");
        return decision;
    }

    private RemoteInstallmentSupplementSubmitBo supplementRequest(String requestId) {
        RemoteInstallmentSupplementSubmitBo request = new RemoteInstallmentSupplementSubmitBo();
        request.setRequestId(requestId);
        request.setMallOrderNo("MO1");
        request.setCreditApplyNo("CA1");
        request.setCustomerId(100L);
        request.setItemCode("INCOME");
        request.setContent(Map.of("incomeAmount", "12000"));
        RemoteSupplementEvidence evidence = new RemoteSupplementEvidence();
        evidence.setEvidenceResourceRef("oss://credit/supplement/100/income.enc");
        evidence.setEvidenceSha256(IMAGE_HASH);
        request.setEvidenceRefs(List.of(evidence));
        return request;
    }

    @Test
    void supplementAsyncAcceptanceThenEventReassessmentWritebackIsIdempotent() {
        RiskResult current = currentSupplementDecision();
        Mockito.when(riskService.getDecision("CREDIT", "CA1")).thenReturn(current);
        RemoteInstallmentSupplementSubmitBo request = supplementRequest("SUPPLEMENT-ASYNC-EVENT-1");
        RemoteRiskSupplementResultVo accepted = new RemoteRiskSupplementResultVo();
        accepted.setRequestId("SUPPLEMENT-ASYNC-EVENT-1");
        accepted.setDecisionId(100L);
        accepted.setReassessmentDecisionId(301L);
        accepted.setReassessmentRequestId("REASSESS-ASYNC-1");
        accepted.setProcessStatus("PROCESSING");
        accepted.setReviewStatus("REASSESSING");
        accepted.setFinalFlag(false);
        Mockito.when(riskService.submitSupplement(Mockito.any())).thenReturn(accepted);

        RemoteCreditActionVo receipt = journeyService.submitSupplement(request);

        assertEquals("PROCESSING", receipt.getStatus());
        assertEquals(301L, receipt.getReassessmentDecisionId());
        assertEquals("REASSESS-ASYNC-1", receipt.getReassessmentRequestId());
        CreditInstallmentSupplement stored = supplementMapper.lambda()
            .eq(CreditInstallmentSupplement::getRequestId, "SUPPLEMENT-ASYNC-EVENT-1").one();
        assertEquals("PROCESSING", stored.getStatus());
        assertEquals("REASSESS-ASYNC-1", stored.getReassessmentRequestId());
        assertEquals(301L, stored.getReassessmentDecisionId());

        RiskResult eventResult = new RiskResult();
        eventResult.setDecisionId(301L);
        eventResult.setRequestId("REASSESS-ASYNC-1");
        eventResult.setProcessStatus("SUCCESS");
        eventResult.setRiskResult("PASS");
        eventResult.setFinalFlag(true);
        eventResult.setReviewStatus("COMPLETED");
        RemoteCreditActionVo written = journeyService.applyReassessmentResult("REASSESS-ASYNC-1", 301L, eventResult);

        assertEquals("SUCCESS", written.getStatus());
        assertEquals("PASS", written.getRiskResult());
        assertEquals("COMPLETED", written.getReviewStatus());
        CreditInstallmentSupplement completed = supplementMapper.selectById(stored.getSupplementId());
        assertEquals("SUCCESS", completed.getStatus());
        assertEquals("PASS", completed.getRiskResult());
        assertEquals("COMPLETED", completed.getReviewStatus());

        RemoteCreditActionVo duplicate = journeyService.applyReassessmentResult("REASSESS-ASYNC-1", 301L, eventResult);
        assertEquals(written.getReceiptNo(), duplicate.getReceiptNo());
        assertEquals("SUCCESS", duplicate.getStatus());
        Mockito.verify(riskService, Mockito.times(1)).submitSupplement(Mockito.any());
        Mockito.verify(riskService, Mockito.never()).getSupplement(Mockito.anyString(), Mockito.anyLong(),
            Mockito.anyLong(), Mockito.anyString());
    }

    @Test
    void consentRevokeReceiptIsIdempotentAndBlocksIdentityImmediately() {
        RemoteInstallmentConsentRevokeBo revoke = new RemoteInstallmentConsentRevokeBo();
        revoke.setRequestId("REVOKE-REQUEST-1");
        revoke.setMallOrderNo("MO1");
        revoke.setCreditApplyNo("CA1");
        revoke.setCustomerId(100L);
        revoke.setConsentType("IDENTITY_VERIFICATION");
        RemoteCreditActionVo first = journeyService.revokeConsent(revoke);
        assertEquals(first.getReceiptNo(), journeyService.revokeConsent(revoke).getReceiptNo());
        assertEquals(1, commandMapper.selectCount(null));
        assertNotNull(consentMapper.selectById(5001L).getRevokedTime());
        assertThrows(ServiceException.class,
            () -> service.start(request("REQ-AFTER-REVOKE", "MO1", "CA1", "OCR", DOC_HASH)));
        assertEquals(0, provider.startCount.get());
    }

    private void passAllRequiredKyc() {
        whenResult("OCR", "PASS", "0.91");
        service.start(request("REQ-JOURNEY-OCR", "MO1", "CA1", "OCR", DOC_HASH));
        service.reviewOcr("MO1", "CA1", 100L, "REQ-JOURNEY-OCR", true, "reviewer-1", "match");
        whenResult("LIVENESS", "PASS", "0.80");
        service.start(request("REQ-JOURNEY-LIVE", "MO1", "CA1", "LIVENESS", DOC_HASH));
        whenResult("FACE_MATCH", "PASS", "0.80");
        service.start(request("REQ-JOURNEY-FACE", "MO1", "CA1", "FACE_MATCH", DOC_HASH));
        assertEquals("PASS", service.currentKycStatus(1L));
    }

    @Test
    void revokedLatestConsentBlocksSupplierInvocation() {
        CreditCustomerConsent consent = consentMapper.lambda().eq(CreditCustomerConsent::getApplyId, 1L).one();
        consent.setRevokedTime(LocalDateTime.now());
        consentMapper.updateById(consent);
        assertThrows(ServiceException.class,
            () -> service.start(request("REQ-CONSENT-REVOKED", "MO1", "CA1", "OCR", DOC_HASH)));
        assertEquals(0, provider.startCount.get());
        assertEquals(0, verificationMapper.selectCount(null));
    }

    @Test
    void replacedDraftConsentUnblocksOcrAgainstRealMapper() {
        CreditConsentServiceImpl consents = new CreditConsentServiceImpl(
            consentMapper, new CreditBehaviorProperties());
        consents.revokeActiveConsents(1L, "IDENTITY_VERIFICATION");
        assertNotNull(consentMapper.selectById(5001L).getRevokedTime());

        ConsentInfo consent = new ConsentInfo();
        consent.setConsentType("IDENTITY_VERIFICATION");
        consent.setNoticeVersion("v1");
        consent.setConsentMethod("EXPRESS");
        consent.setEvidence("web-checkbox:v1:replacement");
        CustomerBasicInfo basic = new CustomerBasicInfo();
        basic.setDocumentType("INE");
        basic.setDocumentNumber("DOC-1");
        basic.setCustomerName("Ana");
        consents.saveConsents(List.of(consent), 1L, 100L, basic);

        whenResult("OCR", "PASS", "0.93");
        RemoteIdentityVerificationVo started = service.start(
            request("REQ-AFTER-REPLACEMENT", "MO1", "CA1", "OCR", DOC_HASH));

        assertEquals("PENDING_REVIEW", started.getStatus());
        assertEquals(1, provider.startCount.get());
    }

    @Test
    void sysConfigMockSwitchDrivesAllThreeVerificationsToSuccessWithoutRealProvider() {
        Mockito.when(identityMockSwitch.enabled()).thenReturn(true);

        RemoteIdentityVerificationVo ocr = service.start(
            request("REQ-MOCK-OCR", "MO1", "CA1", "OCR", DOC_HASH));
        assertEquals("MOCK", ocr.getProvider());
        assertEquals("PASS", ocr.getStatus());
        assertTrue(ocr.getOcrFields().stream().anyMatch(field -> "MOCK_DOCUMENT".equals(field.getFieldValue())));

        RemoteIdentityVerificationBo livenessRequest = request(
            "REQ-MOCK-LIVENESS", "MO1", "CA1", "LIVENESS", null);
        livenessRequest.setEvidenceResourceRef(null);
        livenessRequest.setEvidenceSha256(null);
        RemoteIdentityVerificationVo liveness = service.start(livenessRequest);
        assertEquals("MOCK", liveness.getProvider());
        assertEquals("PASS", liveness.getStatus());
        assertTrue(liveness.getCaptureResourceRef().matches("^oss://credit/identity/mock/100/liveness-capture$"));
        assertTrue(liveness.getCaptureSha256().matches("^[0-9a-f]{64}$"));

        RemoteIdentityVerificationBo faceRequest = request(
            "REQ-MOCK-FACE", "MO1", "CA1", "FACE_MATCH", null);
        faceRequest.setEvidenceResourceRef(liveness.getCaptureResourceRef());
        faceRequest.setEvidenceSha256(liveness.getCaptureSha256());
        RemoteIdentityVerificationVo face = service.start(faceRequest);
        assertEquals("MOCK", face.getProvider());
        assertEquals("PASS", face.getStatus());

        assertEquals("PASS", service.currentKycStatus(1L));
        assertEquals(0, provider.startCount.get());
    }

    @Test
    void legacyProviderPropertyCannotBypassSystemConfigMockSwitch() {
        properties.setProvider("mock");

        ServiceException error = assertThrows(ServiceException.class, () -> service.start(
            request("REQ-MOCK-DISABLED", "MO1", "CA1", "OCR", DOC_HASH)));

        assertEquals("身份验证Mock未在系统参数中开启", error.getMessage());
        assertEquals(0, provider.startCount.get());
        assertEquals(0, verificationMapper.selectCount(null));
    }

    @Test
    void missingProviderConfigurationRejectsBeforeCreatingRequest() {
        properties.setProvider(null);
        assertThrows(ServiceException.class,
            () -> service.start(request("REQ-NO-PROVIDER", "MO1", "CA1", "OCR", DOC_HASH)));
        assertEquals(0, verificationMapper.selectCount(null));
    }

    @Test
    void stepUpDuplicateInstructionSharesOrderAndDuplicateStartDoesNotCallProviderAgain() {
        seedContractAndLine();
        RemoteCreditActionBo command = new RemoteCreditActionBo();
        command.setActionRequestId("RA-STEP-1");
        command.setActionType("STEP_UP");
        command.setDecisionId(88L);
        command.setCustomerId(100L);
        command.setCreditContractId(500L);
        command.setVerificationTypes(List.of("LIVENESS"));
        command.setAttemptLimit(2);
        command.setExpiresAt(LocalDateTime.now().plusDays(1));

        CreditRiskStepUpService.StepUpCreationResult first = riskStepUpService.createFromAction(command);
        CreditRiskStepUpService.StepUpCreationResult duplicated = riskStepUpService.createFromAction(command);

        assertEquals(first.verificationOrderIds(), duplicated.verificationOrderIds());
        assertEquals(1, stepUpMapper.selectByApplyId(1L).size());
        whenResult("LIVENESS", "PROCESSING", "0.90");
        int startsBefore = provider.startCount.get();
        RemoteIdentityVerificationVo started = service.start(
            request("REQ-STEP-DUP-1", "MO1", "CA1", "LIVENESS", DOC_HASH));
        RemoteIdentityVerificationVo replay = service.start(
            request("REQ-STEP-DUP-1", "MO1", "CA1", "LIVENESS", DOC_HASH));

        assertTrue(replay.getDuplicated());
        assertEquals(88L, started.getDecisionId());
        assertEquals(first.verificationOrderIds().getFirst(), started.getStepUpId());
        assertEquals(2, started.getAttemptLimit());
        assertEquals(1, started.getAttemptNo());
        assertEquals(startsBefore + 1, provider.startCount.get());
        CreditRiskStepUp stored = stepUpMapper.selectById(started.getStepUpId());
        assertEquals(1, stored.getAttemptCount());
        assertEquals("SENT", stored.getStepUpStatus());
        assertNotNull(stored.getVerificationOrderId());
        CreditIdentityVerification order = verificationMapper.lambda()
            .eq(CreditIdentityVerification::getVerificationRequestId, "REQ-STEP-DUP-1").one();
        assertEquals(88L, order.getDecisionId());
        assertEquals(stored.getStepUpId(), order.getStepUpId());
    }

    @Test
    void stepUpAttemptLimitRejectsFurtherAttemptsAndMovesToManualReview() {
        seedStepUp(88L, "LIVENESS", 2, LocalDateTime.now().plusDays(1));
        whenResult("LIVENESS", "PROCESSING", "0.90");

        service.start(request("REQ-STEP-LIMIT-1", "MO1", "CA1", "LIVENESS", DOC_HASH));
        service.start(request("REQ-STEP-LIMIT-2", "MO1", "CA1", "LIVENESS", DOC_HASH));
        ServiceException error = assertThrows(ServiceException.class,
            () -> service.start(request("REQ-STEP-LIMIT-3", "MO1", "CA1", "LIVENESS", DOC_HASH)));

        assertTrue(error.getMessage().contains("超过允许加验次数"));
        assertEquals(2, provider.startCount.get());
        CreditRiskStepUp stored = stepUpMapper.selectByApplyId(1L).getFirst();
        assertEquals("MANUAL_REVIEW", stored.getStepUpStatus());
        assertEquals("OVER_LIMIT_MANUAL_REVIEW", stored.getRemark());
        assertEquals(2, stored.getAttemptCount());
        assertEquals(2, verificationMapper.selectCount(null));
    }

    @Test
    void stepUpCooldownAndWindowRejectNewAttempts() {
        seedStepUp(88L, "LIVENESS", 10, LocalDateTime.now().plusDays(1));
        stepUpProperties.setCooldown(Duration.ofSeconds(60));
        whenResult("LIVENESS", "PROCESSING", "0.90");

        service.start(request("REQ-STEP-COOL-1", "MO1", "CA1", "LIVENESS", DOC_HASH));
        ServiceException cooldown = assertThrows(ServiceException.class,
            () -> service.start(request("REQ-STEP-COOL-2", "MO1", "CA1", "LIVENESS", DOC_HASH)));
        assertTrue(cooldown.getMessage().contains("冷却"));
        assertEquals(1, stepUpMapper.selectByApplyId(1L).getFirst().getAttemptCount());

        stepUpProperties.setCooldown(Duration.ZERO);
        stepUpProperties.setMaxAttemptsPerWindow(1);
        ServiceException window = assertThrows(ServiceException.class,
            () -> service.start(request("REQ-STEP-COOL-3", "MO1", "CA1", "LIVENESS", DOC_HASH)));
        assertTrue(window.getMessage().contains("超过允许加验次数"));
        assertEquals("MANUAL_REVIEW", stepUpMapper.selectByApplyId(1L).getFirst().getStepUpStatus());
    }

    @Test
    void stepUpProviderFailureIsRecoverableAndPassTriggersLinkedReevaluation() {
        seedVersion("CA1-V1");
        seedStepUp(88L, "LIVENESS", 2, LocalDateTime.now().plusDays(1));
        provider.startFailure = true;

        RemoteIdentityVerificationVo failed = service.start(
            request("REQ-STEP-TECH-1", "MO1", "CA1", "LIVENESS", DOC_HASH));
        assertEquals("TECHNICAL_FAILURE", failed.getStatus());
        CreditRiskStepUp recoverable = stepUpMapper.selectByApplyId(1L).getFirst();
        assertEquals("SENT", recoverable.getStepUpStatus());
        assertEquals("PROVIDER_TECHNICAL_FAILURE_RECOVERABLE", recoverable.getRemark());
        Mockito.verify(outboxService, Mockito.never()).enqueueCreditReevaluation(Mockito.any(), Mockito.any(),
            Mockito.anyString(), Mockito.anyLong(), Mockito.anyMap());

        provider.startFailure = false;
        whenResult("LIVENESS", "PASS", "0.90");
        RemoteIdentityVerificationVo recovered = service.recover("MO1", "CA1", 100L, "REQ-STEP-TECH-1");
        assertEquals("PASS", recovered.getStatus());

        ArgumentCaptor<String> requestIdCaptor = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<Long> originalDecisionCaptor = ArgumentCaptor.forClass(Long.class);
        @SuppressWarnings("unchecked")
        ArgumentCaptor<Map<String, Object>> evidenceCaptor = ArgumentCaptor.forClass(Map.class);
        Mockito.verify(outboxService, Mockito.times(1)).enqueueCreditReevaluation(Mockito.any(), Mockito.any(),
            requestIdCaptor.capture(), originalDecisionCaptor.capture(), evidenceCaptor.capture());
        assertEquals("SU-88-1-R", requestIdCaptor.getValue());
        assertFalse("CA1-V1".equals(requestIdCaptor.getValue()));
        assertEquals(88L, originalDecisionCaptor.getValue());
        List<?> verificationOrders = (List<?>) evidenceCaptor.getValue().get("verificationOrders");
        assertEquals(1, verificationOrders.size());
        Map<?, ?> evidence = (Map<?, ?>) verificationOrders.getFirst();
        assertEquals("LIVENESS", evidence.get("verificationType"));
        assertNotNull(evidence.get("verificationOrderId"));
        assertNotNull(evidence.get("resultVersion"));
        assertEquals("PASS", evidence.get("resultStatus"));
        Mockito.verify(riskDecisionService).triggerAfterCommit(901L);

        CreditRiskStepUp passed = stepUpMapper.selectById(recoverable.getStepUpId());
        assertEquals("PASSED", passed.getStepUpStatus());
        assertNotNull(passed.getCompletedTime());
        assertTrue(passed.getResultJson().contains("\"reassessmentRequestId\":\"SU-88-1-R\""));
        assertTrue(passed.getResultJson().contains("\"sourceDecisionId\":88"));
        assertTrue(passed.getResultJson().contains("\"channel\":\"MALL\""));
        assertTrue(passed.getResultJson().contains("\"deviceHash\":\""));
        CreditApplyVersion version = versionMapper.selectLatestByApplyId(1L);
        assertEquals("SU-88-1-R", version.getRiskRequestId());
        assertEquals("FROZEN", version.getStatus());
        CreditApply updatedApply = applyMapper.selectById(1L);
        assertEquals("APPLYING", updatedApply.getBizStatus());
        assertEquals("PROCESSING", updatedApply.getProcessStatus());

        service.recover("MO1", "CA1", 100L, "REQ-STEP-TECH-1");
        Mockito.verify(outboxService, Mockito.times(1)).enqueueCreditReevaluation(Mockito.any(), Mockito.any(),
            Mockito.anyString(), Mockito.anyLong(), Mockito.anyMap());
    }

    @Test
    void stepUpBoundaryResultRequiresManualReviewAndApprovalTriggersReevaluation() {
        properties.setFaceBoundaryMargin(new BigDecimal("0.05"));
        seedVersion("CA1-V1");
        seedStepUp(88L, "FACE_MATCH", 3, LocalDateTime.now().plusDays(1));
        whenResult("FACE_MATCH", "PASS", "0.82");

        RemoteIdentityVerificationVo boundary = service.start(
            request("REQ-STEP-BOUNDARY-1", "MO1", "CA1", "FACE_MATCH", DOC_HASH));

        assertEquals("PENDING_REVIEW", boundary.getStatus());
        CreditRiskStepUp manual = stepUpMapper.selectByApplyId(1L).getFirst();
        assertEquals("MANUAL_REVIEW", manual.getStepUpStatus());
        assertEquals("BOUNDARY_MANUAL_REVIEW", manual.getRemark());
        Mockito.verify(outboxService, Mockito.never()).enqueueCreditReevaluation(Mockito.any(), Mockito.any(),
            Mockito.anyString(), Mockito.anyLong(), Mockito.anyMap());
        ServiceException autoAgain = assertThrows(ServiceException.class,
            () -> service.start(request("REQ-STEP-BOUNDARY-2", "MO1", "CA1", "FACE_MATCH", DOC_HASH)));
        assertTrue(autoAgain.getMessage().contains("人工复核"));

        RemoteIdentityVerificationVo approved = service.reviewManual("MO1", "CA1", 100L,
            "REQ-STEP-BOUNDARY-1", true, "reviewer-1", "boundary-approved");

        assertEquals("PASS", approved.getStatus());
        CreditRiskStepUp passed = stepUpMapper.selectById(manual.getStepUpId());
        assertEquals("PASSED", passed.getStepUpStatus());
        Mockito.verify(outboxService, Mockito.times(1)).enqueueCreditReevaluation(Mockito.any(), Mockito.any(),
            Mockito.eq("SU-88-1-R"), Mockito.eq(88L), Mockito.anyMap());
        assertTrue(passed.getResultJson().contains("\"operator\":\"reviewer-1\""));
        assertTrue(passed.getResultJson().contains("\"channel\":\"ADMIN\""));
    }

    private void seedStepUp(Long decisionId, String type, int attemptLimit, LocalDateTime expireTime) {
        CreditRiskStepUp stepUp = new CreditRiskStepUp();
        stepUp.setStepUpId(IdWorker.getId());
        stepUp.setStepUpNo("SU-" + stepUp.getStepUpId());
        stepUp.setRequestId("SUP-" + decisionId + "-1-" + type);
        stepUp.setDecisionId(decisionId);
        stepUp.setApplyId(1L);
        stepUp.setCustomerId(100L);
        stepUp.setRiskDispositionCode("STEP_UP");
        stepUp.setVerificationType(type);
        stepUp.setAttemptLimit(attemptLimit);
        stepUp.setAttemptCount(0);
        stepUp.setStepUpStatus("PENDING");
        stepUp.setRequiredFlag("Y");
        stepUp.setExpireTime(expireTime);
        stepUp.setResultJson("{\"decisionId\":" + decisionId + ",\"attempts\":[]}");
        stepUp.setCreateTime(LocalDateTime.now());
        stepUp.setUpdateTime(LocalDateTime.now());
        stepUp.setDelFlag("0");
        stepUpMapper.insert(stepUp);
    }

    private void seedVersion(String riskRequestId) {
        CreditApplyVersion version = new CreditApplyVersion();
        version.setVersionId(IdWorker.getId());
        version.setApplyId(1L);
        version.setVersionNo(1);
        version.setStatus("FROZEN");
        version.setRequestId("REQ-DRAFT-1");
        version.setRequestHash("hash");
        version.setPayloadData("{}");
        version.setPayloadHash("hash");
        version.setFrozenRequestId("REQ-FROZEN-1");
        version.setFrozenRequestHash("hash");
        version.setFrozenAt(LocalDateTime.now().minusMinutes(5));
        version.setRiskRequestId(riskRequestId);
        version.setRiskDecisionId(88L);
        version.setRiskFinalFlag("N");
        version.setCreateTime(LocalDateTime.now());
        versionMapper.insert(version);
    }

    private void seedContractAndLine() {
        CreditContract contract = new CreditContract();
        contract.setContractId(500L);
        contract.setContractNo("CTR-500");
        contract.setApplyId(1L);
        contract.setCustomerId(100L);
        contract.setBizStatus("EFFECTIVE");
        contractMapper.insert(contract);
        CreditLine line = new CreditLine();
        line.setLineId(300L);
        line.setCreditContractId(500L);
        line.setCustomerId(100L);
        line.setBizStatus("NORMAL");
        lineMapper.insert(line);
    }

    private RemoteIdentityVerificationBo request(String requestId, String orderNo, String applyNo, String type,
                                                 String documentHash) {
        RemoteIdentityVerificationBo request = new RemoteIdentityVerificationBo();
        request.setVerificationRequestId(requestId);
        request.setMallOrderNo(orderNo);
        request.setCreditApplyNo(applyNo);
        request.setCustomerId(100L);
        request.setVerificationType(type);
        request.setEvidenceResourceRef("oss://credit/identity/customer-100/document.enc");
        request.setEvidenceSha256(IMAGE_HASH);
        request.setDocumentHash(documentHash);
        return request;
    }

    private void whenResult(String type, String status, String score) {
        IdentityProviderResult result = new IdentityProviderResult();
        result.setStatus(status);
        result.setScore(new BigDecimal(score));
        result.setProviderRequestId("MOCK-REQUEST");
        result.setOcrFields(new ArrayList<>(List.of(ocrField("documentNumber", "MOCK-ID", score))));
        provider.results.put(type, result);
        provider.startFailure = false;
        provider.emptyOcrFields = false;
    }

    private static RemoteIdentityOcrFieldVo ocrField(String name, String value, String score) {
        RemoteIdentityOcrFieldVo field = new RemoteIdentityOcrFieldVo();
        field.setFieldName(name);
        field.setFieldValue(value);
        field.setConfidence(new BigDecimal(score));
        return field;
    }

    private void seedApply(Long id, String applyNo, String orderNo, Long customerId) {
        CreditApply apply = new CreditApply();
        apply.setApplyId(id);
        apply.setApplyNo(applyNo);
        apply.setMallOrderNo(orderNo);
        apply.setCustomerId(customerId);
        apply.setApplyChannel("MALL");
        apply.setDeviceId("device-1");
        apply.setProcessStatus("PENDING");
        apply.setBizStatus("APPLYING");
        applyMapper.insert(apply);
        CreditCustomer customer = new CreditCustomer();
        customer.setId(id + 1000);
        customer.setApplyId(id);
        customer.setCustomerId(customerId);
        customer.setProcessStatus("PENDING");
        customerMapper.insert(customer);
        CreditCustomerConsent consent = new CreditCustomerConsent();
        consent.setId(id + 5000);
        consent.setApplyId(id);
        consent.setCustomerId(customerId);
        consent.setConsentType("IDENTITY_VERIFICATION");
        consent.setConsentMethod("EXPRESS");
        consent.setEvidence("oss://credit/identity/customer-100/consent.enc");
        consentMapper.insert(consent);
    }

    private static boolean hasEncryptAnnotation(Class<?> type, String fieldName) {
        try {
            return type.getDeclaredField(fieldName).getAnnotation(EncryptField.class) != null;
        } catch (NoSuchFieldException exception) {
            return false;
        }
    }

    private static void createSchema(DataSource dataSource) {
        JdbcTemplate jdbc = new JdbcTemplate(dataSource);
        jdbc.execute("DROP ALL OBJECTS");
        List<Class<?>> entities = List.of(CreditApply.class, CreditCustomer.class, CreditCustomerConsent.class,
            CreditContract.class, CreditProduct.class, LoanApply.class, LoanContract.class, RepaySchedule.class,
            CreditIdentityVerification.class, CreditIdentityVerificationResult.class, CreditInstallmentCommand.class,
            CreditInstallmentSupplement.class, CreditIdentityCallbackEvent.class, CreditRiskStepUp.class,
            CreditApplyVersion.class, CreditApplyPayload.class, CreditLine.class);
        entities.forEach(type -> createTable(jdbc, type));
        jdbc.execute("ALTER TABLE credit_identity_verification ADD CONSTRAINT uk_h2_identity_request UNIQUE (verification_request_id)");
        jdbc.execute("ALTER TABLE credit_identity_verification ADD CONSTRAINT uk_h2_identity_active UNIQUE (active_key)");
        jdbc.execute("ALTER TABLE credit_installment_command ADD CONSTRAINT uk_h2_installment_request UNIQUE (request_id)");
        jdbc.execute("ALTER TABLE credit_installment_command ADD CONSTRAINT uk_h2_installment_plan UNIQUE (apply_id, command_type, plan_id, plan_version, contract_version)");
        jdbc.execute("ALTER TABLE credit_installment_command ADD CONSTRAINT uk_h2_installment_contract UNIQUE (command_type, contract_id, contract_version)");
        jdbc.execute("ALTER TABLE credit_installment_supplement ADD CONSTRAINT uk_h2_supplement_request UNIQUE (request_id)");
        jdbc.execute("ALTER TABLE credit_installment_supplement ADD CONSTRAINT uk_h2_supplement_item UNIQUE (risk_decision_id, item_code)");
    }

    private static void createTable(JdbcTemplate jdbc, Class<?> entityType) {
        List<Field> fields = new ArrayList<>();
        for (Class<?> type = entityType; type != null && type != Object.class; type = type.getSuperclass()) {
            for (Field field : type.getDeclaredFields()) {
                if (Modifier.isStatic(field.getModifiers()) || Modifier.isTransient(field.getModifiers())) {
                    continue;
                }
                TableField tableField = field.getAnnotation(TableField.class);
                if (tableField != null && !tableField.exist()) {
                    continue;
                }
                fields.add(field);
            }
        }
        List<String> columns = fields.stream().map(IdentityVerificationServiceImplH2Test::column).toList();
        jdbc.execute("CREATE TABLE " + entityType.getAnnotation(TableName.class).value()
            + " (" + String.join(", ", columns) + ")");
    }

    private static String column(Field field) {
        TableId id = field.getAnnotation(TableId.class);
        TableField tableField = field.getAnnotation(TableField.class);
        String name = id != null && !id.value().isBlank() ? id.value()
            : tableField != null && !tableField.value().isBlank() ? tableField.value() : underscore(field.getName());
        StringBuilder definition = new StringBuilder(name).append(' ').append(sqlType(field.getType(), field.getName()));
        if (id != null) {
            definition.append(" PRIMARY KEY");
        }
        if ("delFlag".equals(field.getName())) {
            definition.append(" DEFAULT '0'");
        } else if ("version".equals(field.getName())) {
            definition.append(" DEFAULT 0");
        }
        return definition.toString();
    }

    private static String sqlType(Class<?> type, String fieldName) {
        if (type == Long.class || type == long.class) {
            return "BIGINT";
        }
        if (type == Integer.class || type == int.class) {
            return "INT";
        }
        if (type == Boolean.class || type == boolean.class) {
            return "BOOLEAN";
        }
        if (type == BigDecimal.class) {
            return "DECIMAL(38,10)";
        }
        if (type == LocalDateTime.class || type == LocalDate.class) {
            return "TIMESTAMP";
        }
        if (type == String.class) {
            return "delFlag".equals(fieldName) ? "CHAR(1)" : "VARCHAR(10000)";
        }
        throw new IllegalArgumentException("Unsupported H2 field: " + type);
    }

    private static String underscore(String value) {
        return value.replaceAll("([a-z])([A-Z])", "$1_$2").toLowerCase();
    }

    @Configuration(proxyBeanMethods = false)
    @MapperScan("com.folypay.credit.mapper")
    static class MybatisConfig {
        @Bean
        DataSource dataSource() {
            return new DriverManagerDataSource(JDBC_URL, "sa", "");
        }

        @Bean
        SqlSessionFactory sqlSessionFactory(DataSource dataSource) throws Exception {
            MybatisConfiguration configuration = new MybatisConfiguration();
            configuration.setMapUnderscoreToCamelCase(true);
            GlobalConfigUtils.setGlobalConfig(configuration, new GlobalConfig().setDbConfig(new GlobalConfig.DbConfig())
                .setSqlInjector(new DefaultSqlInjector()));
            MybatisSqlSessionFactoryBean factory = new MybatisSqlSessionFactoryBean();
            factory.setDataSource(dataSource);
            factory.setConfiguration(configuration);
            MybatisPlusInterceptor interceptor = new MybatisPlusInterceptor();
            interceptor.addInnerInterceptor(new OptimisticLockerInnerInterceptor());
            factory.setPlugins(interceptor);
            return factory.getObject();
        }

        @Bean
        PlatformTransactionManager transactionManager(DataSource dataSource) {
            return new DataSourceTransactionManager(dataSource);
        }
    }

    static class FailingIdentityVerificationService extends IdentityVerificationServiceImpl {
        private final AtomicInteger kycCalls = new AtomicInteger();
        private int failAt = -1;

        FailingIdentityVerificationService(CreditApplyMapper applyMapper, CreditCustomerMapper customerMapper,
                                           CreditCustomerConsentMapper consentMapper,
                                           CreditIdentityVerificationMapper verificationMapper,
                                           CreditIdentityVerificationResultMapper resultMapper,
                                           CreditIdentityProperties properties, IdentityMockSwitch identityMockSwitch,
                                           List<IdentityVerificationProvider> providers,
                                           IdentityEvidenceStorage evidenceStorage, JsonMapper jsonMapper,
                                           PlatformTransactionManager transactionManager) {
            super(applyMapper, customerMapper, consentMapper, verificationMapper, resultMapper, properties,
                identityMockSwitch, providers, evidenceStorage, jsonMapper, transactionManager);
        }

        void failKycAtCall(int call) {
            this.failAt = call;
        }

        @Override
        protected void updateKycStatus(Long applyId) {
            if (kycCalls.incrementAndGet() == failAt) {
                throw new ServiceException("injected-local-kyc-failure");
            }
            super.updateKycStatus(applyId);
        }
    }

    static class StubProvider implements IdentityVerificationProvider {
        private final Map<String, IdentityProviderResult> results = new HashMap<>();
        private final AtomicInteger startCount = new AtomicInteger();
        private final AtomicInteger queryCount = new AtomicInteger();
        private boolean startFailure;
        private boolean emptyOcrFields;

        @Override
        public String providerCode() {
            return "KYNECT";
        }

        @Override
        public String providerVersion() {
            return "stub-v1";
        }

        @Override
        public IdentityProviderResult start(RemoteIdentityVerificationBo request) {
            startCount.incrementAndGet();
            if (startFailure) {
                throw new IllegalStateException("sensitive-provider-body-must-not-be-logged");
            }
            return copy(request);
        }

        @Override
        public IdentityProviderResult query(CreditIdentityVerification verification) {
            queryCount.incrementAndGet();
            IdentityProviderResult result = copyResult(verification.getVerificationType());
            result.setProviderRequestId(verification.getProviderRequestId() == null
                ? "MOCK-" + verification.getVerificationRequestId() : verification.getProviderRequestId());
            return result;
        }

        private IdentityProviderResult copy(RemoteIdentityVerificationBo request) {
            IdentityProviderResult result = copyResult(request.getVerificationType());
            result.setProviderRequestId("MOCK-" + request.getVerificationRequestId());
            return result;
        }

        private IdentityProviderResult copyResult(String type) {
            IdentityProviderResult source = results.get(type);
            IdentityProviderResult result = new IdentityProviderResult();
            if (source == null) {
                result.setStatus("PROCESSING");
                result.setScore(BigDecimal.ZERO);
                return result;
            }
            result.setStatus(source.getStatus());
            result.setScore(source.getScore());
            result.setProviderRequestId(source.getProviderRequestId());
            result.setFailureCode(source.getFailureCode());
            result.setExpireTime(source.getExpireTime());
            result.setRawResponseRef(source.getRawResponseRef());
            result.setRawResponseSha256(source.getRawResponseSha256());
            result.setOcrFields(emptyOcrFields ? new ArrayList<>() : new ArrayList<>(source.getOcrFields()));
            return result;
        }
    }

    static class StubEvidenceStorage implements IdentityEvidenceStorage {
        private Duration ttl;

        @Override
        public String createTemporaryUrl(String resourceRef, Duration ttl) {
            this.ttl = ttl;
            return "signed:" + resourceRef;
        }
    }
}
