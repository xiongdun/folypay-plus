package com.folypay.risk.service;

import com.folypay.risk.domain.RiskPostloanStrategyLifecycle;
import com.folypay.risk.mapper.RiskPostloanStrategyLifecycleMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** 生命周期独立事务写入，确保并发冲突等被拒绝操作也留下审计事实。 */
@Service
@RequiredArgsConstructor
public class PostloanStrategyLifecycleService {
    private final RiskPostloanStrategyLifecycleMapper lifecycleMapper;

    @Transactional(propagation = Propagation.REQUIRES_NEW, rollbackFor = Exception.class)
    public void append(RiskPostloanStrategyLifecycle row) {
        lifecycleMapper.insert(row);
    }
}
