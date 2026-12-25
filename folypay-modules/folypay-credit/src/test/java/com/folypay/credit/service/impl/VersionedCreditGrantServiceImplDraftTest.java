package com.folypay.credit.service.impl;

import com.folypay.common.mybatis.core.mapper.LambdaCrudChainWrapper;
import com.folypay.common.core.exception.ServiceException;
import com.folypay.credit.api.domain.RemoteCreditDraftCreateBo;
import com.folypay.credit.api.domain.RemoteCreditDraftSaveBo;
import com.folypay.credit.api.domain.RemoteCreditDraftVo;
import com.folypay.credit.api.domain.RemoteCreditFormalSubmitBo;
import com.folypay.credit.api.domain.RemoteCreditGrantStateVo;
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
import com.folypay.credit.core.RiskResult;
import com.folypay.credit.core.RiskService;
import com.folypay.credit.core.RiskSuggestionValidator;
import com.folypay.credit.domain.CreditApply;
import com.folypay.credit.domain.CreditApplyVersion;
import com.folypay.credit.domain.CreditApprovedOffer;
import com.folypay.credit.domain.CreditContract;
import com.folypay.credit.domain.CreditLine;
import com.folypay.credit.domain.CreditProduct;
import com.folypay.credit.domain.CustomerInfo;
import com.folypay.credit.domain.vo.CreditApplyVo;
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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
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

    private VersionedCreditGrantServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new VersionedCreditGrantServiceImpl(applyMapper, versionMapper, offerMapper, contractMapper,
            lineMapper, productMapper, installmentProductResolver, commandMapper, consentMapper, consentService,
            outboxMapper, paymentOrderMapper, customerInfoService, intakeService, identityService, new CreditIdentityProperties(),
            suggestionValidator, repayPlanEngine, requestFactory, riskService, riskDecisionProvider,
            bizStatusLogService, new JsonMapper());
        when(versionMapper.lambda()).thenReturn(versionWrapper);
        when(versionWrapper.eq(any(), any())).thenReturn(versionWrapper);
        when(versionWrapper.one()).thenReturn(null);
        when(applyMapper.lambda()).thenReturn(applyWrapper);
        when(applyWrapper.eq(any(), any())).thenReturn(applyWrapper);
        when(applyWrapper.one()).thenReturn(null);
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
