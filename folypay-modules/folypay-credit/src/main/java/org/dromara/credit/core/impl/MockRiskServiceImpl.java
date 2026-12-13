package org.dromara.credit.core.impl;

import org.dromara.credit.core.RiskResult;
import org.dromara.credit.core.RiskService;
import org.dromara.credit.domain.CreditApply;
import org.dromara.credit.domain.LoanApply;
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
