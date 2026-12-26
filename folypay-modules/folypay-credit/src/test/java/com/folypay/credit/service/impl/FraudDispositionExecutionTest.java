package com.folypay.credit.service.impl;

import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.mybatis.core.mapper.LambdaCrudChainWrapper;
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
import com.folypay.credit.domain.CreditRiskAction;
import com.folypay.credit.domain.CreditRiskStepUp;
import com.folypay.credit.domain.vo.CreditApplyVo;
import com.folypay.credit.domain.vo.CreditContractVo;
import com.folypay.credit.mapper.CreditApplyMapper;
import com.folypay.credit.mapper.CreditApplyVersionMapper;
import com.folypay.credit.mapper.CreditApprovedOfferMapper;
import com.folypay.credit.mapper.CreditContractMapper;
import com.folypay.credit.mapper.CreditCustomerConsentMapper;
import com.folypay.credit.mapper.CreditInstallmentCommandMapper;
import com.folypay.credit.mapper.CreditLineMapper;
import com.folypay.credit.mapper.CreditOutboxEventMapper;
import com.folypay.credit.mapper.CreditPaymentOrderMapper;
import com.folypay.credit.mapper.CreditProductMapper;
import com.folypay.credit.mapper.CreditRiskActionMapper;
import com.folypay.credit.mapper.CreditRiskStepUpMapper;
import com.folypay.credit.service.CreditProductRiskConfigService;
import com.folypay.credit.service.FraudDispositionReceiptService;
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
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.test.util.ReflectionTestUtils;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@DisplayName("欺诈分层处置梯队端到端执行与回执：加验、转人工、试放、降额、缩期、延迟、拒绝、整团降级与失败恢复")
class FraudDispositionExecutionTest {

    private static final long APPLY_ID = 900L;
    private static final long DECISION_ID = 88L;
    private static final String REQUEST_ID = "CA900-V2";

    private final JsonMapper jsonMapper = JsonMapper.builder().build();

    @BeforeEach
    void setUp() {
        // 每个测试构建独立 fixture
    }

    @Test
    @DisplayName("仅设备风险或仅共享关系节点优先加验且不直接拒绝")
    void shouldExecuteReversibleStepUpInsteadOfReject() {
        GrantFixture fixture = new GrantFixture();
        RiskResult risk = risk("MANUAL", false);
        risk.getDispositions().add(disposition("STEP_UP", 10,
            Map.of("attemptLimit", 2), List.of("LIVENESS", "FACE_MATCH")));

        fixture.apply(risk);

        CreditRiskAction stepUpReceipt = fixture.receipt("STEP_UP", 10);
        assertAll(
            () -> assertEquals(VersionedCreditGrantServiceImpl.PENDING_STEP_UP, fixture.version.getStatus()),
            () -> assertEquals("PENDING_STEP_UP", fixture.apply.getBizStatus()),
            () -> assertNull(fixture.offer()),
            () -> assertEquals(2, fixture.stepUps.size()),
            () -> assertTrue(fixture.stepUps.stream().anyMatch(item -> "LIVENESS".equals(item.getVerificationType()))),
            () -> assertTrue(fixture.stepUps.stream().anyMatch(item -> "FACE_MATCH".equals(item.getVerificationType()))),
            () -> assertTrue(fixture.stepUps.stream().allMatch(item -> "PENDING".equals(item.getStepUpStatus())
                && Integer.valueOf(2).equals(item.getAttemptLimit()))),
            () -> assertNotNull(stepUpReceipt),
            () -> assertEquals("SUCCESS", stepUpReceipt.getActionStatus()),
            () -> assertEquals("PENDING_STEP_UP",
                fixture.structured(stepUpReceipt).get("state")),
            () -> assertEquals(List.of("LIVENESS", "FACE_MATCH"),
                fixture.structured(stepUpReceipt).get("verificationTypes")),
            () -> assertNull(fixture.receipt("REJECT", 1)),
            () -> assertFalse(fixture.receipts.values().stream()
                .anyMatch(item -> "REJECT".equals(item.getActionType())))
        );

        fixture.apply(risk);
        assertEquals(2, fixture.stepUps.size());
        assertEquals(stepUpReceipt.getReceiptNo(), fixture.receipt("STEP_UP", 10).getReceiptNo());
    }

    @Test
    @DisplayName("团伙核心拒绝而边缘节点整团降级并进入挑战加验流程")
    void shouldUseDifferentDispositionsForGangCoreAndEdge() {
        GrantFixture coreFixture = new GrantFixture();
        RiskResult core = risk("REJECT", true);
        core.getDispositions().add(disposition("REJECT", 1, Map.of(), List.of()));
        coreFixture.apply(core);

        CreditRiskAction coreReceipt = coreFixture.receipt("REJECT", 1);
        assertAll(
            () -> assertEquals(VersionedCreditGrantServiceImpl.REJECTED, coreFixture.version.getStatus()),
            () -> assertEquals("REJECTED", coreFixture.apply.getBizStatus()),
            () -> assertNull(coreFixture.offer()),
            () -> assertNotNull(coreReceipt),
            () -> assertEquals("SUCCESS", coreReceipt.getActionStatus()),
            () -> assertEquals("REJECTED", coreFixture.structured(coreReceipt).get("state")),
            () -> assertTrue(coreFixture.stepUps.isEmpty())
        );

        GrantFixture edgeFixture = new GrantFixture();
        RiskResult edge = risk("MANUAL", false);
        edge.getDispositions().add(disposition("STEP_UP", 10,
            Map.of("attemptLimit", 2), List.of("LIVENESS", "FACE_MATCH")));
        edge.getDispositions().add(disposition("GANG_DOWNGRADE", 20,
            Map.of("amountRatio", new BigDecimal("0.30"), "maxTerm", 6, "challengeFlow", true), List.of()));
        edgeFixture.apply(edge);

        CreditRiskAction gangReceipt = edgeFixture.receipt("GANG_DOWNGRADE", 20);
        assertAll(
            () -> assertEquals(VersionedCreditGrantServiceImpl.PENDING_STEP_UP, edgeFixture.version.getStatus()),
            () -> assertEquals("PENDING_STEP_UP", edgeFixture.apply.getBizStatus()),
            () -> assertNull(edgeFixture.offer()),
            () -> assertEquals(2, edgeFixture.stepUps.size()),
            () -> assertNotNull(edgeFixture.receipt("STEP_UP", 10)),
            () -> assertEquals("SUCCESS", edgeFixture.receipt("STEP_UP", 10).getActionStatus()),
            () -> assertNotNull(gangReceipt),
            () -> assertEquals("SUCCESS", gangReceipt.getActionStatus()),
            () -> assertEquals("PENDING_CHALLENGE", edgeFixture.structured(gangReceipt).get("state")),
            () -> assertTrue(edgeFixture.structured(gangReceipt).containsKey("parameters")),
            () -> assertNull(edgeFixture.receipt("REJECT", 1))
        );

        GrantFixture downgradeFixture = new GrantFixture();
        RiskResult downgrade = offerRisk(new BigDecimal("5000"), 12);
        downgrade.getDispositions().add(disposition("GANG_DOWNGRADE", 10,
            Map.of("amountRatio", new BigDecimal("0.30"), "maxTerm", 6), List.of()));
        downgrade.getDispositions().add(disposition("SHORTEN_TERM", 20, Map.of("term", 6), List.of()));
        downgradeFixture.apply(downgrade);

        CreditApprovedOffer offer = downgradeFixture.offer();
        CreditRiskAction downgradeReceipt = downgradeFixture.receipt("GANG_DOWNGRADE", 10);
        assertAll(
            () -> assertNotNull(offer),
            () -> assertEquals(VersionedCreditGrantServiceImpl.SHORTENED_OFFERED, downgradeFixture.version.getStatus()),
            () -> assertEquals(0, new BigDecimal("1500").compareTo(offer.getApprovedAmount())),
            () -> assertEquals(6, offer.getTerm()),
            () -> assertEquals("GANG_DOWNGRADE", offer.getDispositionCode()),
            () -> assertNotNull(downgradeReceipt),
            () -> assertEquals("SUCCESS", downgradeReceipt.getActionStatus()),
            () -> assertEquals(0, new BigDecimal("1500").compareTo(downgradeReceipt.getAdjustedAmount())),
            () -> assertEquals(6, downgradeReceipt.getAdjustedTerm()),
            () -> assertEquals("SUCCESS", downgradeFixture.receipt("SHORTEN_TERM", 20).getActionStatus())
        );
    }

    @Test
    @DisplayName("低额试放、缩期、降额与延迟放款形成独立状态和成功回执")
    void shouldExecuteTrialReduceShortenAndDelayWithReceipts() {
        GrantFixture trialFixture = new GrantFixture();
        RiskResult trial = offerRisk(new BigDecimal("3000"), 6);
        trial.getDispositions().add(disposition("APPROVE_LOW_AMOUNT", 10,
            Map.of("amount", new BigDecimal("3000"), "term", 6), List.of()));
        trial.getDispositions().add(disposition("SHORTEN_TERM", 20, Map.of("term", 6), List.of()));
        trialFixture.apply(trial);

        CreditRiskAction trialReceipt = trialFixture.receipt("APPROVE_LOW_AMOUNT", 10);
        CreditRiskAction shortenReceipt = trialFixture.receipt("SHORTEN_TERM", 20);
        assertAll(
            () -> assertEquals(VersionedCreditGrantServiceImpl.TRIAL_OFFERED, trialFixture.version.getStatus()),
            () -> assertEquals("TRIAL_PENDING", trialFixture.apply.getBizStatus()),
            () -> assertEquals("Y", trialFixture.offer().getTrialFlag()),
            () -> assertEquals(0, new BigDecimal("3000").compareTo(trialFixture.offer().getApprovedAmount())),
            () -> assertEquals(6, trialFixture.offer().getTerm()),
            () -> assertEquals("SUCCESS", trialReceipt.getActionStatus()),
            () -> assertEquals(0, new BigDecimal("5000").compareTo(trialReceipt.getPreviousAmount())),
            () -> assertEquals(0, new BigDecimal("3000").compareTo(trialReceipt.getAdjustedAmount())),
            () -> assertEquals(Integer.valueOf(12), trialReceipt.getPreviousTerm()),
            () -> assertEquals(Integer.valueOf(6), trialReceipt.getAdjustedTerm()),
            () -> assertEquals("SUCCESS", shortenReceipt.getActionStatus()),
            () -> assertEquals(Integer.valueOf(6), shortenReceipt.getAdjustedTerm())
        );

        GrantFixture reducedFixture = new GrantFixture();
        RiskResult reduced = offerRisk(new BigDecimal("4000"), 12);
        reduced.getDispositions().add(disposition("REDUCE_LIMIT", 20,
            Map.of("amount", new BigDecimal("4000"), "term", 12), List.of()));
        reducedFixture.apply(reduced);
        assertAll(
            () -> assertEquals(VersionedCreditGrantServiceImpl.REDUCED_OFFERED, reducedFixture.version.getStatus()),
            () -> assertEquals("REDUCED_PENDING", reducedFixture.apply.getBizStatus()),
            () -> assertEquals(0, new BigDecimal("4000").compareTo(reducedFixture.offer().getApprovedAmount())),
            () -> assertEquals("SUCCESS", reducedFixture.receipt("REDUCE_LIMIT", 20).getActionStatus()),
            () -> assertEquals(0, new BigDecimal("4000").compareTo(
                reducedFixture.receipt("REDUCE_LIMIT", 20).getAdjustedAmount()))
        );

        GrantFixture delayFixture = new GrantFixture();
        RiskResult delayed = offerRisk(new BigDecimal("4000"), 12);
        delayed.getDispositions().add(disposition("REDUCE_LIMIT", 20,
            Map.of("amount", new BigDecimal("4000"), "term", 12), List.of()));
        delayed.getDispositions().add(disposition("DELAY", 30, Map.of("delayDays", 1), List.of()));
        delayFixture.apply(delayed);

        CreditRiskAction delayReceipt = delayFixture.receipt("DELAY", 30);
        assertAll(
            () -> assertEquals(VersionedCreditGrantServiceImpl.DELAYED, delayFixture.version.getStatus()),
            () -> assertEquals("DELAYED", delayFixture.apply.getBizStatus()),
            () -> assertEquals("PROCESSING", delayFixture.apply.getProcessStatus()),
            () -> assertNotNull(delayFixture.offer().getEarliestDisburseTime()),
            () -> assertTrue(delayFixture.offer().getEarliestDisburseTime().isAfter(LocalDateTime.now())),
            () -> assertEquals("SUCCESS", delayFixture.receipt("REDUCE_LIMIT", 20).getActionStatus()),
            () -> assertNotNull(delayReceipt),
            () -> assertEquals("SUCCESS", delayReceipt.getActionStatus()),
            () -> assertNotNull(delayReceipt.getEarliestDisburseTime()),
            () -> assertTrue(delayReceipt.getEarliestDisburseTime().isAfter(LocalDateTime.now()))
        );
    }

    @Test
    @DisplayName("转人工处置保留待人工状态并生成成功交接回执")
    void shouldExecuteManualReviewHandoffWithReceipt() {
        GrantFixture explicitFixture = new GrantFixture();
        RiskResult explicit = risk("MANUAL", false);
        explicit.getDispositions().add(disposition("MANUAL_REVIEW", 10, Map.of(), List.of()));
        explicitFixture.apply(explicit);

        CreditRiskAction explicitReceipt = explicitFixture.receipt("MANUAL_REVIEW", 10);
        assertAll(
            () -> assertEquals("FROZEN", explicitFixture.version.getStatus()),
            () -> assertEquals("PROCESSING", explicitFixture.apply.getProcessStatus()),
            () -> assertEquals("APPLYING", explicitFixture.apply.getBizStatus()),
            () -> assertTrue(explicitFixture.apply.getRiskReasonSummary().startsWith("MANUAL_REVIEW:")),
            () -> assertNull(explicitFixture.offer()),
            () -> assertNotNull(explicitReceipt),
            () -> assertEquals("SUCCESS", explicitReceipt.getActionStatus()),
            () -> assertEquals("PENDING_MANUAL_REVIEW", explicitFixture.structured(explicitReceipt).get("state"))
        );

        GrantFixture implicitFixture = new GrantFixture();
        implicitFixture.apply(risk("MANUAL", false));
        CreditRiskAction implicitReceipt = implicitFixture.receipt("MANUAL_REVIEW", 10);
        assertAll(
            () -> assertNotNull(implicitReceipt),
            () -> assertEquals("SUCCESS", implicitReceipt.getActionStatus()),
            () -> assertTrue(implicitFixture.apply.getRiskReasonSummary().startsWith("MANUAL_REVIEW:"))
        );
    }

    @Test
    @DisplayName("加验或降额执行失败保留失败证据，重试恢复前不伪报成功")
    void shouldRecordFailureAndRecoverWithoutFalseSuccess() {
        GrantFixture stepUpFixture = new GrantFixture();
        stepUpFixture.failStepUp = true;
        RiskResult edge = risk("MANUAL", false);
        edge.getDispositions().add(disposition("STEP_UP", 10,
            Map.of("attemptLimit", 2), List.of("LIVENESS", "FACE_MATCH")));
        edge.getDispositions().add(disposition("GANG_DOWNGRADE", 20,
            Map.of("amountRatio", new BigDecimal("0.30"), "maxTerm", 6, "challengeFlow", true), List.of()));

        stepUpFixture.apply(edge);

        CreditRiskAction firstStepUp = stepUpFixture.receipt("STEP_UP", 10);
        CreditRiskAction firstGang = stepUpFixture.receipt("GANG_DOWNGRADE", 20);
        assertAll(
            () -> assertEquals("FROZEN", stepUpFixture.version.getStatus()),
            () -> assertEquals("PROCESSING", stepUpFixture.apply.getProcessStatus()),
            () -> assertEquals("APPLYING", stepUpFixture.apply.getBizStatus()),
            () -> assertTrue(stepUpFixture.apply.getRiskReasonSummary().startsWith("DISPOSITION_RECOVERY:")),
            () -> assertTrue(stepUpFixture.stepUps.isEmpty()),
            () -> assertNull(stepUpFixture.offer()),
            () -> assertNotNull(firstStepUp),
            () -> assertEquals("FAILED", firstStepUp.getActionStatus()),
            () -> assertFalse("SUCCESS".equals(firstStepUp.getActionStatus())),
            () -> assertTrue(firstStepUp.getRejectReason().contains("加验指令执行失败")),
            () -> assertEquals("FAILED", firstGang.getActionStatus()),
            () -> assertTrue(stepUpFixture.receipts.values().stream()
                .noneMatch(item -> "SUCCESS".equals(item.getActionStatus())))
        );

        stepUpFixture.apply(edge);
        assertEquals("FAILED", stepUpFixture.receipt("STEP_UP", 10).getActionStatus());
        assertTrue(stepUpFixture.stepUps.isEmpty());

        stepUpFixture.failStepUp = false;
        stepUpFixture.apply(edge);

        CreditRiskAction recoveredStepUp = stepUpFixture.receipt("STEP_UP", 10);
        CreditRiskAction recoveredGang = stepUpFixture.receipt("GANG_DOWNGRADE", 20);
        assertAll(
            () -> assertEquals(VersionedCreditGrantServiceImpl.PENDING_STEP_UP, stepUpFixture.version.getStatus()),
            () -> assertEquals("PENDING_STEP_UP", stepUpFixture.apply.getBizStatus()),
            () -> assertEquals(2, stepUpFixture.stepUps.size()),
            () -> assertEquals("SUCCESS", recoveredStepUp.getActionStatus()),
            () -> assertEquals(firstStepUp.getReceiptNo(), recoveredStepUp.getReceiptNo()),
            () -> assertEquals("SUCCESS", recoveredGang.getActionStatus()),
            () -> assertNull(recoveredStepUp.getRejectReason())
        );

        GrantFixture offerFixture = new GrantFixture();
        offerFixture.failOfferInsert = true;
        RiskResult reduced = offerRisk(new BigDecimal("4000"), 12);
        reduced.getDispositions().add(disposition("REDUCE_LIMIT", 20,
            Map.of("amount", new BigDecimal("4000"), "term", 12), List.of()));
        offerFixture.apply(reduced);

        CreditRiskAction failedReduce = offerFixture.receipt("REDUCE_LIMIT", 20);
        assertAll(
            () -> assertEquals(VersionedCreditGrantServiceImpl.BLOCKED, offerFixture.version.getStatus()),
            () -> assertEquals("FAIL", offerFixture.apply.getProcessStatus()),
            () -> assertEquals("APPLYING", offerFixture.apply.getBizStatus()),
            () -> assertNull(offerFixture.offer()),
            () -> assertNotNull(failedReduce),
            () -> assertEquals("FAILED", failedReduce.getActionStatus()),
            () -> assertTrue(failedReduce.getRejectReason().contains("授信处置执行失败")),
            () -> assertEquals("RECOVERY_REQUIRED", offerFixture.structured(failedReduce).get("state"))
        );

        GrantFixture delayFixture = new GrantFixture();
        RiskResult missingDelay = offerRisk(new BigDecimal("4000"), 12);
        missingDelay.getDispositions().add(disposition("DELAY", 30, Map.of(), List.of()));
        delayFixture.apply(missingDelay);

        CreditRiskAction failedDelay = delayFixture.receipt("DELAY", 30);
        assertAll(
            () -> assertEquals(VersionedCreditGrantServiceImpl.BLOCKED, delayFixture.version.getStatus()),
            () -> assertNotNull(failedDelay),
            () -> assertEquals("FAILED", failedDelay.getActionStatus()),
            () -> assertTrue(failedDelay.getRejectReason().contains("延迟放款处置缺少最早放款时间")),
            () -> assertNull(delayFixture.offer())
        );
    }

    private RiskResult risk(String result, boolean finalFlag) {
        RiskResult risk = new RiskResult();
        risk.setDecisionId(DECISION_ID);
        risk.setRequestId(REQUEST_ID);
        risk.setProcessStatus("SUCCESS");
        risk.setRiskResult(result);
        risk.setFinalFlag(finalFlag);
        risk.setGrade("A");
        return risk;
    }

    private RiskResult offerRisk(BigDecimal amount, Integer term) {
        RiskResult risk = risk("PASS", true);
        RemoteRiskSuggestion suggestion = new RemoteRiskSuggestion();
        suggestion.setAmount(amount);
        suggestion.setTerm(term);
        suggestion.setRate(new BigDecimal("0.42"));
        suggestion.setRiskGrade("A");
        risk.setSuggestion(suggestion);
        return risk;
    }

    private RemoteRiskDisposition disposition(String code, int priority, Map<String, Object> parameters,
                                              List<String> requiredVerifications) {
        RemoteRiskDisposition disposition = new RemoteRiskDisposition();
        disposition.setCode(code);
        disposition.setPriority(priority);
        disposition.setParameters(new LinkedHashMap<>(parameters));
        disposition.setRequiredVerifications(new ArrayList<>(requiredVerifications));
        return disposition;
    }

    private final class GrantFixture {
        final CreditProduct product;
        final CreditProductRiskConfig config;
        final CreditApply apply;
        final CreditApplyVersion version;
        final List<CreditApprovedOffer> offers = new ArrayList<>();
        final List<CreditRiskStepUp> stepUps = new ArrayList<>();
        final Map<String, CreditRiskAction> receipts = new ConcurrentHashMap<>();
        final FraudDispositionReceiptService receiptService;
        final VersionedCreditGrantServiceImpl service;
        boolean failStepUp;
        boolean failOfferInsert;

        GrantFixture() {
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

            apply = new CreditApply();
            apply.setApplyId(APPLY_ID);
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

            version = new CreditApplyVersion();
            version.setVersionId(71L);
            version.setVersionNo(2);
            version.setStatus("FROZEN");
            version.setRiskRequestId(REQUEST_ID);

            CreditApplyMapper applyMapper = mock(CreditApplyMapper.class);
            when(applyMapper.selectById(APPLY_ID)).thenReturn(apply);
            when(applyMapper.updateById(any(CreditApply.class))).thenReturn(1);
            LambdaCrudChainWrapper<CreditApply, CreditApplyVo> applyWrapper = mock(LambdaCrudChainWrapper.class);
            when(applyMapper.lambda()).thenReturn(applyWrapper);
            when(applyWrapper.eq(any(), any())).thenReturn(applyWrapper);
            when(applyWrapper.one()).thenReturn(apply);

            CreditApplyVersionMapper versionMapper = mock(CreditApplyVersionMapper.class);
            LambdaCrudChainWrapper<CreditApplyVersion, CreditApplyVersion> versionWrapper =
                mock(LambdaCrudChainWrapper.class);
            when(versionMapper.lambda()).thenReturn(versionWrapper);
            when(versionWrapper.eq(any(), any())).thenReturn(versionWrapper);
            when(versionWrapper.orderByDesc(any(com.baomidou.mybatisplus.core.toolkit.support.SFunction.class)))
                .thenReturn(versionWrapper);
            when(versionWrapper.last(anyString())).thenReturn(versionWrapper);
            when(versionWrapper.one()).thenReturn(version);
            when(versionMapper.updateById(any(CreditApplyVersion.class))).thenReturn(1);

            CreditApprovedOfferMapper offerMapper = mock(CreditApprovedOfferMapper.class);
            when(offerMapper.insert(any(CreditApprovedOffer.class))).thenAnswer(invocation -> {
                if (failOfferInsert) {
                    throw new ServiceException("offer insert failed");
                }
                offers.add(invocation.getArgument(0));
                return 1;
            });

            CreditContractMapper contractMapper = mock(CreditContractMapper.class);
            LambdaCrudChainWrapper<CreditContract, CreditContractVo> contractWrapper =
                mock(LambdaCrudChainWrapper.class);
            when(contractMapper.lambda()).thenReturn(contractWrapper);
            when(contractWrapper.eq(any(), any())).thenReturn(contractWrapper);
            when(contractWrapper.one()).thenReturn(null);
            when(contractMapper.selectById(any())).thenReturn(null);
            when(contractMapper.insert(any(CreditContract.class))).thenReturn(1);

            CreditProductMapper productMapper = mock(CreditProductMapper.class);
            when(productMapper.selectById(500L)).thenReturn(product);

            CreditRiskStepUpMapper stepUpMapper = mock(CreditRiskStepUpMapper.class);
            when(stepUpMapper.selectByRequestId(anyString())).thenAnswer(invocation -> stepUps.stream()
                .filter(item -> invocation.getArgument(0, String.class).equals(item.getRequestId()))
                .findFirst().orElse(null));
            when(stepUpMapper.insert(any(CreditRiskStepUp.class))).thenAnswer(invocation -> {
                if (failStepUp) {
                    throw new ServiceException("加验供应商不可用");
                }
                stepUps.add(invocation.getArgument(0));
                return 1;
            });

            CreditProductRiskConfigService configService = mock(CreditProductRiskConfigService.class);
            when(configService.resolveActive(eq(500L), any())).thenReturn(config);

            CreditRiskActionMapper actionMapper = mock(CreditRiskActionMapper.class);
            when(actionMapper.selectByRequestId(anyString())).thenAnswer(invocation ->
                receipts.get(invocation.getArgument(0, String.class)));
            when(actionMapper.insert(any(CreditRiskAction.class))).thenAnswer(invocation -> {
                CreditRiskAction action = invocation.getArgument(0);
                receipts.put(action.getActionRequestId(), action);
                return 1;
            });
            when(actionMapper.updateById(any(CreditRiskAction.class))).thenAnswer(invocation -> {
                CreditRiskAction action = invocation.getArgument(0);
                receipts.put(action.getActionRequestId(), action);
                return 1;
            });
            receiptService = new FraudDispositionReceiptService(actionMapper, jsonMapper);

            service = new VersionedCreditGrantServiceImpl(applyMapper, versionMapper, offerMapper, contractMapper,
                mock(CreditLineMapper.class), productMapper, mock(InstallmentProductResolver.class),
                mock(CreditInstallmentCommandMapper.class), mock(CreditCustomerConsentMapper.class),
                mock(ICreditConsentService.class), mock(CreditOutboxEventMapper.class),
                mock(CreditPaymentOrderMapper.class), mock(ICustomerInfoService.class),
                mock(ICreditIntakeService.class), mock(IIdentityVerificationService.class),
                new CreditIdentityProperties(), new RiskSuggestionValidator(new RepayPlanEngine()),
                new RepayPlanEngine(), mock(RiskDecisionRequestFactory.class), mock(RiskService.class),
                mock(ObjectProvider.class), mock(IBizStatusLogService.class), jsonMapper);
            ReflectionTestUtils.setField(service, "productRiskConfigService", configService);
            ReflectionTestUtils.setField(service, "stepUpMapper", stepUpMapper);
            ReflectionTestUtils.setField(service, "dispositionReceiptService", receiptService);
        }

        void apply(RiskResult risk) {
            service.applyRiskResult(APPLY_ID, risk);
        }

        CreditApprovedOffer offer() {
            return offers.isEmpty() ? null : offers.getFirst();
        }

        CreditRiskAction receipt(String code, int priority) {
            return receiptService.query(receiptService.requestId(DECISION_ID, APPLY_ID, code, priority));
        }

        @SuppressWarnings("unchecked")
        Map<String, Object> structured(CreditRiskAction action) {
            if (action == null || action.getStructuredResult() == null) {
                return Map.of();
            }
            return jsonMapper.readValue(action.getStructuredResult(), new TypeReference<Map<String, Object>>() {
            });
        }
    }
}
