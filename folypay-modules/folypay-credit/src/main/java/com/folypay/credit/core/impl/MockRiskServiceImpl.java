package com.folypay.credit.core.impl;

import com.folypay.credit.core.RiskResult;
import com.folypay.credit.core.RiskService;
import com.folypay.credit.domain.CreditApply;
import com.folypay.credit.domain.LoanApply;
import org.springframework.stereotype.Service;

/**
 * 风控决策本地模拟实现
 * 默认通过并返回固定评分, 接入真实风控时以新实现替换本 Bean
 *
 * @author xiongdun
 * @since 2026/12/12
 */
@Service
public class MockRiskServiceImpl implements RiskService {

    /**
     * credit decision
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    public RiskResult creditDecision(CreditApply apply) {
        return RiskResult.pass(650);
    }

    /**
     * loan decision
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    public RiskResult loanDecision(LoanApply apply) {
        return RiskResult.pass(660);
    }

}
