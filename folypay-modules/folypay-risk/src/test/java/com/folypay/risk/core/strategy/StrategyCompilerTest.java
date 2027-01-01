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
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@DisplayName("策略 DAG 编译、哈希与路由")
class StrategyCompilerTest {

    private final StrategyCompiler compiler = new StrategyCompiler();
    private final StrategyExecutor executor = new StrategyExecutor();

    @BeforeAll
    static void initializeJson() {
        StaticApplicationContext context = new StaticApplicationContext();
        context.getBeanFactory().registerSingleton("jsonMapper", JsonMapper.builder().build());
        context.refresh();
        new SpringUtil().setApplicationContext(context);
    }

    @Test
    @DisplayName("有效 DAG 生成确定性拓扑并按边条件路由")
    void shouldCompileValidDagAndRouteByConditions() {
        CompiledStrategy strategy = compiler.compile(branchingDefinition("v1", "100"));

        assertAll(
            () -> assertEquals(List.of("A", "B", "C", "D"), strategy.topologicalOrder()),
            () -> assertEquals(List.of("A", "B", "D"),
                executor.execute(strategy, Map.of("amount", new BigDecimal("150.00")))),
            () -> assertEquals(List.of("A", "C", "D"),
                executor.execute(strategy, Map.of("amount", new BigDecimal("50.00")))),
            () -> assertThrows(UnsupportedOperationException.class,
                () -> executor.execute(strategy, Map.of()).add("X"))
        );
    }

    @Test
    @DisplayName("未知上游或下游节点在编译前被阻止")
    void shouldRejectUnknownNodes() {
        StrategyDefinition unknownTarget = new StrategyDefinition("risk", "v1", "A",
            List.of(StrategyNode.of("A", "RULE_SET"), StrategyNode.of("B", "LIMIT")),
            List.of(StrategyEdge.between("A", "MISSING")));
        StrategyDefinition unknownSource = new StrategyDefinition("risk", "v1", "A",
            List.of(StrategyNode.of("A", "RULE_SET")),
            List.of(StrategyEdge.between("MISSING", "A")));

        assertAll(
            () -> assertTrue(assertThrows(StrategyValidationException.class,
                () -> compiler.compile(unknownTarget)).getMessage().contains("未知下游节点")),
            () -> assertTrue(assertThrows(StrategyValidationException.class,
                () -> compiler.compile(unknownSource)).getMessage().contains("未知上游节点"))
        );
    }

    @Test
    @DisplayName("孤立及不可达节点不能发布")
    void shouldRejectIsolatedNodes() {
        StrategyDefinition definition = new StrategyDefinition("risk", "v1", "A",
            List.of(StrategyNode.of("A", "RULE_SET"), StrategyNode.of("B", "SCORECARD"),
                StrategyNode.of("C", "LIMIT")),
            List.of(StrategyEdge.between("A", "B")));

        StrategyValidationException exception = assertThrows(StrategyValidationException.class,
            () -> compiler.compile(definition));
        assertTrue(exception.getMessage().contains("孤立或不可达节点"));
        assertTrue(exception.getMessage().contains("C"));
    }

    @Test
    @DisplayName("循环依赖包含涉及节点且不产生拓扑结果")
    void shouldRejectCyclicDag() {
        StrategyDefinition definition = new StrategyDefinition("risk", "v1", "A",
            List.of(StrategyNode.of("A", "RULE_SET"), StrategyNode.of("B", "SCORECARD"),
                StrategyNode.of("C", "LIMIT")),
            List.of(StrategyEdge.between("A", "B"), StrategyEdge.between("B", "C"),
                StrategyEdge.between("C", "A")));

        StrategyValidationException exception = assertThrows(StrategyValidationException.class,
            () -> compiler.compile(definition));
        assertTrue(exception.getMessage().contains("循环依赖"));
        assertTrue(exception.getMessage().contains("A"));
    }

    @Test
    @DisplayName("非法节点类型、重复节点和重复边均被拒绝")
    void shouldRejectInvalidDefinitions() {
        StrategyDefinition illegalType = new StrategyDefinition("risk", "v1", "A",
            List.of(StrategyNode.of("A", "GROOVY")), List.of());
        StrategyDefinition duplicateNode = new StrategyDefinition("risk", "v1", "A",
            List.of(StrategyNode.of("A", "RULE_SET"), StrategyNode.of("A", "MODEL")), List.of());
        StrategyDefinition duplicateEdge = new StrategyDefinition("risk", "v1", "A",
            List.of(StrategyNode.of("A", "RULE_SET"), StrategyNode.of("B", "LIMIT")),
            List.of(StrategyEdge.between("A", "B"), StrategyEdge.between("A", "B")));

        assertAll(
            () -> assertTrue(assertThrows(StrategyValidationException.class,
                () -> compiler.compile(illegalType)).getMessage().contains("非法策略节点类型")),
            () -> assertTrue(assertThrows(StrategyValidationException.class,
                () -> compiler.compile(duplicateNode)).getMessage().contains("节点标识重复")),
            () -> assertTrue(assertThrows(StrategyValidationException.class,
                () -> compiler.compile(duplicateEdge)).getMessage().contains("策略边重复")),
            () -> assertThrows(StrategyValidationException.class, () -> StrategyNodeType.from("SCRIPT"))
        );
    }

    @Test
    @DisplayName("规范化哈希与输入顺序无关且重复编译稳定")
    void shouldProduceStableCanonicalSha256() {
        StrategyDefinition definition = branchingDefinition("v1", "100.00");
        StrategyDefinition reordered = new StrategyDefinition(" risk ", "v1", " A ",
            List.of(definition.nodes().get(3), definition.nodes().get(2),
                definition.nodes().get(1), definition.nodes().get(0)),
            List.of(definition.edges().get(3), definition.edges().get(2),
                definition.edges().get(1), definition.edges().get(0)));

        CompiledStrategy first = compiler.compile(definition);
        CompiledStrategy second = compiler.compile(definition);
        CompiledStrategy third = compiler.compile(reordered);

        assertAll(
            () -> assertEquals(first.normalizedContent(), second.normalizedContent()),
            () -> assertEquals(first.artifactHash(), second.artifactHash()),
            () -> assertEquals(first.normalizedContent(), third.normalizedContent()),
            () -> assertEquals(first.artifactHash(), third.artifactHash()),
            () -> assertTrue(first.artifactHash().matches("[0-9a-f]{64}"))
        );
    }

    @Test
    @DisplayName("修改条件、配置或版本会改变制品哈希")
    void shouldChangeHashWhenDefinitionChanges() {
        CompiledStrategy original = compiler.compile(branchingDefinition("v1", "100"));
        CompiledStrategy changedCondition = compiler.compile(branchingDefinition("v1", "101"));
        CompiledStrategy changedVersion = compiler.compile(branchingDefinition("v2", "100"));
        StrategyDefinition changedConfiguration = new StrategyDefinition("risk", "v1", "A",
            List.of(new StrategyNode("A", "RULE_SET", Map.of("threshold", new BigDecimal("101"))),
                StrategyNode.of("B", "LIMIT")),
            List.of(StrategyEdge.between("A", "B")));
        StrategyDefinition originalConfiguration = new StrategyDefinition("risk", "v1", "A",
            List.of(new StrategyNode("A", "RULE_SET", Map.of("threshold", new BigDecimal("100"))),
                StrategyNode.of("B", "LIMIT")),
            List.of(StrategyEdge.between("A", "B")));

        assertAll(
            () -> assertNotEquals(original.artifactHash(), changedCondition.artifactHash()),
            () -> assertNotEquals(original.artifactHash(), changedVersion.artifactHash()),
            () -> assertNotEquals(compiler.compile(originalConfiguration).artifactHash(),
                compiler.compile(changedConfiguration).artifactHash())
        );
    }

    @Test
    @DisplayName("DECIMAL scale 和节点类型大小写在规范化后等价")
    void shouldNormalizeDecimalScaleAndNodeType() {
        StrategyDefinition first = new StrategyDefinition("risk", "v1", "A",
            List.of(new StrategyNode("A", "rule_set", Map.of("threshold", new BigDecimal("100.00")))),
            List.of());
        StrategyDefinition second = new StrategyDefinition("risk", "v1", "A",
            List.of(new StrategyNode("A", "RULE_SET", Map.of("threshold", new BigDecimal("100")))),
            List.of());

        assertEquals(compiler.compile(first).artifactHash(), compiler.compile(second).artifactHash());
    }

    @Test
    @DisplayName("编译对象及嵌套配置不可变，源集合修改不影响制品")
    void shouldKeepCompiledStrategyDeeplyImmutable() {
        List<String> nestedList = new ArrayList<>(List.of("LOW"));
        Map<String, Object> nestedMap = new HashMap<>();
        nestedMap.put("levels", nestedList);
        Map<String, Object> configuration = new HashMap<>();
        configuration.put("nested", nestedMap);
        List<StrategyNode> sourceNodes = new ArrayList<>();
        sourceNodes.add(new StrategyNode("A", "RULE_SET", configuration));
        List<StrategyEdge> sourceEdges = new ArrayList<>();
        StrategyDefinition definition = new StrategyDefinition("risk", "v1", "A", sourceNodes, sourceEdges);
        CompiledStrategy strategy = compiler.compile(definition);
        String originalContent = strategy.normalizedContent();

        nestedList.add("HIGH");
        nestedMap.put("newKey", "newValue");
        configuration.clear();
        sourceNodes.clear();
        sourceEdges.add(StrategyEdge.between("A", "A"));

        @SuppressWarnings("unchecked")
        Map<String, Object> compiledNested = (Map<String, Object>) strategy.nodes().get(0)
            .configuration().get("nested");
        @SuppressWarnings("unchecked")
        List<Object> compiledLevels = (List<Object>) compiledNested.get("levels");

        assertAll(
            () -> assertEquals(originalContent, strategy.normalizedContent()),
            () -> assertEquals(List.of("LOW"), compiledLevels),
            () -> assertThrows(UnsupportedOperationException.class, () -> compiledLevels.add("HIGH")),
            () -> assertThrows(UnsupportedOperationException.class, () -> compiledNested.put("x", "y")),
            () -> assertThrows(UnsupportedOperationException.class, () -> strategy.nodes().clear()),
            () -> assertThrows(UnsupportedOperationException.class, () -> strategy.edges().clear()),
            () -> assertThrows(UnsupportedOperationException.class, () -> strategy.topologicalOrder().clear()),
            () -> assertThrows(UnsupportedOperationException.class, () -> definition.nodes().clear())
        );
    }

    @Test
    @DisplayName("两阶段策略按阶段编译、保留阶段归属并与快照编解码一致")
    void shouldCompileStagedDefinitionAndRoundTripCodec() {
        StrategyDefinition definition = stagedDefinition();
        CompiledStrategy compiled = compiler.compile(definition);

        StrategyDefinitionCodec codec = new StrategyDefinitionCodec(JsonMapper.builder().build());
        StrategyDefinition decoded = codec.parse(codec.toJson(definition));
        CompiledStrategy decodedCompiled = compiler.compile(decoded);

        assertAll(
            () -> assertEquals(List.of("FRAUD", "CREDIT"), compiled.stages().stream()
                .map(StrategyStage::code).toList()),
            () -> assertEquals("FRAUD", compiled.node("fraud_list").stage()),
            () -> assertEquals("CREDIT", compiled.node("credit_rule").stage()),
            () -> assertEquals("FRAUD", compiled.stage("CREDIT").gateFromStage()),
            () -> assertEquals(compiled.artifactHash(), decodedCompiled.artifactHash()),
            () -> assertEquals(compiled.normalizedContent(), decodedCompiled.normalizedContent()),
            () -> assertTrue(compiled.staged()),
            () -> assertEquals("FRAUD", compiled.stages().getFirst().code())
        );
    }

    @Test
    @DisplayName("历史无阶段策略的规范化内容与哈希不受阶段能力影响")
    void shouldKeepLegacyHashWithoutStageFields() {
        CompiledStrategy legacy = compiler.compile(branchingDefinition("v1", "100"));

        assertAll(
            () -> assertTrue(!legacy.staged()),
            () -> assertTrue(legacy.stages().isEmpty()),
            () -> assertTrue(!legacy.normalizedContent().contains("\"stages\"")),
            () -> assertTrue(!legacy.normalizedContent().contains("\"stage\""))
        );
    }

    @Test
    @DisplayName("非法阶段声明、门控引用、跨阶段边和阶段孤立节点被拒绝")
    void shouldRejectInvalidStageDefinitions() {
        List<StrategyNode> nodes = List.of(StrategyNode.staged("fraud", "RULE_SET", Map.of(), "FRAUD"),
            StrategyNode.staged("credit", "RULE_SET", Map.of(), "CREDIT"));

        StrategyDefinition orphanNodeStage = new StrategyDefinition("risk", "v1", "fraud",
            List.of(StrategyNode.of("fraud", "RULE_SET"), StrategyNode.staged("credit", "RULE_SET", Map.of(), "CREDIT")),
            List.of(StrategyEdge.between("fraud", "credit")), List.of(StrategyStage.of("FRAUD")));
        StrategyDefinition duplicateStage = new StrategyDefinition("risk", "v1", "fraud", nodes, List.of(),
            List.of(StrategyStage.of("FRAUD"), StrategyStage.of("fraud")));
        StrategyDefinition forwardGate = new StrategyDefinition("risk", "v1", "fraud", nodes, List.of(),
            List.of(StrategyStage.gated("FRAUD", "CREDIT", List.of("PASS")), StrategyStage.of("CREDIT")));
        StrategyDefinition noGate = new StrategyDefinition("risk", "v1", "fraud", nodes, List.of(),
            List.of(StrategyStage.of("FRAUD"), StrategyStage.of("CREDIT")));
        StrategyDefinition badVerdict = new StrategyDefinition("risk", "v1", "fraud", nodes, List.of(),
            List.of(StrategyStage.of("FRAUD"), StrategyStage.gated("CREDIT", "FRAUD", List.of("UNKNOWN"))));
        StrategyDefinition crossEdge = new StrategyDefinition("risk", "v1", "fraud", nodes,
            List.of(StrategyEdge.between("fraud", "credit")), List.of(StrategyStage.of("FRAUD"),
                StrategyStage.gated("CREDIT", "FRAUD", List.of("PASS"))));
        StrategyDefinition entryNotFirst = new StrategyDefinition("risk", "v1", "credit", nodes, List.of(),
            List.of(StrategyStage.of("FRAUD"), StrategyStage.gated("CREDIT", "FRAUD", List.of("PASS"))));

        assertAll(
            () -> assertThrows(StrategyValidationException.class, () -> compiler.compile(orphanNodeStage)),
            () -> assertThrows(StrategyValidationException.class, () -> compiler.compile(duplicateStage)),
            () -> assertThrows(StrategyValidationException.class, () -> compiler.compile(forwardGate)),
            () -> assertThrows(StrategyValidationException.class, () -> compiler.compile(noGate)),
            () -> assertThrows(StrategyValidationException.class, () -> compiler.compile(badVerdict)),
            () -> assertThrows(StrategyValidationException.class, () -> compiler.compile(crossEdge)),
            () -> assertThrows(StrategyValidationException.class, () -> compiler.compile(entryNotFirst))
        );
    }

    @Test
    @DisplayName("阶段快照跨实例恢复后保持阶段声明并拒绝篡改阶段")
    void shouldRestoreStagedSnapshotAndRejectTampering() {
        CompiledStrategy compiled = compiler.compile(stagedDefinition());
        StrategyCompiler fresh = new StrategyCompiler(JsonMapper.builder().build());
        CompiledStrategy restored = fresh.restore(compiled.snapshot());

        CompiledStrategySnapshot snapshot = compiled.snapshot();
        CompiledStrategySnapshot tampered = new CompiledStrategySnapshot(snapshot.strategyId(),
            snapshot.version(), snapshot.entryNodeId(), snapshot.nodes(), snapshot.edges(),
            snapshot.topologicalOrder(), snapshot.subStrategies(), snapshot.normalizedContent(),
            snapshot.artifactHash(), List.of(StrategyStage.of("FRAUD")));

        assertAll(
            () -> assertEquals(compiled.artifactHash(), restored.artifactHash()),
            () -> assertEquals(compiled.stages(), restored.stages()),
            () -> assertThrows(StrategyValidationException.class, () -> fresh.restore(tampered))
        );
    }

    private StrategyDefinition stagedDefinition() {
        return new StrategyDefinition("CREDIT_TEST", "V1", "fraud_list",
            List.of(StrategyNode.staged("fraud_list", "RULE_SET", Map.of("ruleSetId", 1), "FRAUD"),
                StrategyNode.staged("fraud_verdict", "RULE_SET", Map.of("ruleSetId", 2), "FRAUD"),
                StrategyNode.staged("credit_rule", "RULE_SET", Map.of("ruleSetId", 3), "CREDIT"),
                StrategyNode.staged("credit_verdict", "RULE_SET", Map.of("ruleSetId", 4), "CREDIT")),
            List.of(StrategyEdge.between("fraud_list", "fraud_verdict"),
                StrategyEdge.between("credit_rule", "credit_verdict")),
            List.of(StrategyStage.of("FRAUD"),
                StrategyStage.gated("CREDIT", "FRAUD", List.of("PASS", "MANUAL"))));
    }

    private StrategyDefinition branchingDefinition(String version, String threshold) {
        ComparisonCondition highAmount = ComparisonCondition.of("amount", ValueType.DECIMAL,
            ConditionOperator.GE, threshold);
        LogicalCondition notHighAmount = LogicalCondition.of(LogicalOperator.NOT, highAmount);
        return new StrategyDefinition("risk", version, "A",
            List.of(StrategyNode.of("A", "RULE_SET"), StrategyNode.of("B", "SCORECARD"),
                StrategyNode.of("C", "MODEL"), StrategyNode.of("D", "LIMIT")),
            List.of(new StrategyEdge("A", "B", highAmount), new StrategyEdge("A", "C", notHighAmount),
                StrategyEdge.between("B", "D"), StrategyEdge.between("C", "D")));
    }
}
