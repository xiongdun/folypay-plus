package com.folypay.risk.core.decision;

import com.folypay.risk.domain.RiskDecision;
import com.folypay.risk.service.IRiskDecisionService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.Objects;

/**
 * 解析关联新版本决策链路中的当前有效决策，旧版本只读保留。
 */
@Component
@RequiredArgsConstructor
public class DecisionLineageResolver {

    private final IRiskDecisionService decisionService;

    /**
     * 沿关联重评链路找到最新创建的有效版本。
     *
     * @param decisionId 任意历史决策ID
     * @return 当前有效版本；链路末端不存在时返回原决策
     */
    public RiskDecision currentEffective(Long decisionId) {
        RiskDecision current = decisionService.queryEntityById(decisionId);
        if (current == null) {
            return null;
        }
        int guard = 0;
        while (guard++ < 64) {
            RiskDecision next = decisionService.queryLatestByOriginalDecisionId(current.getDecisionId());
            if (next == null || !Objects.equals(next.getDecisionId(), current.getDecisionId())) {
                if (next == null) {
                    break;
                }
                current = next;
                continue;
            }
            break;
        }
        return current;
    }

    /**
     * 判断决策是否已被后续重评版本替代。
     *
     * @param decisionId 决策ID
     * @return 存在更新的关联重评版本时返回 true
     */
    public boolean isSuperseded(Long decisionId) {
        RiskDecision current = currentEffective(decisionId);
        return current != null && !Objects.equals(current.getDecisionId(), decisionId);
    }
}
