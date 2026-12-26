package com.folypay.credit.core;

import com.folypay.credit.api.domain.apply.RemoteApplyMessage;
import com.folypay.credit.domain.CreditApply;
import com.folypay.credit.domain.CreditCustomer;
import com.folypay.credit.domain.CreditProduct;
import com.folypay.credit.mapper.CreditApplyMapper;
import com.folypay.credit.mapper.CreditContractMapper;
import com.folypay.credit.mapper.CreditCustomerFinanceMapper;
import com.folypay.credit.mapper.CreditCustomerMapper;
import com.folypay.credit.mapper.CreditLineMapper;
import com.folypay.credit.mapper.CreditProductMapper;
import com.folypay.risk.api.domain.RemoteRiskDecisionBo;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

@DisplayName("授信进件首批准入变量快照")
@ExtendWith(MockitoExtension.class)
class CreditAdmissionSnapshotTest {

    @Mock private CreditContractMapper contractMapper;
    @Mock private CreditLineMapper lineMapper;
    @Mock private CreditProductMapper productMapper;
    @Mock private CreditApplyMapper applyMapper;

    @Test
    @DisplayName("产品类型、征信评分与财务月收入月供进入授信固定快照")
    void shouldPopulateProductTypeAndCoreAdmissionVariables() {
        CreditProduct product = new CreditProduct();
        product.setProductType("INSTALLMENT");
        product.setInterestRate(new BigDecimal("0.120000"));
        when(productMapper.selectById(3L)).thenReturn(product);
        CreditCustomerFinanceMapper financeMapper = org.mockito.Mockito.mock(CreditCustomerFinanceMapper.class);
        when(financeMapper.sumMonthlyIncome(1L)).thenReturn(new BigDecimal("12000"));
        when(financeMapper.sumMonthlyObligation(1L)).thenReturn(new BigDecimal("3000"));
        RiskDecisionRequestFactory factory = new RiskDecisionRequestFactory(
            contractMapper, lineMapper, productMapper, applyMapper);
        factory.financeMapper = financeMapper;

        RemoteRiskDecisionBo request = factory.creditSnapshot(apply(), new RemoteApplyMessage());

        Map<String, Object> snapshot = request.getContextSnapshot();
        assertAll(
            () -> assertEquals("INSTALLMENT", snapshot.get("productType")),
            () -> assertEquals(650, ((Number) snapshot.get("bureau_score")).intValue()),
            () -> assertEquals(0, new BigDecimal("12000").compareTo(
                new BigDecimal(snapshot.get("monthlyIncome").toString()))),
            () -> assertEquals(0, new BigDecimal("3000").compareTo(
                new BigDecimal(snapshot.get("monthlyDebt").toString()))),
            () -> assertEquals(0, new BigDecimal("5000").compareTo(
                new BigDecimal(snapshot.get("applyAmount").toString()))),
            () -> assertEquals(0, new BigDecimal("0.12").compareTo(
                new BigDecimal(snapshot.get("baseRate").toString()))),
            () -> assertEquals(RiskDecisionRequestFactory.OFFLINE_DATA_VERSION, snapshot.get("offlineDataVersion"))
        );
    }

    @Test
    @DisplayName("财务资料缺失时客户月收入兜底且不伪造月供")
    void shouldFallBackToCustomerIncomeWithoutFabricatingDebt() {
        CreditProduct product = new CreditProduct();
        product.setProductType("CASH");
        product.setInterestRate(new BigDecimal("0.100000"));
        when(productMapper.selectById(3L)).thenReturn(product);
        CreditCustomer customer = new CreditCustomer();
        customer.setMonthlyIncome(new BigDecimal("9000"));
        CreditCustomerMapper customerMapper = org.mockito.Mockito.mock(CreditCustomerMapper.class);
        when(customerMapper.selectLatestByCustomerId(2L)).thenReturn(customer);
        RiskDecisionRequestFactory factory = new RiskDecisionRequestFactory(
            contractMapper, lineMapper, productMapper, applyMapper);
        factory.customerMapper = customerMapper;

        RemoteRiskDecisionBo request = factory.creditSnapshot(apply(), new RemoteApplyMessage());

        Map<String, Object> snapshot = request.getContextSnapshot();
        assertAll(
            () -> assertEquals("CASH", snapshot.get("productType")),
            () -> assertEquals(0, new BigDecimal("9000").compareTo(
                new BigDecimal(snapshot.get("monthlyIncome").toString()))),
            () -> assertFalse(snapshot.containsKey("monthlyDebt")),
            () -> assertTrue(snapshot.containsKey("bureau_score"))
        );
    }

    private CreditApply apply() {
        CreditApply apply = new CreditApply();
        apply.setApplyId(1L);
        apply.setApplyNo("CA-ADMISSION-1");
        apply.setCustomerId(2L);
        apply.setProductId(3L);
        apply.setApplyAmount(new BigDecimal("5000"));
        apply.setApplyTerm(12);
        apply.setApplyChannel("APP");
        apply.setBuroScore(650);
        apply.setCreateTime(LocalDateTime.of(2026, 12, 26, 10, 0));
        return apply;
    }
}
