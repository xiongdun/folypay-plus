package com.folypay.credit.service.impl;

import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.mybatis.core.mapper.LambdaCrudChainWrapper;
import com.folypay.credit.api.domain.apply.*;
import com.folypay.credit.domain.*;
import com.folypay.credit.domain.vo.CreditApplyPayloadVo;
import com.folypay.credit.enums.GrantBizStatusEnum;
import com.folypay.credit.enums.ProcessStatusEnum;
import com.folypay.credit.mapper.*;
import com.folypay.credit.service.ICreditIntakeExtraService;
import com.folypay.credit.service.ICreditOutboxEventService;
import com.folypay.credit.service.ICustomerInfoService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

/**
 * 进件受理单元测试(幂等/分类型落库/原始报文快照/触发审批链/CLABE校验)
 *
 * @author xiongdun
 * @since 2026/12/13
 */
@ExtendWith(MockitoExtension.class)
class CreditIntakeServiceImplTest {

    @Mock
    private ICustomerInfoService customerInfoService;
    @Mock
    private CreditApplyMapper applyMapper;
    @Mock
    private CreditCustomerMapper customerMapper;
    @Mock
    private CreditApplyPayloadMapper payloadMapper;
    @Mock
    private CreditCustomerEmploymentMapper employmentMapper;
    @Mock
    private CreditCustomerAddressMapper addressMapper;
    @Mock
    private CreditCustomerBankMapper bankMapper;
    @Mock
    private CreditCustomerDocumentMapper documentMapper;
    @Mock
    private CreditCustomerDeviceMapper deviceMapper;
    @Mock
    private CreditCustomerBuroMapper buroMapper;
    @Mock
    private LambdaCrudChainWrapper<CreditApplyPayload, CreditApplyPayloadVo> payloadWrapper;
    @Mock
    private ICreditIntakeExtraService extraService;
    @Mock
    private ICreditOutboxEventService outboxService;
    @Mock
    private CreditRiskDecisionService riskDecisionService;

    private CreditIntakeServiceImpl service;

    @BeforeEach
    void setup() {
        service = new CreditIntakeServiceImpl(
            customerInfoService, applyMapper, customerMapper, payloadMapper,
            employmentMapper, addressMapper, bankMapper, documentMapper, deviceMapper, buroMapper,
            new JsonMapper(), extraService, outboxService, riskDecisionService);
    }

    private RemoteApplyMessage buildMessage() {
        RemoteApplyMessage msg = new RemoteApplyMessage();
        ApplyHeader header = new ApplyHeader();
        header.setSeqNo("SEQ-1");
        header.setChannel("App");
        header.setPartnerReqNo("P-1");
        msg.setHeader(header);
        ApplyInfo applyInfo = new ApplyInfo();
        applyInfo.setProductId(1L);
        applyInfo.setApplyAmount(new BigDecimal("5000"));
        msg.setApplyInfo(applyInfo);
        CustomerBasicInfo basic = new CustomerBasicInfo();
        basic.setDocumentType("INE");
        basic.setDocumentNumber("INE123");
        basic.setCustomerName("Juan Perez");
        basic.setMobile("+525512345678");
        msg.setCustomerInfo(basic);
        EmploymentInfo emp = new EmploymentInfo();
        emp.setOccupation("DEV");
        emp.setMonthlyIncome(new BigDecimal("10000"));
        msg.setEmployments(List.of(emp));
        AddressInfo addr = new AddressInfo();
        addr.setState("CDMX");
        msg.setAddresses(List.of(addr));
        BankInfo bank = new BankInfo();
        bank.setClabe("123456789012345678");
        msg.setBanks(List.of(bank));
        DocumentInfo doc = new DocumentInfo();
        doc.setDocType("INE_FRONT");
        msg.setDocuments(List.of(doc));
        DeviceInfo device = new DeviceInfo();
        device.setDeviceId("D-1");
        device.setRooted(true);
        msg.setDevice(device);
        BuroInfo buro = new BuroInfo();
        buro.setBuroScore(700);
        msg.setBuro(buro);
        return msg;
    }

    private void mockPayloadChain(CreditApplyPayload one) {
        when(payloadMapper.lambda()).thenReturn(payloadWrapper);
        when(payloadWrapper.eq(any(), any())).thenReturn(payloadWrapper);
        when(payloadWrapper.one()).thenReturn(one);
    }

    private CustomerInfo stubCustomer() {
        CustomerInfo info = new CustomerInfo();
        info.setCustomerId(100L);
        when(customerInfoService.reuseOrCreate(any())).thenReturn(info);
        return info;
    }

    private void stubOutbox() {
        CreditOutboxEvent event = new CreditOutboxEvent();
        event.setOutboxId(900L);
        when(outboxService.enqueueCreditDecision(any(), any())).thenReturn(event);
    }

    @Test
    void testApplyCredit_Duplicate() {
        CreditApplyPayload exist = new CreditApplyPayload();
        exist.setApplyId(55L);
        exist.setCustomerId(100L);
        mockPayloadChain(exist);
        CreditApply existApply = new CreditApply();
        existApply.setApplyNo("CA55");
        when(applyMapper.selectById(55L)).thenReturn(existApply);

        RemoteApplyResult result = service.applyCredit(buildMessage());

        assertTrue(result.getDuplicated());
        assertEquals("DUPLICATE", result.getStatus());
        assertEquals(55L, result.getApplyId());
        assertEquals("CA55", result.getApplyNo());
        verify(applyMapper, never()).insert(any(CreditApply.class));
    }

    @Test
    void testApplyCredit_Success() {
        mockPayloadChain(null);
        stubCustomer();
        stubOutbox();

        RemoteApplyResult result = service.applyCredit(buildMessage());

        assertFalse(result.getDuplicated());
        assertEquals("ACCEPTED", result.getStatus());
        assertEquals(100L, result.getCustomerId());
        assertNotNull(result.getApplyId());
        assertTrue(result.getApplyNo().startsWith("CA"));

        ArgumentCaptor<CreditApply> applyCaptor = ArgumentCaptor.forClass(CreditApply.class);
        verify(applyMapper).insert(applyCaptor.capture());
        assertEquals(100L, applyCaptor.getValue().getCustomerId());
        assertEquals("MXN", applyCaptor.getValue().getCurrency());
        assertEquals(ProcessStatusEnum.PENDING.getCode(), applyCaptor.getValue().getProcessStatus());
        assertEquals(GrantBizStatusEnum.APPLYING.getCode(), applyCaptor.getValue().getBizStatus());
        assertEquals(700, applyCaptor.getValue().getBuroScore());

        verify(customerMapper).insert(any(CreditCustomer.class));

        ArgumentCaptor<CreditCustomerEmployment> empCaptor = ArgumentCaptor.forClass(CreditCustomerEmployment.class);
        verify(employmentMapper).insert(empCaptor.capture());
        assertEquals(result.getApplyId(), empCaptor.getValue().getApplyId());
        assertEquals(100L, empCaptor.getValue().getCustomerId());
        assertEquals("INE123", empCaptor.getValue().getDocumentNumber());
        assertEquals("Juan Perez", empCaptor.getValue().getCustomerName());
        assertEquals("INE", empCaptor.getValue().getDocumentType());

        verify(addressMapper).insert(any(CreditCustomerAddress.class));
        verify(bankMapper).insert(any(CreditCustomerBank.class));
        verify(documentMapper).insert(any(CreditCustomerDocument.class));

        ArgumentCaptor<CreditCustomerDevice> deviceCaptor = ArgumentCaptor.forClass(CreditCustomerDevice.class);
        verify(deviceMapper).insert(deviceCaptor.capture());
        assertEquals("1", deviceCaptor.getValue().getRooted());
        verify(buroMapper).insert(any(CreditCustomerBuro.class));

        ArgumentCaptor<CreditApplyPayload> payloadCaptor = ArgumentCaptor.forClass(CreditApplyPayload.class);
        verify(payloadMapper).insert(payloadCaptor.capture());
        assertEquals("SEQ-1", payloadCaptor.getValue().getSeqNo());
        assertTrue(payloadCaptor.getValue().getPayload().contains("SEQ-1"));

        verify(outboxService).enqueueCreditDecision(any(CreditApply.class), any(RemoteApplyMessage.class));
        verify(riskDecisionService).triggerAfterCommit(900L);
        // 扩展分区随主流程一并落库
        verify(extraService).saveExtras(any(), eq(result.getApplyId()), eq(100L));
    }

    @Test
    void testApplyCredit_ImmediateRiskFailureDoesNotRollbackIntake() {
        mockPayloadChain(null);
        stubCustomer();
        stubOutbox();
        doThrow(new ServiceException("risk timeout")).when(riskDecisionService).triggerAfterCommit(900L);

        RemoteApplyResult result = service.applyCredit(buildMessage());

        assertEquals("ACCEPTED", result.getStatus());
        verify(applyMapper).insert(any(CreditApply.class));
        verify(payloadMapper).insert(any(CreditApplyPayload.class));
        verify(outboxService).enqueueCreditDecision(any(), any());
    }

    @Test
    void testApplyCredit_InvalidClabe() {
        mockPayloadChain(null);
        stubCustomer();
        RemoteApplyMessage msg = buildMessage();
        msg.getBanks().get(0).setClabe("123");
        ServiceException ex = assertThrows(ServiceException.class, () -> service.applyCredit(msg));
        assertTrue(ex.getMessage().contains("CLABE"));
    }

    @Test
    void testApplyCredit_InstallmentComputesApplyAmount() {
        mockPayloadChain(null);
        stubCustomer();
        stubOutbox();
        RemoteApplyMessage msg = buildMessage();
        msg.getApplyInfo().setGoodsPrice(new BigDecimal("12000"));
        msg.getApplyInfo().setDownPayment(new BigDecimal("2000"));
        msg.getApplyInfo().setGoodsId(9L);
        msg.getApplyInfo().setGoodsName("Moto X");
        msg.getApplyInfo().setMallOrderNo("MO1");

        service.applyCredit(msg);

        ArgumentCaptor<CreditApply> captor = ArgumentCaptor.forClass(CreditApply.class);
        verify(applyMapper).insert(captor.capture());
        assertEquals(0, new BigDecimal("10000").compareTo(captor.getValue().getApplyAmount()));
        assertEquals(0, new BigDecimal("2000").compareTo(captor.getValue().getDownPayment()));
        assertEquals(9L, captor.getValue().getGoodsId());
        assertEquals("Moto X", captor.getValue().getGoodsName());
        assertEquals("MO1", captor.getValue().getMallOrderNo());
    }

    @Test
    void testApplyCredit_InstallmentDownPaymentExceedsPrice() {
        mockPayloadChain(null);
        stubCustomer();
        RemoteApplyMessage msg = buildMessage();
        msg.getApplyInfo().setGoodsPrice(new BigDecimal("10000"));
        msg.getApplyInfo().setDownPayment(new BigDecimal("10000"));

        ServiceException ex = assertThrows(ServiceException.class, () -> service.applyCredit(msg));
        assertTrue(ex.getMessage().contains("首付"));
        verify(applyMapper, never()).insert(any(CreditApply.class));
    }

}
