package com.folypay.risk.support;

import com.folypay.risk.api.domain.RemoteRiskDecisionBo;
import com.folypay.risk.core.decision.DecisionArbitrator;
import com.folypay.risk.core.decision.DecisionChainExecutor;
import com.folypay.risk.core.decision.DecisionEvidencePersistence;
import com.folypay.risk.core.decision.DecisionRequestFingerprint;
import com.folypay.risk.core.decision.DecisionRequestValidator;
import com.folypay.risk.core.decision.DecisionResponseMapper;
import com.folypay.risk.core.decision.DecisionStateMapper;
import com.folypay.risk.core.decision.DecisionStrategyExecutor;
import com.folypay.risk.core.decision.DecisionVariablePreparer;
import com.folypay.risk.core.decision.DecisionVersionResolver;
import com.folypay.risk.core.decision.RiskAssessmentCalculator;
import com.folypay.risk.enums.Scene;
import com.folypay.risk.liteflow.decision.DecisionArbitrateComponent;
import com.folypay.risk.liteflow.decision.DecisionInitComponent;
import com.folypay.risk.liteflow.decision.EvidencePersistComponent;
import com.folypay.risk.liteflow.decision.RequestValidateComponent;
import com.folypay.risk.liteflow.decision.StrategyExecuteComponent;
import com.folypay.risk.liteflow.decision.VariablePrepareComponent;
import com.folypay.risk.liteflow.decision.VersionResolveComponent;
import com.folypay.risk.service.DecisionApplicationService;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 由真实技术节点组成、无数据库和远程调用的离线决策测试夹具。
 */
public class DecisionTestFixture {

    public final InMemoryRiskDecisionService decisionService;
    public final JsonMapper jsonMapper = JsonMapper.builder().build();
    public final DecisionRequestValidator validator = new DecisionRequestValidator();
    public final DecisionRequestFingerprint fingerprint = new DecisionRequestFingerprint(jsonMapper);
    public final DecisionResponseMapper responseMapper = new DecisionResponseMapper(jsonMapper);
    public final DecisionInitComponent init = new DecisionInitComponent();
    public final RequestValidateComponent validate = new RequestValidateComponent(validator);
    public final VersionResolveComponent version = new VersionResolveComponent(testVersionResolver());
    public final VariablePrepareComponent variables = new VariablePrepareComponent(testVariablePreparer());
    public final StrategyExecuteComponent strategy = new StrategyExecuteComponent(testStrategyExecutor());
    public final DecisionArbitrateComponent arbitrate = new DecisionArbitrateComponent(
        new DecisionArbitrator(new DecisionStateMapper(), jsonMapper));
    public final EvidencePersistComponent evidence;
    public final DecisionChainExecutor realChain;

    public DecisionTestFixture(InMemoryRiskDecisionService decisionService) {
        this(decisionService, context -> context.setEvidencePersisted(true));
    }

    public DecisionTestFixture(InMemoryRiskDecisionService decisionService, DecisionEvidencePersistence evidencePersistence) {
        this.decisionService = decisionService;
        this.evidence = new EvidencePersistComponent(evidencePersistence, decisionService);
        this.realChain = context -> {
            init.execute(context);
            validate.execute(context);
            version.execute(context);
            variables.execute(context);
            strategy.execute(context);
            arbitrate.execute(context);
            evidence.execute(context);
        };
    }

    public DecisionApplicationService applicationService(DecisionChainExecutor chainExecutor) {
        return new DecisionApplicationService(decisionService, chainExecutor, validator, fingerprint, responseMapper);
    }

    /** 显式离线测试版本解析器，不参与生产 Bean 装配。 */
    public static DecisionVersionResolver testVersionResolver() {
        return new DecisionVersionResolver(null, null, null) {
            @Override
            public com.folypay.risk.core.decision.DecisionVersion resolve(
                com.folypay.risk.core.decision.DecisionContext context) {
                context.getDecision().setVariableSetId(1L);
                context.getDecision().setExecutionMode("TEST");
                return new com.folypay.risk.core.decision.DecisionVersion("STRATEGY-V1", 1L,
                    "VARIABLES-V1", "OFFLINE-BASE-1", "ENGINE-1", "RULE-BASE-1");
            }
        };
    }

    /** 显式离线测试变量准备器，仅用于验证稳定技术链，不代表在线资产执行。 */
    public static DecisionVariablePreparer testVariablePreparer() {
        return new DecisionVariablePreparer(null, null, null, null, null, null, null, null) {
            @Override
            public java.util.Map<String, Object> prepare(com.folypay.risk.core.decision.DecisionContext context) {
                return new java.util.LinkedHashMap<>(context.getRequest().getContextSnapshot());
            }
        };
    }

    /** 显式固定评分测试执行器，决策记录始终标记 TEST。 */
    public static DecisionStrategyExecutor testStrategyExecutor() {
        RiskAssessmentCalculator calculator = new RiskAssessmentCalculator();
        JsonMapper mapper = JsonMapper.builder().build();
        return context -> {
            context.getDecision().setExecutionMode("TEST");
            com.folypay.risk.core.decision.RiskAssessment assessment = calculator.calculate(context.getVariables());
            context.setAssessment(assessment);
            com.folypay.risk.domain.RiskDecisionRuleHit hit = new com.folypay.risk.domain.RiskDecisionRuleHit();
            hit.setRuleCode("TEST_POLICY_ASSESSMENT");
            hit.setRuleName("显式测试策略真实计算结果");
            hit.setRuleSetCode("TEST_POLICY");
            hit.setConditionExpr("{\"executor\":\"FIXED_TEST\",\"actualEvaluation\":true}");
            hit.setHitFlag("Y");
            hit.setHitResult(switch (assessment.outcome()) {
                case PASS, REJECT, MANUAL, SUPPLEMENT -> assessment.outcome().name();
                case WAITING_DATA, FAIL -> "CONTINUE";
            });
            hit.setReasonCode(assessment.reasonCodes().isEmpty() ? "" : assessment.reasonCodes().getFirst());
            hit.setEvidenceData(mapper.writeValueAsString(assessment));
            hit.setHardStopFlag("N");
            hit.setOverrideAllowedFlag("Y");
            context.addRuleHit("TEST_POLICY", hit);
        };
    }

    public static RemoteRiskDecisionBo request(String requestId) {
        RemoteRiskDecisionBo request = new RemoteRiskDecisionBo();
        request.setRequestId(requestId);
        request.setSceneCode(Scene.CREDIT.getCode());
        request.setBizType("CREDIT");
        request.setBizId(1001L);
        request.setBizNo("CREDIT-1001");
        request.setCustomerId(2001L);
        request.setProductId(3001L);
        request.setChannelCode("APP");
        request.setOccurredAt(LocalDateTime.of(2026, 12, 15, 12, 0));
        request.getContextSnapshot().put("baseScore", new BigDecimal("800"));
        request.getContextSnapshot().put("fraudScore", new BigDecimal("100"));
        request.getContextSnapshot().put("applyAmount", new BigDecimal("12000"));
        request.getContextSnapshot().put("riskAmountLimit", new BigDecimal("10000"));
        request.getContextSnapshot().put("baseRate", new BigDecimal("0.12"));
        request.getContextSnapshot().put("riskPremium", new BigDecimal("0.015"));
        request.getContextSnapshot().put("strategyVersion", "STRATEGY-V1");
        request.getContextSnapshot().put("variableSetVersion", "VARIABLES-V1");
        return request;
    }
}
