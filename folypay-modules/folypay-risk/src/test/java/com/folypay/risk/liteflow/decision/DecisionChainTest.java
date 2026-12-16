package com.folypay.risk.liteflow.decision;

import com.folypay.risk.api.domain.RemoteRiskDecisionBo;
import com.folypay.risk.core.decision.DecisionContext;
import com.folypay.risk.domain.RiskDecision;
import com.folypay.risk.enums.ProcessStatus;
import com.folypay.risk.support.DecisionTestFixture;
import com.folypay.risk.support.InMemoryRiskDecisionService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 稳定技术主链顺序和显式 LiteFlow 配置测试。
 */
@DisplayName("风险 LiteFlow 稳定技术主链")
class DecisionChainTest {

    private static final List<String> EXPECTED_STEPS = List.of(
        "decisionInit", "requestValidate", "versionResolve", "variablePrepare",
        "strategyExecute", "decisionArbitrate", "evidencePersist");

    @Test
    @DisplayName("真实节点按固定顺序执行并在留痕后保存最终结论")
    void shouldExecuteTechnicalStepsInStableOrder() {
        InMemoryRiskDecisionService store = new InMemoryRiskDecisionService();
        AtomicReference<List<String>> persistedSteps = new AtomicReference<>();
        DecisionTestFixture fixture = new DecisionTestFixture(store, context -> {
            persistedSteps.set(List.copyOf(context.getExecutedSteps()));
            context.setEvidencePersisted(true);
        });
        RemoteRiskDecisionBo request = DecisionTestFixture.request("REQ-CHAIN");
        RiskDecision decision = new RiskDecision();
        decision.setDecisionId(9001L);
        decision.setSceneCode(request.getSceneCode());
        decision.setRequestId(request.getRequestId());
        decision.setProcessStatus(ProcessStatus.PROCESSING.getCode());
        decision.setFinalFlag("N");
        decision.setAttemptNo(1);
        store.insertDecision(decision);
        DecisionContext context = new DecisionContext(request, store.queryEntityById(9001L));

        fixture.realChain.execute(context);
        RiskDecision saved = store.queryEntityById(9001L);

        assertAll(
            () -> assertEquals(EXPECTED_STEPS, persistedSteps.get()),
            () -> assertTrue(context.isEvidencePersisted()),
            () -> assertEquals("STRATEGY-V1", context.getVersion().strategyVersion()),
            () -> assertEquals("STRATEGY-V1", saved.getStrategyVersion()),
            () -> assertEquals("SUCCESS", saved.getProcessStatus()),
            () -> assertEquals("PASS", saved.getRiskResult()),
            () -> assertEquals("Y", saved.getFinalFlag()),
            () -> assertEquals(1, store.finalWrites())
        );
    }

    @Test
    @DisplayName("显式 XML 规则源只包含七个稳定技术节点")
    void shouldDeclareExactLiteFlowChain() throws IOException {
        try (InputStream input = getClass().getClassLoader()
            .getResourceAsStream("liteflow/risk-decision-chain.el.xml")) {
            assertNotNull(input);
            String xml = new String(input.readAllBytes(), StandardCharsets.UTF_8).replaceAll("\\s+", "");
            assertTrue(xml.contains("<chainname=\"risk_decision_chain\">THEN(decisionInit,requestValidate,"
                + "versionResolve,variablePrepare,strategyExecute,decisionArbitrate,evidencePersist);</chain>"));
        }
        assertEquals(EXPECTED_STEPS, List.of(
            DecisionInitComponent.class.getAnnotation(com.yomahub.liteflow.annotation.LiteflowComponent.class).value(),
            RequestValidateComponent.class.getAnnotation(com.yomahub.liteflow.annotation.LiteflowComponent.class).value(),
            VersionResolveComponent.class.getAnnotation(com.yomahub.liteflow.annotation.LiteflowComponent.class).value(),
            VariablePrepareComponent.class.getAnnotation(com.yomahub.liteflow.annotation.LiteflowComponent.class).value(),
            StrategyExecuteComponent.class.getAnnotation(com.yomahub.liteflow.annotation.LiteflowComponent.class).value(),
            DecisionArbitrateComponent.class.getAnnotation(com.yomahub.liteflow.annotation.LiteflowComponent.class).value(),
            EvidencePersistComponent.class.getAnnotation(com.yomahub.liteflow.annotation.LiteflowComponent.class).value()
        ));
    }
}
