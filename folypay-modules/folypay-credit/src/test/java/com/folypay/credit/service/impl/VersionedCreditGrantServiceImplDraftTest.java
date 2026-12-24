package com.folypay.credit.service.impl;

import com.folypay.common.mybatis.core.mapper.LambdaCrudChainWrapper;
import com.folypay.credit.api.domain.RemoteCreditDraftCreateBo;
import com.folypay.credit.api.domain.RemoteCreditVersionVo;
import com.folypay.credit.api.domain.apply.ApplyHeader;
import com.folypay.credit.api.domain.apply.ApplyInfo;
import com.folypay.credit.api.domain.apply.CustomerBasicInfo;
import com.folypay.credit.api.domain.apply.RemoteApplyMessage;
import com.folypay.credit.config.properties.CreditIdentityProperties;
import com.folypay.credit.core.InstallmentProductResolver;
import com.folypay.credit.core.RepayPlanEngine;
import com.folypay.credit.core.RiskDecisionRequestFactory;
import com.folypay.credit.core.RiskSuggestionValidator;
import com.folypay.credit.domain.CreditApply;
import com.folypay.credit.domain.CreditApplyVersion;
import com.folypay.credit.domain.CreditProduct;
import com.folypay.credit.domain.CustomerInfo;
import com.folypay.credit.domain.vo.CreditApplyVo;
import com.folypay.credit.mapper.CreditApplyMapper;
import com.folypay.credit.mapper.CreditApplyVersionMapper;
import com.folypay.credit.mapper.CreditApprovedOfferMapper;
import com.folypay.credit.mapper.CreditContractMapper;
import com.folypay.credit.mapper.CreditCustomerConsentMapper;
import com.folypay.credit.mapper.CreditInstallmentCommandMapper;
import com.folypay.credit.mapper.CreditLineMapper;
import com.folypay.credit.mapper.CreditOutboxEventMapper;
import com.folypay.credit.mapper.CreditProductMapper;
import com.folypay.credit.service.IBizStatusLogService;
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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.ArgumentMatchers.any;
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
    private CreditOutboxEventMapper outboxMapper;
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
    private ObjectProvider<CreditRiskDecisionService> riskDecisionProvider;
    @Mock
    private IBizStatusLogService bizStatusLogService;
    @Mock
    private LambdaCrudChainWrapper<CreditApplyVersion, CreditApplyVersion> versionWrapper;
    @Mock
    private LambdaCrudChainWrapper<CreditApply, CreditApplyVo> applyWrapper;

    private VersionedCreditGrantServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new VersionedCreditGrantServiceImpl(applyMapper, versionMapper, offerMapper, contractMapper,
            lineMapper, productMapper, installmentProductResolver, commandMapper, consentMapper, outboxMapper,
            customerInfoService, intakeService, identityService, new CreditIdentityProperties(),
            suggestionValidator, repayPlanEngine, requestFactory, riskDecisionProvider, bizStatusLogService,
            new JsonMapper());
        when(versionMapper.lambda()).thenReturn(versionWrapper);
        when(versionWrapper.eq(any(), any())).thenReturn(versionWrapper);
        when(versionWrapper.one()).thenReturn(null);
        when(applyMapper.lambda()).thenReturn(applyWrapper);
        when(applyWrapper.eq(any(), any())).thenReturn(applyWrapper);
        when(applyWrapper.one()).thenReturn(null);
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
