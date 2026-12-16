package com.folypay.risk.core.decision;

import com.folypay.risk.enums.FinalFlag;
import com.folypay.risk.enums.ProcessStatus;
import com.folypay.risk.enums.RiskResult;
import org.springframework.stereotype.Component;

/**
 * 将内核输出统一映射为处理状态、风险结果和最终标记。
 */
@Component
public class DecisionStateMapper {

    /**
     * 映射决策状态，技术失败和等待数据均不伪造业务风险结论。
     *
     * @param outcome 决策内核输出
     * @return 三个状态字段的一致组合
     */
    public DecisionState map(DecisionOutcome outcome) {
        if (outcome == null) {
            throw new IllegalArgumentException("决策输出不能为空");
        }
        return switch (outcome) {
            case PASS -> state(ProcessStatus.SUCCESS, RiskResult.PASS, FinalFlag.Y);
            case REJECT -> state(ProcessStatus.SUCCESS, RiskResult.REJECT, FinalFlag.Y);
            case MANUAL -> state(ProcessStatus.SUCCESS, RiskResult.MANUAL, FinalFlag.N);
            case SUPPLEMENT -> state(ProcessStatus.SUCCESS, RiskResult.SUPPLEMENT, FinalFlag.N);
            case WAITING_DATA -> new DecisionState(ProcessStatus.WAITING_DATA.getCode(), null, FinalFlag.N.getCode());
            case FAIL -> new DecisionState(ProcessStatus.FAIL.getCode(), null, FinalFlag.N.getCode());
        };
    }

    private DecisionState state(ProcessStatus processStatus, RiskResult riskResult, FinalFlag finalFlag) {
        return new DecisionState(processStatus.getCode(), riskResult.getCode(), finalFlag.getCode());
    }
}
