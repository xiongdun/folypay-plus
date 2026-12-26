package com.folypay.credit.core;

import com.folypay.credit.domain.CreditApply;
import com.folypay.credit.domain.CreditApplyPayload;
import com.folypay.credit.domain.CreditContract;
import com.folypay.credit.domain.CreditCustomer;
import com.folypay.credit.domain.CreditCustomerContact;
import com.folypay.credit.domain.CreditCustomerDevice;
import com.folypay.credit.domain.CreditLine;
import com.folypay.credit.domain.CreditLoanOverdueStats;
import com.folypay.credit.domain.CreditProduct;
import com.folypay.credit.domain.LoanApply;
import com.folypay.credit.domain.LoanContract;
import com.folypay.credit.mapper.CreditApplyMapper;
import com.folypay.credit.mapper.CreditApplyPayloadMapper;
import com.folypay.credit.mapper.CreditContractMapper;
import com.folypay.credit.mapper.CreditCustomerContactMapper;
import com.folypay.credit.mapper.CreditCustomerDeviceMapper;
import com.folypay.credit.mapper.CreditCustomerFinanceMapper;
import com.folypay.credit.mapper.CreditCustomerMapper;
import com.folypay.credit.mapper.CreditLineMapper;
import com.folypay.credit.mapper.CreditProductMapper;
import com.folypay.credit.mapper.LoanContractMapper;
import com.folypay.credit.mapper.RepayScheduleMapper;
import com.folypay.credit.service.IIdentityVerificationService;
import com.folypay.risk.api.domain.RemoteRiskDecisionBo;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

/**
 * 用信风险快照完整性：负债、活跃借据、历史逾期、额度使用、KYC、设备与门店上下文。
 */
@ExtendWith(MockitoExtension.class)
class LoanSnapshotContextTest {

    @Mock private CreditContractMapper contractMapper;
    @Mock private CreditLineMapper lineMapper;
    @Mock private CreditProductMapper productMapper;
    @Mock private CreditApplyMapper applyMapper;
    @Mock private CreditCustomerMapper customerMapper;
    @Mock private CreditCustomerFinanceMapper financeMapper;
    @Mock private LoanContractMapper loanContractMapper;
    @Mock private RepayScheduleMapper repayScheduleMapper;
    @Mock private CreditCustomerDeviceMapper deviceMapper;
    @Mock private CreditCustomerContactMapper contactMapper;
    @Mock private CreditApplyPayloadMapper payloadMapper;
    @Mock private IIdentityVerificationService identityVerificationService;

    @Test
    @DisplayName("用信快照包含最新负债、活跃借据、历史逾期、额度使用、KYC、设备、联系人及门店渠道上下文")
    void shouldBuildCompleteLoanSnapshot() {
        CreditApply source = new CreditApply();
        source.setApplyId(4L);
        source.setCustomerId(11L);
        source.setBuroScore(700);
        source.setRiskScore(720);
        source.setApplyChannel("MALL");
        source.setMallOrderNo("MO-1");
        source.setGoodsId(8L);
        source.setGoodsName("Phone");
        source.setApplyAmount(new BigDecimal("8000"));
        source.setDownPayment(new BigDecimal("2000"));
        source.setApplyTerm(12);
        source.setPurpose("PURCHASE");
        source.setPartnerReqNo("PR-1");

        CreditContract contract = new CreditContract();
        contract.setContractId(33L);
        contract.setContractNo("CT-1");
        contract.setApplyId(4L);
        contract.setCustomerId(11L);
        contract.setProductId(22L);
        contract.setCurrency("MXN");
        contract.setBizStatus("EFFECTIVE");
        CreditLine line = new CreditLine();
        line.setLineId(2L);
        line.setCreditContractId(33L);
        line.setCustomerId(11L);
        line.setProductId(22L);
        line.setTotalAmount(new BigDecimal("10000"));
        line.setUsedAmount(new BigDecimal("4000"));
        line.setAvailableAmount(new BigDecimal("6000"));
        line.setFrozenAmount(BigDecimal.ZERO);
        line.setCurrency("MXN");
        line.setBizStatus("NORMAL");
        line.setVersion(3);
        CreditProduct product = new CreditProduct();
        product.setProductId(22L);
        product.setInterestRate(new BigDecimal("0.15"));
        LoanApply apply = new LoanApply();
        apply.setLoanApplyId(9L);
        apply.setApplyNo("LA-9");
        apply.setCreditContractId(33L);
        apply.setLineId(2L);
        apply.setCustomerId(11L);
        apply.setProductId(22L);
        apply.setLoanAmount(new BigDecimal("5000"));
        apply.setLoanTerm(12);
        apply.setInterestRate(new BigDecimal("0.15"));
        apply.setCurrency("MXN");
        apply.setDeviceId("DEV-LOAN");
        apply.setApplyChannel("MALL");
        apply.setPartnerReqNo("MO-1");

        when(contractMapper.selectById(33L)).thenReturn(contract);
        when(lineMapper.selectById(2L)).thenReturn(line);
        when(productMapper.selectById(22L)).thenReturn(product);
        when(applyMapper.selectById(4L)).thenReturn(source);

        CreditCustomer customer = new CreditCustomer();
        customer.setCustomerId(11L);
        customer.setCustomerNo("CUST-11");
        customer.setMonthlyIncome(new BigDecimal("15000"));
        customer.setKycLevel("VERIFIED");
        customer.setProcessStatus("PASS");
        customer.setBizStatus("NORMAL");
        customer.setOccupation("EMPLOYED");
        customer.setBuroScore(700);
        when(customerMapper.selectLatestByCustomerId(11L)).thenReturn(customer);
        when(financeMapper.sumMonthlyIncome(4L)).thenReturn(new BigDecimal("15000"));
        when(financeMapper.sumMonthlyObligation(4L)).thenReturn(new BigDecimal("3200"));
        when(financeMapper.sumObligationBalance(4L)).thenReturn(new BigDecimal("45000"));

        LoanContract activeLoan = new LoanContract();
        activeLoan.setLoanContractId(50L);
        activeLoan.setBillNo("BILL-50");
        activeLoan.setPrincipal(new BigDecimal("12000"));
        activeLoan.setCurrency("MXN");
        activeLoan.setInterestRate(new BigDecimal("0.18"));
        activeLoan.setLoanTerm(12);
        activeLoan.setRepayMethod("EQUAL_INSTALLMENT");
        activeLoan.setBizStatus("OVERDUE");
        when(loanContractMapper.selectActiveByCustomerId(11L)).thenReturn(List.of(activeLoan));
        when(repayScheduleMapper.selectOutstandingByCustomerId(11L)).thenReturn(new BigDecimal("32000"));
        CreditLoanOverdueStats stats = new CreditLoanOverdueStats();
        stats.setOverdueScheduleCount(2L);
        stats.setOverdueAmount(new BigDecimal("4500"));
        stats.setOverdueLoanCount(1L);
        stats.setEarliestOverdueDueDate(LocalDateTime.now().minusDays(12));
        stats.setLastRepaymentTime(LocalDateTime.now().minusDays(3));
        when(repayScheduleMapper.selectOverdueStatsByCustomerId(eq(11L), any(LocalDateTime.class)))
            .thenReturn(stats);

        CreditCustomerDevice device = new CreditCustomerDevice();
        device.setDeviceHash("HASH-DEV");
        device.setBrand("BRAND");
        device.setModel("MODEL");
        device.setOs("Android");
        device.setRooted("0");
        device.setEmulator("0");
        device.setProxyFlag("0");
        device.setSensorConsistent("Y");
        device.setCaptureVersion("SDK-2");
        device.setIp("10.0.0.1");
        when(deviceMapper.selectByApplyId(4L)).thenReturn(List.of(device));

        CreditCustomerContact contact = new CreditCustomerContact();
        contact.setContactRole("SPOUSE");
        contact.setExistingCustomerFlag("1");
        contact.setInformedFlag("1");
        when(contactMapper.selectByApplyId(4L)).thenReturn(List.of(contact));

        CreditApplyPayload payload = new CreditApplyPayload();
        payload.setPayload("{\"storeId\":\"S-1\",\"storeName\":\"Store One\",\"applyInfo\":{\"storeNo\":\"SN-1\"}}");
        when(payloadMapper.selectLatestByApplyId(4L)).thenReturn(payload);
        when(identityVerificationService.currentKycStatus(4L)).thenReturn("PASS");

        RiskDecisionRequestFactory factory = new RiskDecisionRequestFactory(contractMapper, lineMapper,
            productMapper, applyMapper);
        factory.customerMapper = customerMapper;
        factory.financeMapper = financeMapper;
        factory.loanContractMapper = loanContractMapper;
        factory.repayScheduleMapper = repayScheduleMapper;
        factory.deviceMapper = deviceMapper;
        factory.contactMapper = contactMapper;
        factory.payloadMapper = payloadMapper;
        factory.identityVerificationService = identityVerificationService;

        RemoteRiskDecisionBo request = factory.loanSnapshot(apply);

        Map<String, Object> snapshot = request.getContextSnapshot();
        Map<String, Object> profile = map(snapshot.get("customerProfile"));
        Map<String, Object> debt = map(snapshot.get("incomeAndDebt"));
        List<?> activeLoans = (List<?>) snapshot.get("activeLoans");
        Map<String, Object> history = map(snapshot.get("repaymentHistory"));
        Map<String, Object> usage = map(snapshot.get("lineUsage"));
        Map<String, Object> kyc = map(snapshot.get("kycContext"));
        Map<String, Object> deviceContext = map(snapshot.get("deviceContext"));
        Map<String, Object> store = map(snapshot.get("storeContext"));
        Map<String, Object> contacts = map(snapshot.get("contactSummary"));

        assertAll(
            () -> assertEquals(11L, profile.get("customerId")),
            () -> assertEquals("VERIFIED", profile.get("kycLevel")),
            () -> assertEquals("EMPLOYED", profile.get("occupation")),
            () -> assertEquals(0, new BigDecimal("15000").compareTo((BigDecimal) debt.get("monthlyIncome"))),
            () -> assertEquals(0, new BigDecimal("3200").compareTo((BigDecimal) debt.get("declaredMonthlyObligation"))),
            () -> assertEquals(0, new BigDecimal("45000").compareTo((BigDecimal) debt.get("declaredObligationBalance"))),
            () -> assertEquals(0, new BigDecimal("32000").compareTo((BigDecimal) debt.get("activeLoanOutstanding"))),
            () -> assertEquals(1, activeLoans.size()),
            () -> assertEquals("BILL-50", map(activeLoans.get(0)).get("billNo")),
            () -> assertEquals("OVERDUE", map(activeLoans.get(0)).get("bizStatus")),
            () -> assertEquals(2L, history.get("overdueScheduleCount")),
            () -> assertEquals(0, new BigDecimal("4500").compareTo((BigDecimal) history.get("overdueAmount"))),
            () -> assertEquals(1L, history.get("overdueLoanCount")),
            () -> assertEquals(Boolean.TRUE, history.get("overdueFlag")),
            () -> assertTrue((Long) history.get("maxOverdueDays") >= 12L),
            () -> assertEquals(0, new BigDecimal("0.4000").compareTo((BigDecimal) usage.get("usageRate"))),
            () -> assertEquals("NORMAL", usage.get("bizStatus")),
            () -> assertEquals("PASS", kyc.get("kycStatus")),
            () -> assertEquals("VERIFIED", kyc.get("kycLevel")),
            () -> assertEquals("HASH-DEV", deviceContext.get("deviceHash")),
            () -> assertEquals("Android", deviceContext.get("os")),
            () -> assertEquals("SDK-2", deviceContext.get("captureVersion")),
            () -> assertEquals(Boolean.TRUE, deviceContext.get("ipPresent")),
            () -> assertEquals("MALL", store.get("applyChannel")),
            () -> assertEquals("MO-1", store.get("mallOrderNo")),
            () -> assertEquals(8L, store.get("goodsId")),
            () -> assertEquals("Phone", store.get("goodsName")),
            () -> assertEquals(0, new BigDecimal("2000").compareTo((BigDecimal) store.get("downPayment"))),
            () -> assertEquals(0, new BigDecimal("10000").compareTo((BigDecimal) store.get("goodsPrice"))),
            () -> assertEquals(12, store.get("installmentTerm")),
            () -> assertEquals("S-1", store.get("storeId")),
            () -> assertEquals("Store One", store.get("storeName")),
            () -> assertEquals("SN-1", store.get("storeNo")),
            () -> assertEquals(1, contacts.get("contactCount")),
            () -> assertEquals(List.of("SPOUSE"), contacts.get("contactRoles")),
            () -> assertEquals(1, contacts.get("existingCustomerCount")),
            () -> assertEquals("loan-snapshot-v2", request.getExtensions().get("snapshotSchemaVersion"))
        );
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> map(Object value) {
        return (Map<String, Object>) value;
    }
}
