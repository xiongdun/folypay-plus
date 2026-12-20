package com.folypay.risk.core.decision;

import com.folypay.risk.core.variable.VariableResolutionEngine;
import com.folypay.risk.liteflow.decision.StrategyExecuteComponent;
import com.folypay.risk.service.DecisionApplicationService;
import com.folypay.risk.service.DecisionReplayService;
import com.folypay.risk.service.IRiskListEntryService;
import com.folypay.risk.service.IRiskStrategyReleaseService;
import com.folypay.risk.service.ModelInvocationService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.stereotype.Component;

import java.lang.reflect.Field;
import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

@DisplayName("在线主链调用关系防回退")
class OnlineDecisionMainlineContractTest {

    @Test
    @DisplayName("生产节点必须经过发布路由、冻结变量集、名单和模型执行器")
    void shouldKeepProductionAssetExecutionCallGraph() {
        assertAllFields(DecisionVersionResolver.class, IRiskStrategyReleaseService.class);
        assertAllFields(DecisionVariablePreparer.class, VariableResolutionEngine.class);
        assertAllFields(StrategyExecuteComponent.class, DecisionStrategyExecutor.class);
        assertAllFields(ReleasedDecisionStrategyExecutor.class, IRiskStrategyReleaseService.class,
            IRiskListEntryService.class, ModelInvocationService.class);
        assertAllFields(DecisionApplicationService.class, DecisionChainExecutor.class);
    }

    @Test
    @DisplayName("固定评分不能注册为生产执行器或参与历史回放")
    void shouldNotAllowFixedCalculatorAsProductionFallback() {
        assertNull(RiskAssessmentCalculator.class.getAnnotation(Component.class));
        assertFalse(hasField(StrategyExecuteComponent.class, RiskAssessmentCalculator.class));
        assertFalse(hasField(ReleasedDecisionStrategyExecutor.class, RiskAssessmentCalculator.class));
        assertFalse(hasField(DecisionReplayService.class, RiskAssessmentCalculator.class));
        assertFalse(Arrays.stream(RiskDecisionEvidencePersistence.class.getDeclaredMethods())
            .anyMatch(method -> "assessmentRule".equals(method.getName())));
    }

    private void assertAllFields(Class<?> owner, Class<?>... types) {
        for (Class<?> type : types) {
            assertTrue(hasField(owner, type), owner.getSimpleName() + " 缺少 " + type.getSimpleName() + " 调用关系");
        }
    }

    private boolean hasField(Class<?> owner, Class<?> type) {
        return Arrays.stream(owner.getDeclaredFields()).map(Field::getType).anyMatch(type::equals);
    }
}
