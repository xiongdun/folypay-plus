//package com.folypay.risk.service;
//
//import com.folypay.common.core.exception.ServiceException;
//import com.folypay.risk.api.domain.RemoteRiskDecisionBo;
//import com.folypay.risk.api.domain.RemoteRiskDecisionVo;
//import com.folypay.risk.domain.vo.DecisionReplayReportVo;
//import com.folypay.risk.domain.vo.RiskDecisionDetailVo;
//import com.folypay.risk.support.DecisionTestFixture;
//import com.folypay.risk.support.H2EntitySchema;
//import com.folypay.risk.support.OfflineCreditRiskTestConfig;
//import com.folypay.risk.support.OfflineDecisionAssetFixture;
//import org.junit.jupiter.api.BeforeEach;
//import org.junit.jupiter.api.DisplayName;
//import org.junit.jupiter.api.Test;
//import org.springframework.beans.factory.annotation.Autowired;
//import org.springframework.jdbc.core.JdbcTemplate;
//import org.springframework.test.annotation.DirtiesContext;
//import org.springframework.test.context.TestPropertySource;
//import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;
//
//import javax.sql.DataSource;
//import java.math.BigDecimal;
//import java.time.LocalDateTime;
//import java.util.List;
//
//import static org.junit.jupiter.api.Assertions.assertAll;
//import static org.junit.jupiter.api.Assertions.assertEquals;
//import static org.junit.jupiter.api.Assertions.assertFalse;
//import static org.junit.jupiter.api.Assertions.assertThrows;
//import static org.junit.jupiter.api.Assertions.assertTrue;
//
///** 10.4 真实在线证据、跨版本制品回放、篡改识别和归档后的 H2 集成验收。 */
//@SpringJUnitConfig(OfflineCreditRiskTestConfig.class)
//@DirtiesContext(classMode = DirtiesContext.ClassMode.BEFORE_CLASS)
//@TestPropertySource(properties = {
//    "liteflow.enable=true", "liteflow.rule-source=classpath:liteflow/credit-chain.el.xml",
//    "liteflow.print-banner=false", "liteflow.print-execution-log=false"
//})
//@DisplayName("真实在线证据与历史制品集成回放")
//class DecisionReplayEvidenceAcceptanceTest {
//
//    @Autowired
//    private DataSource dataSource;
//    @Autowired
//    private JdbcTemplate jdbcTemplate;
//    @Autowired
//    private OfflineDecisionAssetFixture assetFixture;
//    @Autowired
//    private DecisionApplicationService decisionApplicationService;
//    @Autowired
//    private DecisionEvidenceQueryService evidenceQueryService;
//    @Autowired
//    private DecisionReplayService replayService;
//    @Autowired
//    private DecisionArchiveService archiveService;
//
//    @BeforeEach
//    void setUp() throws Exception {
//        H2EntitySchema.reset(dataSource);
//        assetFixture.seedReplayAssets();
//    }
//
//    @Test
//    @DisplayName("V1/V2 由在线主链生成真实证据，原制品回放一致，篡改拒绝且归档后可回放")
//    void shouldReplayRealOnlineEvidenceAcrossVersionsAndRejectTamperedArtifactAfterArchive() {
//        RemoteRiskDecisionVo v1 = evaluate("V1");
//        assetFixture.activateV2();
//        RemoteRiskDecisionVo v2 = evaluate("V2");
//
//        assertOnlineEvidence(v1, "STRATEGY-V1", "MODEL-V1", "110.00");
//        assertOnlineEvidence(v2, "STRATEGY-V2", "MODEL-V2", "220.00");
//        assertConsistent(replayService.replay(v1.getDecisionId()), "V1", "110.00");
//        assertConsistent(replayService.replay(v2.getDecisionId()), "V2", "220.00");
//
//        jdbcTemplate.update("UPDATE risk_model_version SET config_json = ? WHERE model_version_id = 21",
//            assetFixture.modelContent("MODEL-V2"));
//        DecisionReplayReportVo tampered = replayService.replay(v1.getDecisionId());
//        assertAll(
//            () -> assertFalse(tampered.consistent()),
//            () -> assertEquals("DIFFERENT", tampered.status()),
//            () -> assertFalse(tampered.models().getFirst().consistent()),
//            () -> assertTrue(tampered.models().getFirst().differences().stream()
//                .anyMatch(item -> item.contains("MODEL_EXECUTION_ERROR") && item.contains("哈希不匹配"))),
//            () -> assertEquals("MODEL-V1", tampered.models().getFirst().modelVersion()),
//            () -> assertThrows(ServiceException.class, () -> replayService.replay(999999999L))
//        );
//
//        jdbcTemplate.update("UPDATE risk_model_version SET config_json = ? WHERE model_version_id = 21",
//            assetFixture.modelContent("MODEL-V1"));
//        jdbcTemplate.update("UPDATE risk_decision SET decision_time = ? WHERE decision_id = ?",
//            LocalDateTime.now().minusDays(45), v1.getDecisionId());
//        assertEquals(1, archiveService.archiveExpired(LocalDateTime.now()));
//
//        DecisionReplayReportVo archived = replayService.replay(v1.getDecisionId());
//        assertConsistent(archived, "V1", "110.00");
//        assertTrue(evidenceQueryService.getArchivedDetail(v1.getDecisionId()).isArchived());
//        assertEquals("ONLINE", jdbcTemplate.queryForObject(
//            "SELECT archive_status FROM risk_decision WHERE decision_id = ?", String.class, v2.getDecisionId()));
//    }
//
//    private RemoteRiskDecisionVo evaluate(String version) {
//        RemoteRiskDecisionBo request = DecisionTestFixture.request("REQ-H2-REAL-REPLAY-" + version);
//        request.getContextSnapshot().put("offlineDataVersion", "H2-OFFLINE-V1");
//        RemoteRiskDecisionVo response = decisionApplicationService.evaluate(request);
//        assertAll(
//            () -> assertEquals("SUCCESS", response.getProcessStatus()),
//            () -> assertEquals("PASS", response.getRiskResult()),
//            () -> assertTrue(response.getFinalFlag())
//        );
//        return response;
//    }
//
//    private void assertOnlineEvidence(RemoteRiskDecisionVo response, String strategyVersion,
//                                      String modelVersion, String score) {
//        RiskDecisionDetailVo detail = evidenceQueryService.getOnlineDetail(response.getDecisionId());
//        assertAll(
//            () -> assertEquals(strategyVersion, detail.getDecision().getStrategyVersion()),
//            () -> assertEquals(List.of("POLICY", "FRAUD_MODEL", "LIMIT", "PRICING"),
//                detail.getNodes().stream().filter(node -> !"TECHNICAL".equals(node.getNodeType()))
//                    .map(node -> node.getNodeId()).toList()),
//            () -> assertTrue(evidenceCount("risk_decision_node", response.getDecisionId()) > 0),
//            () -> assertTrue(evidenceCount("risk_decision_rule_hit", response.getDecisionId()) > 0),
//            () -> assertTrue(evidenceCount("risk_decision_model", response.getDecisionId()) > 0),
//            () -> assertFalse(detail.getRuleHits().isEmpty()),
//            () -> assertTrue(detail.getRuleHits().stream().allMatch(hit -> "Y".equals(hit.getHitFlag()))),
//            () -> assertEquals(1, detail.getModels().size()),
//            () -> assertEquals("SUCCESS", detail.getModels().getFirst().getModelStatus()),
//            () -> assertEquals(modelVersion, detail.getModels().getFirst().getModelVersion()),
//            () -> assertEquals(0, new BigDecimal(score).compareTo(detail.getModels().getFirst().getScore())),
//            () -> assertEquals(0, new BigDecimal(score).compareTo(detail.getDecision().getRiskScore())),
//            () -> assertFalse(detail.getFeatures().isEmpty()),
//            () -> assertFalse(detail.getPayloads().isEmpty())
//        );
//    }
//
//    private long evidenceCount(String table, Long decisionId) {
//        Long count = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM " + table + " WHERE decision_id = ?",
//            Long.class, decisionId);
//        return count == null ? 0 : count;
//    }
//
//    private void assertConsistent(DecisionReplayReportVo report, String version, String modelScore) {
//        assertAll(
//            () -> assertEquals("CONSISTENT", report.status(), () -> replayDebug(report)),
//            () -> assertTrue(report.consistent()),
//            () -> assertEquals("PASS", report.originalMachineResult()),
//            () -> assertEquals("PASS", report.replayedResult()),
//            () -> assertEquals("STRATEGY-" + version, report.strategyVersion()),
//            () -> assertEquals(List.of("POLICY", "FRAUD_MODEL", "LIMIT", "PRICING"), report.replayedNodeIds()),
//            () -> assertEquals("MODEL-" + version, report.models().getFirst().modelVersion()),
//            () -> assertEquals(0, new BigDecimal(modelScore).compareTo(report.models().getFirst().replayedScore())),
//            () -> assertEquals(0, new BigDecimal(modelScore).compareTo(report.replayedRiskScore())),
//            () -> assertTrue(report.differences().isEmpty())
//        );
//    }
//
//    private String replayDebug(DecisionReplayReportVo report) {
//        return "" + report.differences() + report.models() + jdbcTemplate.queryForList(
//            "SELECT decision_id, strategy_id, strategy_version, rule_artifact_hash FROM risk_decision WHERE decision_id = ?",
//            report.decisionId()) + jdbcTemplate.queryForList(
//            "SELECT strategy_version_id, strategy_id, version_no, artifact_hash, del_flag FROM risk_strategy_version");
//    }
//}
