package com.folypay.risk.core.decision;

import com.folypay.common.encrypt.utils.EncryptUtils;
import com.folypay.risk.core.evidence.EvidencePayloadStorage;
import com.folypay.risk.core.evidence.StoredEvidencePayload;
import com.folypay.risk.domain.RiskDecision;
import com.folypay.risk.domain.RiskDecisionNode;
import com.folypay.risk.domain.RiskOutboxEvent;
import org.mockito.ArgumentCaptor;
import com.folypay.risk.domain.RiskDecisionPayload;
import com.folypay.risk.mapper.RiskDecisionFeatureMapper;
import com.folypay.risk.mapper.RiskDecisionModelMapper;
import com.folypay.risk.mapper.RiskDecisionNodeMapper;
import com.folypay.risk.mapper.RiskDecisionPayloadMapper;
import com.folypay.risk.mapper.RiskDecisionRuleHitMapper;
import com.folypay.risk.mapper.RiskOutboxEventMapper;
import com.folypay.risk.service.IRiskReviewTaskService;
import com.folypay.risk.service.RiskOutboxDispatchService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@DisplayName("真实空命中证据持久化")
class RiskDecisionEvidencePersistenceTest {

    private final RiskDecisionNodeMapper nodeMapper = mock(RiskDecisionNodeMapper.class);
    private final RiskDecisionPayloadMapper payloadMapper = mock(RiskDecisionPayloadMapper.class);
    private final RiskDecisionFeatureMapper featureMapper = mock(RiskDecisionFeatureMapper.class);
    private final RiskDecisionRuleHitMapper ruleHitMapper = mock(RiskDecisionRuleHitMapper.class);
    private final RiskDecisionModelMapper modelMapper = mock(RiskDecisionModelMapper.class);
    private final RiskOutboxEventMapper outboxMapper = mock(RiskOutboxEventMapper.class);
    private final RiskDecisionOutboxFactory outboxFactory = mock(RiskDecisionOutboxFactory.class);
    private final EvidencePayloadStorage payloadStorage = mock(EvidencePayloadStorage.class);

    @Test
    @DisplayName("无真实命中时保存策略节点和变量但不写虚构规则")
    void shouldNotInsertSyntheticRuleWhenNoRuleMatched() {
        AtomicLong nodeIds = new AtomicLong(1000);
        when(nodeMapper.insertBatch(anyList())).thenAnswer(invocation -> {
            List<RiskDecisionNode> nodes = invocation.getArgument(0);
            nodes.forEach(node -> node.setNodeRecordId(nodeIds.incrementAndGet()));
            return true;
        });
        when(featureMapper.insertBatch(anyList())).thenReturn(true);
        when(payloadMapper.insert(any(RiskDecisionPayload.class))).thenReturn(1);
        when(outboxMapper.insert(any(RiskOutboxEvent.class))).thenReturn(1);
        when(outboxFactory.create(any(), any())).thenAnswer(invocation -> {
            RiskOutboxEvent event = new RiskOutboxEvent();
            event.setOutboxId(9001L);
            return event;
        });
        when(payloadStorage.store(any(), any(), any(), any())).thenAnswer(invocation -> {
            String content = invocation.getArgument(3);
            return new StoredEvidencePayload("DB", "", EncryptUtils.encryptBySha256(content), "N", content);
        });
        RiskDecisionEvidencePersistence persistence = new RiskDecisionEvidencePersistence(nodeMapper, payloadMapper,
            featureMapper, ruleHitMapper, modelMapper, outboxMapper, outboxFactory,
            mock(IRiskReviewTaskService.class), JsonMapper.builder().build(), payloadStorage);
        RiskOutboxDispatchService dispatchService = mock(RiskOutboxDispatchService.class);
        ReflectionTestUtils.setField(persistence, "outboxDispatchService", dispatchService);
        DecisionContext context = context();

        persistence.persist(context);

        assertTrue(context.isEvidencePersisted());
        verify(dispatchService).dispatchAfterCommit(9001L);
        verifyNoInteractions(ruleHitMapper);
        verifyNoInteractions(modelMapper);
    }

    @Test
    @DisplayName("分层处置包含加验时同一事务保存最终结论与STEP_UP_REQUEST指令Outbox")
    void shouldPersistStepUpInstructionOutboxWithFinalDecision() {
        AtomicLong nodeIds = new AtomicLong(2000);
        when(nodeMapper.insertBatch(anyList())).thenAnswer(invocation -> {
            List<RiskDecisionNode> nodes = invocation.getArgument(0);
            nodes.forEach(node -> node.setNodeRecordId(nodeIds.incrementAndGet()));
            return true;
        });
        when(featureMapper.insertBatch(anyList())).thenReturn(true);
        when(payloadMapper.insert(any(RiskDecisionPayload.class))).thenReturn(1);
        when(outboxMapper.insert(any(RiskOutboxEvent.class))).thenReturn(1);
        when(payloadStorage.store(any(), any(), any(), any())).thenAnswer(invocation -> {
            String content = invocation.getArgument(3);
            return new StoredEvidencePayload("DB", "", EncryptUtils.encryptBySha256(content), "N", content);
        });
        JsonMapper jsonMapper = JsonMapper.builder().build();
        RiskDecisionOutboxFactory factory = new RiskDecisionOutboxFactory(jsonMapper,
            new DecisionResponseMapper(jsonMapper));
        RiskDecisionEvidencePersistence persistence = new RiskDecisionEvidencePersistence(nodeMapper, payloadMapper,
            featureMapper, ruleHitMapper, modelMapper, outboxMapper, factory,
            mock(IRiskReviewTaskService.class), jsonMapper, payloadStorage);
        DecisionContext context = context();
        context.getDecision().setRiskResult("PASS");
        context.getDecision().setFinalFlag("Y");
        context.setAssessment(new RiskAssessment(DecisionOutcome.PASS, null, null, "LOW", null, null,
            List.of("PASS_STEP_UP")));
        context.getDecision().setDispositionJson("{\"dispositions\":[{\"code\":\"STEP_UP\","
            + "\"target\":\"CUSTOMER\",\"requiredVerifications\":[\"IDENTITY\",\"FACE\"]}],"
            + "\"suggestion\":null}");

        persistence.persist(context);

        ArgumentCaptor<RiskOutboxEvent> captor = ArgumentCaptor.forClass(RiskOutboxEvent.class);
        verify(outboxMapper, times(2)).insert(captor.capture());
        List<RiskOutboxEvent> events = captor.getAllValues();
        assertTrue(events.stream().anyMatch(event -> "DECISION_FINAL".equals(event.getEventType())));
        RiskOutboxEvent stepUp = events.stream()
            .filter(event -> "STEP_UP_REQUEST".equals(event.getEventType())).findFirst().orElseThrow();
        assertTrue(stepUp.getEventId().startsWith("STEP_UP_REQUEST-900-1"));
        assertTrue(stepUp.getPayloadData().contains("FACE"));
        assertTrue(stepUp.getPayloadData().contains("STEP_UP_REQUEST"));
    }

    private DecisionContext context() {
        RiskDecision decision = new RiskDecision();
        decision.setDecisionId(900L);
        decision.setAttemptNo(1);
        decision.setDecisionTime(LocalDateTime.of(2026, 12, 15, 12, 0));
        decision.setRequestTime(LocalDateTime.of(2026, 12, 15, 11, 59));
        decision.setVariableSetId(200L);
        decision.setVariableSetVersion("VS1");
        decision.setStrategyVersion("SV1");
        decision.setRuleArtifactHash("a".repeat(64));
        decision.setRiskResult("MANUAL");
        decision.setFinalFlag("N");
        DecisionContext context = new DecisionContext(null, decision);
        context.setVersion(new DecisionVersion("SV1", 1L, "VS1", "OFFLINE-V1", "ENGINE-1",
            "a".repeat(64)));
        context.setVariables(new java.util.LinkedHashMap<>(Map.of("baseScore", new BigDecimal("800"))));
        context.setAssessment(new RiskAssessment(DecisionOutcome.MANUAL, null, null, null, null, null,
            List.of("NO_RULE_HIT")));
        context.recordStep("versionResolve");
        context.recordStep("variablePrepare");
        context.recordStep("strategyExecute");
        context.recordStep("decisionArbitrate");
        context.recordStep("evidencePersist");
        return context;
    }
}
