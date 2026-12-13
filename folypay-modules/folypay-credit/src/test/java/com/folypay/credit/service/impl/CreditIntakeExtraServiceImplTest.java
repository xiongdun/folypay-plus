package com.folypay.credit.service.impl;

import com.folypay.common.mybatis.core.mapper.LambdaCrudChainWrapper;
import com.folypay.credit.api.domain.apply.*;
import com.folypay.credit.domain.*;
import com.folypay.credit.domain.vo.CreditApplyVo;
import com.folypay.credit.domain.vo.CreditCustomerFinanceVo;
import com.folypay.credit.domain.vo.CustomerInfoVo;
import com.folypay.credit.enums.ConsentMethodEnum;
import com.folypay.credit.enums.GuarantorConsentStatusEnum;
import com.folypay.credit.mapper.*;
import com.folypay.credit.service.ICreditConsentService;
import com.folypay.credit.service.ICustomerInfoService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

/**
 * 进件受理扩展单元测试(联系人/担保人纳入主档/担保人授权/收入与负债/验证结果)
 *
 * @author xiongdun
 * @since 2026/12/13
 */
@ExtendWith(MockitoExtension.class)
class CreditIntakeExtraServiceImplTest {

    @Mock
    private ICreditConsentService consentService;
    @Mock
    private ICustomerInfoService customerInfoService;
    @Mock
    private CreditApplyMapper applyMapper;
    @Mock
    private CustomerInfoMapper customerInfoMapper;
    @Mock
    private LambdaCrudChainWrapper<CustomerInfo, CustomerInfoVo> customerWrapper;
    @Mock
    private CreditCustomerContactMapper contactMapper;
    @Mock
    private CreditCustomerGuarantorMapper guarantorMapper;
    @Mock
    private CreditCustomerFinanceMapper financeMapper;
    @Mock
    private LambdaCrudChainWrapper<CreditCustomerFinance, CreditCustomerFinanceVo> financeWrapper;
    @Mock
    private CreditCustomerVerificationMapper verificationMapper;

    @InjectMocks
    private CreditIntakeExtraServiceImpl extraService;

    private CustomerBasicInfo basic() {
        CustomerBasicInfo basic = new CustomerBasicInfo();
        basic.setDocumentType("INE");
        basic.setDocumentNumber("INE123");
        basic.setCustomerName("Juan Perez");
        return basic;
    }

    private RemoteApplyMessage message() {
        RemoteApplyMessage message = new RemoteApplyMessage();
        message.setCustomerInfo(basic());
        return message;
    }

    @Test
    void testSaveContacts() {
        when(customerInfoMapper.lambda()).thenReturn(customerWrapper);
        when(customerWrapper.eq(any(), any())).thenReturn(customerWrapper);
        when(customerWrapper.exists()).thenReturn(true, false);

        ContactInfo reference = new ContactInfo();
        reference.setContactRole("PERSONAL_REFERENCE");
        reference.setFirstName("Maria");
        reference.setMobile("+525500000001");
        reference.setInformed(true);
        ContactInfo spouse = new ContactInfo();
        spouse.setContactRole("SPOUSE");
        spouse.setFirstName("Ana");
        spouse.setMobile("+525500000002");
        spouse.setInformed(false);
        spouse.setMaritalRegime("SEPARACION_BIENES");
        RemoteApplyMessage message = message();
        message.setContacts(List.of(reference, spouse));

        extraService.saveExtras(message, 1L, 100L);

        ArgumentCaptor<CreditCustomerContact> captor = ArgumentCaptor.forClass(CreditCustomerContact.class);
        verify(contactMapper, times(2)).insert(captor.capture());
        CreditCustomerContact savedReference = captor.getAllValues().get(0);
        CreditCustomerContact savedSpouse = captor.getAllValues().get(1);
        assertEquals("PERSONAL_REFERENCE", savedReference.getContactRole());
        assertEquals("1", savedReference.getInformedFlag());
        assertEquals("1", savedReference.getExistingCustomerFlag());
        assertEquals("SPOUSE", savedSpouse.getContactRole());
        assertEquals("0", savedSpouse.getInformedFlag());
        assertEquals("0", savedSpouse.getExistingCustomerFlag());
        assertEquals("SEPARACION_BIENES", savedSpouse.getMaritalRegime());
        assertEquals(1L, savedSpouse.getApplyId());
        assertEquals(100L, savedSpouse.getCustomerId());
        assertEquals("INE123", savedSpouse.getDocumentNumber());
        assertEquals("Juan Perez", savedSpouse.getCustomerName());
    }

    private GuarantorInfo guarantor(String evidence) {
        GuarantorInfo info = new GuarantorInfo();
        info.setGuarantorRole("AVAL");
        info.setDocumentType("INE");
        info.setDocumentNumber("INE999");
        info.setCustomerName("Carlos Lopez");
        info.setMobile("+525500000009");
        info.setConsentEvidence(evidence);
        return info;
    }

    @Test
    void testSaveGuarantor_FirstTimeAndPendingConsent() {
        // 主档中不存在: 建档并返回新主档ID; 未提供授权证据, 标记待补授权
        CustomerInfo newInfo = new CustomerInfo();
        newInfo.setCustomerId(200L);
        when(customerInfoService.reuseOrCreate(any())).thenReturn(newInfo);
        RemoteApplyMessage message = message();
        message.setGuarantors(List.of(guarantor(null)));

        extraService.saveExtras(message, 1L, 100L);

        ArgumentCaptor<CustomerBasicInfo> basicCaptor = ArgumentCaptor.forClass(CustomerBasicInfo.class);
        verify(customerInfoService).reuseOrCreate(basicCaptor.capture());
        assertEquals("INE999", basicCaptor.getValue().getDocumentNumber());

        ArgumentCaptor<CreditCustomerGuarantor> captor = ArgumentCaptor.forClass(CreditCustomerGuarantor.class);
        verify(guarantorMapper).insert(captor.capture());
        CreditCustomerGuarantor saved = captor.getValue();
        // 双方身份: 借款人一侧与担保人一侧分别保存
        assertEquals(100L, saved.getCustomerId());
        assertEquals("INE123", saved.getDocumentNumber());
        assertEquals("Juan Perez", saved.getCustomerName());
        assertEquals(200L, saved.getGuarantorCustomerId());
        assertEquals("INE999", saved.getGuarantorDocumentNumber());
        assertEquals("Carlos Lopez", saved.getGuarantorCustomerName());
        assertEquals(GuarantorConsentStatusEnum.PENDING.getCode(), saved.getConsentStatus());
        assertNull(saved.getConsentId());
        // 报文自带的授权列表为空时不会新建担保人授权记录
        verify(consentService, never()).saveConsents(argThat(list -> list != null && !list.isEmpty()), any(), any(), any());
    }

    @Test
    void testSaveGuarantor_ExistingAndAuthorized() {
        // 主档中已存在: 直接使用已有主档ID; 提供授权证据, 关联授权记录
        CustomerInfo existing = new CustomerInfo();
        existing.setCustomerId(300L);
        when(customerInfoService.reuseOrCreate(any())).thenReturn(existing);
        CreditCustomerConsent consent = new CreditCustomerConsent();
        consent.setId(77L);
        when(consentService.saveConsents(any(), eq(1L), eq(100L), any())).thenReturn(List.of(consent));
        RemoteApplyMessage message = message();
        message.setGuarantors(List.of(guarantor("signed-by-guarantor")));

        extraService.saveExtras(message, 1L, 100L);

        ArgumentCaptor<CreditCustomerGuarantor> captor = ArgumentCaptor.forClass(CreditCustomerGuarantor.class);
        verify(guarantorMapper).insert(captor.capture());
        assertEquals(300L, captor.getValue().getGuarantorCustomerId());
        assertEquals(GuarantorConsentStatusEnum.AUTHORIZED.getCode(), captor.getValue().getConsentStatus());
        assertEquals(77L, captor.getValue().getConsentId());
        ArgumentCaptor<List<ConsentInfo>> consentCaptor = ArgumentCaptor.forClass(List.class);
        // 第一次保存报文自带的(空)授权列表, 第二次保存担保人本人授权
        verify(consentService, times(2)).saveConsents(consentCaptor.capture(), eq(1L), eq(100L), any());
        ConsentInfo consentInfo = consentCaptor.getAllValues().get(1).get(0);
        assertEquals(CreditIntakeExtraServiceImpl.GUARANTOR_CONSENT_TYPE, consentInfo.getConsentType());
        assertEquals(ConsentMethodEnum.EXPRESS_WRITTEN.getCode(), consentInfo.getConsentMethod());
        assertEquals("signed-by-guarantor", consentInfo.getEvidence());
    }

    private CreditCustomerFinance finance(String type, String amount) {
        CreditCustomerFinance entity = new CreditCustomerFinance();
        entity.setFinanceType(type);
        entity.setAmount(new BigDecimal(amount));
        return entity;
    }

    @Test
    void testSaveFinancesAndRatio() {
        RemoteApplyMessage message = message();
        FinanceInfo income = new FinanceInfo();
        income.setFinanceType("INCOME");
        income.setCategory("REMESA");
        income.setAmount(new BigDecimal("3000"));
        FinanceInfo obligation = new FinanceInfo();
        obligation.setFinanceType("OBLIGATION");
        obligation.setInstitution("Banco X");
        obligation.setAmount(new BigDecimal("2500"));
        message.setFinances(List.of(income, obligation));
        extraService.saveExtras(message, 1L, 100L);
        ArgumentCaptor<CreditCustomerFinance> captor = ArgumentCaptor.forClass(CreditCustomerFinance.class);
        verify(financeMapper, times(2)).insert(captor.capture());
        assertEquals("REMESA", captor.getAllValues().get(0).getCategory());
        assertEquals("Banco X", captor.getAllValues().get(1).getInstitution());

        when(financeMapper.lambda()).thenReturn(financeWrapper);
        when(financeWrapper.eq(any(), any())).thenReturn(financeWrapper);
        when(financeWrapper.list()).thenReturn(List.of(
            finance("INCOME", "10000"), finance("INCOME", "5000"), finance("OBLIGATION", "3000"), finance("OBLIGATION", "2000")));
        assertEquals(new BigDecimal("0.3333"), extraService.calculateDebtToIncomeRatio(1L));
    }

    @Test
    void testCalculateRatio_NoIncome() {
        when(financeMapper.lambda()).thenReturn(financeWrapper);
        when(financeWrapper.eq(any(), any())).thenReturn(financeWrapper);
        when(financeWrapper.list()).thenReturn(List.of(finance("OBLIGATION", "3000")));
        assertNull(extraService.calculateDebtToIncomeRatio(1L));
    }

    @Test
    void testSaveVerification() {
        CreditApply apply = new CreditApply();
        apply.setApplyId(1L);
        apply.setCustomerId(100L);
        when(applyMapper.selectById(1L)).thenReturn(apply);
        CustomerInfo customerInfo = new CustomerInfo();
        customerInfo.setDocumentType("INE");
        customerInfo.setDocumentNumber("INE123");
        customerInfo.setCustomerName("Juan Perez");
        when(customerInfoMapper.selectById(100L)).thenReturn(customerInfo);

        extraService.saveVerification(1L, "CURP", "PASS", new BigDecimal("0.98"), "RENAPO", "{\"ok\":true}");

        ArgumentCaptor<CreditCustomerVerification> captor = ArgumentCaptor.forClass(CreditCustomerVerification.class);
        verify(verificationMapper).insert(captor.capture());
        CreditCustomerVerification saved = captor.getValue();
        assertEquals(1L, saved.getApplyId());
        assertEquals(100L, saved.getCustomerId());
        assertEquals("INE123", saved.getDocumentNumber());
        assertEquals("CURP", saved.getCheckType());
        assertEquals("PASS", saved.getResult());
        assertEquals(new BigDecimal("0.98"), saved.getScore());
        assertEquals("RENAPO", saved.getSource());
        assertEquals("{\"ok\":true}", saved.getRawResponse());
        assertNotNull(saved.getCheckedTime());
    }

}
