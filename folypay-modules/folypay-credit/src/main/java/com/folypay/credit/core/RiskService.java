package com.folypay.credit.core;

import com.folypay.credit.domain.CreditApply;
import com.folypay.credit.domain.LoanApply;
import com.folypay.risk.api.domain.RemoteRiskDecisionBo;
import com.folypay.risk.api.domain.RemoteRiskEventBo;
import com.folypay.risk.api.domain.RemoteRiskEventReceipt;
import com.folypay.risk.api.domain.RemoteRiskSupplementResultVo;
import com.folypay.risk.api.domain.RemoteRiskSupplementSubmitBo;

import java.util.List;

/**
 * 风控决策服务(授信/用信)
 * credit 内部防腐端口，真实实现通过 risk 模块 Dubbo 契约调用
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

    /**
     * 使用已经固定的完整快照执行或恢复风险决策。
     *
     * @param request 固定决策请求
     * @return 当前处理状态或风险结果
     */
    RiskResult evaluate(RemoteRiskDecisionBo request);

    /**
     * 按原场景和请求流水号恢复结果，不重新作出业务决策。
     *
     * @param sceneCode 决策场景
     * @param requestId 原请求流水号
     * @return 已有状态或结果，不存在时返回null
     */
    RiskResult getDecision(String sceneCode, String requestId);

    /** 批量投递贷后事件并取得逐项回执。 */
    List<RemoteRiskEventReceipt> ingestEventBatch(List<RemoteRiskEventBo> events);

    /** 真实风险补件能力；Mock风险默认不支持，禁止模拟重评成功。 */
    default RemoteRiskSupplementResultVo submitSupplement(RemoteRiskSupplementSubmitBo request) {
        throw new UnsupportedOperationException("Risk supplement submission is not supported");
    }

    /** 按原决策和请求号查单，不触发重评。 */
    default RemoteRiskSupplementResultVo getSupplement(String sceneCode, Long decisionId, Long customerId,
                                                       String requestId) {
        throw new UnsupportedOperationException("Risk supplement query is not supported");
    }

}
