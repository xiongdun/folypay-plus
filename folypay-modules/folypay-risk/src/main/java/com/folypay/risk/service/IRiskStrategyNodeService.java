package com.folypay.risk.service;

import com.folypay.risk.core.strategy.CompiledStrategy;
import com.folypay.risk.domain.RiskStrategyVersion;
import com.folypay.risk.domain.vo.RiskStrategyNodeVo;

import java.util.List;

/**
 * 风险策略版本节点快照服务。
 */
public interface IRiskStrategyNodeService {

    /** 查询版本节点快照 */
    List<RiskStrategyNodeVo> queryByVersionId(Long strategyVersionId);

    /** 为可编辑版本重建编译节点快照 */
    void replaceDraftSnapshot(RiskStrategyVersion version, CompiledStrategy compiledStrategy);
}
