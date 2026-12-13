package com.folypay.credit.core;

import com.folypay.credit.domain.CreditApply;
import com.folypay.credit.domain.LoanApply;

/**
 * 风控决策服务(授信/用信)
 * 本地模拟实现, 预留 risk 模块 Dubbo 或真实风控引擎扩展点
 *
 * @author xiongdun
 * @since 2026/12/12
 */
public interface RiskService {

    /**
     * 授信风控决策
     */
    RiskResult creditDecision(CreditApply apply);

    /**
     * 用信风控决策
     */
    RiskResult loanDecision(LoanApply apply);

}
