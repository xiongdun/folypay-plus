package com.folypay.risk.core.strategy;

import com.folypay.risk.core.decision.DecisionOutcome;
import com.folypay.risk.core.decision.DecisionVersion;
import com.folypay.risk.core.decision.RiskAssessment;
import com.folypay.risk.domain.RiskDecisionRuleHit;
import com.folypay.risk.enums.FinalFlag;
import com.folypay.risk.service.RelationVariableCodes;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

@DisplayName("六类欺诈剧本规则模板、策略定义与证据输出")
class FraudScriptCatalogTest {

    private static final String SCRIPT_PREFIX = FraudScriptCatalog.SCRIPT_NODE_PREFIX;

    private final JsonMapper jsonMapper = JsonMapper.builder().build();
    private final StrategyDefinitionCodec codec = new StrategyDefinitionCodec(jsonMapper);
    private final StrategyCompiler compiler = new StrategyCompiler(jsonMapper);
    private final StrategyAssessmentEvaluator evaluator = new StrategyAssessmentEvaluator(codec, jsonMapper);
    private final DecisionVersion version = new DecisionVersion(FraudScriptCatalog.STRATEGY_VERSION, 1L,
        "FRAUD-VARIABLES-V1", "OFFLINE-FRAUD-V1", FraudScriptCatalog.ENGINE_VERSION, "a".repeat(64));

    @Test
    @DisplayName("六类欺诈剧本模板完整、信号契约一致且反欺诈策略可编译与JSON往返")
    void shouldDefineSixFraudScriptsAndCompileStrategy() {
        List<FraudScriptCatalog.FraudScriptTemplate> scripts = FraudScriptCatalog.scripts();
        List<String> scriptCodes = scripts.stream().map(FraudScriptCatalog.FraudScriptTemplate::code).toList();
        StrategyDefinition definition = FraudScriptCatalog.strategyDefinition();
        CompiledStrategy compiled = compiler.compile(definition);
        CompiledStrategy restored = compiler.compile(codec.parse(codec.toJson(definition)));
        Set<String> allRuleCodes = new LinkedHashSet<>();
        Set<String> allReasonCodes = new LinkedHashSet<>();
        List<String> evidenceFields = new ArrayList<>();
        boolean uniqueRuleCodes = scripts.stream().flatMap(script -> script.rules().stream())
            .allMatch(rule -> allRuleCodes.add(rule.ruleCode()));
        boolean uniqueReasonCodes = scripts.stream().flatMap(script -> script.rules().stream())
            .allMatch(rule -> allReasonCodes.add(rule.reasonCode()));
        scripts.forEach(script -> evidenceFields.addAll(script.evidenceFields()));
        Set<String> signalCodes = new LinkedHashSet<>();
        boolean uniqueSignals = FraudScriptCatalog.signals().stream().allMatch(signal -> signalCodes.add(signal.code()));
        List<String> expectedOrder = new ArrayList<>();
        scripts.forEach(script -> expectedOrder.add(script.nodeId()));
        expectedOrder.add(FraudScriptCatalog.VERDICT_NODE_ID);

        assertAll(
            () -> assertEquals(FraudScriptCatalog.STRATEGY_CODE, definition.strategyId()),
            () -> assertEquals(FraudScriptCatalog.STRATEGY_VERSION, definition.version()),
            () -> assertEquals(FraudScriptCatalog.DECISION_DOMAIN, FraudScriptCatalog.SCENE_CODE),
            () -> assertEquals("MANUAL", StrategyDegradePolicy.artifactPath(
                FraudScriptCatalog.DEGRADE_POLICY_JSON)),
            () -> assertEquals(List.of(
                FraudScriptCatalog.SCRIPT_IDENTITY_IMPERSONATION,
                FraudScriptCatalog.SCRIPT_DOCUMENT_PACKAGING,
                FraudScriptCatalog.SCRIPT_AGENCY_PROXY,
                FraudScriptCatalog.SCRIPT_GANG,
                FraudScriptCatalog.SCRIPT_HARVESTING,
                FraudScriptCatalog.SCRIPT_INSIDER_COLLUSION), scriptCodes),
            () -> assertEquals(6, scripts.size()),
            () -> assertTrue(scripts.stream().allMatch(script -> !script.rules().isEmpty())),
            () -> assertTrue(scripts.stream().allMatch(script -> !script.evidenceFields().isEmpty())),
            () -> assertTrue(uniqueRuleCodes),
            () -> assertTrue(uniqueReasonCodes),
            () -> assertTrue(uniqueSignals),
            () -> assertTrue(FraudScriptCatalog.referencedVariables().stream()
                .allMatch(code -> signalCodes.contains(code))),
            () -> assertTrue(evidenceFields.stream().allMatch(code -> signalCodes.contains(code))),
            () -> assertTrue(FraudScriptCatalog.conditionVariables().stream()
                .allMatch(code -> signalCodes.contains(code))),
            () -> assertEquals(scripts.getFirst().nodeId(), compiled.entryNodeId()),
            () -> assertEquals(expectedOrder, compiled.topologicalOrder()),
            () -> assertEquals(7, compiled.nodes().size()),
            () -> assertEquals(compiled.artifactHash(), restored.artifactHash())
        );
    }

    @Test
    @DisplayName("身份冒用剧本命中三源不一致、生物核验边界与确认历史欺诈")
    void shouldHitIdentityImpersonationScript() {
        Map<String, Object> mismatch = normalVariables();
        mismatch.put(FraudScriptCatalog.SIGNAL_IDENTITY_MISMATCH_FLAG, true);
        mismatch.put(FraudScriptCatalog.SIGNAL_IDENTITY_MISMATCH_FIELDS, "NAME_DOCUMENT,PHONE_CLABE");
        mismatch.put(FraudScriptCatalog.SIGNAL_IDENTITY_MISMATCH_SOURCES,
            "OCR,DOCUMENT,PHONE,BANK_ACCOUNT");
        FraudEvaluation mismatchResult = assess(mismatch);

        Map<String, Object> boundary = normalVariables();
        boundary.put(FraudScriptCatalog.SIGNAL_FACE_VERIFICATION_BOUNDARY, true);
        FraudEvaluation boundaryResult = assess(boundary);

        Map<String, Object> history = normalVariables();
        history.put(FraudScriptCatalog.SIGNAL_IDENTITY_HISTORY_FRAUD_COUNT, new BigDecimal("1"));
        FraudEvaluation historyResult = assess(history);

        RiskDecisionRuleHit mismatchHit = hit(mismatchResult, "FRAUD_IDENTITY_MISMATCH");
        Map<String, Object> mismatchEvidence = evidence(mismatchHit);
        assertAll(
            () -> assertEquals(DecisionOutcome.MANUAL, mismatchResult.assessment().outcome()),
            () -> assertTrue(mismatchResult.assessment().reasonCodes().contains("FRAUD_IDENTITY_MISMATCH")),
            () -> assertEquals(FraudScriptCatalog.SCRIPT_IDENTITY_IMPERSONATION, mismatchHit.getRuleSetCode()),
            () -> assertEquals(FraudScriptCatalog.SCRIPT_IDENTITY_IMPERSONATION,
                mismatchEvidence.get("scriptCode")),
            () -> assertEquals(FraudScriptCatalog.SCRIPT_IDENTITY_IMPERSONATION,
                mismatchEvidence.get("fraudType")),
            () -> assertEquals("NAME_DOCUMENT,PHONE_CLABE",
                evidenceValues(mismatchHit).get(FraudScriptCatalog.SIGNAL_IDENTITY_MISMATCH_FIELDS)),
            () -> assertEquals("KYNECT",
                evidenceValues(mismatchHit).get(FraudScriptCatalog.SIGNAL_KYC_PROVIDER)),
            () -> assertEquals(DecisionOutcome.MANUAL, boundaryResult.assessment().outcome()),
            () -> assertTrue(boundaryResult.assessment().reasonCodes().contains(
                "FRAUD_IDENTITY_BIOMETRIC_BOUNDARY")),
            () -> assertEquals("FRAUD_IDENTITY_BIOMETRIC_BOUNDARY",
                hit(boundaryResult, "FRAUD_IDENTITY_BIOMETRIC_BOUNDARY").getReasonCode()),
            () -> assertEquals(DecisionOutcome.REJECT, historyResult.assessment().outcome()),
            () -> assertTrue(historyResult.assessment().reasonCodes().contains(
                "FRAUD_IDENTITY_HISTORY_CONFIRMED")),
            () -> assertEquals(FinalFlag.Y.getCode(),
                hit(historyResult, "FRAUD_IDENTITY_HISTORY_CONFIRMED").getHardStopFlag())
        );
    }

    @Test
    @DisplayName("资料包装剧本命中单位收入证明不一致与联系人重复")
    void shouldHitDocumentPackagingScript() {
        Map<String, Object> employment = normalVariables();
        employment.put(FraudScriptCatalog.SIGNAL_EMPLOYMENT_INFO_MISMATCH_FLAG, true);
        employment.put(FraudScriptCatalog.SIGNAL_EMPLOYMENT_MISMATCH_FIELDS, "EMPLOYER_RFC,INCOME_PROOF");
        FraudEvaluation employmentResult = assess(employment);

        Map<String, Object> contact = normalVariables();
        contact.put(FraudScriptCatalog.SIGNAL_CONTACT_REUSE_COUNT, new BigDecimal("6"));
        FraudEvaluation contactResult = assess(contact);

        RiskDecisionRuleHit employmentHit = hit(employmentResult, "FRAUD_DOCUMENT_EMPLOYMENT_MISMATCH");
        assertAll(
            () -> assertEquals(DecisionOutcome.MANUAL, employmentResult.assessment().outcome()),
            () -> assertEquals(FraudScriptCatalog.SCRIPT_DOCUMENT_PACKAGING, employmentHit.getRuleSetCode()),
            () -> assertEquals("EMPLOYER_RFC,INCOME_PROOF",
                evidenceValues(employmentHit).get(FraudScriptCatalog.SIGNAL_EMPLOYMENT_MISMATCH_FIELDS)),
            () -> assertEquals(DecisionOutcome.MANUAL, contactResult.assessment().outcome()),
            () -> assertTrue(contactResult.assessment().reasonCodes().contains("FRAUD_DOCUMENT_CONTACT_REUSE")),
            () -> assertEquals(FraudScriptCatalog.SCRIPT_DOCUMENT_PACKAGING,
                hit(contactResult, "FRAUD_DOCUMENT_CONTACT_REUSE").getRuleSetCode())
        );
    }

    @Test
    @DisplayName("中介代办剧本命中极短规范填写与批量提交，不因正常犹豫误伤")
    void shouldHitAgencyProxyScriptWithoutMisclassifyingNormalHesitation() {
        Map<String, Object> fastStandard = normalVariables();
        fastStandard.put(FraudScriptCatalog.SIGNAL_APPLICATION_DURATION_SECONDS, new BigDecimal("30"));
        fastStandard.put(FraudScriptCatalog.SIGNAL_FIELD_CHANGE_COUNT, new BigDecimal("1"));
        fastStandard.put(FraudScriptCatalog.SIGNAL_COPY_PASTE_COUNT, new BigDecimal("2"));
        FraudEvaluation fastResult = assess(fastStandard);

        Map<String, Object> batch = normalVariables();
        batch.put(FraudScriptCatalog.SIGNAL_BATCH_SUBMIT_FLAG, true);
        batch.put(FraudScriptCatalog.SIGNAL_APPLICATION_DURATION_SECONDS, new BigDecimal("50"));
        batch.put(FraudScriptCatalog.SIGNAL_FIELD_CHANGE_COUNT, new BigDecimal("4"));
        FraudEvaluation batchResult = assess(batch);

        Map<String, Object> hesitation = normalVariables();
        hesitation.put(FraudScriptCatalog.SIGNAL_APPLICATION_DURATION_SECONDS, new BigDecimal("300"));
        hesitation.put(FraudScriptCatalog.SIGNAL_FIELD_CHANGE_COUNT, new BigDecimal("12"));
        FraudEvaluation hesitationResult = assess(hesitation);

        assertAll(
            () -> assertEquals(DecisionOutcome.MANUAL, fastResult.assessment().outcome()),
            () -> assertTrue(fastResult.assessment().reasonCodes().contains("FRAUD_AGENCY_FAST_STANDARD")),
            () -> assertEquals(FraudScriptCatalog.SCRIPT_AGENCY_PROXY,
                hit(fastResult, "FRAUD_AGENCY_FAST_STANDARD").getRuleSetCode()),
            () -> assertEquals(DecisionOutcome.MANUAL, batchResult.assessment().outcome()),
            () -> assertTrue(batchResult.assessment().reasonCodes().contains("FRAUD_AGENCY_BATCH_SUBMIT")),
            () -> assertEquals(DecisionOutcome.PASS, hesitationResult.assessment().outcome()),
            () -> assertTrue(hesitationResult.assessment().reasonCodes().contains(
                FraudScriptCatalog.NO_HIT_REASON_CODE)),
            () -> assertTrue(hesitationResult.assessment().reasonCodes().stream()
                .noneMatch(code -> code.startsWith("FRAUD_AGENCY")))
        );
    }

    @Test
    @DisplayName("团伙作案剧本区分核心拒绝、二度隐藏关联与边缘共享节点转人工")
    void shouldHitGangScriptAndDistinguishCoreAndEdgeNodes() {
        Map<String, Object> core = normalVariables();
        core.put(RelationVariableCodes.DENSE_SUBGRAPH_SIZE, new BigDecimal("4"));
        core.put(RelationVariableCodes.SHARED_NODE_COUNT, new BigDecimal("2"));
        core.put(RelationVariableCodes.RELATED_FRAUD_RATE, new BigDecimal("0.50"));
        core.put(FraudScriptCatalog.SIGNAL_SHARED_RELATION_TYPES, "DEVICE,CONTACT");
        FraudEvaluation coreResult = assess(core);

        Map<String, Object> secondDegree = normalVariables();
        secondDegree.put(RelationVariableCodes.SECOND_DEGREE_COUNT, new BigDecimal("3"));
        secondDegree.put(RelationVariableCodes.RELATED_FRAUD_RATE, new BigDecimal("0.10"));
        FraudEvaluation secondDegreeResult = assess(secondDegree);

        Map<String, Object> batchConcentrated = normalVariables();
        batchConcentrated.put(RelationVariableCodes.SHARED_NODE_COUNT, new BigDecimal("1"));
        batchConcentrated.put(FraudScriptCatalog.SIGNAL_SHARED_APPLY_COUNT_24H, new BigDecimal("3"));
        batchConcentrated.put(FraudScriptCatalog.SIGNAL_SHARED_RELATION_TYPES, "DEVICE,ADDRESS");
        FraudEvaluation batchResult = assess(batchConcentrated);

        Map<String, Object> edge = normalVariables();
        edge.put(RelationVariableCodes.SHARED_NODE_COUNT, new BigDecimal("1"));
        edge.put(RelationVariableCodes.DENSE_SUBGRAPH_SIZE, new BigDecimal("3"));
        edge.put(RelationVariableCodes.RELATED_FRAUD_RATE, BigDecimal.ZERO);
        edge.put(FraudScriptCatalog.SIGNAL_SHARED_RELATION_TYPES, "DEVICE");
        FraudEvaluation edgeResult = assess(edge);

        RiskDecisionRuleHit edgeHit = hit(edgeResult, "FRAUD_GANG_EDGE_STEP_UP");
        assertAll(
            () -> assertEquals(DecisionOutcome.REJECT, coreResult.assessment().outcome()),
            () -> assertTrue(coreResult.assessment().reasonCodes().contains("FRAUD_GANG_CORE")),
            () -> assertEquals(FinalFlag.Y.getCode(), hit(coreResult, "FRAUD_GANG_CORE").getHardStopFlag()),
            () -> assertEquals(DecisionOutcome.MANUAL, secondDegreeResult.assessment().outcome()),
            () -> assertTrue(secondDegreeResult.assessment().reasonCodes().contains(
                "FRAUD_GANG_SECOND_DEGREE_LINK")),
            () -> assertEquals(DecisionOutcome.MANUAL, batchResult.assessment().outcome()),
            () -> assertTrue(batchResult.assessment().reasonCodes().contains("FRAUD_GANG_BATCH_CONCENTRATED")),
            () -> assertEquals(FraudScriptCatalog.SCRIPT_GANG,
                hit(batchResult, "FRAUD_GANG_BATCH_CONCENTRATED").getRuleSetCode()),
            () -> assertEquals(DecisionOutcome.MANUAL, edgeResult.assessment().outcome()),
            () -> assertFalse(DecisionOutcome.REJECT.equals(edgeResult.assessment().outcome())),
            () -> assertEquals(FraudScriptCatalog.SCRIPT_GANG, edgeHit.getRuleSetCode()),
            () -> assertEquals("DEVICE", evidenceValues(edgeHit).get(
                FraudScriptCatalog.SIGNAL_SHARED_RELATION_TYPES))
        );
    }

    @Test
    @DisplayName("薅取型剧本命中首借顶格、多渠道路由与短期逾期")
    void shouldHitHarvestingScript() {
        Map<String, Object> firstLoanMax = normalVariables();
        firstLoanMax.put(FraudScriptCatalog.SIGNAL_APPLY_TO_LIMIT_RATIO, new BigDecimal("0.98"));
        FraudEvaluation firstLoanResult = assess(firstLoanMax);

        Map<String, Object> multiChannel = normalVariables();
        multiChannel.put(FraudScriptCatalog.SIGNAL_MULTI_CHANNEL_APPLY_24H, new BigDecimal("3"));
        FraudEvaluation multiChannelResult = assess(multiChannel);

        Map<String, Object> overdue = normalVariables();
        overdue.put(FraudScriptCatalog.SIGNAL_SHORT_TERM_OVERDUE_COUNT_90D, new BigDecimal("1"));
        FraudEvaluation overdueResult = assess(overdue);

        assertAll(
            () -> assertEquals(DecisionOutcome.PASS, firstLoanResult.assessment().outcome()),
            () -> assertTrue(firstLoanResult.assessment().reasonCodes().contains(
                "FRAUD_HARVESTING_FIRST_LOAN_MAX")),
            () -> assertEquals(FraudScriptCatalog.SCRIPT_HARVESTING,
                hit(firstLoanResult, "FRAUD_HARVESTING_FIRST_LOAN_MAX").getRuleSetCode()),
            () -> assertEquals(DecisionOutcome.PASS, multiChannelResult.assessment().outcome()),
            () -> assertTrue(multiChannelResult.assessment().reasonCodes().contains(
                "FRAUD_HARVESTING_MULTI_CHANNEL")),
            () -> assertEquals(DecisionOutcome.REJECT, overdueResult.assessment().outcome()),
            () -> assertEquals(FinalFlag.Y.getCode(),
                hit(overdueResult, "FRAUD_HARVESTING_OVERDUE").getHardStopFlag())
        );
    }

    @Test
    @DisplayName("内外勾结剧本命中通过率坏账率双高、非工作时间集中操作与确认案件")
    void shouldHitInsiderCollusionScript() {
        Map<String, Object> highPassBad = normalVariables();
        highPassBad.put(FraudScriptCatalog.SIGNAL_EMPLOYEE_PASS_RATE_DEVIATION, new BigDecimal("0.25"));
        highPassBad.put(FraudScriptCatalog.SIGNAL_EMPLOYEE_BAD_RATE_DEVIATION, new BigDecimal("0.15"));
        FraudEvaluation highPassBadResult = assess(highPassBad);

        Map<String, Object> offHours = normalVariables();
        offHours.put(FraudScriptCatalog.SIGNAL_OFF_HOURS_OPERATION_COUNT_7D, new BigDecimal("4"));
        offHours.put(FraudScriptCatalog.SIGNAL_CUSTOMER_CONCENTRATION_RATIO, new BigDecimal("0.60"));
        FraudEvaluation offHoursResult = assess(offHours);

        Map<String, Object> confirmed = normalVariables();
        confirmed.put(FraudScriptCatalog.SIGNAL_INSIDER_CONFIRMED_FLAG, true);
        FraudEvaluation confirmedResult = assess(confirmed);

        assertAll(
            () -> assertEquals(DecisionOutcome.MANUAL, highPassBadResult.assessment().outcome()),
            () -> assertTrue(highPassBadResult.assessment().reasonCodes().contains("FRAUD_INSIDER_HIGH_PASS_BAD")),
            () -> assertEquals(FraudScriptCatalog.SCRIPT_INSIDER_COLLUSION,
                hit(highPassBadResult, "FRAUD_INSIDER_HIGH_PASS_BAD").getRuleSetCode()),
            () -> assertEquals(DecisionOutcome.MANUAL, offHoursResult.assessment().outcome()),
            () -> assertTrue(offHoursResult.assessment().reasonCodes().contains("FRAUD_INSIDER_OFF_HOURS")),
            () -> assertEquals(DecisionOutcome.REJECT, confirmedResult.assessment().outcome()),
            () -> assertEquals(FinalFlag.Y.getCode(),
                hit(confirmedResult, "FRAUD_INSIDER_CONFIRMED").getHardStopFlag())
        );
    }

    @Test
    @DisplayName("正常客户不误伤并显式通过，多剧本同时命中保留全部剧本证据")
    void shouldPassNormalCustomerAndKeepMultipleScriptHits() {
        Map<String, Object> normal = normalVariables();
        assertTrue(normal.keySet().containsAll(FraudScriptCatalog.referencedVariables()));
        FraudEvaluation normalResult = assess(normal);

        Map<String, Object> multiScript = normalVariables();
        multiScript.put(FraudScriptCatalog.SIGNAL_IDENTITY_MISMATCH_FLAG, true);
        multiScript.put(FraudScriptCatalog.SIGNAL_INCOME_PROOF_MISMATCH_FLAG, true);
        FraudEvaluation multiResult = assess(multiScript);

        List<RiskDecisionRuleHit> normalHits = normalResult.hits().stream()
            .filter(item -> FinalFlag.Y.getCode().equals(item.getHitFlag())).toList();
        Set<String> multiScripts = new LinkedHashSet<>(multiResult.hits().stream()
            .filter(item -> FinalFlag.Y.getCode().equals(item.getHitFlag()))
            .map(RiskDecisionRuleHit::getRuleSetCode).toList());

        assertAll(
            () -> assertEquals(DecisionOutcome.PASS, normalResult.assessment().outcome()),
            () -> assertEquals(List.of(FraudScriptCatalog.NO_HIT_REASON_CODE),
                normalResult.assessment().reasonCodes()),
            () -> assertEquals(1, normalHits.size()),
            () -> assertEquals("FRAUD_CLEAR_PASS", normalHits.getFirst().getRuleCode()),
            () -> assertTrue(normalHits.stream().map(RiskDecisionRuleHit::getRuleSetCode)
                .noneMatch(code -> code.startsWith("IDENTITY_") || code.startsWith("DOCUMENT_"))),
            () -> assertEquals(DecisionOutcome.MANUAL, multiResult.assessment().outcome()),
            () -> assertTrue(multiResult.assessment().reasonCodes().contains("FRAUD_IDENTITY_MISMATCH")),
            () -> assertTrue(multiResult.assessment().reasonCodes().contains(
                "FRAUD_DOCUMENT_EMPLOYMENT_MISMATCH")),
            () -> assertFalse(multiResult.assessment().reasonCodes().contains(
                FraudScriptCatalog.NO_HIT_REASON_CODE)),
            () -> assertTrue(multiScripts.contains(FraudScriptCatalog.SCRIPT_IDENTITY_IMPERSONATION)),
            () -> assertTrue(multiScripts.contains(FraudScriptCatalog.SCRIPT_DOCUMENT_PACKAGING))
        );
    }

    @Test
    @DisplayName("关键反欺诈变量缺失时转人工补采，不静默通过")
    void shouldRequireManualReviewWhenCriticalSignalMissing() {
        Map<String, Object> missing = normalVariables();
        missing.remove(FraudScriptCatalog.SIGNAL_IDENTITY_MISMATCH_FLAG);
        FraudEvaluation result = assess(missing);
        RiskDecisionRuleHit incomplete = hit(result, "FRAUD_DATA_INCOMPLETE");

        assertAll(
            () -> assertEquals(DecisionOutcome.MANUAL, result.assessment().outcome()),
            () -> assertEquals(List.of(FraudScriptCatalog.DATA_INCOMPLETE_REASON_CODE),
                result.assessment().reasonCodes()),
            () -> assertEquals("MANUAL", incomplete.getHitResult()),
            () -> assertNotNull(incomplete.getEvidenceData())
        );
    }

    @Test
    @DisplayName("V2 允许可选行为与关系信号缺失，但关键信号齐全且无命中时明确通过")
    void shouldPassV2WithOnlyClearanceSignalsAndNoRiskHit() {
        Map<String, Object> available = normalVariables();
        available.keySet().retainAll(FraudScriptCatalog.CLEARANCE_REQUIRED_SIGNALS);

        FraudEvaluation result = assess(FraudScriptCatalog.STRATEGY_VERSION_V2, available);

        assertAll(
            () -> assertEquals(DecisionOutcome.PASS, result.assessment().outcome()),
            () -> assertEquals(List.of(FraudScriptCatalog.NO_HIT_REASON_CODE),
                result.assessment().reasonCodes()),
            () -> assertEquals("FRAUD_CLEAR_PASS", hit(result, "FRAUD_CLEAR_PASS").getRuleCode())
        );
    }

    @Test
    @DisplayName("V2 任一关键信号缺失或命中风险规则都不得自动通过")
    void shouldBlockV2OnMissingClearanceSignalOrRiskHit() {
        Map<String, Object> missing = normalVariables();
        missing.keySet().retainAll(FraudScriptCatalog.CLEARANCE_REQUIRED_SIGNALS);
        missing.remove(FraudScriptCatalog.SIGNAL_DEVICE_RISK_SCORE);

        Map<String, Object> mismatch = normalVariables();
        mismatch.keySet().retainAll(FraudScriptCatalog.CLEARANCE_REQUIRED_SIGNALS);
        mismatch.put(FraudScriptCatalog.SIGNAL_IDENTITY_MISMATCH_FLAG, true);

        FraudEvaluation missingResult = assess(FraudScriptCatalog.STRATEGY_VERSION_V2, missing);
        FraudEvaluation mismatchResult = assess(FraudScriptCatalog.STRATEGY_VERSION_V2, mismatch);

        assertAll(
            () -> assertEquals(DecisionOutcome.MANUAL, missingResult.assessment().outcome()),
            () -> assertTrue(missingResult.assessment().reasonCodes().contains(
                FraudScriptCatalog.DATA_INCOMPLETE_REASON_CODE)),
            () -> assertEquals(DecisionOutcome.MANUAL, mismatchResult.assessment().outcome()),
            () -> assertTrue(mismatchResult.assessment().reasonCodes().contains("FRAUD_IDENTITY_MISMATCH")),
            () -> assertFalse(mismatchResult.assessment().reasonCodes().contains(
                FraudScriptCatalog.NO_HIT_REASON_CODE))
        );
    }

    @Test
    @DisplayName("欺诈分层处置梯队覆盖加验、转人工、低额试放、降额、缩期、延迟、拒绝与整团降级")
    void shouldProduceLayeredDispositionLadderWithReversibleFirstAndCoreEdgeDifference() {
        assertTrue(FraudScriptCatalog.scripts().stream().flatMap(script -> script.rules().stream())
            .allMatch(rule -> !rule.dispositions().isEmpty()));

        Map<String, Object> device = normalVariables();
        device.put(FraudScriptCatalog.SIGNAL_DEVICE_ENVIRONMENT_RISK_FLAG, true);
        FraudEvaluation deviceResult = assess(device);

        Map<String, Object> sharedOnly = normalVariables();
        sharedOnly.put(RelationVariableCodes.SHARED_NODE_COUNT, new BigDecimal("1"));
        sharedOnly.put(RelationVariableCodes.DENSE_SUBGRAPH_SIZE, BigDecimal.ONE);
        sharedOnly.put(RelationVariableCodes.RELATED_FRAUD_RATE, BigDecimal.ZERO);
        sharedOnly.put(FraudScriptCatalog.SIGNAL_SHARED_RELATION_TYPES, "DEVICE");
        FraudEvaluation sharedResult = assess(sharedOnly);

        Map<String, Object> mismatch = normalVariables();
        mismatch.put(FraudScriptCatalog.SIGNAL_IDENTITY_MISMATCH_FLAG, true);
        FraudEvaluation mismatchResult = assess(mismatch);

        Map<String, Object> core = normalVariables();
        core.put(RelationVariableCodes.DENSE_SUBGRAPH_SIZE, new BigDecimal("4"));
        core.put(RelationVariableCodes.SHARED_NODE_COUNT, new BigDecimal("2"));
        core.put(RelationVariableCodes.RELATED_FRAUD_RATE, new BigDecimal("0.50"));
        FraudEvaluation coreResult = assess(core);

        Map<String, Object> edge = normalVariables();
        edge.put(RelationVariableCodes.SHARED_NODE_COUNT, new BigDecimal("1"));
        edge.put(RelationVariableCodes.DENSE_SUBGRAPH_SIZE, new BigDecimal("3"));
        edge.put(RelationVariableCodes.RELATED_FRAUD_RATE, BigDecimal.ZERO);
        edge.put(FraudScriptCatalog.SIGNAL_SHARED_RELATION_TYPES, "DEVICE");
        FraudEvaluation edgeResult = assess(edge);

        Map<String, Object> firstLoan = normalVariables();
        firstLoan.put(FraudScriptCatalog.SIGNAL_APPLY_TO_LIMIT_RATIO, new BigDecimal("0.98"));
        FraudEvaluation firstLoanResult = assess(firstLoan);

        Map<String, Object> multiChannel = normalVariables();
        multiChannel.put(FraudScriptCatalog.SIGNAL_MULTI_CHANNEL_APPLY_24H, new BigDecimal("3"));
        FraudEvaluation multiChannelResult = assess(multiChannel);

        var deviceStepUp = disposition(deviceResult, "STEP_UP");
        var sharedStepUp = disposition(sharedResult, "STEP_UP");
        var edgeStepUp = disposition(edgeResult, "STEP_UP");
        var edgeDowngrade = disposition(edgeResult, FraudScriptCatalog.GANG_DOWNGRADE_CODE);
        var lowAmount = disposition(firstLoanResult, "APPROVE_LOW_AMOUNT");
        var shortenTerm = disposition(firstLoanResult, "SHORTEN_TERM");
        var reduceLimit = disposition(multiChannelResult, "REDUCE_LIMIT");
        var delay = disposition(multiChannelResult, "DELAY");

        assertAll(
            () -> assertEquals(DecisionOutcome.MANUAL, deviceResult.assessment().outcome()),
            () -> assertTrue(codes(deviceResult).contains("STEP_UP")),
            () -> assertFalse(codes(deviceResult).contains("REJECT")),
            () -> assertEquals(List.of("LIVENESS", "FACE_MATCH"), deviceStepUp.getRequiredVerifications()),
            () -> assertEquals(2, deviceStepUp.getParameters().get("attemptLimit")),
            () -> assertEquals(DecisionOutcome.MANUAL, sharedResult.assessment().outcome()),
            () -> assertTrue(sharedResult.assessment().reasonCodes().contains("FRAUD_SHARED_RELATION_ONLY")),
            () -> assertEquals(List.of("LIVENESS", "FACE_MATCH"), sharedStepUp.getRequiredVerifications()),
            () -> assertFalse(codes(sharedResult).contains("REJECT")),
            () -> assertEquals(DecisionOutcome.MANUAL, mismatchResult.assessment().outcome()),
            () -> assertEquals(List.of("MANUAL_REVIEW"), codes(mismatchResult)),
            () -> assertEquals(DecisionOutcome.REJECT, coreResult.assessment().outcome()),
            () -> assertEquals(List.of("REJECT"), codes(coreResult)),
            () -> assertEquals(DecisionOutcome.MANUAL, edgeResult.assessment().outcome()),
            () -> assertTrue(codes(edgeResult).containsAll(List.of("STEP_UP", "GANG_DOWNGRADE"))),
            () -> assertFalse(codes(edgeResult).contains("REJECT")),
            () -> assertEquals(List.of("LIVENESS", "FACE_MATCH"), edgeStepUp.getRequiredVerifications()),
            () -> assertEquals(0, new BigDecimal("0.30").compareTo(
                new BigDecimal(edgeDowngrade.getParameters().get("amountRatio").toString()))),
            () -> assertEquals(3, edgeDowngrade.getParameters().get("maxTerm")),
            () -> assertEquals(Boolean.TRUE, edgeDowngrade.getParameters().get("challengeFlow")),
            () -> assertEquals(DecisionOutcome.PASS, firstLoanResult.assessment().outcome()),
            () -> assertEquals(List.of("APPROVE_LOW_AMOUNT", "SHORTEN_TERM"), codes(firstLoanResult)),
            () -> assertEquals(0, new BigDecimal("3000").compareTo(
                new BigDecimal(lowAmount.getParameters().get("amount").toString()))),
            () -> assertEquals(6, shortenTerm.getParameters().get("term")),
            () -> assertEquals(0, new BigDecimal("3000").compareTo(
                firstLoanResult.assessment().suggestion().getAmount())),
            () -> assertEquals(6, firstLoanResult.assessment().suggestion().getTerm()),
            () -> assertEquals(DecisionOutcome.PASS, multiChannelResult.assessment().outcome()),
            () -> assertEquals(List.of("REDUCE_LIMIT", "DELAY"), codes(multiChannelResult)),
            () -> assertEquals(0, new BigDecimal("4000").compareTo(
                new BigDecimal(reduceLimit.getParameters().get("amount").toString()))),
            () -> assertEquals(1, delay.getParameters().get("delayDays")),
            () -> assertEquals(0, new BigDecimal("4000").compareTo(
                multiChannelResult.assessment().suggestion().getAmount())),
            () -> assertEquals(12, multiChannelResult.assessment().suggestion().getTerm()),
            () -> assertNotNull(multiChannelResult.assessment().suggestion().getEarliestDisburseTime())
        );
    }

    private List<String> codes(FraudEvaluation evaluation) {
        return evaluation.assessment().dispositions().stream()
            .map(item -> item.getCode()).toList();
    }

    private com.folypay.risk.api.domain.RemoteRiskDisposition disposition(FraudEvaluation evaluation, String code) {
        return evaluation.assessment().dispositions().stream()
            .filter(item -> code.equals(item.getCode()))
            .findFirst()
            .orElseThrow(() -> new AssertionError("未输出处置动作: " + code));
    }

    private FraudEvaluation assess(Map<String, Object> variables) {
        return assess(FraudScriptCatalog.STRATEGY_VERSION, variables);
    }

    private FraudEvaluation assess(String strategyVersion, Map<String, Object> variables) {
        CompiledStrategy compiled = compiler.compile(FraudScriptCatalog.strategyDefinition(
            FraudScriptCatalog.STRATEGY_CODE, strategyVersion));
        List<String> executed = new StrategyExecutor().execute(compiled, variables);
        StrategyAssessmentEvaluator.AssessmentBuilder builder = evaluator.builder();
        List<RiskDecisionRuleHit> hits = new ArrayList<>();
        for (String nodeId : executed) {
            StrategyNode node = compiled.node(nodeId);
            if (!"RULE_SET".equals(node.nodeType())) {
                throw new IllegalStateException("欺诈剧本策略仅支持规则集节点: " + nodeId);
            }
            hits.addAll(evaluator.evaluateRules(node, variables, version, builder));
        }
        return new FraudEvaluation(evaluator.complete(builder), List.copyOf(hits));
    }

    private RiskDecisionRuleHit hit(FraudEvaluation evaluation, String ruleCode) {
        return evaluation.hits().stream()
            .filter(item -> ruleCode.equals(item.getRuleCode())
                && FinalFlag.Y.getCode().equals(item.getHitFlag()))
            .findFirst()
            .orElseThrow(() -> new AssertionError("未命中规则: " + ruleCode));
    }

    private Map<String, Object> evidence(RiskDecisionRuleHit hit) {
        return jsonMapper.readValue(hit.getEvidenceData(), new TypeReference<>() {
        });
    }

    private Map<String, Object> evidenceValues(RiskDecisionRuleHit hit) {
        Object values = evidence(hit).get("evidenceValues");
        if (!(values instanceof Map<?, ?> map)) {
            throw new AssertionError("规则证据缺少 evidenceValues: " + hit.getRuleCode());
        }
        Map<String, Object> result = new LinkedHashMap<>();
        map.forEach((key, value) -> result.put(String.valueOf(key), value));
        return result;
    }

    private Map<String, Object> normalVariables() {
        Map<String, Object> variables = new LinkedHashMap<>();
        variables.put(FraudScriptCatalog.SIGNAL_IDENTITY_MISMATCH_FLAG, false);
        variables.put(FraudScriptCatalog.SIGNAL_IDENTITY_HISTORY_FRAUD_COUNT, BigDecimal.ZERO);
        variables.put(FraudScriptCatalog.SIGNAL_FACE_VERIFICATION_FAILED, false);
        variables.put(FraudScriptCatalog.SIGNAL_FACE_VERIFICATION_BOUNDARY, false);
        variables.put(FraudScriptCatalog.SIGNAL_IDENTITY_MISMATCH_FIELDS, "NONE");
        variables.put(FraudScriptCatalog.SIGNAL_IDENTITY_MISMATCH_SOURCES, "OCR,DOCUMENT,PHONE,BANK_ACCOUNT");
        variables.put(FraudScriptCatalog.SIGNAL_KYC_PROVIDER, "KYNECT");
        variables.put(FraudScriptCatalog.SIGNAL_KYC_THRESHOLD_VERSION, "KYNECT-THRESHOLD-V1");
        variables.put(FraudScriptCatalog.SIGNAL_FACE_MATCH_SCORE, new BigDecimal("92"));
        variables.put(FraudScriptCatalog.SIGNAL_LIVENESS_SCORE, new BigDecimal("95"));
        variables.put(FraudScriptCatalog.SIGNAL_EMPLOYMENT_INFO_MISMATCH_FLAG, false);
        variables.put(FraudScriptCatalog.SIGNAL_INCOME_PROOF_MISMATCH_FLAG, false);
        variables.put(FraudScriptCatalog.SIGNAL_EMPLOYMENT_MISMATCH_FIELDS, "NONE");
        variables.put(FraudScriptCatalog.SIGNAL_INCOME_PROOF_MISMATCH_FIELDS, "NONE");
        variables.put(FraudScriptCatalog.SIGNAL_CONTACT_REUSE_COUNT, BigDecimal.ZERO);
        variables.put(FraudScriptCatalog.SIGNAL_CONTACT_REUSE_WINDOW_DAYS, new BigDecimal("30"));
        variables.put(FraudScriptCatalog.SIGNAL_APPLICATION_DURATION_SECONDS, new BigDecimal("240"));
        variables.put(FraudScriptCatalog.SIGNAL_FIELD_CHANGE_COUNT, new BigDecimal("5"));
        variables.put(FraudScriptCatalog.SIGNAL_COPY_PASTE_COUNT, BigDecimal.ZERO);
        variables.put(FraudScriptCatalog.SIGNAL_BATCH_SUBMIT_FLAG, false);
        variables.put(FraudScriptCatalog.SIGNAL_DEVICE_ENVIRONMENT_RISK_FLAG, false);
        variables.put(FraudScriptCatalog.SIGNAL_DEVICE_ROOTED_FLAG, false);
        variables.put(FraudScriptCatalog.SIGNAL_DEVICE_EMULATOR_FLAG, false);
        variables.put(FraudScriptCatalog.SIGNAL_DEVICE_PROXY_FLAG, false);
        variables.put(FraudScriptCatalog.SIGNAL_DEVICE_TAMPERED_FLAG, false);
        variables.put(FraudScriptCatalog.SIGNAL_DEVICE_HOOK_FLAG, false);
        variables.put(FraudScriptCatalog.SIGNAL_DEVICE_SENSOR_CONSISTENT_FLAG, true);
        variables.put(FraudScriptCatalog.SIGNAL_DEVICE_RISK_SCORE, new BigDecimal("5"));
        variables.put(RelationVariableCodes.FIRST_DEGREE_COUNT, new BigDecimal("1"));
        variables.put(RelationVariableCodes.SECOND_DEGREE_COUNT, BigDecimal.ZERO);
        variables.put(RelationVariableCodes.SHARED_NODE_COUNT, BigDecimal.ZERO);
        variables.put(RelationVariableCodes.DENSE_SUBGRAPH_SIZE, new BigDecimal("1"));
        variables.put(RelationVariableCodes.RELATED_OVERDUE_RATE, BigDecimal.ZERO);
        variables.put(RelationVariableCodes.RELATED_FRAUD_RATE, BigDecimal.ZERO);
        variables.put(FraudScriptCatalog.SIGNAL_SHARED_RELATION_TYPES, "NONE");
        variables.put(FraudScriptCatalog.SIGNAL_SHARED_APPLY_COUNT_24H, BigDecimal.ZERO);
        variables.put(FraudScriptCatalog.SIGNAL_SHORT_TERM_OVERDUE_COUNT_90D, BigDecimal.ZERO);
        variables.put(FraudScriptCatalog.SIGNAL_RECENT_OVERDUE_COUNT_30D, BigDecimal.ZERO);
        variables.put(FraudScriptCatalog.SIGNAL_NEW_CUSTOMER_FLAG, true);
        variables.put(FraudScriptCatalog.SIGNAL_FIRST_LOAN_FLAG, true);
        variables.put(FraudScriptCatalog.SIGNAL_APPLY_TO_LIMIT_RATIO, new BigDecimal("0.60"));
        variables.put(FraudScriptCatalog.SIGNAL_MULTI_CHANNEL_APPLY_24H, BigDecimal.ZERO);
        variables.put(FraudScriptCatalog.SIGNAL_INSIDER_CONFIRMED_FLAG, false);
        variables.put(FraudScriptCatalog.SIGNAL_EMPLOYEE_PASS_RATE_DEVIATION, BigDecimal.ZERO);
        variables.put(FraudScriptCatalog.SIGNAL_EMPLOYEE_BAD_RATE_DEVIATION, BigDecimal.ZERO);
        variables.put(FraudScriptCatalog.SIGNAL_OFF_HOURS_OPERATION_COUNT_7D, BigDecimal.ZERO);
        variables.put(FraudScriptCatalog.SIGNAL_CUSTOMER_CONCENTRATION_RATIO, new BigDecimal("0.20"));
        variables.put(FraudScriptCatalog.SIGNAL_EMPLOYEE_REF_HASH, "employee-hash-001");
        variables.put(FraudScriptCatalog.SIGNAL_STORE_REF_HASH, "store-hash-001");
        return variables;
    }

    private record FraudEvaluation(RiskAssessment assessment, List<RiskDecisionRuleHit> hits) {
    }
}
