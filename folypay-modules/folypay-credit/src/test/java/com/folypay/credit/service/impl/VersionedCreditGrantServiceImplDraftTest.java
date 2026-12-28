package com.folypay.credit.service.impl;

import com.folypay.common.mybatis.core.mapper.LambdaCrudChainWrapper;
import com.folypay.common.core.exception.ServiceException;
import com.folypay.credit.api.domain.RemoteCreditDraftCreateBo;
import com.folypay.credit.api.domain.RemoteCreditDraftSaveBo;
import com.folypay.credit.api.domain.RemoteCreditDraftVo;
import com.folypay.credit.api.domain.RemoteCreditFormalSubmitBo;
import com.folypay.credit.api.domain.RemoteCreditGrantStateVo;
import com.folypay.credit.api.domain.RemoteCreditOfferRenewBo;
import com.folypay.credit.api.domain.RemoteCreditOfferSignBo;
import com.folypay.credit.api.domain.RemoteCreditVersionVo;
import com.folypay.credit.api.domain.RemoteRepayScheduleVo;
import com.folypay.credit.api.domain.apply.ApplyHeader;
import com.folypay.credit.api.domain.apply.ApplyInfo;
import com.folypay.credit.api.domain.apply.CustomerBasicInfo;
import com.folypay.credit.api.domain.apply.ConsentInfo;
import com.folypay.credit.api.domain.apply.RemoteApplyMessage;
import com.folypay.credit.config.properties.CreditIdentityProperties;
import com.folypay.credit.core.InstallmentProductResolver;
import com.folypay.credit.core.RepayPlanEngine;
import com.folypay.credit.core.RiskDecisionRequestFactory;
import com.folypay.credit.core.RepayPlanResult;
import com.folypay.credit.core.contract.MexicanInstallmentContractRenderer;
import com.folypay.credit.core.RiskResult;
import com.folypay.credit.core.RiskService;
import com.folypay.credit.core.RiskSuggestionValidator;
import com.folypay.credit.domain.CreditApply;
import com.folypay.credit.domain.CreditApplyVersion;
import com.folypay.credit.domain.CreditApprovedOffer;
import com.folypay.credit.domain.CreditContract;
import com.folypay.credit.domain.CreditCustomerConsent;
import com.folypay.credit.domain.CreditInstallmentCommand;
import com.folypay.credit.domain.CreditLine;
import com.folypay.credit.domain.CreditProduct;
import com.folypay.credit.domain.CreditProductRiskConfig;
import com.folypay.credit.mapper.CreditCustomerFinanceMapper;
import com.folypay.credit.service.CreditProductRiskConfigService;
import com.folypay.risk.api.domain.RemoteRiskDisposition;
import com.folypay.risk.api.domain.RemoteRiskSuggestion;
import org.springframework.test.util.ReflectionTestUtils;
import java.util.Map;
import com.folypay.credit.domain.CustomerInfo;
import com.folypay.credit.domain.vo.CreditApplyVo;
import com.folypay.credit.domain.vo.CreditContractVo;
import com.folypay.credit.domain.vo.CreditCustomerConsentVo;
import com.folypay.credit.domain.vo.CreditInstallmentCommandVo;
import com.folypay.credit.domain.vo.CreditLineVo;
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
import com.folypay.credit.service.IBizStatusLogService;
import com.folypay.credit.service.ICreditConsentService;
import com.folypay.credit.service.ICreditIntakeService;
import com.folypay.credit.service.ICustomerInfoService;
import com.folypay.credit.service.IIdentityVerificationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.factory.ObjectProvider;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class VersionedCreditGrantServiceImplDraftTest {

    @Mock
    private CreditApplyMapper applyMapper;
    @Mock
    private CreditApplyVersionMapper versionMapper;
    @Mock
    private CreditApprovedOfferMapper offerMapper;
    @Mock
    private CreditContractMapper contractMapper;
    @Mock
    private CreditLineMapper lineMapper;
    @Mock
    private CreditProductMapper productMapper;
    @Mock
    private InstallmentProductResolver installmentProductResolver;
    @Mock
    private CreditInstallmentCommandMapper commandMapper;
    @Mock
    private CreditCustomerConsentMapper consentMapper;
    @Mock
    private ICreditConsentService consentService;
    @Mock
    private CreditOutboxEventMapper outboxMapper;
    @Mock
    private CreditPaymentOrderMapper paymentOrderMapper;
    @Mock
    private ICustomerInfoService customerInfoService;
    @Mock
    private ICreditIntakeService intakeService;
    @Mock
    private IIdentityVerificationService identityService;
    @Mock
    private RiskSuggestionValidator suggestionValidator;
    @Mock
    private RepayPlanEngine repayPlanEngine;
    @Mock
    private RiskDecisionRequestFactory requestFactory;
    @Mock
    private RiskService riskService;
    @Mock
    private ObjectProvider<CreditRiskDecisionService> riskDecisionProvider;
    @Mock
    private IBizStatusLogService bizStatusLogService;
    @Mock
    private LambdaCrudChainWrapper<CreditApplyVersion, CreditApplyVersion> versionWrapper;
    @Mock
    private LambdaCrudChainWrapper<CreditApply, CreditApplyVo> applyWrapper;
    @Mock
    private LambdaCrudChainWrapper<CreditApprovedOffer, CreditApprovedOffer> offerWrapper;
    @Mock
    private LambdaCrudChainWrapper<CreditLine, CreditLineVo> lineWrapper;
    @Mock
    private LambdaCrudChainWrapper<CreditContract, CreditContractVo> contractWrapper;
    @Mock
    private LambdaCrudChainWrapper<CreditCustomerConsent, CreditCustomerConsentVo> consentWrapper;
    @Mock
    private LambdaCrudChainWrapper<CreditInstallmentCommand, CreditInstallmentCommandVo> commandWrapper;

    private VersionedCreditGrantServiceImpl service;

    @BeforeEach
    void setUp() {
        com.baomidou.mybatisplus.core.metadata.TableInfoHelper.initTableInfo(
            new org.apache.ibatis.builder.MapperBuilderAssistant(
                new com.baomidou.mybatisplus.core.MybatisConfiguration(), ""), CreditApprovedOffer.class);
        com.baomidou.mybatisplus.core.metadata.TableInfoHelper.initTableInfo(
            new org.apache.ibatis.builder.MapperBuilderAssistant(
                new com.baomidou.mybatisplus.core.MybatisConfiguration(), ""), CreditContract.class);
        service = new VersionedCreditGrantServiceImpl(applyMapper, versionMapper, offerMapper, contractMapper,
            lineMapper, productMapper, installmentProductResolver, commandMapper, consentMapper, consentService,
            outboxMapper, paymentOrderMapper, customerInfoService, intakeService, identityService, new CreditIdentityProperties(),
            suggestionValidator, repayPlanEngine, requestFactory, riskService, riskDecisionProvider,
            bizStatusLogService, new JsonMapper());
        lenient().when(versionMapper.lambda()).thenReturn(versionWrapper);
        lenient().when(versionWrapper.eq(any(), any())).thenReturn(versionWrapper);
        lenient().when(versionWrapper.one()).thenReturn(null);
        lenient().when(applyMapper.lambda()).thenReturn(applyWrapper);
        lenient().when(applyWrapper.eq(any(), any())).thenReturn(applyWrapper);
        lenient().when(applyWrapper.one()).thenReturn(null);
        lenient().when(versionWrapper.orderByDesc(any(com.baomidou.mybatisplus.core.toolkit.support.SFunction.class))).thenReturn(versionWrapper);
        lenient().when(versionWrapper.last(anyString())).thenReturn(versionWrapper);
    }

    @Test
    void createDraftResolvesInstallmentProductFromCreditDatabase() {
        CreditProduct product = new CreditProduct();
        product.setProductId(900L);
        when(installmentProductResolver.resolve("MXN", new BigDecimal("8000"), 12)).thenReturn(product);
        CustomerInfo customer = new CustomerInfo();
        customer.setCustomerId(100L);
        when(customerInfoService.reuseOrCreate(any())).thenReturn(customer);

        RemoteCreditVersionVo result = service.createDraft(request(null));

        ArgumentCaptor<CreditApply> applyCaptor = ArgumentCaptor.forClass(CreditApply.class);
        verify(applyMapper).insert(applyCaptor.capture());
        assertEquals(900L, applyCaptor.getValue().getProductId());
        assertEquals(100L, applyCaptor.getValue().getCustomerId());
        assertEquals("MP1", applyCaptor.getValue().getVersionedBusinessKey());
        ArgumentCaptor<CreditApplyVersion> versionCaptor = ArgumentCaptor.forClass(CreditApplyVersion.class);
        verify(versionMapper).insert(versionCaptor.capture());
        assertNotNull(versionCaptor.getValue().getPayloadHash());
        assertEquals(1, versionCaptor.getValue().getVersionNo());
        assertEquals("MP1", result.getMallOrderNo());
    }

    @Test
    void getLatestDraftRestoresSavedVersionPayload() {
        CreditApply apply = ownedApply();
        RemoteApplyMessage message = request(null).getApplication();
        message.getApplyInfo().setProductId(500L);
        message.getCustomerInfo().setCustomerName("Sofía Prueba");
        CreditApplyVersion version = new CreditApplyVersion();
        version.setVersionNo(3);
        version.setStatus("DRAFT");
        version.setPayloadData(new JsonMapper().writeValueAsString(message));
        when(applyWrapper.one()).thenReturn(apply);
        when(versionWrapper.one()).thenReturn(version);

        RemoteCreditDraftVo draft = service.getLatestDraft("MP1", 7L, "CA900");

        assertEquals("CA900", draft.getApplyNo());
        assertEquals(3, draft.getVersion());
        assertEquals("Sofía Prueba", draft.getApplication().getCustomerInfo().getCustomerName());
    }

    @Test
    void submitRejectsMissingRequiredConsentBeforeFreezingVersion() {
        CreditApply apply = ownedApply();
        RemoteCreditFormalSubmitBo submit = new RemoteCreditFormalSubmitBo();
        submit.setRequestId("SUBMIT-1");
        submit.setCustomerUserId(7L);
        submit.setMallOrderNo("MP1");
        submit.setCreditApplyNo("CA900");
        submit.setVersion(2);
        RemoteApplyMessage message = request(null).getApplication();
        message.getApplyInfo().setProductId(500L);
        submit.setApplication(message);
        CreditApplyVersion version = new CreditApplyVersion();
        version.setVersionNo(2);
        version.setStatus("DRAFT");
        when(applyWrapper.one()).thenReturn(apply);
        when(versionWrapper.one()).thenReturn(null, version);
        when(identityService.currentKycStatus(900L)).thenReturn("PASS");

        ServiceException error = assertThrows(ServiceException.class, () -> service.submitVersion(submit));

        assertEquals("授信所需授权不存在、已撤回或证据无效", error.getMessage());
        verify(intakeService, never()).saveVersionedProfile(any(), any(), any(Boolean.class));
    }

    @Test
    void saveDraftPersistsExplicitIdentityConsentForOcrBeforeFormalSubmit() {
        CreditApply apply = ownedApply();
        stubSaveDraftLookups(apply);
        RemoteCreditDraftSaveBo request = draftSaveRequest();
        ConsentInfo consent = explicitIdentityConsent();
        request.getApplication().setConsents(List.of(consent));

        RemoteCreditVersionVo saved = service.saveDraft(request);

        assertNotNull(saved.getVersion());
        verify(consentService).revokeActiveConsents(900L, "IDENTITY_VERIFICATION");
        verify(consentService).saveConsents(List.of(consent), 900L, 100L,
            request.getApplication().getCustomerInfo());
        verify(intakeService, never()).saveVersionedProfile(any(), any(), any(Boolean.class));
    }

    @Test
    void saveDraftRevokesExistingIdentityConsentWhenCheckboxIsCleared() {
        CreditApply apply = ownedApply();
        stubSaveDraftLookups(apply);
        RemoteCreditDraftSaveBo request = draftSaveRequest();
        request.getApplication().setConsents(List.of());

        service.saveDraft(request);

        verify(consentService).revokeActiveConsents(900L, "IDENTITY_VERIFICATION");
        verify(consentService, never()).saveConsents(any(), any(), any(), any());
    }

    @Test
    void getGrantStateReturnsReadableOfferPlanAndConfirmStep() {
        CreditApply apply = ownedApply();
        CreditApplyVersion version = new CreditApplyVersion();
        version.setVersionId(1L);
        version.setVersionNo(2);
        version.setStatus("OFFERED");
        version.setRiskResult("PASS");
        version.setRiskProcessStatus("SUCCESS");
        version.setRiskFinalFlag("Y");
        CreditApprovedOffer offer = new CreditApprovedOffer();
        offer.setOfferId(21L);
        offer.setOfferNo("OF-1");
        offer.setOfferVersion(2);
        offer.setStatus("ACTIVE");
        offer.setApprovedAmount(new BigDecimal("10999.00"));
        offer.setTerm(12);
        offer.setInterestRate(new BigDecimal("0.120000"));
        offer.setFeeAmount(BigDecimal.ZERO);
        offer.setTaxAmount(new BigDecimal("17.60"));
        offer.setTotalAmount(new BigDecimal("11126.59"));
        offer.setCurrency("MXN");
        offer.setValidUntil(LocalDateTime.now().plusMinutes(20));
        RemoteRepayScheduleVo schedule = new RemoteRepayScheduleVo();
        schedule.setPeriod(1);
        schedule.setPrincipal(new BigDecimal("867.26"));
        schedule.setInterest(new BigDecimal("109.99"));
        schedule.setFee(BigDecimal.ZERO);
        schedule.setTax(new BigDecimal("17.60"));
        schedule.setRemainAmount(new BigDecimal("994.85"));
        schedule.setBizStatus("NOT_DUE");
        offer.setRepaymentPreviewJson(new JsonMapper().writeValueAsString(List.of(schedule)));
        stubGrantStateLookups(apply, version, offer);

        RemoteCreditGrantStateVo state = service.getGrantState("MP1", 7L);

        assertEquals("CONFIRM", state.getNextStep());
        assertNotNull(state.getPlan());
        assertEquals("OF-1", state.getPlan().getPlanId());
        assertEquals(0, new BigDecimal("10999.00").compareTo(state.getPlan().getAmount()));
        assertEquals(1, state.getPlan().getRepaymentPreview().size());
        assertEquals(0, new BigDecimal("994.85").compareTo(
            state.getPlan().getRepaymentPreview().getFirst().getRemainAmount()));
        assertEquals("SUCCESS", state.getRiskProcessStatus());
        assertEquals(2, state.getOfferVersion());
        assertTrue(state.getCanConfirm());
        assertEquals(java.time.ZoneOffset.ofHours(-6), state.getServerTime().getOffset());
        verify(riskService, never()).getDecision(anyString(), anyString());
    }

    @Test
    void getGrantStateReturnsSupplementProjectionForCustomerResultPage() {
        CreditApply apply = ownedApply();
        CreditApplyVersion version = new CreditApplyVersion();
        version.setVersionId(1L);
        version.setVersionNo(2);
        version.setStatus("FROZEN");
        version.setRiskDecisionId(77L);
        version.setRiskRequestId("CA900-V2");
        version.setRiskResult("SUPPLEMENT");
        version.setRiskFinalFlag("N");
        version.setRiskProcessStatus("SUCCESS");
        stubGrantStateLookups(apply, version, null);
        RiskResult decision = new RiskResult();
        decision.setDecisionId(77L);
        decision.setProcessStatus("SUCCESS");
        decision.setRiskResult("SUPPLEMENT");
        decision.setFinalFlag(false);
        decision.setReviewStatus("WAITING_SUPPLEMENT");
        decision.setSupplementItems(List.of("INCOME"));
        decision.setSupplementDeadline(LocalDateTime.now().plusHours(2));
        decision.setDueTime(LocalDateTime.now().plusHours(2));
        when(riskService.getDecision("CREDIT", "CA900-V2")).thenReturn(decision);

        RemoteCreditGrantStateVo state = service.getGrantState("MP1", 7L);

        assertEquals("RISK", state.getNextStep());
        assertEquals("SUPPLEMENT", state.getRiskResult());
        assertEquals("WAITING_SUPPLEMENT", state.getReviewStatus());
        assertEquals(List.of("INCOME"), state.getSupplementItems());
        assertNotNull(state.getSupplementDeadline());
        assertNotNull(state.getDueTime());
    }

    @Test
    void getGrantStateStillReturnsWhenRiskReviewLookupFails() {
        CreditApply apply = ownedApply();
        CreditApplyVersion version = new CreditApplyVersion();
        version.setVersionNo(2);
        version.setStatus("FROZEN");
        version.setRiskDecisionId(77L);
        version.setRiskRequestId("CA900-V2");
        version.setRiskResult("MANUAL");
        version.setRiskFinalFlag("N");
        stubGrantStateLookups(apply, version, null);
        when(riskService.getDecision("CREDIT", "CA900-V2")).thenThrow(new ServiceException("risk unavailable"));

        RemoteCreditGrantStateVo state = service.getGrantState("MP1", 7L);

        assertEquals("MANUAL", state.getRiskResult());
        assertEquals("RISK", state.getNextStep());
        assertEquals(List.of(), state.getSupplementItems());
    }

    @Test
    void getGrantStateMovesToDeliveryAfterDownPaymentSuccess() {
        CreditApply apply = ownedApply();
        CreditApplyVersion version = new CreditApplyVersion();
        version.setVersionNo(2);
        version.setStatus("SIGNED");
        version.setRiskResult("PASS");
        version.setRiskFinalFlag("Y");
        CreditApprovedOffer offer = signedOffer();
        stubGrantStateLookups(apply, version, offer);
        CreditContract contract = new CreditContract();
        contract.setContractId(31L);
        contract.setBizStatus("EFFECTIVE");
        contract.setProcessStatus("SIGNED");
        when(contractMapper.selectById(31L)).thenReturn(contract);
        when(lineMapper.lambda()).thenReturn(lineWrapper);
        when(lineWrapper.eq(any(), any())).thenReturn(lineWrapper);
        when(lineWrapper.one()).thenReturn(null);

        when(paymentOrderMapper.selectCount(any())).thenReturn(1L);
        assertEquals("DELIVERY", service.getGrantState("MP1", 7L).getNextStep());

        when(paymentOrderMapper.selectCount(any())).thenReturn(0L);
        assertEquals("DOWN_PAYMENT", service.getGrantState("MP1", 7L).getNextStep());
    }

    @Test
    void offeredContractUsesProductExpiryInsteadOfOfferWindow() {
        CreditApply apply = ownedApply();
        when(applyMapper.selectById(900L)).thenReturn(apply);
        CreditApplyVersion version = new CreditApplyVersion();
        version.setVersionId(71L);
        version.setVersionNo(2);
        version.setStatus("FROZEN");
        when(versionWrapper.one()).thenReturn(version);
        LocalDateTime productExpire = LocalDateTime.now().plusDays(180);
        CreditProduct product = new CreditProduct();
        product.setProductId(500L);
        product.setRepayMethod("EQUAL_INSTALLMENT");
        product.setTaxRate(BigDecimal.ZERO);
        product.setFeeRate(BigDecimal.ZERO);
        product.setCatRate(BigDecimal.ZERO);
        product.setExpireDate(productExpire);
        when(productMapper.selectById(500L)).thenReturn(product);
        when(suggestionValidator.validate(any(), any(), any(), any(), any(), any(), anyBoolean())).thenReturn(null);
        RepayPlanResult plan = new RepayPlanResult();
        plan.setSchedules(List.of());
        plan.setTotalFee(BigDecimal.ZERO);
        plan.setTotalTax(BigDecimal.ZERO);
        plan.setTotalAmount(new BigDecimal("8000"));
        when(repayPlanEngine.generate(any(), any(), any())).thenReturn(plan);
        when(contractMapper.lambda()).thenReturn(contractWrapper);
        when(contractWrapper.eq(any(), any())).thenReturn(contractWrapper);
        when(contractWrapper.one()).thenReturn(null);
        RiskResult risk = new RiskResult();
        risk.setDecisionId(88L);
        risk.setRequestId("CA900-V2");
        risk.setProcessStatus("SUCCESS");
        risk.setRiskResult("PASS");
        risk.setFinalFlag(true);
        risk.setSuggestAmount(new BigDecimal("8000"));
        risk.setRate(new BigDecimal("0.12"));

        service.applyRiskResult(900L, risk);

        ArgumentCaptor<CreditContract> contractCaptor = ArgumentCaptor.forClass(CreditContract.class);
        verify(contractMapper).insert(contractCaptor.capture());
        assertEquals(productExpire, contractCaptor.getValue().getExpireDate());
        ArgumentCaptor<CreditApprovedOffer> offerCaptor = ArgumentCaptor.forClass(CreditApprovedOffer.class);
        verify(offerMapper).insert(offerCaptor.capture());
        assertTrue(offerCaptor.getValue().getValidUntil().isBefore(productExpire));
    }

    @Test
    void confirmOfferPersistsIndependentSigningDeadline() {
        CreditApply apply = ownedApply();
        apply.setProcessStatus("SUCCESS");
        apply.setBizStatus("APPROVED_PENDING");
        CreditApplyVersion version = new CreditApplyVersion();
        version.setVersionId(71L);
        version.setVersionNo(2);
        version.setStatus("OFFERED");
        version.setRiskFinalFlag("Y");
        version.setRiskResult("PASS");
        CreditApprovedOffer offer = new CreditApprovedOffer();
        offer.setOfferId(21L);
        offer.setOfferNo("OF-1");
        offer.setApplyId(900L);
        offer.setVersionId(71L);
        offer.setVersionNo(2);
        offer.setOfferVersion(2);
        offer.setStatus("ACTIVE");
        offer.setProductId(500L);
        offer.setValidUntil(LocalDateTime.now(offerLifecycleZone()).plusMinutes(5));
        offer.setValidUntilZone("America/Mexico_City");
        CreditProduct product = new CreditProduct();
        product.setProductId(500L);
        product.setExpireDate(LocalDateTime.now().plusDays(30));
        CreditCustomerConsent consent = new CreditCustomerConsent();
        consent.setConsentMethod("EXPRESS");
        consent.setEvidence("EVIDENCE");
        var lifecycle = new com.folypay.credit.service.CreditOfferLifecycle(
            new com.folypay.credit.config.properties.CreditOfferProperties());
        ReflectionTestUtils.setField(service, "offerLifecycle", lifecycle);
        assertTrue(lifecycle.signingDeadline(java.time.Instant.now(), product.getExpireDate())
            .atZone(lifecycle.businessZone()).toInstant().isAfter(java.time.Instant.now()));

        when(applyWrapper.one()).thenReturn(apply);
        when(offerMapper.selectById(21L)).thenReturn(offer);
        when(versionWrapper.one()).thenReturn(version);
        when(identityService.currentKycStatus(900L)).thenReturn("PASS");
        when(consentMapper.lambda()).thenReturn(consentWrapper);
        when(consentWrapper.eq(any(), any())).thenReturn(consentWrapper);
        when(consentWrapper.orderByDesc(any(com.baomidou.mybatisplus.core.toolkit.support.SFunction.class)))
            .thenReturn(consentWrapper);
        when(consentWrapper.list()).thenReturn(List.of(consent));
        when(commandMapper.lambda()).thenReturn(commandWrapper);
        when(commandWrapper.eq(any(), any())).thenReturn(commandWrapper);
        when(commandWrapper.one()).thenReturn(null);
        when(commandMapper.insert(any(CreditInstallmentCommand.class))).thenReturn(1);
        when(productMapper.selectById(500L)).thenReturn(product);
        when(offerMapper.update(isNull(), any())).thenReturn(1);
        when(versionMapper.updateById(any(CreditApplyVersion.class))).thenReturn(1);
        when(applyMapper.updateById(any(CreditApply.class))).thenReturn(1);

        var request = new com.folypay.credit.api.domain.RemoteCreditOfferConfirmBo();
        request.setRequestId("CONFIRM-1");
        request.setActorType("CUSTOMER");
        request.setCustomerUserId(7L);
        request.setMallOrderNo("MP1");
        request.setCreditApplyNo("CA900");
        request.setOfferId(21L);
        request.setOfferVersion(2);
        LocalDateTime earliest = LocalDateTime.now(offerLifecycleZone()).plusMinutes(30).minusSeconds(2);
        service.confirmOffer(request);
        LocalDateTime latest = LocalDateTime.now(offerLifecycleZone()).plusMinutes(30).plusSeconds(2);

        @SuppressWarnings("unchecked")
        ArgumentCaptor<com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper<CreditApprovedOffer>>
            updateCaptor = ArgumentCaptor.forClass(
                com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper.class);
        verify(offerMapper).update(isNull(), updateCaptor.capture());
        assertTrue(updateCaptor.getValue().getParamNameValuePairs().values().stream()
            .filter(LocalDateTime.class::isInstance).map(LocalDateTime.class::cast)
            .anyMatch(value -> !value.isBefore(earliest) && !value.isAfter(latest)));
    }

    @Test
    void signedContractAndLineUseProductExpiry() {
        CreditApply apply = ownedApply();
        CreditApplyVersion version = new CreditApplyVersion();
        version.setVersionId(71L);
        version.setVersionNo(2);
        version.setStatus("CONFIRMED");
        CreditApprovedOffer offer = signedOffer();
        offer.setApplyId(900L);
        offer.setStatus("CONFIRMED");
        offer.setAcceptedAt(LocalDateTime.now().minusMinutes(1));
        offer.setVersionId(71L);
        offer.setVersionNo(2);
        offer.setOfferVersion(2);
        CreditContract contract = new CreditContract();
        contract.setContractId(31L);
        contract.setApplyId(900L);
        contract.setCustomerId(100L);
        contract.setExpireDate(LocalDateTime.now().plusMinutes(10));
        contract.setProcessStatus("SIGNING");
        contract.setBizStatus("PENDING");
        LocalDateTime productExpire = LocalDateTime.now().plusDays(180);
        CreditProduct product = new CreditProduct();
        product.setProductId(500L);
        product.setExpireDate(productExpire);
        when(applyWrapper.one()).thenReturn(apply);
        when(offerMapper.selectById(21L)).thenReturn(offer);
        when(identityService.currentKycStatus(900L)).thenReturn("PASS");
        when(consentMapper.lambda()).thenReturn(consentWrapper);
        when(consentWrapper.eq(any(), any())).thenReturn(consentWrapper);
        when(consentWrapper.orderByDesc(any(com.baomidou.mybatisplus.core.toolkit.support.SFunction.class)))
            .thenReturn(consentWrapper);
        CreditCustomerConsent consent = new CreditCustomerConsent();
        consent.setConsentMethod("EXPRESS");
        consent.setEvidence("EVIDENCE");
        when(consentWrapper.list()).thenReturn(List.of(consent));
        when(versionWrapper.one()).thenReturn(version);
        when(contractMapper.selectById(31L)).thenReturn(contract);
        when(commandMapper.lambda()).thenReturn(commandWrapper);
        when(commandWrapper.eq(any(), any())).thenReturn(commandWrapper);
        when(commandWrapper.one()).thenReturn(null);
        when(offerMapper.update(isNull(), any())).thenReturn(1);
        when(contractMapper.update(isNull(), any())).thenReturn(1);
        when(productMapper.selectById(500L)).thenReturn(product);
        when(lineMapper.lambda()).thenReturn(lineWrapper);
        when(lineWrapper.eq(any(), any())).thenReturn(lineWrapper);
        when(lineWrapper.one()).thenReturn(null);

        RemoteCreditOfferSignBo sign = signRequest();
        var document = new MexicanInstallmentContractRenderer().render(
            apply, offer, contract, null, sign.getContractVersion(), JsonMapper.builder().build());
        sign.setContractContentSha256(document.contentSha256());
        sign.setContractReadConfirmed(false);
        assertThrows(ServiceException.class, () -> service.signOfferContract(sign));
        sign.setContractReadConfirmed(true);
        sign.setContractContentSha256("b".repeat(64));
        ServiceException stale = assertThrows(ServiceException.class, () -> service.signOfferContract(sign));
        assertEquals("合同内容已更新，请重新阅读当前版本后再签署", stale.getMessage());
        sign.setContractContentSha256(document.contentSha256());
        service.signOfferContract(sign);

        ArgumentCaptor<CreditLine> lineCaptor = ArgumentCaptor.forClass(CreditLine.class);
        verify(lineMapper).insert(lineCaptor.capture());
        assertEquals(productExpire, lineCaptor.getValue().getExpireDate());
        @SuppressWarnings("unchecked")
        ArgumentCaptor<com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper<CreditContract>>
            updateCaptor = ArgumentCaptor.forClass(
                com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper.class);
        verify(contractMapper).update(isNull(), updateCaptor.capture());
        assertTrue(updateCaptor.getValue().getParamNameValuePairs().values().contains(productExpire));
    }

    private RemoteCreditOfferSignBo signRequest() {
        RemoteCreditOfferSignBo request = new RemoteCreditOfferSignBo();
        request.setRequestId("SIGN-1");
        request.setActorType("CUSTOMER");
        request.setCustomerUserId(7L);
        request.setMallOrderNo("MP1");
        request.setCreditApplyNo("CA900");
        request.setOfferId(21L);
        request.setOfferVersion(2);
        request.setContractId(31L);
        request.setContractVersion(1);
        request.setEvidenceResourceRef("oss://evidence/sign");
        request.setEvidenceSha256("a".repeat(64));
        return request;
    }

    private java.time.ZoneId offerLifecycleZone() {
        return java.time.ZoneId.of("America/Mexico_City");
    }

    private CreditApprovedOffer signedOffer() {
        CreditApprovedOffer offer = new CreditApprovedOffer();
        offer.setOfferId(21L);
        offer.setOfferNo("OF-1");
        offer.setOfferVersion(2);
        offer.setStatus("SIGNED");
        offer.setContractId(31L);
        offer.setContractVersion(1);
        offer.setApprovedAmount(new BigDecimal("10999.00"));
        offer.setTerm(12);
        offer.setInterestRate(new BigDecimal("0.120000"));
        offer.setFeeAmount(BigDecimal.ZERO);
        offer.setTaxAmount(BigDecimal.ZERO);
        offer.setTotalAmount(new BigDecimal("10999.00"));
        offer.setCurrency("MXN");
        offer.setValidUntil(LocalDateTime.now().plusMinutes(20));
        offer.setRepaymentPreviewJson("[]");
        return offer;
    }

    private void stubGrantStateLookups(CreditApply apply, CreditApplyVersion version, CreditApprovedOffer offer) {
        when(applyWrapper.one()).thenReturn(apply);
        when(versionWrapper.one()).thenReturn(version);
        when(offerMapper.lambda()).thenReturn(offerWrapper);
        when(offerWrapper.eq(any(), any())).thenReturn(offerWrapper);
        when(offerWrapper.ne(any(), any())).thenReturn(offerWrapper);
        lenient().when(offerWrapper.orderByDesc(any(com.baomidou.mybatisplus.core.toolkit.support.SFunction.class),
            any(com.baomidou.mybatisplus.core.toolkit.support.SFunction.class))).thenReturn(offerWrapper);
        when(offerWrapper.last(anyString())).thenReturn(offerWrapper);
        when(offerWrapper.one()).thenReturn(offer);
        when(identityService.currentKycStatus(900L)).thenReturn("PASS");
    }

    @Test
    void riskOfferPersistsRiskSnapshotAndRecalculatedCat() {
        CreditApply apply = ownedApply();
        when(applyMapper.selectById(900L)).thenReturn(apply);
        CreditApplyVersion version = new CreditApplyVersion();
        version.setVersionId(71L);
        version.setVersionNo(2);
        version.setStatus("FROZEN");
        version.setRiskRequestId("CA900-V2");
        when(versionWrapper.one()).thenReturn(version);
        CreditProduct product = new CreditProduct();
        product.setProductId(500L);
        product.setProductType("INSTALLMENT");
        product.setBizStatus("ON_SHELF");
        product.setCurrency("MXN");
        product.setMinAmount(new BigDecimal("500"));
        product.setMaxAmount(new BigDecimal("50000"));
        product.setMinTerm(3);
        product.setMaxTerm(24);
        product.setInterestRate(new BigDecimal("0.32"));
        product.setCatRate(new BigDecimal("0.35"));
        product.setTaxRate(new BigDecimal("0.16"));
        product.setFeeRate(new BigDecimal("0.02"));
        product.setRepayMethod("EQUAL_INSTALLMENT");
        product.setRiskAutoGrant("Y");
        when(productMapper.selectById(500L)).thenReturn(product);
        CreditProductRiskConfig config = new CreditProductRiskConfig();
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
        config.setTermOptionsJson("[12]");
        config.setMinDownPaymentRate(new BigDecimal("0.10"));
        config.setMaxDtiRate(new BigDecimal("0.40"));
        config.setAutoEffectiveFlag("Y");
        CreditProductRiskConfigService configService = mock(CreditProductRiskConfigService.class);
        when(configService.resolveActive(eq(500L), any())).thenReturn(config);
        CreditCustomerFinanceMapper financeMapper = mock(CreditCustomerFinanceMapper.class);
        when(financeMapper.sumMonthlyIncome(900L)).thenReturn(new BigDecimal("10000"));
        when(contractMapper.lambda()).thenReturn(contractWrapper);
        when(contractWrapper.eq(any(), any())).thenReturn(contractWrapper);
        when(contractWrapper.one()).thenReturn(null);
        when(contractMapper.insert(any(CreditContract.class))).thenReturn(1);
        when(offerMapper.insert(any(CreditApprovedOffer.class))).thenReturn(1);
        when(versionMapper.updateById(any(CreditApplyVersion.class))).thenReturn(1);
        when(applyMapper.updateById(any(CreditApply.class))).thenReturn(1);
        VersionedCreditGrantServiceImpl configured = new VersionedCreditGrantServiceImpl(applyMapper, versionMapper,
            offerMapper, contractMapper, lineMapper, productMapper, installmentProductResolver, commandMapper,
            consentMapper, consentService, outboxMapper, paymentOrderMapper, customerInfoService, intakeService,
            identityService, new CreditIdentityProperties(), new RiskSuggestionValidator(new RepayPlanEngine()),
            new RepayPlanEngine(), requestFactory, riskService, riskDecisionProvider, bizStatusLogService,
            new JsonMapper());
        ReflectionTestUtils.setField(configured, "productRiskConfigService", configService);
        ReflectionTestUtils.setField(configured, "financeMapper", financeMapper);
        RiskResult risk = new RiskResult();
        risk.setDecisionId(88L);
        risk.setRequestId("CA900-V2");
        risk.setProcessStatus("SUCCESS");
        risk.setRiskResult("PASS");
        risk.setFinalFlag(true);
        risk.setGrade("A");
        RemoteRiskSuggestion suggestion = new RemoteRiskSuggestion();
        suggestion.setAmount(new BigDecimal("4000"));
        suggestion.setTerm(12);
        suggestion.setRate(new BigDecimal("0.42"));
        suggestion.setRiskGrade("A");
        risk.setSuggestion(suggestion);
        RemoteRiskDisposition disposition = new RemoteRiskDisposition();
        disposition.setCode("APPROVE_LOW_AMOUNT");
        disposition.setPriority(1);
        disposition.setParameters(Map.of("earliestDisburseTime", "2026-12-30T10:00:00"));
        risk.setDispositions(List.of(disposition));
        risk.setExtensions(Map.of("customerMessageKey", "MSG_LOW_AMOUNT"));

        configured.applyRiskResult(900L, risk);

        ArgumentCaptor<CreditApprovedOffer> offerCaptor = ArgumentCaptor.forClass(CreditApprovedOffer.class);
        verify(offerMapper).insert(offerCaptor.capture());
        CreditApprovedOffer offer = offerCaptor.getValue();
        ArgumentCaptor<CreditContract> contractCaptor = ArgumentCaptor.forClass(CreditContract.class);
        verify(contractMapper).insert(contractCaptor.capture());
        assertAll(
            () -> assertEquals("A", offer.getRiskGrade()),
            () -> assertEquals(2, offer.getOfferVersion()),
            () -> assertEquals("APPROVE_LOW_AMOUNT", offer.getDispositionCode()),
            () -> assertEquals("MSG_LOW_AMOUNT", offer.getCustomerMessageKey()),
            () -> assertEquals(88L, offer.getRiskDecisionId()),
            () -> assertEquals(88L, offer.getRiskConfigId()),
            () -> assertEquals(2, offer.getRiskConfigVersion()),
            () -> assertEquals(0, new BigDecimal("4000").compareTo(offer.getApprovedAmount())),
            () -> assertEquals(0, new BigDecimal("4000").compareTo(offer.getRiskSuggestAmount())),
            () -> assertEquals(0, new BigDecimal("0.30").compareTo(offer.getInterestRate())),
            () -> assertEquals(0, new BigDecimal("0.42").compareTo(offer.getRiskSuggestRate())),
            () -> assertEquals("Y", offer.getTrialFlag()),
            () -> assertEquals("CAT_V2", offer.getCatCalcVersion()),
            () -> assertNotNull(offer.getCatRate()),
            () -> assertTrue(offer.getCatRate().compareTo(BigDecimal.ZERO) > 0),
            () -> assertNotNull(offer.getEarliestDisburseTime()),
            () -> assertEquals(offer.getCatRate(), contractCaptor.getValue().getCatRate()),
            () -> assertEquals("TRIAL_OFFERED", version.getStatus()),
            () -> assertEquals(0, new BigDecimal("0.30").compareTo(apply.getApproveRate())),
            () -> assertEquals(0, new BigDecimal("4000").compareTo(apply.getApproveAmount()))
        );
    }

    @Test
    void renewOfferCreatesNextVersionOnceAndKeepsApprovedTerms() {
        CreditApply apply = ownedApply();
        apply.setProcessStatus("SUCCESS");
        apply.setBizStatus("APPROVED_PENDING");
        CreditApplyVersion version = new CreditApplyVersion();
        version.setVersionId(71L);
        version.setVersionNo(2);
        version.setStatus("OFFERED");
        version.setRiskFinalFlag("Y");
        version.setRiskResult("PASS");
        CreditApprovedOffer old = signedOffer();
        old.setApplyId(900L);
        old.setVersionId(71L);
        old.setVersionNo(2);
        old.setStatus("ACTIVE");
        old.setValidUntil(LocalDateTime.now().minusMinutes(1));
        old.setProductId(500L);
        CreditContract contract = new CreditContract();
        contract.setContractId(31L);
        contract.setProcessStatus("SIGNING");
        contract.setBizStatus("PENDING");
        CreditProduct product = new CreditProduct();
        product.setProductId(500L);
        product.setExpireDate(LocalDateTime.now().plusDays(30));

        when(applyWrapper.one()).thenReturn(apply);
        when(offerMapper.selectById(21L)).thenReturn(old);
        when(versionWrapper.one()).thenReturn(version);
        when(offerMapper.lambda()).thenReturn(offerWrapper);
        when(offerWrapper.eq(any(), any())).thenReturn(offerWrapper);
        when(offerWrapper.ne(any(), any())).thenReturn(offerWrapper);
        when(offerWrapper.orderByDesc(any(com.baomidou.mybatisplus.core.toolkit.support.SFunction.class),
            any(com.baomidou.mybatisplus.core.toolkit.support.SFunction.class))).thenReturn(offerWrapper);
        when(offerWrapper.last(anyString())).thenReturn(offerWrapper);
        when(offerWrapper.one()).thenReturn(old);
        when(commandMapper.lambda()).thenReturn(commandWrapper);
        when(commandWrapper.eq(any(), any())).thenReturn(commandWrapper);
        when(commandWrapper.one()).thenReturn(null);
        when(commandMapper.insert(any(CreditInstallmentCommand.class))).thenReturn(1);
        when(productMapper.selectById(500L)).thenReturn(product);
        when(contractMapper.selectById(31L)).thenReturn(contract);
        when(paymentOrderMapper.selectCount(any())).thenReturn(0L);
        when(offerMapper.update(isNull(), any())).thenReturn(1);
        when(offerMapper.insert(any(CreditApprovedOffer.class))).thenReturn(1);

        RemoteCreditOfferRenewBo request = new RemoteCreditOfferRenewBo();
        request.setRequestId("RENEW-1");
        request.setActorType("CUSTOMER");
        request.setCustomerUserId(7L);
        request.setMallOrderNo("MP1");
        request.setCreditApplyNo("CA900");
        request.setOfferId(21L);
        request.setOfferVersion(2);

        var first = service.renewOffer(request);
        ArgumentCaptor<CreditApprovedOffer> offerCaptor = ArgumentCaptor.forClass(CreditApprovedOffer.class);
        ArgumentCaptor<CreditInstallmentCommand> commandCaptor = ArgumentCaptor.forClass(CreditInstallmentCommand.class);
        verify(offerMapper).insert(offerCaptor.capture());
        verify(commandMapper).insert(commandCaptor.capture());
        CreditApprovedOffer renewed = offerCaptor.getValue();
        when(commandWrapper.one()).thenReturn(commandCaptor.getValue());
        var retry = service.renewOffer(request);

        assertEquals("SUCCESS", first.getStatus());
        assertEquals(first.getReceiptNo(), retry.getReceiptNo());
        assertEquals(3, renewed.getOfferVersion());
        assertEquals("ACTIVE", renewed.getStatus());
        assertEquals(0, old.getApprovedAmount().compareTo(renewed.getApprovedAmount()));
        assertEquals(0, old.getInterestRate().compareTo(renewed.getInterestRate()));
        assertEquals("America/Mexico_City", renewed.getValidUntilZone());
        assertEquals("OFFER_RENEW_V1", commandCaptor.getValue().getCommandType());
        assertEquals("OFFERED", version.getStatus());
        verify(offerMapper).insert(any(CreditApprovedOffer.class));
    }

    @Test
    void selectOfferReplacesActiveVersionWritesNewPlanAndReplaysIdempotently() {
        CreditApply apply = ownedApply();
        apply.setProcessStatus("SUCCESS");
        apply.setBizStatus("APPROVED_PENDING");
        CreditApplyVersion version = activeOfferVersion();
        CreditApprovedOffer offer = activeOffer("ACTIVE");
        offer.setContractId(1001L);
        offer.setContractVersion(2);
        CreditProduct product = offerProduct();
        when(applyWrapper.one()).thenReturn(apply);
        when(versionWrapper.one()).thenReturn(version);
        when(offerMapper.lambda()).thenReturn(offerWrapper);
        when(offerWrapper.eq(any(), any())).thenReturn(offerWrapper);
        when(offerWrapper.ne(any(), any())).thenReturn(offerWrapper);
        when(offerWrapper.orderByDesc(any(com.baomidou.mybatisplus.core.toolkit.support.SFunction.class),
            any(com.baomidou.mybatisplus.core.toolkit.support.SFunction.class))).thenReturn(offerWrapper);
        when(offerWrapper.last(anyString())).thenReturn(offerWrapper);
        when(offerWrapper.one()).thenReturn(null, offer, offer, null, offer);
        when(commandMapper.lambda()).thenReturn(commandWrapper);
        when(commandWrapper.eq(any(), any())).thenReturn(commandWrapper);
        when(commandWrapper.one()).thenReturn(null);
        when(productMapper.selectById(500L)).thenReturn(product);
        RepayPlanResult plan = new RepayPlanResult();
        plan.setSchedules(List.of());
        plan.setTotalFee(BigDecimal.ZERO);
        plan.setTotalTax(BigDecimal.ZERO);
        plan.setTotalAmount(new BigDecimal("8000"));
        plan.setCatRate(new BigDecimal("0.30"));
        when(repayPlanEngine.generate(any(), any(), any())).thenReturn(plan);
        when(commandMapper.insert(any(CreditInstallmentCommand.class))).thenReturn(1);
        when(offerMapper.update(isNull(), any())).thenReturn(1);
        when(offerMapper.insert(any(CreditApprovedOffer.class))).thenReturn(1);
        when(applyMapper.updateById(any(CreditApply.class))).thenReturn(1);
        var request = new com.folypay.credit.api.domain.RemoteCreditOfferSelectBo();
        request.setRequestId("SELECT-1");
        request.setActorType("CUSTOMER");
        request.setCustomerUserId(7L);
        request.setMallOrderNo("MP1");
        request.setCreditApplyNo("CA900");
        request.setDownPayment(new BigDecimal("2000"));
        request.setTerm(12);

        var first = service.selectOffer(request);

        assertEquals("SUCCESS", first.getStatus());
        assertEquals("OFFER_SELECT", first.getActionType());
        assertEquals(1001L, first.getContractId());
        assertEquals(2, first.getContractVersion());
        assertEquals(0, new BigDecimal("8000").compareTo(first.getAdjustedAmount()));
        assertEquals(12, first.getAdjustedTerm());
        ArgumentCaptor<CreditApprovedOffer> offerCaptor = ArgumentCaptor.forClass(CreditApprovedOffer.class);
        verify(offerMapper).insert(offerCaptor.capture());
        CreditApprovedOffer created = offerCaptor.getValue();
        assertEquals(3, created.getOfferVersion());
        assertEquals("ACTIVE", created.getStatus());
        assertEquals(0, new BigDecimal("8000").compareTo(created.getApprovedAmount()));
        assertEquals(0, new BigDecimal("2000").compareTo(created.getDownPaymentAmount()));
        assertEquals(12, created.getTerm());
        assertEquals(0, new BigDecimal("2000").compareTo(apply.getDownPayment()));
        assertEquals(0, new BigDecimal("8000").compareTo(apply.getApplyAmount()));
        assertEquals(12, apply.getApplyTerm());
        ArgumentCaptor<CreditInstallmentCommand> commandCaptor =
            ArgumentCaptor.forClass(CreditInstallmentCommand.class);
        verify(commandMapper).insert(commandCaptor.capture());
        assertEquals("OFFER_SELECT_V1", commandCaptor.getValue().getCommandType());
        assertNull(commandCaptor.getValue().getContractId());
        assertEquals(2, commandCaptor.getValue().getContractVersion());
        assertEquals(3, commandCaptor.getValue().getPlanVersion());
        verify(offerMapper).update(isNull(), any());

        when(commandWrapper.one()).thenReturn(commandCaptor.getValue());
        var retry = service.selectOffer(request);
        assertEquals(first.getReceiptNo(), retry.getReceiptNo());
        assertEquals(1001L, retry.getContractId());
        assertEquals(2, retry.getContractVersion());
        verify(offerMapper, times(1)).insert(any(CreditApprovedOffer.class));
        verify(offerMapper, times(1)).update(isNull(), any());
        verify(commandMapper, times(1)).insert(any(CreditInstallmentCommand.class));
        verify(applyMapper, times(1)).updateById(any(CreditApply.class));
    }

    @Test
    void selectOfferRejectsConfirmedOfferAndRiskNotFinalBeforeReplacement() {
        CreditApply apply = ownedApply();
        when(applyWrapper.one()).thenReturn(apply);
        when(offerMapper.lambda()).thenReturn(offerWrapper);
        when(offerWrapper.eq(any(), any())).thenReturn(offerWrapper);
        when(offerWrapper.ne(any(), any())).thenReturn(offerWrapper);
        when(offerWrapper.orderByDesc(any(com.baomidou.mybatisplus.core.toolkit.support.SFunction.class),
            any(com.baomidou.mybatisplus.core.toolkit.support.SFunction.class))).thenReturn(offerWrapper);
        when(offerWrapper.last(anyString())).thenReturn(offerWrapper);
        CreditApprovedOffer confirmed = activeOffer("CONFIRMED");
        when(offerWrapper.one()).thenReturn(null, confirmed);
        var request = selectRequest();

        ServiceException confirmedError = assertThrows(ServiceException.class, () -> service.selectOffer(request));
        assertEquals("方案已确认或签署，不能修改首付或期数", confirmedError.getMessage());
        verify(offerMapper, never()).insert(any(CreditApprovedOffer.class));

        CreditApplyVersion notFinal = activeOfferVersion();
        notFinal.setRiskFinalFlag("N");
        CreditApprovedOffer active = activeOffer("ACTIVE");
        when(versionWrapper.one()).thenReturn(notFinal);
        when(offerWrapper.one()).thenReturn(null, active);
        ServiceException riskError = assertThrows(ServiceException.class, () -> service.selectOffer(request));
        assertEquals("风控尚未最终通过或当前版本不允许选择首付与期数", riskError.getMessage());
        verify(offerMapper, never()).insert(any(CreditApprovedOffer.class));
    }

    @Test
    void selectOfferEnforcesDownPaymentApplyAmountAndTermConstraints() {
        CreditApply apply = ownedApply();
        when(applyWrapper.one()).thenReturn(apply);
        when(versionWrapper.one()).thenReturn(activeOfferVersion());
        when(offerMapper.lambda()).thenReturn(offerWrapper);
        when(offerWrapper.eq(any(), any())).thenReturn(offerWrapper);
        when(offerWrapper.ne(any(), any())).thenReturn(offerWrapper);
        when(offerWrapper.orderByDesc(any(com.baomidou.mybatisplus.core.toolkit.support.SFunction.class),
            any(com.baomidou.mybatisplus.core.toolkit.support.SFunction.class))).thenReturn(offerWrapper);
        when(offerWrapper.last(anyString())).thenReturn(offerWrapper);
        CreditApprovedOffer active = activeOffer("ACTIVE");
        when(offerWrapper.one()).thenReturn(null, active, null, active, null, active);
        when(productMapper.selectById(500L)).thenReturn(offerProduct());

        var tooHigh = selectRequest();
        tooHigh.setDownPayment(new BigDecimal("10000"));
        ServiceException highError = assertThrows(ServiceException.class, () -> service.selectOffer(tooHigh));
        assertEquals("首付金额不能大于或等于车价", highError.getMessage());

        var exceedsApproved = selectRequest();
        exceedsApproved.setDownPayment(BigDecimal.ZERO);
        ServiceException zeroError = assertThrows(ServiceException.class, () -> service.selectOffer(exceedsApproved));
        assertEquals("首付金额必须大于0", zeroError.getMessage());

        var badTerm = selectRequest();
        badTerm.setTerm(24);
        ServiceException termError = assertThrows(ServiceException.class, () -> service.selectOffer(badTerm));
        assertEquals("期数超出产品与核准允许范围(3-12)", termError.getMessage());
        verify(offerMapper, never()).insert(any(CreditApprovedOffer.class));
    }

    @Test
    void selectOfferReselectsWithinOriginalApprovedCapsAndPreservesRiskApprovalTime() {
        CreditApply apply = ownedApply();
        apply.setProcessStatus("SUCCESS");
        apply.setBizStatus("APPROVED_PENDING");
        LocalDateTime riskApprovedAt = LocalDateTime.of(2026, 12, 20, 9, 30);
        apply.setApproveTime(riskApprovedAt);
        CreditApplyVersion version = activeOfferVersion();
        CreditApprovedOffer initial = activeOffer("ACTIVE");
        initial.setContractId(1001L);
        initial.setContractVersion(2);
        CreditProduct product = offerProduct();
        when(applyWrapper.one()).thenReturn(apply);
        when(versionWrapper.one()).thenReturn(version);
        when(offerMapper.lambda()).thenReturn(offerWrapper);
        when(offerWrapper.eq(any(), any())).thenReturn(offerWrapper);
        when(offerWrapper.ne(any(), any())).thenReturn(offerWrapper);
        when(offerWrapper.orderByDesc(any(com.baomidou.mybatisplus.core.toolkit.support.SFunction.class),
            any(com.baomidou.mybatisplus.core.toolkit.support.SFunction.class))).thenReturn(offerWrapper);
        when(offerWrapper.last(anyString())).thenReturn(offerWrapper);
        when(offerWrapper.one()).thenReturn(null, initial, initial);
        when(commandMapper.lambda()).thenReturn(commandWrapper);
        when(commandWrapper.eq(any(), any())).thenReturn(commandWrapper);
        when(commandWrapper.one()).thenReturn(null);
        when(productMapper.selectById(500L)).thenReturn(product);
        RepayPlanResult plan = new RepayPlanResult();
        plan.setSchedules(List.of());
        plan.setTotalFee(BigDecimal.ZERO);
        plan.setTotalTax(BigDecimal.ZERO);
        plan.setTotalAmount(new BigDecimal("6000"));
        when(repayPlanEngine.generate(any(), any(), any())).thenReturn(plan);
        when(commandMapper.insert(any(CreditInstallmentCommand.class))).thenReturn(1);
        when(offerMapper.update(isNull(), any())).thenReturn(1);
        when(offerMapper.insert(any(CreditApprovedOffer.class))).thenReturn(1);
        when(applyMapper.updateById(any(CreditApply.class))).thenReturn(1);
        var first = selectRequest();
        first.setRequestId("SELECT-A");
        first.setDownPayment(new BigDecimal("4000"));
        first.setTerm(6);

        var firstReceipt = service.selectOffer(first);

        assertEquals(0, new BigDecimal("6000").compareTo(firstReceipt.getAdjustedAmount()));
        assertEquals(1001L, firstReceipt.getContractId());
        ArgumentCaptor<CreditApprovedOffer> firstOfferCaptor = ArgumentCaptor.forClass(CreditApprovedOffer.class);
        verify(offerMapper).insert(firstOfferCaptor.capture());
        CreditApprovedOffer target = firstOfferCaptor.getValue();
        assertEquals(3, target.getOfferVersion());
        assertEquals(0, new BigDecimal("6000").compareTo(target.getApprovedAmount()));
        assertEquals(6, target.getTerm());
        assertEquals(0, new BigDecimal("8000").compareTo(apply.getApproveAmount()));
        assertEquals(12, apply.getApproveTerm());
        assertEquals(riskApprovedAt, apply.getApproveTime());

        when(offerWrapper.one()).thenReturn(null, target, target);
        var second = selectRequest();
        second.setRequestId("SELECT-B");
        second.setDownPayment(new BigDecimal("2000"));
        second.setTerm(12);

        var secondReceipt = service.selectOffer(second);

        assertEquals(0, new BigDecimal("8000").compareTo(secondReceipt.getAdjustedAmount()));
        assertEquals(1001L, secondReceipt.getContractId());
        assertEquals(12, secondReceipt.getAdjustedTerm());
        assertEquals(0, new BigDecimal("8000").compareTo(apply.getApplyAmount()));
        assertEquals(0, new BigDecimal("2000").compareTo(apply.getDownPayment()));
        assertEquals(12, apply.getApplyTerm());
        assertEquals(0, new BigDecimal("8000").compareTo(apply.getApproveAmount()));
        assertEquals(12, apply.getApproveTerm());
        assertEquals(riskApprovedAt, apply.getApproveTime());
        ArgumentCaptor<CreditApprovedOffer> offers = ArgumentCaptor.forClass(CreditApprovedOffer.class);
        verify(offerMapper, times(2)).insert(offers.capture());
        CreditApprovedOffer reselected = offers.getAllValues().getLast();
        assertEquals(4, reselected.getOfferVersion());
        assertEquals(0, new BigDecimal("8000").compareTo(reselected.getApprovedAmount()));
        assertEquals(12, reselected.getTerm());
        ArgumentCaptor<CreditInstallmentCommand> commands = ArgumentCaptor.forClass(CreditInstallmentCommand.class);
        verify(commandMapper, times(2)).insert(commands.capture());
        for (CreditInstallmentCommand command : commands.getAllValues()) {
            assertNull(command.getContractId());
            assertEquals(2, command.getContractVersion());
        }
        assertNotEquals(commands.getAllValues().getFirst().getPlanVersion(),
            commands.getAllValues().getLast().getPlanVersion());
    }

    @Test
    void getGrantStateUsesOriginalApprovedCapsAndRiskPassedTimeAfterPlanReselection() {
        CreditApply apply = ownedApply();
        apply.setApplyAmount(new BigDecimal("6000"));
        apply.setDownPayment(new BigDecimal("4000"));
        apply.setApplyTerm(6);
        apply.setRiskFinalFlag("Y");
        apply.setRiskResult("PASS");
        LocalDateTime riskPassedAt = LocalDateTime.of(2026, 12, 20, 9, 45);
        apply.setApproveTime(riskPassedAt);
        CreditApplyVersion version = activeOfferVersion();
        CreditApprovedOffer offer = activeOffer("ACTIVE");
        offer.setApprovedAmount(new BigDecimal("6000"));
        offer.setTerm(6);
        offer.setRiskSuggestAmount(new BigDecimal("8000"));
        offer.setRiskSuggestTerm(12);
        stubGrantStateLookups(apply, version, offer);
        when(productMapper.selectById(500L)).thenReturn(offerProduct());

        RemoteCreditGrantStateVo state = service.getGrantState("MP1", 7L);

        assertEquals(0, new BigDecimal("8000").compareTo(state.getMaxApplyAmount()));
        assertEquals(12, state.getMaxTerm());
        assertEquals(riskPassedAt, state.getRiskPassedTime());
        assertEquals(0, new BigDecimal("10000").compareTo(state.getGoodsPrice()));
    }

    @Test
    void getGrantStateReturnsAbsoluteEventTimesForCrossServiceTimeline() {
        CreditApply apply = ownedApply();
        apply.setRiskFinalFlag("Y");
        apply.setRiskResult("PASS");
        LocalDateTime riskPassed = LocalDateTime.of(2026, 12, 28, 10, 7, 11);
        apply.setApproveTime(riskPassed);
        CreditApplyVersion version = activeOfferVersion();
        LocalDateTime submitted = LocalDateTime.of(2026, 12, 28, 10, 6, 37);
        version.setFrozenAt(submitted);
        CreditApprovedOffer offer = activeOffer("SIGNED");
        LocalDateTime offerTime = LocalDateTime.of(2026, 12, 28, 4, 9, 38);
        offer.setCreateTime(offerTime);
        LocalDateTime signed = LocalDateTime.of(2026, 12, 28, 10, 10, 58);
        offer.setSignedAt(signed);
        stubGrantStateLookups(apply, version, offer);

        RemoteCreditGrantStateVo state = service.getGrantState("MP1", 7L);

        java.time.ZoneId systemZone = java.time.ZoneId.systemDefault();
        assertEquals(submitted.atZone(systemZone).toOffsetDateTime(), state.getSubmittedAt());
        assertEquals(riskPassed.atZone(systemZone).toOffsetDateTime(), state.getRiskPassedAt());
        assertEquals(offerTime.atZone(java.time.ZoneId.of("America/Mexico_City")).toOffsetDateTime(),
            state.getOfferAt());
        assertEquals(signed.atZone(systemZone).toOffsetDateTime(), state.getSignedAt());
    }

    private CreditApplyVersion activeOfferVersion() {
        CreditApplyVersion version = new CreditApplyVersion();
        version.setVersionId(71L);
        version.setVersionNo(2);
        version.setStatus("OFFERED");
        version.setRiskFinalFlag("Y");
        version.setRiskResult("PASS");
        return version;
    }

    private CreditApprovedOffer activeOffer(String status) {
        CreditApprovedOffer offer = new CreditApprovedOffer();
        offer.setOfferId(21L);
        offer.setOfferNo("OF-1");
        offer.setApplyId(900L);
        offer.setCustomerId(100L);
        offer.setVersionId(71L);
        offer.setVersionNo(2);
        offer.setOfferVersion(2);
        offer.setProductId(500L);
        offer.setStatus(status);
        offer.setApprovedAmount(new BigDecimal("8000"));
        offer.setTerm(12);
        offer.setInterestRate(new BigDecimal("0.12"));
        offer.setCurrency("MXN");
        offer.setValidUntil(LocalDateTime.now(offerLifecycleZone()).plusMinutes(20));
        offer.setValidUntilZone("America/Mexico_City");
        return offer;
    }

    private CreditProduct offerProduct() {
        CreditProduct product = new CreditProduct();
        product.setProductId(500L);
        product.setProductType("INSTALLMENT");
        product.setBizStatus("ON_SHELF");
        product.setCurrency("MXN");
        product.setMinAmount(new BigDecimal("500"));
        product.setMaxAmount(new BigDecimal("20000"));
        product.setMinTerm(3);
        product.setMaxTerm(24);
        product.setInterestRate(new BigDecimal("0.12"));
        product.setCatRate(new BigDecimal("0.30"));
        product.setTaxRate(new BigDecimal("0.16"));
        product.setFeeRate(BigDecimal.ZERO);
        product.setRepayMethod("EQUAL_INSTALLMENT");
        product.setExpireDate(LocalDateTime.now().plusDays(30));
        return product;
    }

    private com.folypay.credit.api.domain.RemoteCreditOfferSelectBo selectRequest() {
        var request = new com.folypay.credit.api.domain.RemoteCreditOfferSelectBo();
        request.setRequestId("SELECT-1");
        request.setActorType("CUSTOMER");
        request.setCustomerUserId(7L);
        request.setMallOrderNo("MP1");
        request.setCreditApplyNo("CA900");
        request.setDownPayment(new BigDecimal("2000"));
        request.setTerm(12);
        return request;
    }


    private CreditApply ownedApply() {
        CreditApply apply = new CreditApply();
        apply.setApplyId(900L);
        apply.setApplyNo("CA900");
        apply.setCustomerId(100L);
        apply.setMallUserId(7L);
        apply.setMallOrderNo("MP1");
        apply.setProductId(500L);
        apply.setApplyAmount(new BigDecimal("8000"));
        apply.setDownPayment(new BigDecimal("2000"));
        apply.setApplyTerm(12);
        apply.setApproveAmount(new BigDecimal("8000"));
        apply.setApproveTerm(12);
        apply.setApproveRate(new BigDecimal("0.12"));
        apply.setApproveTime(LocalDateTime.of(2026, 12, 20, 9, 0));
        apply.setCurrency("MXN");
        return apply;
    }

    private void stubSaveDraftLookups(CreditApply apply) {
        when(applyWrapper.one()).thenReturn(apply);
        when(offerMapper.lambda()).thenReturn(offerWrapper);
        when(offerWrapper.eq(any(), any())).thenReturn(offerWrapper);
        when(offerWrapper.one()).thenReturn(null);
    }

    private RemoteCreditDraftSaveBo draftSaveRequest() {
        RemoteCreditDraftSaveBo request = new RemoteCreditDraftSaveBo();
        request.setRequestId("DRAFT-SAVE-1");
        request.setCustomerUserId(7L);
        request.setMallOrderNo("MP1");
        request.setCreditApplyNo("CA900");
        request.setApplication(request(500L).getApplication());
        return request;
    }

    private ConsentInfo explicitIdentityConsent() {
        ConsentInfo consent = new ConsentInfo();
        consent.setConsentType("IDENTITY_VERIFICATION");
        consent.setNoticeVersion("v1");
        consent.setConsentMethod("EXPRESS");
        consent.setConsentTime(LocalDateTime.of(2026, 12, 24, 10, 0));
        consent.setEvidence("web-checkbox:v1:evidence");
        return consent;
    }

    private RemoteCreditDraftCreateBo request(Long productId) {
        RemoteCreditDraftCreateBo request = new RemoteCreditDraftCreateBo();
        request.setRequestId("DRAFT-1");
        request.setCustomerUserId(7L);
        request.setMallOrderNo("MP1");
        RemoteApplyMessage message = new RemoteApplyMessage();
        ApplyHeader header = new ApplyHeader();
        header.setSeqNo("DRAFT-1");
        header.setPartnerReqNo("MP1");
        header.setChannel("MALL");
        message.setHeader(header);
        ApplyInfo info = new ApplyInfo();
        info.setProductId(productId);
        info.setApplyAmount(new BigDecimal("8000"));
        info.setCurrency("MXN");
        info.setApplyTerm(12);
        info.setPurpose("分期购买");
        info.setDownPayment(new BigDecimal("2000"));
        info.setGoodsPrice(new BigDecimal("10000"));
        info.setMallOrderNo("MP1");
        message.setApplyInfo(info);
        CustomerBasicInfo customer = new CustomerBasicInfo();
        customer.setDocumentType("INE");
        customer.setDocumentNumber("DOC1");
        customer.setCustomerName("Ana");
        customer.setMobile("+525512345678");
        message.setCustomerInfo(customer);
        request.setApplication(message);
        return request;
    }
}
