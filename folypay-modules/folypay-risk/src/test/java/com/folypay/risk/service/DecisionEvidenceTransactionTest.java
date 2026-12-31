package com.folypay.risk.service;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.config.GlobalConfig;
import com.baomidou.mybatisplus.core.injector.DefaultSqlInjector;
import com.baomidou.mybatisplus.core.toolkit.GlobalConfigUtils;
import com.baomidou.mybatisplus.spring.MybatisSqlSessionFactoryBean;
import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.core.utils.SpringUtils;
import com.folypay.common.mybatis.core.page.PageQuery;
import com.folypay.risk.api.domain.RemoteRiskDecisionBo;
import com.folypay.risk.api.domain.RemoteRiskDecisionVo;
import com.folypay.risk.core.decision.DecisionArbitrator;
import com.folypay.risk.core.decision.DecisionEvidencePersistence;
import com.folypay.risk.core.decision.DecisionRequestFingerprint;
import com.folypay.risk.core.decision.DecisionRequestValidator;
import com.folypay.risk.core.decision.DecisionResponseMapper;
import com.folypay.risk.core.decision.DecisionStateMapper;
import com.folypay.risk.core.decision.RiskDecisionEvidencePersistence;
import com.folypay.risk.core.decision.RiskDecisionOutboxFactory;
import com.folypay.risk.core.evidence.DecisionArchiveRepository;
import com.folypay.risk.core.evidence.DecisionEvidenceAssembler;
import com.folypay.risk.core.evidence.DecisionEvidenceRepository;
import com.folypay.risk.core.evidence.EvidenceObjectStorage;
import com.folypay.risk.core.evidence.MyBatisDecisionEvidenceRepository;
import com.folypay.risk.core.evidence.TieredEvidencePayloadStorage;
import com.folypay.risk.core.outbox.RiskOutboxPublisher;
import com.folypay.risk.config.properties.RiskEvidenceProperties;
import com.folypay.risk.domain.RiskDecision;
import com.folypay.risk.domain.RiskDecisionArchive;
import com.folypay.risk.domain.RiskDecisionModel;
import com.folypay.risk.domain.RiskOutboxEvent;
import com.folypay.risk.domain.RiskReviewTask;
import com.folypay.risk.domain.bo.RiskDecisionBo;
import com.folypay.risk.domain.bo.RiskDecisionFeatureBo;
import com.folypay.risk.domain.bo.RiskDecisionModelBo;
import com.folypay.risk.domain.bo.RiskDecisionNodeBo;
import com.folypay.risk.domain.bo.RiskDecisionPayloadBo;
import com.folypay.risk.domain.bo.RiskDecisionRuleHitBo;
import com.folypay.risk.domain.bo.RiskReviewTaskBo;
import com.folypay.risk.enums.FinalFlag;
import com.folypay.risk.enums.ProcessStatus;
import com.folypay.risk.enums.RiskResult;
import com.folypay.risk.liteflow.decision.DecisionArbitrateComponent;
import com.folypay.risk.liteflow.decision.DecisionInitComponent;
import com.folypay.risk.liteflow.decision.EvidencePersistComponent;
import com.folypay.risk.liteflow.decision.RequestValidateComponent;
import com.folypay.risk.liteflow.decision.StrategyExecuteComponent;
import com.folypay.risk.liteflow.decision.VariablePrepareComponent;
import com.folypay.risk.liteflow.decision.VersionResolveComponent;
import com.folypay.risk.mapper.RiskDecisionFeatureMapper;
import com.folypay.risk.mapper.RiskDecisionMapper;
import com.folypay.risk.mapper.RiskDecisionModelMapper;
import com.folypay.risk.mapper.RiskDecisionNodeMapper;
import com.folypay.risk.mapper.RiskDecisionPayloadMapper;
import com.folypay.risk.mapper.RiskDecisionRuleHitMapper;
import com.folypay.risk.mapper.RiskOutboxEventMapper;
import com.folypay.risk.mapper.RiskReviewActionMapper;
import com.folypay.risk.mapper.RiskReviewTaskMapper;
import com.folypay.risk.service.impl.RiskDecisionFeatureServiceImpl;
import com.folypay.risk.service.impl.RiskDecisionModelServiceImpl;
import com.folypay.risk.service.impl.RiskDecisionNodeServiceImpl;
import com.folypay.risk.service.impl.RiskDecisionPayloadServiceImpl;
import com.folypay.risk.service.impl.RiskDecisionRuleHitServiceImpl;
import com.folypay.risk.service.impl.RiskDecisionServiceImpl;
import com.folypay.risk.service.impl.RiskReviewServiceImpl;
import com.folypay.risk.service.impl.RiskReviewTaskServiceImpl;
import com.folypay.risk.service.impl.RiskReviewTransactionService;
import com.folypay.risk.support.DecisionTestFixture;
import io.github.linpeilie.Converter;
import org.apache.ibatis.session.SqlSessionFactory;
import org.h2.api.Trigger;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.aop.support.AopUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.ClassPathResource;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.jdbc.datasource.init.ScriptUtils;
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.EnableTransactionManagement;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

import javax.sql.DataSource;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 使用真实 Spring 事务、MyBatis Mapper 与 H2 验证决策证据原子性及最终态约束。
 */
@SpringJUnitConfig(DecisionEvidenceTransactionTest.TestConfig.class)
@DisplayName("风险决策证据事务与最终态")
class DecisionEvidenceTransactionTest {

    private static final List<String> EVIDENCE_TABLES = List.of(
        "risk_decision_node", "risk_decision_payload", "risk_decision_feature",
        "risk_decision_rule_hit", "risk_decision_model", "risk_outbox_event");

    @Autowired
    private DataSource dataSource;
    @Autowired
    private JdbcTemplate jdbcTemplate;
    @Autowired
    private RiskDecisionServiceImpl decisionService;
    @Autowired
    private EvidencePersistComponent evidencePersist;
    @Autowired
    private IRiskReviewService reviewService;
    @Autowired
    private IRiskReviewTaskService reviewTaskService;
    @Autowired
    private DecisionApplicationService applicationService;
    @Autowired
    private JsonMapper jsonMapper;
    @Autowired
    private DecisionResponseMapper responseMapper;
    @Autowired
    private RiskDecisionFeatureMapper featureMapper;
    @Autowired
    private RiskDecisionRuleHitMapper ruleHitMapper;
    @Autowired
    private RiskDecisionModelMapper modelMapper;
    @Autowired
    private RiskDecisionNodeMapper nodeMapper;
    @Autowired
    private RiskDecisionPayloadMapper payloadMapper;
    @Autowired
    private RecordingRiskOutboxPublisher outboxPublisher;

    @BeforeEach
    void setUp() throws Exception {
        try (var connection = dataSource.getConnection()) {
            ScriptUtils.executeSqlScript(connection, new ClassPathResource("risk-evidence-h2.sql"));
        }
        outboxPublisher.events.clear();
    }

    @Test
    @DisplayName("最终 PASS 与全部必要证据、实际模型结果、版本及 Outbox 同事务提交")
    void shouldCommitFinalDecisionAndAllEvidenceTogether() {
        RemoteRiskDecisionBo request = DecisionTestFixture.request("REQ-H2-SUCCESS");
        request.getExtensions().put("withModel", true);

        RemoteRiskDecisionVo response = applicationService.evaluate(request);
        RiskDecision saved = decisionService.queryEntityById(response.getDecisionId());

        assertAll(
            () -> assertTrue(AopUtils.isAopProxy(evidencePersist)),
            () -> assertNotNull(EvidencePersistComponent.class.getAnnotation(Transactional.class)),
            () -> assertEquals("PASS", response.getRiskResult()),
            () -> assertTrue(response.getFinalFlag()),
            () -> assertEquals("SUCCESS", saved.getProcessStatus()),
            () -> assertEquals("STRATEGY-V1", saved.getStrategyVersion()),
            () -> assertEquals("VARIABLES-V1", saved.getVariableSetVersion()),
            () -> assertEquals("OFFLINE-BASE-1", saved.getOfflineDataVersion()),
            () -> assertEquals("ENGINE-1", saved.getEngineVersion()),
            () -> assertEquals("RULE-BASE-1", saved.getRuleArtifactHash()),
            () -> assertEquals(64, saved.getSnapshotHash().length()),
            () -> assertEquals("", saved.getSnapshotUri()),
            () -> assertEquals(7, count("risk_decision_node")),
            () -> assertEquals(1, count("risk_decision_payload")),
            () -> assertEquals(request.getContextSnapshot().size(), count("risk_decision_feature")),
            () -> assertEquals(1, count("risk_decision_rule_hit")),
            () -> assertEquals(1, count("risk_decision_model")),
            () -> assertEquals(1, count("risk_outbox_event")),
            () -> assertEquals("FRAUD_SCORECARD", value("SELECT model_code FROM risk_decision_model")),
            () -> assertEquals("DECISION_FINAL", value("SELECT event_type FROM risk_outbox_event")),
            () -> assertEquals(64, ((String) value("SELECT payload_hash FROM risk_outbox_event")).length())
        );
    }

    @Test
    @DisplayName("最终 PASS 证据事务提交后立即发布 Outbox 事件并标记发布成功")
    void shouldDispatchFinalOutboxImmediatelyAfterTransactionCommit() {
        RemoteRiskDecisionBo request = DecisionTestFixture.request("REQ-H2-IMMEDIATE-DISPATCH");

        RemoteRiskDecisionVo response = applicationService.evaluate(request);

        assertAll(
            () -> assertEquals("PASS", response.getRiskResult()),
            () -> assertTrue(response.getFinalFlag()),
            () -> assertEquals(1, outboxPublisher.events.size()),
            () -> assertEquals("DECISION_FINAL", outboxPublisher.events.getFirst().getEventType()),
            () -> assertEquals("SUCCESS", value("SELECT publish_status FROM risk_outbox_event "
                + "WHERE event_type = 'DECISION_FINAL'")),
            () -> assertNotNull(value("SELECT published_time FROM risk_outbox_event "
                + "WHERE event_type = 'DECISION_FINAL'"))
        );
    }

    @Test
    @DisplayName("大型请求和模型输入加密写内存对象存储，URI哈希密级与最终结论同事务")
    void shouldCommitLargePayloadMetadataWithFinalDecision() {
        RemoteRiskDecisionBo request = DecisionTestFixture.request("REQ-H2-LARGE-PAYLOAD");
        request.getExtensions().put("withModel", true);
        request.getExtensions().put("largeModelInput", true);
        request.getExtensions().put("rawReport", "raw-report".repeat(400));

        RemoteRiskDecisionVo response = applicationService.evaluate(request);
        RiskDecision saved = decisionService.queryEntityById(response.getDecisionId());
        String payloadSummary = value("SELECT payload_summary FROM risk_decision_payload");
        String modelSummary = value("SELECT input_summary FROM risk_decision_model");

        assertAll(
            () -> assertEquals("PASS", response.getRiskResult()),
            () -> assertTrue(response.getFinalFlag()),
            () -> assertEquals("OSS", value("SELECT storage_type FROM risk_decision_payload")),
            () -> assertEquals("Y", value("SELECT encryption_flag FROM risk_decision_payload")),
            () -> assertTrue(value("SELECT payload_uri FROM risk_decision_payload").startsWith("memory://")),
            () -> assertEquals(64, value("SELECT payload_hash FROM risk_decision_payload").length()),
            () -> assertEquals("INTERNAL", value("SELECT sensitive_level FROM risk_decision_payload")),
            () -> assertFalse(payloadSummary.contains("raw-report")),
            () -> assertTrue(value("SELECT input_uri FROM risk_decision_model").startsWith("memory://")),
            () -> assertEquals("Y", value("SELECT encryption_flag FROM risk_decision_model")),
            () -> assertEquals(64, value("SELECT input_hash FROM risk_decision_model").length()),
            () -> assertFalse(modelSummary.contains("largeInput")),
            () -> assertEquals(64, saved.getSnapshotHash().length())
        );
    }

    @Test
    @DisplayName("大报文后续证据失败时 URI 哈希元数据与最终结论一并回滚")
    void shouldRollbackLargePayloadMetadataWhenFinalEvidenceFails() {
        RemoteRiskDecisionBo request = DecisionTestFixture.request("REQ-H2-LARGE-ROLLBACK");
        request.getExtensions().put("withModel", true);
        request.getExtensions().put("largeModelInput", true);
        request.getExtensions().put("rawReport", "raw-report".repeat(400));
        jdbcTemplate.execute("DROP TABLE risk_outbox_event");

        RemoteRiskDecisionVo response = applicationService.evaluate(request);
        RiskDecision saved = decisionService.queryEntityById(response.getDecisionId());

        assertAll(
            () -> assertEquals("FAIL", response.getProcessStatus()),
            () -> assertFalse(response.getFinalFlag()),
            () -> assertEquals("N", saved.getFinalFlag()),
            () -> assertEquals("", saved.getRiskResult()),
            () -> assertEquals(0, count("risk_decision_payload")),
            () -> assertEquals(0, count("risk_decision_model")),
            () -> assertEquals(0, count("risk_decision_node")),
            () -> assertEquals(0, count("risk_decision_feature")),
            () -> assertEquals(0, count("risk_decision_rule_hit"))
        );
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "risk_decision_node", "risk_decision_payload", "risk_decision_feature",
        "risk_decision_rule_hit", "risk_decision_model", "risk_outbox_event"
    })
    @DisplayName("任一必要证据或 Outbox 写入失败均回滚且不返回最终结论")
    void shouldRollbackAllEvidenceWhenAnyRequiredWriteFails(String failureTable) {
        jdbcTemplate.execute("DROP TABLE " + failureTable);
        RemoteRiskDecisionBo request = DecisionTestFixture.request("REQ-H2-FAIL-" + failureTable);
        request.getExtensions().put("withModel", true);

        RemoteRiskDecisionVo response = applicationService.evaluate(request);
        RiskDecision saved = decisionService.queryEntityById(response.getDecisionId());

        assertAll(
            () -> assertEquals(ProcessStatus.FAIL.getCode(), response.getProcessStatus()),
            () -> assertNull(response.getRiskResult()),
            () -> assertFalse(response.getFinalFlag()),
            () -> assertEquals(ProcessStatus.FAIL.getCode(), saved.getProcessStatus()),
            () -> assertEquals("", saved.getRiskResult()),
            () -> assertEquals(FinalFlag.N.getCode(), saved.getFinalFlag()),
            () -> assertEquals("DECISION_EXECUTION_ERROR", saved.getErrorCode())
        );
        for (String table : EVIDENCE_TABLES) {
            if (!table.equals(failureTable)) {
                assertEquals(0, count(table), table + " 必须随失败一起回滚");
            }
        }
    }

    @Test
    @DisplayName("主记录最终条件更新失败时全部证据回滚且不返回 PASS")
    void shouldRollbackEvidenceWhenFinalDecisionUpdateFails() {
        jdbcTemplate.execute("CREATE TRIGGER reject_final_update BEFORE UPDATE ON risk_decision "
            + "FOR EACH ROW CALL \"" + FinalUpdateFailureTrigger.class.getName() + "\"");
        RemoteRiskDecisionBo request = DecisionTestFixture.request("REQ-H2-MAIN-FAIL");
        request.getExtensions().put("withModel", true);

        RemoteRiskDecisionVo response = applicationService.evaluate(request);
        RiskDecision saved = decisionService.queryEntityById(response.getDecisionId());

        assertAll(
            () -> assertEquals(ProcessStatus.FAIL.getCode(), response.getProcessStatus()),
            () -> assertNull(response.getRiskResult()),
            () -> assertFalse(response.getFinalFlag()),
            () -> assertEquals(ProcessStatus.FAIL.getCode(), saved.getProcessStatus()),
            () -> assertEquals(FinalFlag.N.getCode(), saved.getFinalFlag())
        );
        for (String table : EVIDENCE_TABLES) {
            assertEquals(0, count(table), table + " 必须随主记录失败一起回滚");
        }
    }

    @Test
    @DisplayName("最终结论只能更新一次，通用历史写删被拒绝且中间态恢复不受影响")
    void shouldProtectFinalDecisionWithoutBlockingIntermediateRecovery() {
        RemoteRiskDecisionVo response = applicationService.evaluate(DecisionTestFixture.request("REQ-H2-FINAL"));
        Long finalId = response.getDecisionId();
        RiskDecisionBo historicalUpdate = new RiskDecisionBo();
        historicalUpdate.setDecisionId(finalId);
        historicalUpdate.setRemark("forbidden");

        RiskDecision completed = decisionService.queryEntityById(finalId);
        completed.setRiskResult(RiskResult.REJECT.getCode());

        assertAll(
            () -> assertFalse(decisionService.completeAttempt(completed)),
            () -> assertThrows(ServiceException.class, () -> decisionService.updateByBo(historicalUpdate)),
            () -> assertThrows(ServiceException.class,
                () -> decisionService.deleteWithValidByIds(List.of(finalId), false)),
            () -> assertEquals(RiskResult.PASS.getCode(), decisionService.queryEntityById(finalId).getRiskResult())
        );

        RiskDecision pending = pendingDecision("REQ-H2-INTERMEDIATE");
        decisionService.insertDecision(pending);
        Long pendingId = pending.getDecisionId();
        assertTrue(decisionService.startAttempt(pendingId, LocalDateTime.now(), LocalDateTime.now().minusMinutes(5)));
        assertTrue(decisionService.failAttempt(pendingId, 1, "RETRYABLE", "retry", 1L));
        RiskDecisionBo intermediateUpdate = new RiskDecisionBo();
        intermediateUpdate.setDecisionId(pendingId);
        intermediateUpdate.setRemark("recoverable");
        assertTrue(decisionService.updateByBo(intermediateUpdate));
        assertEquals("recoverable", decisionService.queryEntityById(pendingId).getRemark());

        RiskDecisionBo illegalFinal = new RiskDecisionBo();
        illegalFinal.setDecisionId(pendingId);
        illegalFinal.setRiskResult(RiskResult.PASS.getCode());
        illegalFinal.setFinalFlag(FinalFlag.Y.getCode());
        assertThrows(ServiceException.class, () -> decisionService.updateByBo(illegalFinal));
        RiskDecisionBo illegalInsert = new RiskDecisionBo();
        illegalInsert.setRiskResult(RiskResult.PASS.getCode());
        illegalInsert.setFinalFlag(FinalFlag.Y.getCode());
        assertThrows(ServiceException.class, () -> decisionService.insertByBo(illegalInsert));
        assertTrue(decisionService.deleteWithValidByIds(List.of(pendingId), true));
    }

    @Test
    @DisplayName("节点、请求、变量、规则和模型证据的通用更新删除均为追加写约束")
    void shouldRejectGenericMutationOfAllDecisionEvidence() {
        RiskDecisionFeatureServiceImpl features = new RiskDecisionFeatureServiceImpl(featureMapper);
        RiskDecisionRuleHitServiceImpl rules = new RiskDecisionRuleHitServiceImpl(ruleHitMapper);
        RiskDecisionModelServiceImpl models = new RiskDecisionModelServiceImpl(modelMapper);
        RiskDecisionNodeServiceImpl nodes = new RiskDecisionNodeServiceImpl(nodeMapper);
        RiskDecisionPayloadServiceImpl payloads = new RiskDecisionPayloadServiceImpl(payloadMapper);
        List<Runnable> forbiddenOperations = List.of(
            () -> features.updateByBo(new RiskDecisionFeatureBo()),
            () -> features.deleteWithValidByIds(List.of(1L), false),
            () -> rules.updateByBo(new RiskDecisionRuleHitBo()),
            () -> rules.deleteWithValidByIds(List.of(1L), false),
            () -> models.updateByBo(new RiskDecisionModelBo()),
            () -> models.deleteWithValidByIds(List.of(1L), false),
            () -> nodes.updateByBo(new RiskDecisionNodeBo()),
            () -> nodes.deleteWithValidByIds(List.of(1L), false),
            () -> payloads.updateByBo(new RiskDecisionPayloadBo()),
            () -> payloads.deleteWithValidByIds(List.of(1L), false)
        );

        for (Runnable operation : forbiddenOperations) {
            assertThrows(ServiceException.class, operation::run);
        }
    }

    @Test
    @DisplayName("双人复核及重复人工最终结果幂等且机器 MANUAL 原始证据保持可查")
    void shouldAppendIdempotentReviewResultWithoutOverwritingMachineEvidence() {
        RemoteRiskDecisionVo machine = manualDecision("REQ-H2-REVIEW");
        Long decisionId = machine.getDecisionId();
        RiskReviewTask task = reviewTaskService.queryEntityById(taskId(decisionId));
        String machineRuleResult = value("SELECT hit_result FROM risk_decision_rule_hit");
        reviewTaskService.claim(task.getReviewTaskId(), 8001L, "reviewer");

        RiskDecision pending = reviewService.completeReview(decisionId, task.getReviewTaskId(), "PASS",
            "MANUAL_APPROVED", "reviewed", 8001L, "reviewer");
        RiskDecision reviewed = reviewService.secondReview(decisionId, task.getReviewTaskId(), "PASS",
            "MANUAL_APPROVED", "verified", 8002L, "approver");
        RiskDecision repeated = reviewService.secondReview(decisionId, task.getReviewTaskId(), "PASS",
            "MANUAL_APPROVED", "verified", 8002L, "approver");

        assertAll(
            () -> assertEquals("MANUAL", machine.getRiskResult()),
            () -> assertFalse(machine.getFinalFlag()),
            () -> assertEquals("MANUAL", pending.getRiskResult()),
            () -> assertEquals("PASS", reviewed.getRiskResult()),
            () -> assertEquals(FinalFlag.Y.getCode(), reviewed.getFinalFlag()),
            () -> assertEquals(reviewed.getDecisionId(), repeated.getDecisionId()),
            () -> assertEquals(3, count("risk_review_action")),
            () -> assertEquals("MANUAL", value("SELECT before_result FROM risk_review_action WHERE action_type = 'SUBMIT'")),
            () -> assertEquals("PASS", value("SELECT after_result FROM risk_review_action WHERE action_type = 'SECOND_REVIEW'")),
            () -> assertEquals("APPROVED", reviewTaskService.queryEntityById(task.getReviewTaskId()).getTaskStatus()),
            () -> assertEquals("MANUAL", machineRuleResult),
            () -> assertEquals("MANUAL", value("SELECT hit_result FROM risk_decision_rule_hit")),
            () -> assertTrue(decisionService.queryEntityById(decisionId).getReasonCodes().contains("SCORE_REVIEW_REQUIRED")),
            () -> assertEquals(1, count("risk_decision_payload")),
            () -> assertEquals(2, count("risk_outbox_event"))
        );
        assertThrows(ServiceException.class, () -> reviewService.secondReview(decisionId, task.getReviewTaskId(), "REJECT",
            "MANUAL_REJECTED", "conflict", 8002L, "approver"));
        assertEquals(4, count("risk_review_action"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"risk_review_action", "risk_outbox_event"})
    @DisplayName("人工复审动作或 Outbox 失败时任务与最终主记录一并回滚")
    void shouldRollbackManualFinalResultWhenReviewEvidenceFails(String failureTable) {
        RemoteRiskDecisionVo machine = manualDecision("REQ-H2-REVIEW-FAIL-" + failureTable);
        RiskReviewTask task = reviewTaskService.queryEntityById(taskId(machine.getDecisionId()));
        reviewTaskService.claim(task.getReviewTaskId(), 8001L, "reviewer");
        reviewService.completeReview(machine.getDecisionId(), task.getReviewTaskId(), "PASS",
            "MANUAL_APPROVED", "reviewed", 8001L, "reviewer");
        jdbcTemplate.execute("DROP TABLE " + failureTable);

        assertThrows(RuntimeException.class, () -> reviewService.secondReview(machine.getDecisionId(), task.getReviewTaskId(),
            "PASS", "MANUAL_APPROVED", "verified", 8002L, "approver"));

        RiskDecision saved = decisionService.queryEntityById(machine.getDecisionId());
        assertAll(
            () -> assertEquals("MANUAL", saved.getRiskResult()),
            () -> assertEquals(FinalFlag.N.getCode(), saved.getFinalFlag()),
            () -> assertEquals(ProcessStatus.SUCCESS.getCode(), saved.getProcessStatus()),
            () -> assertEquals("PENDING_SECOND_REVIEW",
                reviewTaskService.queryEntityById(task.getReviewTaskId()).getTaskStatus()),
            () -> assertEquals("MANUAL", value("SELECT hit_result FROM risk_decision_rule_hit"))
        );
        if (!"risk_review_action".equals(failureTable)) {
            assertEquals(3, count("risk_review_action"));
        }
        if (!"risk_outbox_event".equals(failureTable)) {
            assertEquals(1, count("risk_outbox_event"));
        }
    }

    @Test
    @DisplayName("重复人工路由仅生成一个任务且并发领取只有一个归属")
    void shouldGenerateUniqueTaskAndClaimAtomically() throws Exception {
        RemoteRiskDecisionVo machine = manualDecision("REQ-H2-TASK-UNIQUE");
        RemoteRiskDecisionBo duplicate = DecisionTestFixture.request("REQ-H2-TASK-UNIQUE");
        duplicate.getContextSnapshot().put("baseScore", new BigDecimal("600"));
        assertEquals(machine.getDecisionId(), applicationService.evaluate(duplicate).getDecisionId());
        assertEquals(1, count("risk_review_task"));
        Long reviewTaskId = taskId(machine.getDecisionId());
        assertEquals(1, reviewTaskService.queryQueue(new RiskReviewTaskBo(), new PageQuery()).getRows().size());

        ExecutorService executor = Executors.newFixedThreadPool(2);
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);
        try {
            List<Future<String>> results = List.of(
                executor.submit(() -> claimAfterSignal(reviewTaskId, 8101L, ready, start)),
                executor.submit(() -> claimAfterSignal(reviewTaskId, 8102L, ready, start)));
            assertTrue(ready.await(10, TimeUnit.SECONDS));
            start.countDown();
            List<String> outcomes = new java.util.ArrayList<>();
            for (Future<String> result : results) {
                outcomes.add(result.get(20, TimeUnit.SECONDS));
            }
            assertEquals(1, outcomes.stream().filter("CLAIMED"::equals).count());
            assertEquals(1, outcomes.stream().filter("REJECTED"::equals).count());
        } finally {
            executor.shutdownNow();
        }
        RiskReviewTask task = reviewTaskService.queryEntityById(reviewTaskId);
        assertTrue(List.of(8101L, 8102L).contains(task.getAssigneeId()));
        assertEquals("CLAIMED", task.getTaskStatus());
        assertEquals(1, count("risk_review_action"));
    }

    @Test
    @DisplayName("复审详情包含机器版本模型和时间线且敏感字段按权限脱敏")
    void shouldMaskSensitiveReviewEvidenceByPermission() {
        RemoteRiskDecisionBo request = DecisionTestFixture.request("REQ-H2-REVIEW-DETAIL");
        request.getContextSnapshot().put("baseScore", new BigDecimal("600"));
        request.getExtensions().put("withModel", true);
        RemoteRiskDecisionVo machine = applicationService.evaluate(request);
        jdbcTemplate.update("UPDATE risk_decision_feature SET sensitive_level = 'SENSITIVE'");
        jdbcTemplate.update("UPDATE risk_decision_model SET sensitive_level = 'SENSITIVE'");
        jdbcTemplate.update("UPDATE risk_decision_payload SET sensitive_level = 'SENSITIVE'");

        var masked = reviewTaskService.getDetail(taskId(machine.getDecisionId()), 9001L, false);
        var authorized = reviewTaskService.getDetail(taskId(machine.getDecisionId()), 9002L, true);

        assertAll(
            () -> assertTrue(masked.isSensitiveMasked()),
            () -> assertFalse(authorized.isSensitiveMasked()),
            () -> assertNotNull(masked.getEvidence().getVersions()),
            () -> assertEquals(1, masked.getEvidence().getModels().size()),
            () -> assertFalse(masked.getEvidence().getTimeline().isEmpty()),
            () -> assertTrue(masked.getEvidence().getFeatures().stream().allMatch(feature ->
                "******".equals(feature.getValueString()) && feature.getValueNumber() == null
                    && feature.getValueBool() == null && feature.getValueTime() == null)),
            () -> assertEquals("******", masked.getEvidence().getModels().getFirst().getInputSummary()),
            () -> assertEquals("******", masked.getEvidence().getModels().getFirst().getOutputData()),
            () -> assertEquals("******", masked.getEvidence().getRuleHits().getFirst().getEvidenceData()),
            () -> assertTrue(authorized.getEvidence().getFeatures().stream()
                .anyMatch(feature -> feature.getValueNumber() != null))
        );
    }

    @Test
    @DisplayName("越权提交与自审自批均被阻止并追加拒绝审计")
    void shouldRejectUnauthorizedAndSelfApprovalWithAudit() {
        RemoteRiskDecisionVo machine = manualDecision("REQ-H2-SEPARATION");
        Long taskId = taskId(machine.getDecisionId());
        reviewTaskService.claim(taskId, 8001L, "reviewer");

        assertThrows(ServiceException.class, () -> reviewService.completeReview(machine.getDecisionId(), taskId,
            "PASS", "MANUAL_APPROVED", "intruder", 8999L, "intruder"));
        assertThrows(ServiceException.class, () -> reviewService.secondReview(machine.getDecisionId(), taskId,
            "PASS", "MANUAL_APPROVED", "self", 8001L, "reviewer"));
        reviewService.completeReview(machine.getDecisionId(), taskId, "PASS",
            "MANUAL_APPROVED", "reviewed", 8001L, "reviewer");
        assertThrows(ServiceException.class, () -> reviewService.secondReview(machine.getDecisionId(), taskId,
            "PASS", "MANUAL_APPROVED", "self", 8001L, "reviewer"));

        assertAll(
            () -> assertEquals(3, countWhere("risk_review_action", "action_status = 'REJECTED'")),
            () -> assertEquals("PENDING_SECOND_REVIEW", reviewTaskService.queryEntityById(taskId).getTaskStatus()),
            () -> assertEquals("MANUAL", decisionService.queryEntityById(machine.getDecisionId()).getRiskResult()),
            () -> assertEquals(FinalFlag.N.getCode(), decisionService.queryEntityById(machine.getDecisionId()).getFinalFlag()),
            () -> assertEquals(1, count("risk_outbox_event"))
        );
    }

    @Test
    @DisplayName("非硬限制机器拒绝可双人推翻且前后结论和原证据保留")
    void shouldOverrideMachineRejectWithSecondReview() {
        RemoteRiskDecisionVo machine = manualDecision("REQ-H2-OVERRIDE");
        Long taskId = taskId(machine.getDecisionId());
        reviewTaskService.claim(taskId, 8001L, "reviewer");
        jdbcTemplate.update("UPDATE risk_review_task SET machine_result = 'REJECT', hard_limit_flag = 'N'");

        reviewService.completeReview(machine.getDecisionId(), taskId, "PASS",
            "MANUAL_OVERRIDE", "documented override", 8001L, "reviewer");
        RiskDecision result = reviewService.secondReview(machine.getDecisionId(), taskId, "PASS",
            "MANUAL_OVERRIDE", "independent verification", 8002L, "approver");

        assertAll(
            () -> assertEquals("PASS", result.getRiskResult()),
            () -> assertEquals(FinalFlag.Y.getCode(), result.getFinalFlag()),
            () -> assertEquals("Y", reviewTaskService.queryEntityById(taskId).getOverrideFlag()),
            () -> assertEquals(2, countWhere("risk_review_action", "action_type = 'OVERRIDE'")),
            () -> assertEquals("REJECT", value("SELECT before_result FROM risk_review_action "
                + "WHERE action_type = 'OVERRIDE' ORDER BY action_seq DESC LIMIT 1")),
            () -> assertEquals("PASS", value("SELECT after_result FROM risk_review_action "
                + "WHERE action_type = 'OVERRIDE' ORDER BY action_seq DESC LIMIT 1")),
            () -> assertEquals("MANUAL", value("SELECT hit_result FROM risk_decision_rule_hit"))
        );
    }

    @Test
    @DisplayName("合规硬限制不可推翻且不产生最终通过")
    void shouldRejectHardLimitOverride() {
        RemoteRiskDecisionVo machine = manualDecision("REQ-H2-HARD-LIMIT");
        Long taskId = taskId(machine.getDecisionId());
        reviewTaskService.claim(taskId, 8001L, "reviewer");
        jdbcTemplate.update("UPDATE risk_review_task SET machine_result = 'REJECT', hard_limit_flag = 'Y'");

        assertThrows(ServiceException.class, () -> reviewService.completeReview(machine.getDecisionId(), taskId,
            "PASS", "MANUAL_OVERRIDE", "attempt override", 8001L, "reviewer"));

        assertAll(
            () -> assertEquals("CLAIMED", reviewTaskService.queryEntityById(taskId).getTaskStatus()),
            () -> assertEquals(FinalFlag.N.getCode(), decisionService.queryEntityById(machine.getDecisionId()).getFinalFlag()),
            () -> assertEquals("MANUAL", decisionService.queryEntityById(machine.getDecisionId()).getRiskResult()),
            () -> assertEquals(1, countWhere("risk_review_action", "hard_limit_check_status = 'FAILED'")),
            () -> assertEquals("MANUAL", value("SELECT hit_result FROM risk_decision_rule_hit"))
        );
    }

    @Test
    @DisplayName("补件提交幂等且新流水号重评关联原决策并关闭原任务")
    void shouldSubmitSupplementAndReassessWithOriginalDecisionLink() {
        RemoteRiskDecisionVo machine = manualDecision("REQ-H2-SUPPLEMENT-REASSESS");
        Long taskId = taskId(machine.getDecisionId());
        reviewTaskService.claim(taskId, 8001L, "reviewer");
        LocalDateTime deadline = LocalDateTime.now().plusMinutes(5);
        reviewService.requestSupplement(taskId, List.of("INCOME", "IDENTITY"), "memory://supplement-request",
            deadline, "required", 8001L, "reviewer");
        reviewService.requestSupplement(taskId, List.of("INCOME", "IDENTITY"), "memory://supplement-request",
            deadline, "required", 8001L, "reviewer");
        reviewService.submitSupplement(taskId, List.of("income.pdf", "identity.pdf"), "memory://supplement",
            "submitted", 8001L, "reviewer");
        reviewService.submitSupplement(taskId, List.of("income.pdf", "identity.pdf"), "memory://supplement",
            "submitted", 8001L, "reviewer");

        RemoteRiskDecisionBo reassessment = DecisionTestFixture.request("REQ-H2-REASSESSMENT");
        RemoteRiskDecisionVo result = reviewService.reassess(taskId, reassessment, 8001L, "reviewer");
        RemoteRiskDecisionVo repeated = reviewService.reassess(taskId, reassessment, 8001L, "reviewer");

        assertAll(
            () -> assertEquals(1, countWhere("risk_review_action", "action_type = 'REQUEST_SUPPLEMENT'")),
            () -> assertEquals(1, countWhere("risk_review_action", "action_type = 'SUBMIT_SUPPLEMENT'")),
            () -> assertEquals(1, countWhere("risk_outbox_event", "event_type = 'SUPPLEMENT_REQUEST'")),
            () -> assertEquals("SUCCESS", value("SELECT publish_status FROM risk_outbox_event "
                + "WHERE event_type = 'SUPPLEMENT_REQUEST'")),
            () -> assertTrue(outboxPublisher.events.stream()
                .anyMatch(event -> "SUPPLEMENT_REQUEST".equals(event.getEventType()))),
            () -> assertEquals("PASS", result.getRiskResult()),
            () -> assertEquals(result.getDecisionId(), repeated.getDecisionId()),
            () -> assertEquals(machine.getDecisionId(),
                decisionService.queryEntityById(result.getDecisionId()).getOriginalDecisionId()),
            () -> assertEquals("CLOSED", reviewTaskService.queryEntityById(taskId).getTaskStatus()),
            () -> assertEquals("SUPPLEMENT", decisionService.queryEntityById(machine.getDecisionId()).getRiskResult()),
            () -> assertEquals(FinalFlag.N.getCode(), decisionService.queryEntityById(machine.getDecisionId()).getFinalFlag())
        );
    }

    @Test
    @DisplayName("补件超时形成最终拒绝并可通过原业务键恢复")
    void shouldCloseExpiredSupplementAndPublishRecoverableResult() {
        RemoteRiskDecisionVo machine = manualDecision("REQ-H2-SUPPLEMENT-TIMEOUT");
        Long taskId = taskId(machine.getDecisionId());
        reviewTaskService.claim(taskId, 8001L, "reviewer");
        reviewService.requestSupplement(taskId, List.of("INCOME"), "", LocalDateTime.now().plusMinutes(2),
            "required", 8001L, "reviewer");

        assertEquals(1, reviewService.closeExpiredSupplements(LocalDateTime.now().plusMinutes(3), 100));
        assertEquals(0, reviewService.closeExpiredSupplements(LocalDateTime.now().plusMinutes(4), 100));
        RemoteRiskDecisionVo recovered = applicationService.getDecision("CREDIT", machine.getRequestId());

        assertAll(
            () -> assertEquals("TIMEOUT", reviewTaskService.queryEntityById(taskId).getTaskStatus()),
            () -> assertEquals("REJECT", recovered.getRiskResult()),
            () -> assertTrue(recovered.getFinalFlag()),
            () -> assertTrue(recovered.getReasonCodes().contains("SUPPLEMENT_TIMEOUT")),
            () -> assertEquals(1, countWhere("risk_outbox_event", "event_type = 'REVIEW_CALLBACK'")),
            () -> assertEquals("SUCCESS", value("SELECT publish_status FROM risk_outbox_event "
                + "WHERE event_type = 'REVIEW_CALLBACK'")),
            () -> assertTrue(outboxPublisher.events.stream()
                .anyMatch(event -> "REVIEW_CALLBACK".equals(event.getEventType())))
        );
    }

    @Test
    @DisplayName("人工最终Outbox缺失时按同一事件键恢复且结果查询不重复决策")
    void shouldRecoverSameFinalOutboxAfterCallbackLoss() {
        RemoteRiskDecisionVo machine = manualDecision("REQ-H2-RECOVERY");
        Long taskId = taskId(machine.getDecisionId());
        reviewTaskService.claim(taskId, 8001L, "reviewer");
        reviewService.completeReview(machine.getDecisionId(), taskId, "PASS",
            "MANUAL_APPROVED", "reviewed", 8001L, "reviewer");
        reviewService.secondReview(machine.getDecisionId(), taskId, "PASS",
            "MANUAL_APPROVED", "verified", 8002L, "approver");
        String eventId = value("SELECT event_id FROM risk_outbox_event WHERE event_type = 'REVIEW_CALLBACK'");
        jdbcTemplate.update("DELETE FROM risk_outbox_event WHERE event_type = 'REVIEW_CALLBACK'");

        reviewService.recoverFinalResult(taskId);
        reviewService.recoverFinalResult(taskId);
        RemoteRiskDecisionVo recovered = applicationService.getDecision("CREDIT", machine.getRequestId());

        assertAll(
            () -> assertEquals(eventId, value("SELECT event_id FROM risk_outbox_event WHERE event_type = 'REVIEW_CALLBACK'")),
            () -> assertEquals(1, countWhere("risk_outbox_event", "event_type = 'REVIEW_CALLBACK'")),
            () -> assertEquals(machine.getDecisionId(), recovered.getDecisionId()),
            () -> assertEquals("PASS", recovered.getRiskResult()),
            () -> assertTrue(recovered.getFinalFlag()),
            () -> assertEquals(1, count("risk_decision"))
        );
    }

    @Test
    @DisplayName("月度索引归档表仍强制决策主键及跨月业务键全局唯一")
    void shouldKeepArchiveBusinessUniquenessAcrossMonths() {
        String insert = "INSERT INTO risk_decision_archive (decision_id, scene_code, request_id, archive_month, "
            + "original_decision_time, archive_payload, payload_hash, encryption_flag, sensitive_level, "
            + "archive_time, retention_until) VALUES (?, 'CREDIT', ?, ?, TIMESTAMP '2026-01-15 10:00:00', "
            + "'ciphertext', ?, 'Y', 'INTERNAL', TIMESTAMP '2026-03-01 00:00:00', TIMESTAMP '2036-01-01 00:00:00')";
        jdbcTemplate.update(insert, 1L, "REQ-UNIQUE", "2026-01", "a".repeat(64));

        assertThrows(DataAccessException.class,
            () -> jdbcTemplate.update(insert, 1L, "REQ-OTHER", "2026-02", "b".repeat(64)));
        assertThrows(DataAccessException.class,
            () -> jdbcTemplate.update(insert, 2L, "REQ-UNIQUE", "2026-02", "c".repeat(64)));
        assertEquals(1, count("risk_decision_archive"));
    }

    private RemoteRiskDecisionVo manualDecision(String requestId) {
        RemoteRiskDecisionBo request = DecisionTestFixture.request(requestId);
        request.getContextSnapshot().put("baseScore", new BigDecimal("600"));
        RemoteRiskDecisionVo decision = applicationService.evaluate(request);
        assertEquals("MANUAL", decision.getRiskResult());
        return decision;
    }

    private Long taskId(Long decisionId) {
        return jdbcTemplate.queryForObject("SELECT review_task_id FROM risk_review_task WHERE decision_id = ?",
            Long.class, decisionId);
    }

    private static void executeDecisionChain(com.folypay.risk.core.decision.DecisionContext context,
                                             EvidencePersistComponent evidencePersist, JsonMapper jsonMapper) {
        new DecisionInitComponent().execute(context);
        new RequestValidateComponent(new DecisionRequestValidator()).execute(context);
        new VersionResolveComponent(DecisionTestFixture.testVersionResolver()).execute(context);
        new VariablePrepareComponent(DecisionTestFixture.testVariablePreparer()).execute(context);
        new StrategyExecuteComponent(DecisionTestFixture.testStrategyExecutor()).execute(context);
        new DecisionArbitrateComponent(new DecisionArbitrator(new DecisionStateMapper(), jsonMapper)).execute(context);
        if (Boolean.TRUE.equals(context.getRequest().getExtensions().get("withModel"))) {
            RiskDecisionModel model = modelResult();
            if (Boolean.TRUE.equals(context.getRequest().getExtensions().get("largeModelInput"))) {
                model.setInputSummary("{\"largeInput\":\"" + "model-input".repeat(300) + "\"}");
            }
            context.getModelResults().add(model);
        }
        evidencePersist.execute(context);
    }

    private static RiskDecisionModel modelResult() {
        RiskDecisionModel model = new RiskDecisionModel();
        model.setModelId(11L);
        model.setModelVersionId(22L);
        model.setModelCode("FRAUD_SCORECARD");
        model.setModelVersion("MODEL-V1");
        model.setArtifactUri("memory://models/fraud-v1");
        model.setArtifactHash("a".repeat(64));
        model.setInputSummary("{\"baseScore\":800}");
        model.setOutputData("{\"score\":100}");
        model.setScore(new BigDecimal("100"));
        model.setRiskLevel("LOW");
        model.setModelStatus("SUCCESS");
        model.setReasonCode("MODEL_SUCCESS");
        return model;
    }

    private RiskDecision pendingDecision(String requestId) {
        RiskDecision decision = new RiskDecision();
        decision.setSceneCode("CREDIT");
        decision.setRequestId(requestId);
        decision.setCustomerId(2001L);
        decision.setRequestHash("b".repeat(64));
        decision.setProcessStatus(ProcessStatus.PENDING.getCode());
        decision.setRiskResult("");
        decision.setFinalFlag(FinalFlag.N.getCode());
        decision.setAttemptNo(0);
        return decision;
    }

    private String claimAfterSignal(Long reviewTaskId, Long operatorId,
                                    CountDownLatch ready, CountDownLatch start) throws InterruptedException {
        ready.countDown();
        start.await();
        try {
            reviewTaskService.claim(reviewTaskId, operatorId, "reviewer-" + operatorId);
            return "CLAIMED";
        } catch (ServiceException exception) {
            return "REJECTED";
        }
    }

    private long count(String table) {
        Long count = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM " + table + " WHERE del_flag = '0'", Long.class);
        return count == null ? 0 : count;
    }

    private long countWhere(String table, String condition) {
        Long count = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM " + table
            + " WHERE del_flag = '0' AND " + condition, Long.class);
        return count == null ? 0 : count;
    }

    private String value(String sql) {
        return jdbcTemplate.queryForObject(sql, String.class);
    }

    /** 仅在最终状态迁移时抛错，保留后续 FAIL 恢复更新能力。 */
    public static class FinalUpdateFailureTrigger implements Trigger {

        @Override
        public void init(Connection connection, String schemaName, String triggerName,
                         String tableName, boolean before, int type) {
            // H2 测试触发器无需初始化。
        }

        @Override
        public void fire(Connection connection, Object[] oldRow, Object[] newRow) throws SQLException {
            if (ProcessStatus.PROCESSING.getCode().equals(oldRow[13])
                && ProcessStatus.SUCCESS.getCode().equals(newRow[13])
                && FinalFlag.Y.getCode().equals(newRow[15])) {
                throw new SQLException("injected final decision update failure");
            }
        }
    }

    @Configuration(proxyBeanMethods = false)
    @EnableTransactionManagement(proxyTargetClass = true)
    @MapperScan("com.folypay.risk.mapper")
    static class TestConfig {

        @Bean
        DataSource dataSource() {
            return new DriverManagerDataSource(
                "jdbc:h2:mem:risk_evidence;MODE=MySQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1", "sa", "");
        }

        @Bean
        SqlSessionFactory sqlSessionFactory(DataSource dataSource) throws Exception {
            MybatisConfiguration configuration = new MybatisConfiguration();
            configuration.setMapUnderscoreToCamelCase(true);
            GlobalConfigUtils.setGlobalConfig(configuration, new GlobalConfig()
                .setDbConfig(new GlobalConfig.DbConfig())
                .setSqlInjector(new DefaultSqlInjector()));
            MybatisSqlSessionFactoryBean factory = new MybatisSqlSessionFactoryBean();
            factory.setDataSource(dataSource);
            factory.setConfiguration(configuration);
            return factory.getObject();
        }

        @Bean
        PlatformTransactionManager transactionManager(DataSource dataSource) {
            return new DataSourceTransactionManager(dataSource);
        }

        @Bean
        JdbcTemplate jdbcTemplate(DataSource dataSource) {
            return new JdbcTemplate(dataSource);
        }

        @Bean
        JsonMapper jsonMapper() {
            return JsonMapper.builder().build();
        }

        @Bean
        RiskEvidenceProperties riskEvidenceProperties() {
            RiskEvidenceProperties properties = new RiskEvidenceProperties();
            properties.setLargePayloadThresholdBytes(1024);
            properties.setEncryptionKey("0123456789abcdef");
            return properties;
        }

        @Bean
        EvidenceObjectStorage evidenceObjectStorage() {
            Map<String, byte[]> objects = new ConcurrentHashMap<>();
            return new EvidenceObjectStorage() {
                @Override
                public String put(String objectKey, byte[] content) {
                    String uri = "memory://" + objectKey;
                    objects.put(uri, content.clone());
                    return uri;
                }

                @Override
                public byte[] get(String uri) {
                    byte[] content = objects.get(uri);
                    if (content == null) {
                        throw new ServiceException("内存证据对象不存在");
                    }
                    return content.clone();
                }
            };
        }

        @Bean
        TieredEvidencePayloadStorage evidencePayloadStorage(EvidenceObjectStorage objectStorage,
                                                              RiskEvidenceProperties properties) {
            return new TieredEvidencePayloadStorage(objectStorage, properties);
        }

        @Bean
        Converter converter() {
            return new Converter();
        }

        @Bean
        SpringUtils springUtils() {
            return new SpringUtils();
        }

        @Bean
        DecisionResponseMapper decisionResponseMapper(JsonMapper jsonMapper) {
            return new DecisionResponseMapper(jsonMapper);
        }

        @Bean
        DecisionApplicationService decisionApplicationService(RiskDecisionServiceImpl decisionService,
                                                               EvidencePersistComponent evidencePersist,
                                                               JsonMapper jsonMapper,
                                                               DecisionResponseMapper responseMapper) {
            return new DecisionApplicationService(decisionService,
                context -> executeDecisionChain(context, evidencePersist, jsonMapper),
                new DecisionRequestValidator(), new DecisionRequestFingerprint(jsonMapper), responseMapper);
        }

        @Bean
        DecisionEvidenceRepository decisionEvidenceRepository(RiskDecisionMapper decisionMapper,
                                                               RiskDecisionPayloadMapper payloadMapper,
                                                               RiskDecisionNodeMapper nodeMapper,
                                                               RiskDecisionFeatureMapper featureMapper,
                                                               RiskDecisionRuleHitMapper ruleHitMapper,
                                                               RiskDecisionModelMapper modelMapper,
                                                               RiskReviewActionMapper reviewActionMapper) {
            return new MyBatisDecisionEvidenceRepository(decisionMapper, payloadMapper, nodeMapper,
                featureMapper, ruleHitMapper, modelMapper, reviewActionMapper);
        }

        @Bean
        DecisionEvidenceQueryService decisionEvidenceQueryService(DecisionEvidenceRepository evidenceRepository) {
            DecisionArchiveRepository archiveRepository = new DecisionArchiveRepository() {
                @Override
                public void save(RiskDecisionArchive archive) {
                    throw new UnsupportedOperationException();
                }

                @Override
                public com.folypay.risk.core.evidence.DecisionEvidence findEvidence(Long decisionId) {
                    return null;
                }

                @Override
                public RiskDecisionArchive findRecord(Long decisionId) {
                    return null;
                }
            };
            return new DecisionEvidenceQueryService(evidenceRepository, archiveRepository, new DecisionEvidenceAssembler());
        }

        @Bean
        IRiskReviewTaskService riskReviewTaskService(RiskReviewTaskMapper reviewTaskMapper,
                                                      RiskReviewActionMapper reviewActionMapper,
                                                      RiskDecisionRuleHitMapper ruleHitMapper,
                                                      DecisionEvidenceQueryService evidenceQueryService) {
            return new RiskReviewTaskServiceImpl(reviewTaskMapper, reviewActionMapper, ruleHitMapper, evidenceQueryService);
        }

        @Bean
        RiskReviewTransactionService riskReviewTransactionService(
            IRiskDecisionService decisionService, IRiskReviewTaskService reviewTaskService,
            RiskReviewTaskMapper reviewTaskMapper, RiskReviewActionMapper reviewActionMapper,
            RiskOutboxEventMapper outboxMapper, RiskDecisionOutboxFactory outboxFactory, JsonMapper jsonMapper,
            RiskOutboxDispatchService outboxDispatchService) {
            return new RiskReviewTransactionService(decisionService, reviewTaskService, reviewTaskMapper,
                reviewActionMapper, outboxMapper, outboxFactory, jsonMapper, outboxDispatchService);
        }

        @Bean
        RecordingRiskOutboxPublisher riskOutboxPublisher() {
            return new RecordingRiskOutboxPublisher();
        }

        @Bean
        RiskOutboxDispatchService riskOutboxDispatchService(RiskOutboxEventMapper outboxMapper,
                                                              RecordingRiskOutboxPublisher publisher) {
            return new RiskOutboxDispatchService(outboxMapper, publisher);
        }

        @Bean
        RiskDecisionOutboxFactory riskDecisionOutboxFactory(JsonMapper jsonMapper,
                                                             DecisionResponseMapper responseMapper) {
            return new RiskDecisionOutboxFactory(jsonMapper, responseMapper);
        }

        @Bean
        RiskDecisionServiceImpl riskDecisionService(RiskDecisionMapper decisionMapper) {
            return new RiskDecisionServiceImpl(decisionMapper);
        }

        @Bean
        RiskDecisionEvidencePersistence riskDecisionEvidencePersistence(
            RiskDecisionNodeMapper nodeMapper, RiskDecisionPayloadMapper payloadMapper,
            RiskDecisionFeatureMapper featureMapper, RiskDecisionRuleHitMapper ruleHitMapper,
            RiskDecisionModelMapper modelMapper, RiskOutboxEventMapper outboxMapper,
            RiskDecisionOutboxFactory outboxFactory, IRiskReviewTaskService reviewTaskService,
            JsonMapper jsonMapper, TieredEvidencePayloadStorage payloadStorage) {
            return new RiskDecisionEvidencePersistence(nodeMapper, payloadMapper, featureMapper,
                ruleHitMapper, modelMapper, outboxMapper, outboxFactory, reviewTaskService, jsonMapper, payloadStorage);
        }

        @Bean
        EvidencePersistComponent evidencePersistComponent(DecisionEvidencePersistence evidencePersistence,
                                                           IRiskDecisionService decisionService) {
            return new EvidencePersistComponent(evidencePersistence, decisionService);
        }

        @Bean
        IRiskReviewService riskReviewService(IRiskReviewTaskService reviewTaskService,
                                              RiskReviewTransactionService reviewTransactionService,
                                              DecisionApplicationService decisionApplicationService,
                                              RiskReviewActionMapper reviewActionMapper) {
            return new RiskReviewServiceImpl(reviewTaskService, reviewTransactionService,
                decisionApplicationService, reviewActionMapper);
        }
    }

    static class RecordingRiskOutboxPublisher implements RiskOutboxPublisher {

        private final List<RiskOutboxEvent> events = new CopyOnWriteArrayList<>();

        @Override
        public void publish(RiskOutboxEvent event) {
            events.add(event);
        }
    }
}
