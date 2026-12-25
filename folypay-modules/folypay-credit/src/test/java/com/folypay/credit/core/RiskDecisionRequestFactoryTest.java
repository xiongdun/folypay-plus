package com.folypay.credit.core;

import com.folypay.credit.domain.CreditApply;
import com.folypay.credit.domain.CreditContract;
import com.folypay.credit.domain.CreditLine;
import com.folypay.credit.domain.CreditProduct;
import com.folypay.credit.domain.LoanApply;
import com.folypay.credit.mapper.CreditApplyMapper;
import com.folypay.credit.mapper.CreditContractMapper;
import com.folypay.credit.mapper.CreditLineMapper;
import com.folypay.credit.mapper.CreditProductMapper;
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
