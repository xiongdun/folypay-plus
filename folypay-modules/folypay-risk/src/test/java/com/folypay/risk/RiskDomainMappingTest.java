package com.folypay.risk;

import cn.hutool.extra.spring.SpringUtil;
import com.folypay.common.core.utils.MapstructUtils;
import com.folypay.risk.domain.RiskDecision;
import com.folypay.risk.domain.RiskDecisionFeature;
import com.folypay.risk.domain.RiskDecisionModel;
import com.folypay.risk.domain.RiskDecisionNode;
import com.folypay.risk.domain.RiskDecisionPayload;
import com.folypay.risk.domain.RiskDecisionRuleHit;
import com.folypay.risk.domain.RiskOutboxEvent;
import com.folypay.risk.domain.bo.RiskDecisionBo;
import com.folypay.risk.domain.bo.RiskDecisionFeatureBo;
import com.folypay.risk.domain.bo.RiskDecisionModelBo;
import com.folypay.risk.domain.bo.RiskDecisionNodeBo;
import com.folypay.risk.domain.bo.RiskDecisionPayloadBo;
import com.folypay.risk.domain.bo.RiskDecisionRuleHitBo;
import com.folypay.risk.domain.bo.RiskOutboxEventBo;
import com.folypay.risk.domain.vo.RiskDecisionFeatureVo;
import com.folypay.risk.domain.vo.RiskDecisionModelVo;
import com.folypay.risk.domain.vo.RiskDecisionNodeVo;
import com.folypay.risk.domain.vo.RiskDecisionPayloadVo;
import com.folypay.risk.domain.vo.RiskDecisionRuleHitVo;
import com.folypay.risk.domain.vo.RiskDecisionVo;
import com.folypay.risk.domain.vo.RiskOutboxEventVo;
import com.folypay.risk.enums.FinalFlag;
import com.folypay.risk.enums.MissingReason;
import com.folypay.risk.enums.OutboxStatus;
import com.folypay.risk.enums.ProcessStatus;
import com.folypay.risk.enums.RiskResult;
import com.folypay.risk.enums.Scene;
import io.github.linpeilie.Converter;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.context.support.StaticApplicationContext;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * 使用真实 MapStruct Plus 生成转换器的离线映射测试，不启动应用或连接数据库。
 */
@DisplayName("risk 领域对象 MapStruct 离线映射")
class RiskDomainMappingTest {

    @BeforeAll
    static void initializeConverter() {
        StaticApplicationContext context = new StaticApplicationContext();
        context.getBeanFactory().registerSingleton("converter", new Converter());
        context.refresh();
        new SpringUtil().setApplicationContext(context);
    }

    @Test
    @DisplayName("决策 BO 转 Entity 保留最终结论、建议与固定版本")
    void shouldConvertDecisionBoToEntity() {
        LocalDateTime endTime = LocalDateTime.of(2026, 12, 15, 10, 30);
        RiskDecisionBo bo = new RiskDecisionBo();
        bo.setDecisionId(1001L);
        bo.setSceneCode(Scene.CREDIT.getCode());
        bo.setRequestId("REQ-1001");
        bo.setProcessStatus(ProcessStatus.SUCCESS.getCode());
        bo.setRiskResult(RiskResult.PASS.getCode());
        bo.setFinalFlag(FinalFlag.Y.getCode());
        bo.setEndTime(endTime);
        bo.setRiskScore(new BigDecimal("715.25"));
        bo.setFraudScore(new BigDecimal("32.50"));
        bo.setRiskLevel("LOW");
        bo.setReasonCodes("[\"R001\",\"R002\"]");
        bo.setSuggestAmount(new BigDecimal("25000.00"));
        bo.setSuggestInterestRate(new BigDecimal("0.1800"));
        bo.setSuggestCatRate(new BigDecimal("0.2500"));
        bo.setStrategyVersion("STG-20261215-01");
        bo.setReleaseId(88L);
        bo.setVariableSetVersion("VS-07");
        bo.setOfflineDataVersion("OFF-20261215");
        bo.setEngineVersion("ENGINE-1");
        bo.setRuleArtifactHash("rule-artifact-sha256");
        bo.setRequestHash("request-sha256");
        bo.setDegradeCode("D001");
        bo.setDegradeDetail("{\"source\":\"buro\"}");
        bo.setSnapshotUri("oss://risk/snapshot/1001");
        bo.setSnapshotHash("snapshot-sha256");
        bo.setExecutionMode("REAL");
        bo.setAttemptNo(1);
        bo.setCostTime(128L);

        RiskDecision entity = MapstructUtils.convert(bo, RiskDecision.class);

        assertAll(
            () -> assertEquals(1001L, entity.getDecisionId()),
            () -> assertEquals("CREDIT", entity.getSceneCode()),
            () -> assertEquals("REQ-1001", entity.getRequestId()),
            () -> assertEquals("SUCCESS", entity.getProcessStatus()),
            () -> assertEquals("PASS", entity.getRiskResult()),
            () -> assertEquals("Y", entity.getFinalFlag()),
            () -> assertEquals(endTime, entity.getEndTime()),
            () -> assertEquals(new BigDecimal("715.25"), entity.getRiskScore()),
            () -> assertEquals(new BigDecimal("32.50"), entity.getFraudScore()),
            () -> assertEquals(new BigDecimal("25000.00"), entity.getSuggestAmount()),
            () -> assertEquals(new BigDecimal("0.1800"), entity.getSuggestInterestRate()),
            () -> assertEquals(new BigDecimal("0.2500"), entity.getSuggestCatRate()),
            () -> assertEquals("STG-20261215-01", entity.getStrategyVersion()),
            () -> assertEquals(88L, entity.getReleaseId()),
            () -> assertEquals("VS-07", entity.getVariableSetVersion()),
            () -> assertEquals("OFF-20261215", entity.getOfflineDataVersion()),
            () -> assertEquals("ENGINE-1", entity.getEngineVersion()),
            () -> assertEquals("rule-artifact-sha256", entity.getRuleArtifactHash()),
            () -> assertEquals("request-sha256", entity.getRequestHash()),
            () -> assertEquals("D001", entity.getDegradeCode()),
            () -> assertEquals("oss://risk/snapshot/1001", entity.getSnapshotUri()),
            () -> assertEquals("snapshot-sha256", entity.getSnapshotHash()),
            () -> assertEquals(1, entity.getAttemptNo()),
            () -> assertEquals(128L, entity.getCostTime())
        );
    }

    @Test
    @DisplayName("决策 Entity 转 VO 保留最终字段及 BaseEntity 公共审计字段")
    void shouldConvertDecisionEntityToVoWithAuditFields() {
        LocalDateTime createTime = LocalDateTime.of(2026, 12, 15, 9, 0);
        LocalDateTime updateTime = createTime.plusMinutes(20);
        RiskDecision entity = new RiskDecision();
        entity.setDecisionId(1002L);
        entity.setProcessStatus(ProcessStatus.FAIL.getCode());
        entity.setRiskResult(RiskResult.REJECT.getCode());
        entity.setFinalFlag(FinalFlag.N.getCode());
        entity.setReasonCodes("[\"TECH-001\"]");
        entity.setCreateDept(10L);
        entity.setCreateBy(20L);
        entity.setCreateTime(createTime);
        entity.setUpdateBy(30L);
        entity.setUpdateTime(updateTime);

        RiskDecisionVo vo = MapstructUtils.convert(entity, RiskDecisionVo.class);

        assertAll(
            () -> assertEquals(1002L, vo.getDecisionId()),
            () -> assertEquals("FAIL", vo.getProcessStatus()),
            () -> assertEquals("REJECT", vo.getRiskResult()),
            () -> assertEquals("N", vo.getFinalFlag()),
            () -> assertEquals("[\"TECH-001\"]", vo.getReasonCodes()),
            () -> assertEquals(10L, vo.getCreateDept()),
            () -> assertEquals(20L, vo.getCreateBy()),
            () -> assertEquals(createTime, vo.getCreateTime()),
            () -> assertEquals(30L, vo.getUpdateBy()),
            () -> assertEquals(updateTime, vo.getUpdateTime())
        );
    }

    @Test
    @DisplayName("报文和节点证据双向分层映射")
    void shouldConvertPayloadAndNodeMappings() {
        RiskDecisionPayloadBo payloadBo = new RiskDecisionPayloadBo();
        payloadBo.setPayloadId(201L);
        payloadBo.setDecisionId(1001L);
        payloadBo.setPayloadType("REQUEST");
        payloadBo.setAttemptNo(1);
        payloadBo.setPayloadHash("payload-hash");
        payloadBo.setEncryptionFlag("Y");
        RiskDecisionPayload payload = MapstructUtils.convert(payloadBo, RiskDecisionPayload.class);
        RiskDecisionPayloadVo payloadVo = MapstructUtils.convert(payload, RiskDecisionPayloadVo.class);

        RiskDecisionNodeBo nodeBo = new RiskDecisionNodeBo();
        nodeBo.setNodeRecordId(301L);
        nodeBo.setDecisionId(1001L);
        nodeBo.setAttemptNo(2);
        nodeBo.setNodeId("RULE_SET");
        nodeBo.setDegradeSource("buro");
        nodeBo.setCostTime(35L);
        RiskDecisionNode node = MapstructUtils.convert(nodeBo, RiskDecisionNode.class);
        RiskDecisionNodeVo nodeVo = MapstructUtils.convert(node, RiskDecisionNodeVo.class);

        assertAll(
            () -> assertEquals(201L, payload.getPayloadId()),
            () -> assertEquals("payload-hash", payload.getPayloadHash()),
            () -> assertEquals(1001L, payloadVo.getDecisionId()),
            () -> assertEquals("REQUEST", payloadVo.getPayloadType()),
            () -> assertEquals("Y", payloadVo.getEncryptionFlag()),
            () -> assertEquals(301L, node.getNodeRecordId()),
            () -> assertEquals(2, node.getAttemptNo()),
            () -> assertEquals("RULE_SET", nodeVo.getNodeId()),
            () -> assertEquals("buro", nodeVo.getDegradeSource()),
            () -> assertEquals(35L, nodeVo.getCostTime())
        );
    }

    @Test
    @DisplayName("规则、变量和模型证据双向分层映射")
    void shouldConvertRuleFeatureAndModelMappings() {
        RiskDecisionRuleHitBo ruleBo = new RiskDecisionRuleHitBo();
        ruleBo.setRuleHitId(401L);
        ruleBo.setDecisionId(1001L);
        ruleBo.setNodeRecordId(301L);
        ruleBo.setRuleCode("BLACKLIST");
        ruleBo.setHitResult("REJECT");
        ruleBo.setReasonCode("R-BLACK");
        ruleBo.setHardStopFlag("Y");
        RiskDecisionRuleHit rule = MapstructUtils.convert(ruleBo, RiskDecisionRuleHit.class);
        RiskDecisionRuleHitVo ruleVo = MapstructUtils.convert(rule, RiskDecisionRuleHitVo.class);

        LocalDateTime eventTime = LocalDateTime.of(2026, 12, 14, 8, 0);
        LocalDateTime availableTime = eventTime.plusMinutes(5);
        RiskDecisionFeatureBo featureBo = new RiskDecisionFeatureBo();
        featureBo.setFeatureId(501L);
        featureBo.setDecisionId(1001L);
        featureBo.setVariableCode("APPLICATION_COUNT_30D");
        featureBo.setDataType("NUMBER");
        featureBo.setValueNumber(BigDecimal.ZERO);
        featureBo.setEventTime(eventTime);
        featureBo.setAvailableTime(availableTime);
        featureBo.setQualityStatus("ZERO");
        featureBo.setMissingReason(MissingReason.NONE.getCode());
        RiskDecisionFeature feature = MapstructUtils.convert(featureBo, RiskDecisionFeature.class);
        RiskDecisionFeatureVo featureVo = MapstructUtils.convert(feature, RiskDecisionFeatureVo.class);

        RiskDecisionModelBo modelBo = new RiskDecisionModelBo();
        modelBo.setDecisionModelId(601L);
        modelBo.setDecisionId(1001L);
        modelBo.setAttemptNo(1);
        modelBo.setCallSeq(1);
        modelBo.setModelCode("APPLICATION_SCORE");
        modelBo.setModelVersion("M-03");
        modelBo.setArtifactHash("artifact-hash");
        modelBo.setModelStatus("SUCCESS");
        modelBo.setScore(new BigDecimal("680.00"));
        RiskDecisionModel model = MapstructUtils.convert(modelBo, RiskDecisionModel.class);
        RiskDecisionModelVo modelVo = MapstructUtils.convert(model, RiskDecisionModelVo.class);

        assertAll(
            () -> assertEquals(401L, rule.getRuleHitId()),
            () -> assertEquals("R-BLACK", rule.getReasonCode()),
            () -> assertEquals("BLACKLIST", ruleVo.getRuleCode()),
            () -> assertEquals("REJECT", ruleVo.getHitResult()),
            () -> assertEquals("Y", ruleVo.getHardStopFlag()),
            () -> assertEquals(501L, feature.getFeatureId()),
            () -> assertEquals(eventTime, feature.getEventTime()),
            () -> assertEquals(availableTime, featureVo.getAvailableTime()),
            () -> assertEquals(BigDecimal.ZERO, featureVo.getValueNumber()),
            () -> assertEquals("ZERO", featureVo.getQualityStatus()),
            () -> assertEquals("NONE", featureVo.getMissingReason()),
            () -> assertEquals(601L, model.getDecisionModelId()),
            () -> assertEquals("artifact-hash", model.getArtifactHash()),
            () -> assertEquals("M-03", modelVo.getModelVersion()),
            () -> assertEquals("SUCCESS", modelVo.getModelStatus()),
            () -> assertEquals(new BigDecimal("680.00"), modelVo.getScore())
        );
    }

    @Test
    @DisplayName("Outbox BO 和 Entity 映射保留事件与发布状态")
    void shouldConvertOutboxMappings() {
        LocalDateTime availableTime = LocalDateTime.of(2026, 12, 15, 10, 30);
        RiskOutboxEventBo bo = new RiskOutboxEventBo();
        bo.setOutboxId(701L);
        bo.setEventId("EVENT-701");
        bo.setEventType("DECISION_FINAL");
        bo.setAggregateType("DECISION");
        bo.setAggregateId("1001");
        bo.setPayloadData("{\"decisionId\":1001}");
        bo.setPayloadHash("event-hash");
        bo.setPublishStatus(OutboxStatus.PENDING.getCode());
        bo.setAvailableTime(availableTime);
        bo.setRetryCount(0);

        RiskOutboxEvent entity = MapstructUtils.convert(bo, RiskOutboxEvent.class);
        RiskOutboxEventVo vo = MapstructUtils.convert(entity, RiskOutboxEventVo.class);

        assertAll(
            () -> assertEquals(701L, entity.getOutboxId()),
            () -> assertEquals("EVENT-701", entity.getEventId()),
            () -> assertEquals("event-hash", entity.getPayloadHash()),
            () -> assertEquals("1001", vo.getAggregateId()),
            () -> assertEquals("DECISION_FINAL", vo.getEventType()),
            () -> assertEquals("PENDING", vo.getPublishStatus()),
            () -> assertEquals(availableTime, vo.getAvailableTime()),
            () -> assertEquals(0, vo.getRetryCount())
        );
    }
}
