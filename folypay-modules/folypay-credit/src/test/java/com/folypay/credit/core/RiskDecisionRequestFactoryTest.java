package com.folypay.credit.core;

import com.folypay.credit.domain.CreditApply;
import com.folypay.credit.domain.CreditApplyPayload;
import com.folypay.credit.domain.CreditContract;
import com.folypay.credit.domain.CreditLine;
import com.folypay.credit.domain.CreditProduct;
import com.folypay.credit.domain.LoanApply;
import com.folypay.credit.mapper.CreditApplyMapper;
import com.folypay.credit.mapper.CreditApplyPayloadMapper;
import com.folypay.credit.mapper.CreditContractMapper;
import com.folypay.credit.mapper.CreditLineMapper;
import com.folypay.credit.mapper.CreditProductMapper;
import com.folypay.risk.api.domain.FraudSignalCodes;
import com.folypay.risk.api.domain.RemoteRiskDecisionBo;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.when;

/** 用信风险快照评分来源测试。 */
@ExtendWith(MockitoExtension.class)
class RiskDecisionRequestFactoryTest {

    @Mock private CreditContractMapper contractMapper;
    @Mock private CreditLineMapper lineMapper;
    @Mock private CreditProductMapper productMapper;
    @Mock private CreditApplyMapper applyMapper;
    @Mock private CreditApplyPayloadMapper payloadMapper;

    @Test
    void mallWithoutBuroScoreUsesActualCreditRiskScore() {
        CreditApply source = stubSnapshot(null, 720);

        RemoteRiskDecisionBo request = factory().loanSnapshot(loanApply());

        assertEquals(720, request.getContextSnapshot().get("baseScore"));
        assertEquals(720, request.getContextSnapshot().get("creditRiskScore"));
        assertEquals(720, source.getRiskScore());
        assertEquals(RiskDecisionRequestFactory.OFFLINE_DATA_VERSION,
            request.getContextSnapshot().get("offlineDataVersion"));
    }

    @Test
    void buroScoreRemainsPreferredWhenPresent() {
        stubSnapshot(800, 720);

        RemoteRiskDecisionBo request = factory().loanSnapshot(loanApply());

        assertEquals(800, request.getContextSnapshot().get("baseScore"));
        assertEquals(720, request.getContextSnapshot().get("creditRiskScore"));
        assertEquals(RiskDecisionRequestFactory.OFFLINE_DATA_VERSION,
            request.getContextSnapshot().get("offlineDataVersion"));
    }

    @Test
    void creditSnapshotRecordsStoreEmployeeAndSalespersonContext() {
        CreditApply apply = new CreditApply();
        apply.setApplyId(21L);
        apply.setApplyNo("CA-STORE-1");
        apply.setCustomerId(22L);
        apply.setProductId(23L);
        apply.setApplyAmount(new java.math.BigDecimal("5000"));
        apply.setApplyChannel("MALL");
        apply.setMallOrderNo("MO-21");
        CreditProduct product = new CreditProduct();
        product.setProductType("INSTALLMENT");
        when(productMapper.selectById(23L)).thenReturn(product);
        CreditApplyPayload payload = new CreditApplyPayload();
        payload.setPayload("{\"storeId\":\"S-21\",\"storeName\":\"Store 21\","
            + "\"employeeId\":\"E-21\",\"employeeName\":\"Staff 21\","
            + "\"salespersonId\":\"SP-21\",\"batchKey\":\"BATCH-21\","
            + "\"keyFieldEditCount\":2,\"applyInfo\":{\"storeNo\":\"SN-21\"}}");
        when(payloadMapper.selectLatestByApplyId(21L)).thenReturn(payload);
        RiskDecisionRequestFactory factory = factory();
        factory.payloadMapper = payloadMapper;

        RemoteRiskDecisionBo request = factory.creditSnapshot(apply, new com.folypay.credit.api.domain.apply.RemoteApplyMessage());

        @SuppressWarnings("unchecked")
        java.util.Map<String, Object> store = (java.util.Map<String, Object>) request.getContextSnapshot()
            .get("storeContext");
        assertEquals("S-21", store.get("storeId"));
        assertEquals("SN-21", store.get("storeNo"));
        assertEquals("E-21", store.get("employeeId"));
        assertEquals("SP-21", store.get("salespersonId"));
        assertEquals("BATCH-21", store.get("batchKey"));
        assertEquals(2, store.get("keyFieldEditCount"));
    }

    @Test
    void limitAdjustSnapshotFixesOfflineDataVersion() {
        CreditContract contract = new CreditContract();
        contract.setContractId(31L);
        contract.setContractNo("CC-31");
        contract.setCustomerId(32L);
        contract.setProductId(33L);
        contract.setContractAmount(new java.math.BigDecimal("20000"));
        CreditLine line = new CreditLine();
        line.setLineId(34L);
        line.setCreditContractId(31L);
        line.setCustomerId(32L);
        line.setTotalAmount(new java.math.BigDecimal("15000"));
        line.setUsedAmount(new java.math.BigDecimal("2000"));
        line.setAvailableAmount(new java.math.BigDecimal("13000"));

        RemoteRiskDecisionBo request = RiskDecisionRequestFactory.limitAdjustSnapshot(contract, line,
            new java.math.BigDecimal("18000"), "behavior upgrade", "LA-1", "SYSTEM");

        assertEquals("LIMIT_ADJUST", request.getSceneCode());
        assertEquals(RiskDecisionRequestFactory.OFFLINE_DATA_VERSION,
            request.getContextSnapshot().get("offlineDataVersion"));
        assertEquals(34L, request.getContextSnapshot().get("lineId"));
        assertEquals(new java.math.BigDecimal("18000"), request.getContextSnapshot().get("targetAmount"));
    }

    @Test
    void creditSnapshotKeepsFraudSignalsAlignedWithMergedVariablesAndNeverBuildsFraudDomain() {
        CreditApply apply = new CreditApply();
        apply.setApplyId(21L);
        apply.setApplyNo("CA-MERGED-1");
        apply.setCustomerId(22L);
        apply.setProductId(23L);
        apply.setApplyAmount(new java.math.BigDecimal("6000"));
        apply.setApplyChannel("MALL");
        apply.setApplyTerm(12);
        apply.setCurrency("MXN");
        apply.setBuroScore(720);
        CreditProduct product = new CreditProduct();
        product.setProductId(23L);
        product.setProductType("INSTALLMENT");
        product.setInterestRate(new java.math.BigDecimal("0.32"));
        product.setMaxAmount(new java.math.BigDecimal("20000"));
        when(productMapper.selectById(23L)).thenReturn(product);
        FraudSignalAssembler assembler = org.mockito.Mockito.mock(FraudSignalAssembler.class);
        java.util.Map<String, Object> signals = new java.util.LinkedHashMap<>();
        signals.put(FraudSignalCodes.IDENTITY_HISTORY_FRAUD_COUNT, 0L);
        signals.put(FraudSignalCodes.DEVICE_ROOTED_FLAG, false);
        signals.put(FraudSignalCodes.FACE_MATCH_SCORE, new java.math.BigDecimal("92"));
        signals.put(FraudSignalCodes.DEVICE_RISK_SCORE, new java.math.BigDecimal("5"));
        when(assembler.assemble(org.mockito.ArgumentMatchers.eq(apply), org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.eq(product)))
            .thenReturn(signals);
        RiskDecisionRequestFactory factory = factory();
        factory.fraudSignalAssembler = assembler;

        RemoteRiskDecisionBo request = factory.creditSnapshot(apply,
            new com.folypay.credit.api.domain.apply.RemoteApplyMessage());

        java.util.Set<String> mergedCreditVariables = java.util.Set.of(
            "applyAmount", "productType", "riskAmountLimit", "baseRate", "riskPremium",
            "monthlyDebt", "monthlyIncome", "monthlyInstallment", "recent_apply_count_7d",
            "recent_apply_count_30d", "recent_apply_count_90d", "recent_apply_amount_30d",
            "recent_apply_avg_per_day_30d", "debt_to_income_ratio", "installment_income_ratio",
            "bureau_score", "blacklist_hit", "device_risk_score", "multi_institution_count_30d");
        java.util.Set<String> snapshotVariableKeys = java.util.Set.of(
            "applyAmount", "productType", "riskAmountLimit", "baseRate", "riskPremium", "bureau_score");
        org.junit.jupiter.api.Assertions.assertAll(
            () -> org.junit.jupiter.api.Assertions.assertEquals("CREDIT", request.getSceneCode()),
            () -> org.junit.jupiter.api.Assertions.assertEquals("CREDIT", request.getBizType()),
            () -> org.junit.jupiter.api.Assertions.assertNull(request.getDecisionDomain()),
            () -> org.junit.jupiter.api.Assertions.assertEquals("CA-MERGED-1", request.getRequestId()),
            () -> org.junit.jupiter.api.Assertions.assertTrue(mergedCreditVariables.containsAll(snapshotVariableKeys)),
            () -> snapshotVariableKeys.forEach(key -> org.junit.jupiter.api.Assertions.assertTrue(
                request.getContextSnapshot().containsKey(key), key)),
            () -> signals.forEach((code, value) ->
                org.junit.jupiter.api.Assertions.assertEquals(value, request.getContextSnapshot().get(code), code)),
            () -> org.junit.jupiter.api.Assertions.assertTrue(signals.keySet().contains(FraudSignalCodes.DEVICE_RISK_SCORE)),
            () -> org.junit.jupiter.api.Assertions.assertTrue(mergedCreditVariables.contains(FraudSignalCodes.DEVICE_RISK_SCORE)),
            () -> org.mockito.Mockito.verify(assembler).assemble(org.mockito.ArgumentMatchers.eq(apply),
                org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.eq(product))
        );
    }

    private LoanApply loanApply() {
        LoanApply apply = new LoanApply();
        apply.setCreditContractId(1L);
        apply.setLineId(2L);
        apply.setProductId(3L);
        return apply;
    }

    private RiskDecisionRequestFactory factory() {
        return new RiskDecisionRequestFactory(contractMapper, lineMapper, productMapper, applyMapper);
    }

    private CreditApply stubSnapshot(Integer buroScore, Integer riskScore) {
        LoanApply apply = new LoanApply();
        apply.setCreditContractId(1L);
        apply.setLineId(2L);
        apply.setProductId(3L);
        CreditContract contract = new CreditContract();
        contract.setApplyId(4L);
        CreditLine line = new CreditLine();
        CreditProduct product = new CreditProduct();
        CreditApply source = new CreditApply();
        source.setBuroScore(buroScore);
        source.setRiskScore(riskScore);
        when(contractMapper.selectById(1L)).thenReturn(contract);
        when(lineMapper.selectById(2L)).thenReturn(line);
        when(productMapper.selectById(3L)).thenReturn(product);
        when(applyMapper.selectById(4L)).thenReturn(source);
        return source;
    }
}
