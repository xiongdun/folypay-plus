package com.folypay.risk.core.strategy;

import com.folypay.risk.core.rule.ComparisonCondition;
import com.folypay.risk.core.rule.ConditionOperator;
import com.folypay.risk.core.rule.ValueType;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** 编译策略快照跨实例恢复与篡改拒绝测试。 */
class CompiledStrategySnapshotTest {

    private final JsonMapper jsonMapper = JsonMapper.builder().build();
    private final StrategyCompiler compiler = new StrategyCompiler(jsonMapper);

    @Test
    void restoresFrozenRuntimeDirectlyFromSharedSnapshot() {
        StrategyDefinition definition = new StrategyDefinition("CREDIT_TEST", "V1", "entry",
            List.of(new StrategyNode("entry", "RULE_SET", Map.of("ruleSetId", 10)),
                new StrategyNode("next", "RULE_SET", Map.of("ruleSetId", 11))),
            List.of(new StrategyEdge("entry", "next",
                ComparisonCondition.of("age", ValueType.INTEGER, ConditionOperator.GE, 18))));
        CompiledStrategy compiled = compiler.compile(definition);

        String cached = jsonMapper.writeValueAsString(compiled.snapshot());
        CompiledStrategySnapshot decoded = jsonMapper.readValue(cached, CompiledStrategySnapshot.class);
        CompiledStrategy restored = compiler.restore(decoded);

        assertEquals(compiled.artifactHash(), restored.artifactHash());
        assertEquals(compiled.normalizedContent(), restored.normalizedContent());
        assertEquals(compiled.topologicalOrder(), restored.topologicalOrder());
        assertEquals(compiled.node("entry").configuration(), restored.node("entry").configuration());
    }

    @Test
    void rejectsTamperedSnapshotEvenWhenEnvelopeSuppliesOldHash() {
        StrategyDefinition definition = new StrategyDefinition("CREDIT_TEST", "V1", "entry",
            List.of(new StrategyNode("entry", "RULE_SET", Map.of("ruleSetId", 10))), List.of());
        CompiledStrategySnapshot snapshot = compiler.compile(definition).snapshot();
        CompiledStrategySnapshot tampered = new CompiledStrategySnapshot(snapshot.strategyId(), snapshot.version(),
            snapshot.entryNodeId(), List.of(new StrategyNode("entry", "RULE_SET", Map.of("ruleSetId", 999))),
            snapshot.edges(), snapshot.topologicalOrder(), snapshot.subStrategies(), snapshot.normalizedContent(),
            snapshot.artifactHash());

        assertThrows(StrategyValidationException.class, () -> compiler.restore(tampered));
    }
}
