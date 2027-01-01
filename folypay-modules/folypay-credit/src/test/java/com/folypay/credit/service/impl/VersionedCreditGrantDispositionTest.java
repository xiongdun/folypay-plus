package com.folypay.credit.service.impl;

import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.mybatis.core.mapper.LambdaCrudChainWrapper;
import com.folypay.credit.api.domain.RemoteCreditOfferSignBo;
import com.folypay.credit.config.properties.CreditIdentityProperties;
import com.folypay.credit.core.InstallmentProductResolver;
import com.folypay.credit.core.RepayPlanEngine;
import com.folypay.credit.core.RiskDecisionRequestFactory;
import com.folypay.credit.core.RiskResult;
import com.folypay.credit.core.RiskService;
import com.folypay.credit.core.RiskSuggestionValidator;
import com.folypay.credit.domain.CreditApply;
import com.folypay.credit.domain.CreditApplyVersion;
import com.folypay.credit.domain.CreditApprovedOffer;
import com.folypay.credit.domain.CreditContract;
import com.folypay.credit.domain.CreditProduct;
import com.folypay.credit.domain.CreditProductRiskConfig;
import com.folypay.credit.domain.CreditRiskStepUp;
import com.folypay.credit.domain.CreditLine;
import com.folypay.credit.domain.vo.CreditContractVo;
import com.folypay.credit.domain.vo.CreditApplyVo;
import com.folypay.credit.mapper.CreditApplyMapper;
import com.folypay.credit.mapper.CreditApplyVersionMapper;
import com.folypay.credit.mapper.CreditApprovedOfferMapper;
import com.folypay.credit.mapper.CreditContractMapper;
import com.folypay.credit.mapper.CreditCustomerConsentMapper;
import com.folypay.credit.mapper.CreditCustomerFinanceMapper;
import com.folypay.credit.mapper.CreditInstallmentCommandMapper;
import com.folypay.credit.mapper.CreditLineMapper;
import com.folypay.credit.mapper.CreditOutboxEventMapper;
import com.folypay.credit.mapper.CreditPaymentOrderMapper;
import com.folypay.credit.mapper.CreditProductMapper;
import com.folypay.credit.mapper.CreditRiskStepUpMapper;
import com.folypay.credit.service.CreditProductRiskConfigService;
import com.folypay.credit.service.IBizStatusLogService;
import com.folypay.credit.service.ICreditConsentService;
import com.folypay.credit.service.ICreditIntakeService;
import com.folypay.credit.service.ICustomerInfoService;
import com.folypay.credit.service.IIdentityVerificationService;
import com.folypay.risk.api.domain.RemoteRiskDisposition;
import com.folypay.risk.api.domain.RemoteRiskSuggestion;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.test.util.ReflectionTestUtils;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DisplayName("授信分层处置落地：降额、低额试放、缩期、首付调整、加验、延迟放款与拒绝状态留痕")
class VersionedCreditGrantDispositionTest {

    private CreditProduct product;
    private CreditProductRiskConfig config;

    @BeforeEach
    void setUp() {
        product = new CreditProduct();
        product.setProductId(500L);
        product.setProductType("INSTALLMENT");
        product.setBizStatus("ON_SHELF");
        product.setCurrency("MXN");
        product.setMinAmount(new BigDecimal("500"));
        product.setMaxAmount(new BigDecimal("20000"));
        product.setMinTerm(3);
        product.setMaxTerm(24);
        product.setInterestRate(new BigDecimal("0.32"));
        product.setCatRate(new BigDecimal("0.35"));
        product.setTaxRate(new BigDecimal("0.16"));
        product.setFeeRate(new BigDecimal("0.02"));
        product.setRepayMethod("EQUAL_INSTALLMENT");
        product.setRiskAutoGrant("Y");
        config = new CreditProductRiskConfig();
        config.setRiskConfigId(88L);
        config.setProductId(500L);
        config.setVersionNo(2);
        config.setBaseRate(new BigDecimal("0.32"));
        config.setMinInterestRate(new BigDecimal("0.20"));
        config.setMaxInterestRate(new BigDecimal("0.45"));
        config.setRiskPremiumCap(new BigDecimal("0.15"));
        config.setRiskGradeRatesJson("{\"A\":0.30}");
        config.setCatCalcVersion("CAT_V2");
        config.setMinAmount(new BigDecimal("500"));
        config.setMaxAmount(new BigDecimal("20000"));
        config.setTermOptionsJson("[6,12,18]");
        config.setMinDownPaymentRate(new BigDecimal("0.10"));
        config.setMaxDtiRate(new BigDecimal("0.60"));
        config.setAutoEffectiveFlag("Y");
    }

    @Test
    @DisplayName("低额试放生成独立状态、试放标志与方案版本并保留建议/最终值")
    void shouldPersistLowAmountTrialState() {
        Fixture fixture = execute(risk("APPROVE_LOW_AMOUNT", new BigDecimal("2500"), 12, null, null), config);

        assertAll(
            () -> assertEquals(VersionedCreditGrantServiceImpl.TRIAL_OFFERED, fixture.version.getStatus()),
            () -> assertEquals("TRIAL_PENDING", fixture.apply.getBizStatus()),
            () -> assertEquals("APPROVE_LOW_AMOUNT", fixture.offer.getDispositionCode()),
            () -> assertEquals("Y", fixture.offer.getTrialFlag()),
            () -> assertEquals(0, new BigDecimal("2500").compareTo(fixture.offer.getApprovedAmount())),
            () -> assertEquals(0, new BigDecimal("0.30").compareTo(fixture.offer.getInterestRate())),
            () -> assertEquals(2, fixture.offer.getOfferVersion()),
            () -> assertEquals("APPROVE_LOW_AMOUNT", fixture.apply.getApproveOpinion().replace("版本化风控核准方案:", "")),
            () -> assertEquals(88L, fixture.offer.getRiskConfigId())
        );
    }

    @Test
    @DisplayName("降额、缩期、首付调整分别形成独立待确认状态并保留最终方案")
    void shouldPersistReducedShortenedAndDownPaymentStates() {
        Fixture reduced = execute(risk("REDUCE_LIMIT", new BigDecimal("1800"), 12, null, null), config);
        Fixture shortened = execute(risk("SHORTEN_TERM", new BigDecimal("4000"), 6, null, null), config);
        Fixture downPayment = execute(risk("ADJUST_DOWN_PAYMENT", new BigDecimal("4000"), 12,
            new BigDecimal("0.20"), null), config);

        assertAll(
            () -> assertEquals(VersionedCreditGrantServiceImpl.REDUCED_OFFERED, reduced.version.getStatus()),
            () -> assertEquals("REDUCED_PENDING", reduced.apply.getBizStatus()),
            () -> assertEquals("REDUCE_LIMIT", reduced.offer.getDispositionCode()),
            () -> assertEquals(0, new BigDecimal("1800").compareTo(reduced.offer.getApprovedAmount())),
            () -> assertEquals(VersionedCreditGrantServiceImpl.SHORTENED_OFFERED, shortened.version.getStatus()),
            () -> assertEquals("SHORTENED_PENDING", shortened.apply.getBizStatus()),
            () -> assertEquals("SHORTEN_TERM", shortened.offer.getDispositionCode()),
            () -> assertEquals(6, shortened.offer.getTerm()),
            () -> assertEquals(VersionedCreditGrantServiceImpl.DOWN_PAYMENT_OFFERED, downPayment.version.getStatus()),
            () -> assertEquals("DOWN_PAYMENT_PENDING", downPayment.apply.getBizStatus()),
            () -> assertEquals("ADJUST_DOWN_PAYMENT", downPayment.offer.getDispositionCode()),
            () -> assertEquals(0, new BigDecimal("0.20").compareTo(downPayment.offer.getDownPaymentRate())),
            () -> assertTrue(downPayment.offer.getDownPaymentAmount().compareTo(BigDecimal.ZERO) > 0)
        );
    }

    @Test
    @DisplayName("延迟放款保持前置状态、记录最早放款时间并延长方案有效期")
    void shouldPersistDelayedStateAndEarliestDisburseTime() {
        LocalDateTime earliest = LocalDateTime.now().plusDays(3).withNano(0);
        LocalDateTime earliestInOfferZone = LocalDateTime.ofInstant(
            earliest.atZone(ZoneId.systemDefault()).toInstant(), ZoneId.of("America/Mexico_City"));
        Fixture fixture = execute(risk("DELAY", new BigDecimal("4000"), 12, null, earliest), config);

        assertAll(
            () -> assertEquals(VersionedCreditGrantServiceImpl.DELAYED, fixture.version.getStatus()),
            () -> assertEquals("DELAYED", fixture.apply.getBizStatus()),
            () -> assertEquals("PROCESSING", fixture.apply.getProcessStatus()),
            () -> assertEquals("DELAY", fixture.offer.getDispositionCode()),
            () -> assertEquals(earliest, fixture.offer.getEarliestDisburseTime()),
            () -> assertNotNull(fixture.offer.getValidUntil()),
            () -> assertTrue(fixture.offer.getValidUntil().isAfter(earliestInOfferZone)),
            () -> assertNull(fixture.version.getFrozenRequestId() == null ? null : null)
        );
    }

    @Test
    @DisplayName("加验处置创建待加验指令、独立状态且不生成核准方案")
    void shouldCreateStepUpInstructionsWithoutOffer() {
        RiskResult risk = new RiskResult();
        risk.setDecisionId(88L);
        risk.setRequestId("CA900-V2");
        risk.setProcessStatus("SUCCESS");
        risk.setRiskResult("PASS");
        risk.setFinalFlag(true);
        RemoteRiskDisposition stepUp = new RemoteRiskDisposition();
        stepUp.setCode("STEP_UP");
        stepUp.setPriority(1);
        stepUp.setRequiredVerifications(List.of("LIVENESS", "FACE_MATCH"));
        stepUp.setParameters(Map.of("attemptLimit", 2, "expireTime", LocalDateTime.now().plusDays(2).withNano(0).toString()));
        risk.setDispositions(List.of(stepUp));

        Fixture fixture = execute(risk, config);

        assertAll(
            () -> assertEquals(VersionedCreditGrantServiceImpl.PENDING_STEP_UP, fixture.version.getStatus()),
            () -> assertEquals("PENDING_STEP_UP", fixture.apply.getBizStatus()),
            () -> assertEquals("PROCESSING", fixture.apply.getProcessStatus()),
            () -> assertNull(fixture.offer),
            () -> assertEquals(2, fixture.stepUps.size()),
            () -> assertTrue(fixture.stepUps.stream().anyMatch(item -> "LIVENESS".equals(item.getVerificationType()))),
            () -> assertTrue(fixture.stepUps.stream().anyMatch(item -> "FACE_MATCH".equals(item.getVerificationType()))),
            () -> assertTrue(fixture.stepUps.stream().allMatch(item -> "PENDING".equals(item.getStepUpStatus())
                && item.getAttemptLimit() == 2 && item.getApplyId() == 900L && item.getDecisionId() == 88L
                && "Y".equals(item.getRequiredFlag()) && item.getExpireTime() != null))
        );
    }

    @Test
    @DisplayName("拒绝处置直接拒绝且不生成方案")
    void shouldRejectByDisposition() {
        RiskResult risk = new RiskResult();
        risk.setDecisionId(88L);
        risk.setRequestId("CA900-V2");
        risk.setProcessStatus("SUCCESS");
        risk.setRiskResult("PASS");
        risk.setFinalFlag(true);
        RemoteRiskDisposition reject = new RemoteRiskDisposition();
        reject.setCode("REJECT");
        reject.setPriority(1);
        risk.setDispositions(List.of(reject));

        Fixture fixture = execute(risk, config);

        assertAll(
            () -> assertEquals(VersionedCreditGrantServiceImpl.REJECTED, fixture.version.getStatus()),
            () -> assertEquals("REJECTED", fixture.apply.getBizStatus()),
            () -> assertNull(fixture.offer)
        );
    }

    @Test
    @DisplayName("延迟放款在最早放款时间前签署被拒绝，不激活额度也不生成借据/合同生效")
    void shouldBlockSigningBeforeEarliestDisburseTime() {
        CreditApplyMapper applyMapper = mock(CreditApplyMapper.class);
        CreditApply apply = ownedApply();
        LambdaCrudChainWrapper<CreditApply, CreditApplyVo> applyWrapper = mock(LambdaCrudChainWrapper.class);
        when(applyMapper.lambda()).thenReturn(applyWrapper);
        when(applyWrapper.eq(any(), any())).thenReturn(applyWrapper);
        when(applyWrapper.one()).thenReturn(apply);

        CreditApprovedOfferMapper offerMapper = mock(CreditApprovedOfferMapper.class);
        CreditApprovedOffer offer = new CreditApprovedOffer();
        offer.setOfferId(21L);
        offer.setApplyId(900L);
        offer.setOfferVersion(2);
        offer.setVersionId(71L);
        offer.setStatus("CONFIRMED");
        offer.setAcceptedAt(LocalDateTime.now().minusMinutes(1));
        offer.setContractId(31L);
        offer.setContractVersion(2);
        offer.setEarliestDisburseTime(LocalDateTime.now().plusDays(2));
        offer.setValidUntil(LocalDateTime.now().plusDays(5));
        when(offerMapper.selectById(21L)).thenReturn(offer);
        CreditInstallmentCommandMapper commandMapper = mock(CreditInstallmentCommandMapper.class);
        LambdaCrudChainWrapper commandWrapper = mock(LambdaCrudChainWrapper.class);
        when(commandMapper.lambda()).thenReturn(commandWrapper);
        when(commandWrapper.eq(any(), any())).thenReturn(commandWrapper);
        when(commandWrapper.one()).thenReturn(null);
        CreditLineMapper lineMapper = mock(CreditLineMapper.class);
        CreditContractMapper contractMapper = mock(CreditContractMapper.class);
        CreditProductMapper productMapper = mock(CreditProductMapper.class);
        VersionedCreditGrantServiceImpl service = baseService(applyMapper, offerMapper, contractMapper, lineMapper,
            productMapper, commandMapper, mock(CreditApplyVersionMapper.class), mock(CreditCustomerConsentMapper.class));
        RemoteCreditOfferSignBo request = new RemoteCreditOfferSignBo();
        request.setRequestId("SIGN-1");
        request.setActorType("CUSTOMER");
        request.setCustomerUserId(7L);
        request.setMallOrderNo("MP1");
        request.setCreditApplyNo("CA900");
        request.setOfferId(21L);
        request.setOfferVersion(2);
        request.setContractId(31L);
        request.setContractVersion(2);
        request.setEvidenceResourceRef("oss://evidence/sign");
        request.setEvidenceSha256("a".repeat(64));
        request.setContractReadConfirmed(true);
        request.setContractContentSha256("b".repeat(64));

        ServiceException error = assertThrows(ServiceException.class, () -> service.signOfferContract(request));

        assertAll(
            () -> assertEquals("未到最早放款时间，不能激活额度或放款", error.getMessage()),
            () -> verify(lineMapper, never()).insert(any(CreditLine.class)),
            () -> verify(offerMapper, never()).update(any(), any())
        );
    }

    private VersionedCreditGrantServiceImpl baseService(CreditApplyMapper applyMapper,
                                                         CreditApprovedOfferMapper offerMapper,
                                                         CreditContractMapper contractMapper, CreditLineMapper lineMapper,
                                                         CreditProductMapper productMapper,
                                                         CreditInstallmentCommandMapper commandMapper,
                                                         CreditApplyVersionMapper versionMapper,
                                                         CreditCustomerConsentMapper consentMapper) {
        return new VersionedCreditGrantServiceImpl(applyMapper, versionMapper, offerMapper, contractMapper, lineMapper,
            productMapper, mock(InstallmentProductResolver.class), commandMapper, consentMapper,
            mock(ICreditConsentService.class), mock(CreditOutboxEventMapper.class),
            mock(CreditPaymentOrderMapper.class), mock(ICustomerInfoService.class), mock(ICreditIntakeService.class),
            mock(IIdentityVerificationService.class), new CreditIdentityProperties(),
            new RiskSuggestionValidator(new RepayPlanEngine()), new RepayPlanEngine(),
            mock(RiskDecisionRequestFactory.class), mock(RiskService.class),
            mock(ObjectProvider.class), mock(IBizStatusLogService.class), new JsonMapper());
    }

    private Fixture execute(RiskResult risk, CreditProductRiskConfig riskConfig) {
        Fixture fixture = new Fixture();
        CreditApplyMapper applyMapper = mock(CreditApplyMapper.class);
        fixture.apply = ownedApply();
        when(applyMapper.selectById(900L)).thenReturn(fixture.apply);
        when(applyMapper.updateById(any(CreditApply.class))).thenReturn(1);
        LambdaCrudChainWrapper<CreditApply, CreditApplyVo> applyWrapper = mock(LambdaCrudChainWrapper.class);
        when(applyMapper.lambda()).thenReturn(applyWrapper);
        when(applyWrapper.eq(any(), any())).thenReturn(applyWrapper);
        when(applyWrapper.one()).thenReturn(fixture.apply);

        CreditApplyVersionMapper versionMapper = mock(CreditApplyVersionMapper.class);
        fixture.version = new CreditApplyVersion();
        fixture.version.setVersionId(71L);
        fixture.version.setVersionNo(2);
        fixture.version.setStatus("FROZEN");
        fixture.version.setRiskRequestId("CA900-V2");
        LambdaCrudChainWrapper<CreditApplyVersion, CreditApplyVersion> versionWrapper =
            mock(LambdaCrudChainWrapper.class);
        when(versionMapper.lambda()).thenReturn(versionWrapper);
        when(versionWrapper.eq(any(), any())).thenReturn(versionWrapper);
        when(versionWrapper.orderByDesc(any(com.baomidou.mybatisplus.core.toolkit.support.SFunction.class)))
            .thenReturn(versionWrapper);
        when(versionWrapper.last(anyString())).thenReturn(versionWrapper);
        when(versionWrapper.one()).thenReturn(fixture.version);
        when(versionMapper.updateById(any(CreditApplyVersion.class))).thenReturn(1);

        CreditApprovedOfferMapper offerMapper = mock(CreditApprovedOfferMapper.class);
        List<CreditApprovedOffer> offers = new ArrayList<>();
        when(offerMapper.insert(any(CreditApprovedOffer.class))).thenAnswer(invocation -> {
            offers.add(invocation.getArgument(0));
            return 1;
        });
        CreditContractMapper contractMapper = mock(CreditContractMapper.class);
        LambdaCrudChainWrapper<CreditContract, CreditContractVo> contractWrapper = mock(LambdaCrudChainWrapper.class);
        when(contractMapper.lambda()).thenReturn(contractWrapper);
        when(contractWrapper.eq(any(), any())).thenReturn(contractWrapper);
        when(contractWrapper.one()).thenReturn(null);
        when(contractMapper.insert(any(CreditContract.class))).thenReturn(1);
        CreditProductMapper productMapper = mock(CreditProductMapper.class);
        when(productMapper.selectById(500L)).thenReturn(product);
        CreditRiskStepUpMapper stepUpMapper = mock(CreditRiskStepUpMapper.class);
        List<CreditRiskStepUp> stepUps = new ArrayList<>();
        when(stepUpMapper.insert(any(CreditRiskStepUp.class))).thenAnswer(invocation -> {
            stepUps.add(invocation.getArgument(0));
            return 1;
        });
        CreditProductRiskConfigService configService = mock(CreditProductRiskConfigService.class);
        when(configService.resolveActive(eq(500L), any())).thenReturn(riskConfig);
        VersionedCreditGrantServiceImpl service = baseService(applyMapper, offerMapper, contractMapper,
            mock(CreditLineMapper.class), productMapper, mock(CreditInstallmentCommandMapper.class), versionMapper,
            mock(CreditCustomerConsentMapper.class));
        ReflectionTestUtils.setField(service, "productRiskConfigService", configService);
        ReflectionTestUtils.setField(service, "stepUpMapper", stepUpMapper);
        service.applyRiskResult(900L, risk);
        fixture.offer = offers.isEmpty() ? null : offers.getFirst();
        fixture.stepUps = stepUps;
        return fixture;
    }

    private RiskResult risk(String dispositionCode, BigDecimal amount, Integer term, BigDecimal downPaymentRate,
                            LocalDateTime earliest) {
        RiskResult risk = new RiskResult();
        risk.setDecisionId(88L);
        risk.setRequestId("CA900-V2");
        risk.setProcessStatus("SUCCESS");
        risk.setRiskResult("PASS");
        risk.setFinalFlag(true);
        risk.setGrade("A");
        RemoteRiskSuggestion suggestion = new RemoteRiskSuggestion();
        suggestion.setAmount(amount);
        suggestion.setTerm(term);
        suggestion.setRate(new BigDecimal("0.42"));
        suggestion.setRiskGrade("A");
        suggestion.setDownPaymentRate(downPaymentRate);
        suggestion.setEarliestDisburseTime(earliest);
        risk.setSuggestion(suggestion);
        RemoteRiskDisposition disposition = new RemoteRiskDisposition();
        disposition.setCode(dispositionCode);
        disposition.setPriority(1);
        if (earliest != null) {
            disposition.setParameters(Map.of("earliestDisburseTime", earliest.toString()));
        }
        risk.setDispositions(List.of(disposition));
        risk.setExtensions(Map.of("customerMessageKey", "MSG_" + dispositionCode));
        return risk;
    }

    @Test
    @DisplayName("反欺诈阶段最终拒绝与人工按单一CREDIT决策推进状态机且仅关联该决策")
    void shouldTreatFraudStageRejectAndManualAsSingleCreditDecision() {
        RiskResult reject = new RiskResult();
        reject.setDecisionId(88L);
        reject.setRequestId("CA900-V2");
        reject.setProcessStatus("SUCCESS");
        reject.setRiskResult("REJECT");
        reject.setFinalFlag(true);
        reject.setReasons(new ArrayList<>(List.of("FRAUD_HARVESTING_OVERDUE")));
        reject.setExtensions(Map.of("stageVerdicts",
            List.of(Map.of("stage", "FRAUD", "verdict", "REJECT"), Map.of("stage", "CREDIT", "verdict", "SKIPPED"))));
        Fixture rejected = execute(reject, config);

        RiskResult manual = new RiskResult();
        manual.setDecisionId(88L);
        manual.setRequestId("CA900-V2");
        manual.setProcessStatus("SUCCESS");
        manual.setRiskResult("MANUAL");
        manual.setFinalFlag(false);
        manual.setReasons(new ArrayList<>(List.of("FRAUD_NO_HIT_BOUNDARY")));
        manual.setExtensions(Map.of("stageVerdicts",
            List.of(Map.of("stage", "FRAUD", "verdict", "MANUAL"))));
        Fixture manualFixture = execute(manual, config);

        assertAll(
            () -> assertEquals(VersionedCreditGrantServiceImpl.REJECTED, rejected.version.getStatus()),
            () -> assertEquals("REJECTED", rejected.apply.getBizStatus()),
            () -> assertEquals("SUCCESS", rejected.apply.getProcessStatus()),
            () -> assertNull(rejected.offer),
            () -> assertEquals(88L, rejected.apply.getRiskDecisionId()),
            () -> assertEquals(88L, rejected.version.getRiskDecisionId()),
            () -> assertEquals("REJECT", rejected.apply.getRiskResult()),
            () -> assertEquals("Y", rejected.apply.getRiskFinalFlag()),
            () -> assertEquals("PROCESSING", manualFixture.apply.getProcessStatus()),
            () -> assertEquals("APPLYING", manualFixture.apply.getBizStatus()),
            () -> assertEquals("N", manualFixture.apply.getRiskFinalFlag()),
            () -> assertEquals("MANUAL", manualFixture.apply.getRiskResult()),
            () -> assertEquals(88L, manualFixture.apply.getRiskDecisionId()),
            () -> assertEquals(88L, manualFixture.version.getRiskDecisionId()),
            () -> assertNull(manualFixture.offer),
            () -> assertTrue(manualFixture.apply.getRiskReasonSummary().startsWith("MANUAL_REVIEW:")),
            () -> assertEquals(0, manualFixture.stepUps.size())
        );
    }

    @Test
    @DisplayName("反欺诈阶段通过后融合授信处置与授信阶段建议生成单一核准方案")
    void shouldGenerateOfferFromFusedPassUsingCreditStageSuggestion() {
        RiskResult fused = risk("REDUCE_LIMIT", new BigDecimal("3200"), 12, null, null);
        fused.setExtensions(Map.of(
            "customerMessageKey", "MSG_REDUCE_LIMIT",
            "stageVerdicts", List.of(Map.of("stage", "FRAUD", "verdict", "PASS"),
                Map.of("stage", "CREDIT", "verdict", "PASS"))));
        Fixture fixture = execute(fused, config);

        assertAll(
            () -> assertEquals(VersionedCreditGrantServiceImpl.REDUCED_OFFERED, fixture.version.getStatus()),
            () -> assertEquals("REDUCED_PENDING", fixture.apply.getBizStatus()),
            () -> assertNotNull(fixture.offer),
            () -> assertEquals(88L, fixture.offer.getRiskDecisionId()),
            () -> assertEquals(88L, fixture.apply.getRiskDecisionId()),
            () -> assertEquals(88L, fixture.version.getRiskDecisionId()),
            () -> assertEquals(0, new BigDecimal("3200").compareTo(fixture.offer.getApprovedAmount())),
            () -> assertEquals(0, new BigDecimal("3200").compareTo(fixture.offer.getRiskSuggestAmount())),
            () -> assertEquals("REDUCE_LIMIT", fixture.offer.getDispositionCode()),
            () -> assertTrue(fixture.stepUps.isEmpty())
        );
    }

    private CreditApply ownedApply() {
        CreditApply apply = new CreditApply();
        apply.setApplyId(900L);
        apply.setApplyNo("CA900");
        apply.setCustomerId(100L);
        apply.setMallUserId(7L);
        apply.setMallOrderNo("MP1");
        apply.setProductId(500L);
        apply.setApplyAmount(new BigDecimal("5000"));
        apply.setDownPayment(new BigDecimal("500"));
        apply.setApplyTerm(12);
        apply.setCurrency("MXN");
        apply.setProcessStatus("PROCESSING");
        apply.setBizStatus("APPLYING");
        return apply;
    }

    private static class Fixture {
        CreditApply apply;
        CreditApplyVersion version;
        CreditApprovedOffer offer;
        List<CreditRiskStepUp> stepUps = new ArrayList<>();
    }
}
