package com.folypay.risk.core.strategy;

import com.folypay.common.encrypt.utils.EncryptUtils;
import com.folypay.risk.api.domain.RemoteRiskDisposition;
import com.folypay.risk.core.decision.DecisionOutcome;
import com.folypay.risk.core.decision.DecisionVersion;
import com.folypay.risk.core.decision.RiskAssessment;
import com.folypay.risk.core.model.ModelExecutionRequest;
import com.folypay.risk.core.model.ModelExecutionResult;
import com.folypay.risk.core.model.ModelMetadata;
import com.folypay.risk.core.model.ScorecardModelExecutor;
import com.folypay.risk.core.variable.CoreVariableCatalog;
import com.folypay.risk.core.variable.CoreVariableCatalog.CoreVariableDefinition;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

@DisplayName("首批准入变量策略、A卡评分卡与分层处置策略")
class FirstBatchCreditAdmissionCatalogTest {

    private final JsonMapper jsonMapper = JsonMapper.builder().build();
    private final StrategyDefinitionCodec codec = new StrategyDefinitionCodec(jsonMapper);
    private final StrategyCompiler compiler = new StrategyCompiler(jsonMapper);
    private final StrategyAssessmentEvaluator evaluator = new StrategyAssessmentEvaluator(codec, jsonMapper);

    @Test
    @DisplayName("冻结变量集覆盖两类产品核心变量且策略定义可编译与JSON往返一致")
    void shouldDefinePublishableVariablePoliciesAndCompileStrategy() {
        Set<String> expected = new LinkedHashSet<>(CoreVariableCatalog.productCodes(CoreVariableCatalog.PRODUCT_CASH));
        expected.addAll(CoreVariableCatalog.productCodes(CoreVariableCatalog.PRODUCT_INSTALLMENT));
        expected.addAll(List.of("applyAmount", "productType", "riskAmountLimit", "baseRate", "riskPremium"));
        List<String> codes = FirstBatchCreditAdmissionCatalog.variableCodes();
        StrategyDefinition definition = FirstBatchCreditAdmissionCatalog.strategyDefinition(
            FirstBatchCreditAdmissionCatalog.STRATEGY_CODE, FirstBatchCreditAdmissionCatalog.STRATEGY_VERSION, 21L);
        CompiledStrategy compiled = compiler.compile(definition);
        String json = codec.toJson(definition);
        CompiledStrategy restored = compiler.compile(codec.parse(json));

        assertAll(
            () -> assertEquals(expected.size(), codes.size()),
            () -> assertTrue(codes.containsAll(expected)),
            () -> assertEquals(codes.size(), Set.copyOf(codes).size()),
            () -> assertTrue(codes.stream().allMatch(code -> CoreVariableCatalog.all().containsKey(code))),
            () -> assertTrue(FirstBatchCreditAdmissionCatalog.MODEL_INPUT_VARIABLES.stream().allMatch(codes::contains)),
            () -> assertEquals("A_CARD_SCORE", compiled.entryNodeId()),
            () -> assertEquals(List.of("A_CARD_SCORE", "LIMIT", "PRICING", "ADMISSION_RULES"),
                compiled.topologicalOrder()),
            () -> assertEquals(compiled.artifactHash(), restored.artifactHash()),
            () -> assertEquals(4, definition.nodes().size()),
            () -> assertTrue(definition.nodes().stream().allMatch(node -> codes.containsAll(
                conditionVariables(node.configuration())))),
            () -> assertEquals("FAIL",
                StrategyDegradePolicy.artifactPath(FirstBatchCreditAdmissionCatalog.DEGRADE_POLICY_JSON))
        );
    }

    @Test
    @DisplayName("优质现金客户标准通过并返回A卡评分、风险等级与额度利率建议")
    void shouldPassPrimeCashCustomerWithScorecardResult() {
        RiskAssessment assessment = assess(primeCash());

        assertAll(
            () -> assertEquals(DecisionOutcome.PASS, assessment.outcome()),
            () -> assertEquals("B", assessment.riskGrade()),
            () -> assertEquals(0, new BigDecimal("620").compareTo(assessment.riskScore())),
            () -> assertTrue(assessment.reasonCodes().contains("PRIME_PASS")),
            () -> assertTrue(assessment.dispositions().isEmpty()),
            () -> assertEquals(0, new BigDecimal("8000").compareTo(assessment.suggestion().getAmount())),
            () -> assertEquals(0, new BigDecimal("0.13").compareTo(assessment.suggestion().getRate())),
            () -> assertNull(assessment.suggestion().getTerm())
        );
    }

    @Test
    @DisplayName("现金贷高月供收入比通过小额短期分层处置并覆盖额度期限建议")
    void shouldApplyLowAmountShortTermForHighDtiCash() {
        Map<String, Object> variables = primeCash();
        variables.put("debt_to_income_ratio", new BigDecimal("0.50"));

        RiskAssessment assessment = assess(variables);

        assertAll(
            () -> assertEquals(DecisionOutcome.PASS, assessment.outcome()),
            () -> assertEquals("C", assessment.riskGrade()),
            () -> assertEquals(List.of("APPROVE_LOW_AMOUNT"), dispositionCodes(assessment)),
            () -> assertEquals(0, new BigDecimal("3000").compareTo(assessment.suggestion().getAmount())),
            () -> assertEquals(6, assessment.suggestion().getTerm()),
            () -> assertTrue(assessment.reasonCodes().contains("HIGH_DTI_LOW_AMOUNT"))
        );
    }

    @Test
    @DisplayName("消费分期月供收入比偏高执行降额分层处置并保留定价建议")
    void shouldReduceLimitForInstallmentIncomeRatio() {
        Map<String, Object> variables = primeCash();
        variables.put("productType", "INSTALLMENT");
        variables.put("installment_income_ratio", new BigDecimal("0.45"));

        RiskAssessment assessment = assess(variables);

        RemoteRiskDisposition disposition = assessment.dispositions().getFirst();
        assertAll(
            () -> assertEquals(DecisionOutcome.PASS, assessment.outcome()),
            () -> assertEquals(List.of("REDUCE_LIMIT"), dispositionCodes(assessment)),
            () -> assertEquals(0, new BigDecimal("4000").compareTo(assessment.suggestion().getAmount())),
            () -> assertEquals(12, assessment.suggestion().getTerm()),
            () -> assertEquals(0, new BigDecimal("4000").compareTo(
                new BigDecimal(disposition.getParameters().get("amount").toString()))),
            () -> assertEquals(12, Integer.parseInt(disposition.getParameters().get("term").toString()))
        );
    }

    @Test
    @DisplayName("现金贷近期高频申请缩短期限，多头借贷升级人工核验")
    void shouldLayerShortenTermAndStepUpDispositions() {
        Map<String, Object> frequent = primeCash();
        frequent.put("recent_apply_count_7d", new BigDecimal("2"));
        RiskAssessment shorten = assess(frequent);

        Map<String, Object> multi = primeCash();
        multi.put("multi_institution_count_30d", new BigDecimal("4"));
        RiskAssessment stepUp = assess(multi);

        assertAll(
            () -> assertEquals(DecisionOutcome.PASS, shorten.outcome()),
            () -> assertEquals(List.of("SHORTEN_TERM"), dispositionCodes(shorten)),
            () -> assertEquals(3, shorten.suggestion().getTerm()),
            () -> assertEquals(DecisionOutcome.MANUAL, stepUp.outcome()),
            () -> assertEquals(List.of("STEP_UP"), dispositionCodes(stepUp)),
            () -> assertEquals(List.of("LIVENESS", "FACE_MATCH"),
                stepUp.dispositions().getFirst().getRequiredVerifications()),
            () -> assertTrue(stepUp.reasonCodes().contains("MULTI_BORROWING_STEP_UP"))
        );
    }

    @Test
    @DisplayName("黑名单、高危设备、高负债和无效金额命中硬拒绝并跳过后续规则")
    void shouldHardRejectUnsafeApplications() {
        Map<String, Object> blacklist = primeCash();
        blacklist.put("blacklist_hit", true);
        Map<String, Object> device = primeCash();
        device.put("device_risk_score", new BigDecimal("85"));
        Map<String, Object> dti = primeCash();
        dti.put("debt_to_income_ratio", new BigDecimal("0.61"));
        Map<String, Object> installment = primeCash();
        installment.put("productType", "INSTALLMENT");
        installment.put("installment_income_ratio", new BigDecimal("0.61"));
        Map<String, Object> invalid = primeCash();
        invalid.put("applyAmount", BigDecimal.ZERO);

        assertAll(
            () -> assertEquals(DecisionOutcome.REJECT, assess(blacklist).outcome()),
            () -> assertTrue(assess(blacklist).reasonCodes().contains("BLACKLIST_HIT")),
            () -> assertEquals(DecisionOutcome.REJECT, assess(device).outcome()),
            () -> assertTrue(assess(device).reasonCodes().contains("DEVICE_HIGH_RISK")),
            () -> assertEquals(DecisionOutcome.REJECT, assess(dti).outcome()),
            () -> assertTrue(assess(dti).reasonCodes().contains("DEBT_TO_INCOME_TOO_HIGH")),
            () -> assertEquals(DecisionOutcome.REJECT, assess(installment).outcome()),
            () -> assertTrue(assess(installment).reasonCodes().contains("INSTALLMENT_INCOME_TOO_HIGH")),
            () -> assertEquals(DecisionOutcome.REJECT, assess(invalid).outcome()),
            () -> assertTrue(assess(invalid).reasonCodes().contains("INVALID_APPLY_AMOUNT"))
        );
    }

    @Test
    @DisplayName("观察名单条件放行但记录观察处置，缺失关键变量显式转人工不静默通过")
    void shouldObserveWatchlistAndNeverSilentlyPassMissingInputs() {
        Map<String, Object> watchlist = primeCash();
        watchlist.put("device_risk_score", new BigDecimal("50"));
        RiskAssessment observed = assess(watchlist);

        Map<String, Object> missingBlacklist = primeCash();
        missingBlacklist.remove("blacklist_hit");
        RiskAssessment missing = assess(missingBlacklist);

        Map<String, Object> minimal = new LinkedHashMap<>();
        minimal.put("applyAmount", new BigDecimal("10000"));
        minimal.put("productType", "CASH");
        minimal.put("riskAmountLimit", new BigDecimal("8000"));
        minimal.put("baseRate", new BigDecimal("0.12"));
        minimal.put("riskPremium", new BigDecimal("0.01"));
        RiskAssessment sparse = assess(minimal);

        assertAll(
            () -> assertEquals(DecisionOutcome.PASS, observed.outcome()),
            () -> assertEquals(List.of("OBSERVE"), dispositionCodes(observed)),
            () -> assertEquals(DecisionOutcome.MANUAL, missing.outcome()),
            () -> assertEquals(List.of("EXPLICIT_REVIEW"), missing.reasonCodes().stream()
                .filter("EXPLICIT_REVIEW"::equals).toList()),
            () -> assertTrue(missing.dispositions().isEmpty()),
            () -> assertEquals(DecisionOutcome.MANUAL, sparse.outcome()),
            () -> assertEquals("D", sparse.riskGrade()),
            () -> assertTrue(sparse.reasonCodes().stream().anyMatch(code -> code.startsWith("MISSING_"))),
            () -> assertFalse(DecisionOutcome.PASS.equals(sparse.outcome()))
        );
    }

    private RiskAssessment assess(Map<String, Object> variables) {
        StrategyDefinition definition = FirstBatchCreditAdmissionCatalog.strategyDefinition(
            FirstBatchCreditAdmissionCatalog.STRATEGY_CODE, FirstBatchCreditAdmissionCatalog.STRATEGY_VERSION, 21L);
        CompiledStrategy compiled = compiler.compile(definition);
        List<String> executed = new StrategyExecutor().execute(compiled, variables);
        String scorecard = FirstBatchCreditAdmissionCatalog.scorecardJson();
        String artifactHash = EncryptUtils.encryptBySha256(scorecard);
        ModelMetadata metadata = new ModelMetadata(FirstBatchCreditAdmissionCatalog.MODEL_CODE, "SCORECARD",
            FirstBatchCreditAdmissionCatalog.MODEL_VERSION, "1", FirstBatchCreditAdmissionCatalog.VARIABLE_SET_VERSION,
            artifactHash, true, FirstBatchCreditAdmissionCatalog.ENGINE_VERSION);
        Map<String, Object> inputs = new LinkedHashMap<>();
        FirstBatchCreditAdmissionCatalog.MODEL_INPUT_VARIABLES.forEach(
            code -> inputs.put(code, variables.get(code)));
        ModelExecutionResult modelResult = new ScorecardModelExecutor(jsonMapper).execute(
            new ModelExecutionRequest(metadata, scorecard, inputs));
        DecisionVersion version = new DecisionVersion(FirstBatchCreditAdmissionCatalog.STRATEGY_VERSION, 1L,
            FirstBatchCreditAdmissionCatalog.VARIABLE_SET_VERSION, "OFFLINE-BASE-1",
            FirstBatchCreditAdmissionCatalog.ENGINE_VERSION, compiled.artifactHash());
        StrategyAssessmentEvaluator.AssessmentBuilder builder = evaluator.builder();
        for (String nodeId : executed) {
            StrategyNode node = compiled.node(nodeId);
            switch (node.nodeType()) {
                case "MODEL" -> evaluator.applyModel(node, modelResult, builder);
                case "LIMIT", "PRICING" -> evaluator.applyAmountOrPricing(node, variables, builder);
                case "RULE_SET" -> evaluator.evaluateRules(node, variables, version, builder);
                default -> throw new IllegalStateException("unexpected node: " + nodeId);
            }
        }
        return evaluator.complete(builder);
    }

    private Map<String, Object> primeCash() {
        Map<String, Object> variables = new LinkedHashMap<>();
        variables.put("applyAmount", new BigDecimal("10000"));
        variables.put("productType", "CASH");
        variables.put("riskAmountLimit", new BigDecimal("8000"));
        variables.put("baseRate", new BigDecimal("0.12"));
        variables.put("riskPremium", new BigDecimal("0.01"));
        variables.put("bureau_score", new BigDecimal("650"));
        variables.put("debt_to_income_ratio", new BigDecimal("0.30"));
        variables.put("recent_apply_count_7d", BigDecimal.ZERO);
        variables.put("recent_apply_count_30d", BigDecimal.ONE);
        variables.put("recent_apply_amount_30d", new BigDecimal("5000"));
        variables.put("multi_institution_count_30d", BigDecimal.ONE);
        variables.put("device_risk_score", BigDecimal.TEN);
        variables.put("blacklist_hit", false);
        return variables;
    }

    @Test
    @DisplayName("组合策略内嵌反欺诈阶段与授信阶段并仅以 FRAUD->PASS 门控连接")
    void shouldComposeFraudStageAndCreditStageIntoOneDefinition() {
        StrategyDefinition definition = FirstBatchCreditAdmissionCatalog.strategyDefinition(
            FirstBatchCreditAdmissionCatalog.STRATEGY_CODE, "V6", 21L, 31L);
        CompiledStrategy compiled = compiler.compile(definition);
        CompiledStrategy restored = compiler.compile(codec.parse(codec.toJson(definition)));
        List<StrategyNode> fraudNodes = definition.nodes().stream()
            .filter(node -> FraudScriptCatalog.STAGE_CODE.equals(node.stage())).toList();
        List<StrategyNode> creditNodes = definition.nodes().stream()
            .filter(node -> FirstBatchCreditAdmissionCatalog.CREDIT_STAGE_CODE.equals(node.stage())).toList();
        StrategyNode fraudModel = definition.nodes().stream()
            .filter(node -> FraudScriptCatalog.MODEL_NODE_ID.equals(node.nodeId())).findFirst().orElseThrow();
        StrategyNode creditModel = definition.nodes().stream()
            .filter(node -> "A_CARD_SCORE".equals(node.nodeId())).findFirst().orElseThrow();

        assertAll(
            () -> assertEquals(2, definition.stages().size()),
            () -> assertEquals(FraudScriptCatalog.STAGE_CODE, definition.stages().get(0).code()),
            () -> assertFalse(definition.stages().get(0).hasGate()),
            () -> assertEquals(FirstBatchCreditAdmissionCatalog.CREDIT_STAGE_CODE, definition.stages().get(1).code()),
            () -> assertEquals(FraudScriptCatalog.STAGE_CODE, definition.stages().get(1).gateFromStage()),
            () -> assertEquals(List.of("PASS"), definition.stages().get(1).allowedVerdicts()),
            () -> assertEquals(FraudScriptCatalog.LIST_NODE_ID, compiled.entryNodeId()),
            () -> assertEquals(9, fraudNodes.size()),
            () -> assertEquals(4, creditNodes.size()),
            () -> assertTrue(fraudNodes.stream().allMatch(node -> FraudScriptCatalog.STAGE_CODE.equals(node.stage()))),
            () -> assertEquals(31L, ((Number) fraudModel.configuration().get("modelVersionId")).longValue()),
            () -> assertEquals("FRAUD", fraudModel.configuration().get("scoreTarget")),
            () -> assertEquals(21L, ((Number) creditModel.configuration().get("modelVersionId")).longValue()),
            () -> assertEquals("RISK", creditModel.configuration().get("scoreTarget")),
            () -> assertTrue(definition.edges().stream().noneMatch(edge -> {
                StrategyNode from = definition.nodes().stream()
                    .filter(node -> node.nodeId().equals(edge.fromNodeId())).findFirst().orElseThrow();
                StrategyNode to = definition.nodes().stream()
                    .filter(node -> node.nodeId().equals(edge.toNodeId())).findFirst().orElseThrow();
                return !from.stage().equals(to.stage());
            })),
            () -> assertEquals(compiled.artifactHash(), restored.artifactHash()),
            () -> assertEquals(13, compiled.nodes().size())
        );
    }

    private List<String> dispositionCodes(RiskAssessment assessment) {
        return assessment.dispositions().stream().map(RemoteRiskDisposition::getCode).toList();
    }

    private List<String> conditionVariables(Map<String, Object> configuration) {
        Set<String> variables = new LinkedHashSet<>();
        collectVariables(configuration, variables);
        return List.copyOf(variables);
    }

    private void collectVariables(Object value, Set<String> variables) {
        if (value instanceof Map<?, ?> map) {
            Object code = map.get("variableCode");
            if (code != null) {
                variables.add(code.toString());
            }
            map.values().forEach(nested -> collectVariables(nested, variables));
        } else if (value instanceof List<?> list) {
            list.forEach(nested -> collectVariables(nested, variables));
        }
    }
}
