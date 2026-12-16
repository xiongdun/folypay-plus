package com.folypay.risk.core.strategy;

import cn.hutool.extra.spring.SpringUtil;
import com.folypay.risk.core.rule.ComparisonCondition;
import com.folypay.risk.core.rule.ConditionOperator;
import com.folypay.risk.core.rule.LogicalCondition;
import com.folypay.risk.core.rule.LogicalOperator;
import com.folypay.risk.core.rule.ValueType;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.context.support.StaticApplicationContext;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

@DisplayName("策略历史样本回归与定义编解码")
class StrategyRegressionServiceTest {

    private final StrategyCompiler compiler = new StrategyCompiler();
    private final StrategyExecutor executor = new StrategyExecutor();
    private final StrategyRegressionService regressionService = new StrategyRegressionService();
    private final StrategyDefinitionCodec codec = new StrategyDefinitionCodec();

    @BeforeAll
    static void initializeJson() {
        StaticApplicationContext context = new StaticApplicationContext();
        context.getBeanFactory().registerSingleton("jsonMapper", JsonMapper.builder().build());
        context.refresh();
        new SpringUtil().setApplicationContext(context);
    }

    @Test
    @DisplayName("差异越界报告包含样本明细且不能通过门禁")
    void shouldRejectDifferenceAboveApprovedThreshold() {
        CompiledStrategy baseline = definition("V1", "100");
        CompiledStrategy candidate = definition("V2", "200");
        List<StrategyRegressionSample> samples = List.of(sample("S1", "150", baseline),
            sample("S2", "50", baseline));

        StrategyRegressionReport rejected = regressionService.regress(candidate, samples, BigDecimal.ZERO);
        StrategyRegressionReport approved = regressionService.regress(candidate, samples, new BigDecimal("0.5"));

        assertAll(
            () -> assertFalse(rejected.passed()),
            () -> assertEquals(1, rejected.differenceCount()),
            () -> assertEquals("S1", rejected.differences().getFirst().sampleId()),
            () -> assertEquals(List.of("A", "C"), rejected.differences().getFirst().expectedNodeIds()),
            () -> assertEquals(List.of("A", "B"), rejected.differences().getFirst().actualNodeIds()),
            () -> assertTrue(approved.passed())
        );
    }

    @Test
    @DisplayName("JSON编解码保留结构化条件且重新编译哈希一致")
    void shouldRoundTripDefinitionWithoutChangingArtifact() {
        StrategyDefinition source = new StrategyDefinition("risk", "V1", "A",
            List.of(StrategyNode.of("A", "RULE_SET"), StrategyNode.of("B", "LIMIT"),
                StrategyNode.of("C", "LIMIT")),
            List.of(new StrategyEdge("A", "B", condition("100.00")),
                new StrategyEdge("A", "C", LogicalCondition.of(LogicalOperator.NOT, condition("100.00")))));
        CompiledStrategy original = compiler.compile(source);

        String json = codec.toJson(source);
        CompiledStrategy restored = compiler.compile(codec.parse(json));

        assertEquals(original.artifactHash(), restored.artifactHash());
        assertEquals(original.normalizedContent(), restored.normalizedContent());
    }

    private StrategyRegressionSample sample(String id, String amount, CompiledStrategy baseline) {
        Map<String, Object> variables = Map.of("amount", new BigDecimal(amount));
        return new StrategyRegressionSample(id, variables, executor.execute(baseline, variables));
    }

    private CompiledStrategy definition(String version, String threshold) {
        return compiler.compile(new StrategyDefinition("risk", version, "A",
            List.of(StrategyNode.of("A", "RULE_SET"), StrategyNode.of("B", "LIMIT"),
                StrategyNode.of("C", "LIMIT")),
            List.of(new StrategyEdge("A", "B", condition(threshold)),
                new StrategyEdge("A", "C", LogicalCondition.of(LogicalOperator.NOT, condition(threshold))))));
    }

    private ComparisonCondition condition(String threshold) {
        return ComparisonCondition.of("amount", ValueType.DECIMAL, ConditionOperator.LT, threshold);
    }
}
