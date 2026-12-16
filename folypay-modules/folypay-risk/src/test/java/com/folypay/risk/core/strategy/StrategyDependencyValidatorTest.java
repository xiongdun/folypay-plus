package com.folypay.risk.core.strategy;

import cn.hutool.extra.spring.SpringUtil;
import com.folypay.risk.core.rule.ComparisonCondition;
import com.folypay.risk.core.rule.ConditionOperator;
import com.folypay.risk.core.rule.ValueType;
import com.folypay.risk.domain.RiskVariable;
import com.folypay.risk.domain.RiskVariableVersion;
import com.folypay.risk.mapper.RiskVariableMapper;
import com.folypay.risk.mapper.RiskVariableSetItemMapper;
import com.folypay.risk.mapper.RiskVariableSetMapper;
import com.folypay.risk.mapper.RiskVariableVersionMapper;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.context.support.StaticApplicationContext;
import tools.jackson.databind.json.JsonMapper;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@DisplayName("策略变量依赖发布检查")
class StrategyDependencyValidatorTest {

    private RiskVariableMapper variableMapper;
    private RiskVariableVersionMapper variableVersionMapper;
    private StrategyDependencyValidator validator;
    private CompiledStrategy strategy;

    @BeforeAll
    static void initializeJson() {
        StaticApplicationContext context = new StaticApplicationContext();
        context.getBeanFactory().registerSingleton("jsonMapper", JsonMapper.builder().build());
        context.refresh();
        new SpringUtil().setApplicationContext(context);
    }

    @BeforeEach
    void setUp() {
        variableMapper = mock(RiskVariableMapper.class);
        variableVersionMapper = mock(RiskVariableVersionMapper.class);
        validator = new StrategyDependencyValidator(variableMapper, variableVersionMapper,
            mock(RiskVariableSetMapper.class), mock(RiskVariableSetItemMapper.class));
        ComparisonCondition amount = ComparisonCondition.of("amount", ValueType.DECIMAL, ConditionOperator.GE, 100);
        strategy = new StrategyCompiler().compile(new StrategyDefinition("risk", "V1", "A",
            List.of(StrategyNode.of("A", "RULE_SET"), StrategyNode.of("B", "LIMIT")),
            List.of(new StrategyEdge("A", "B", amount))));
    }

    @Test
    @DisplayName("未知变量阻止发布并指出变量编码")
    void shouldRejectUnknownVariable() {
        when(variableMapper.selectByCode("amount")).thenReturn(null);
        StrategyValidationException exception = assertThrows(StrategyValidationException.class,
            () -> validator.validate(strategy, null, null));
        assertTrue(exception.getMessage().contains("amount"));
    }

    @Test
    @DisplayName("变量类型不兼容阻止发布")
    void shouldRejectIncompatibleVariableType() {
        RiskVariable variable = enabledVariable();
        RiskVariableVersion version = publishedVersion("STRING");
        when(variableMapper.selectByCode("amount")).thenReturn(variable);
        when(variableVersionMapper.selectByVersion(1L, "V1")).thenReturn(version);

        StrategyValidationException exception = assertThrows(StrategyValidationException.class,
            () -> validator.validate(strategy, null, null));
        assertTrue(exception.getMessage().contains("类型不兼容"));
    }

    @Test
    @DisplayName("已启用且当前版本已发布的兼容变量通过检查")
    void shouldAcceptPublishedCompatibleVariable() {
        RiskVariable variable = enabledVariable();
        RiskVariableVersion version = publishedVersion("NUMBER");
        when(variableMapper.selectByCode("amount")).thenReturn(variable);
        when(variableVersionMapper.selectByVersion(1L, "V1")).thenReturn(version);
        assertDoesNotThrow(() -> validator.validate(strategy, null, null));
    }

    private RiskVariable enabledVariable() {
        RiskVariable variable = new RiskVariable();
        variable.setVariableId(1L);
        variable.setVariableCode("amount");
        variable.setVariableStatus("ENABLED");
        variable.setCurrentVersion("V1");
        return variable;
    }

    private RiskVariableVersion publishedVersion(String dataType) {
        RiskVariableVersion version = new RiskVariableVersion();
        version.setVariableVersionId(1L);
        version.setVariableId(1L);
        version.setVersionNo("V1");
        version.setVersionStatus("PUBLISHED");
        version.setDataType(dataType);
        return version;
    }
}
