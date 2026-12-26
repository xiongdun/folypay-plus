package com.folypay.risk.service;

import com.folypay.common.encrypt.utils.EncryptUtils;
import com.folypay.risk.domain.RiskDecision;
import com.folypay.risk.domain.RiskFeatureFact;
import com.folypay.risk.domain.RiskSample;
import com.folypay.risk.domain.RiskYDef;
import com.folypay.risk.domain.bo.FraudConfirmationBo;
import com.folypay.risk.domain.bo.RiskListEntryBo;
import com.folypay.risk.domain.bo.RiskSampleLabelBo;
import com.folypay.risk.domain.vo.FraudFeedbackResultVo;
import com.folypay.risk.domain.vo.RiskListEntryVo;
import com.folypay.risk.domain.vo.RiskSampleLabelVo;
import com.folypay.risk.mapper.RiskDecisionMapper;
import com.folypay.risk.mapper.RiskFeatureFactMapper;
import com.folypay.risk.mapper.RiskSampleMapper;
import com.folypay.risk.mapper.RiskYDefMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DisplayName("欺诈确认名单、特征与样本回流")
class FraudFeedbackServiceTest {

    private static final LocalDateTime DECISION_TIME = LocalDateTime.of(2026, 12, 20, 10, 0);

    private final RiskDecisionMapper decisionMapper = mock(RiskDecisionMapper.class);
    private final IRiskListEntryService listEntryService = mock(IRiskListEntryService.class);
    private final FeatureFactService featureFactService = mock(FeatureFactService.class);
    private final RelationNetworkService relationNetworkService = mock(RelationNetworkService.class);
    private final RiskFeatureFactMapper featureFactMapper = mock(RiskFeatureFactMapper.class);
    private final RiskSampleMapper sampleMapper = mock(RiskSampleMapper.class);
    private final DecisionSampleFlowService decisionSampleFlowService = mock(DecisionSampleFlowService.class);
    private final IRiskSampleLabelService sampleLabelService = mock(IRiskSampleLabelService.class);
    private final RiskYDefMapper yDefMapper = mock(RiskYDefMapper.class);

    private FraudFeedbackService service;

    @BeforeEach
    void setUp() {
        service = new FraudFeedbackService(decisionMapper, listEntryService, featureFactService,
            relationNetworkService, featureFactMapper, sampleMapper, decisionSampleFlowService,
            sampleLabelService, yDefMapper, JsonMapper.builder().build());
    }

    @Test
    @DisplayName("确认欺诈写入观察名单、欺诈特征与关系风险，拒绝样本只追加FRAUD标签不标记好客户")
    void shouldWriteObservationListFeatureRelationAndFraudLabel() {
        RiskDecision decision = decision();
        when(decisionMapper.selectById(1001L)).thenReturn(decision);
        when(featureFactMapper.selectBySource("DECISION", "1001")).thenReturn(List.of());
        when(listEntryService.queryList(any())).thenReturn(List.of());
        AtomicLong ids = new AtomicLong(8000L);
        List<RiskListEntryBo> insertedEntries = new ArrayList<>();
        when(listEntryService.insertByBo(any())).thenAnswer(invocation -> {
            RiskListEntryBo bo = invocation.getArgument(0);
            bo.setEntryId(ids.incrementAndGet());
            insertedEntries.add(bo);
            return true;
        });
        when(featureFactService.record(any())).thenAnswer(invocation -> invocation.getArgument(0));
        when(relationNetworkService.maintain(anyLong(), any(), anyLong(), eq("FRAUD_FEEDBACK"), eq("1001"),
            any(), anyMap(), eq("Y"), eq("FRAUD")))
            .thenReturn(new RelationMaintenanceResult(1L, 1, 0, 1, 0, List.of(), List.of()));
        RiskSample rejected = rejectedSample();
        when(sampleMapper.selectByDecisionId(1001L)).thenReturn(List.of(rejected));
        when(sampleLabelService.queryBySampleId(501L)).thenReturn(List.of());
        when(yDefMapper.selectLatestPublished()).thenReturn(yDef());
        when(sampleLabelService.append(any())).thenAnswer(invocation -> {
            RiskSampleLabelBo bo = invocation.getArgument(0);
            RiskSampleLabelVo vo = new RiskSampleLabelVo();
            vo.setLabelId(601L);
            vo.setSampleId(bo.getSampleId());
            vo.setLabelType(bo.getLabelType());
            vo.setLabelStatus("MATURE");
            return vo;
        });

        FraudConfirmationBo bo = new FraudConfirmationBo();
        bo.setDecisionId(1001L);
        bo.setConfirmationSource("POSTLOAN");
        bo.setReasonCode("CONFIRMED_FRAUD");
        bo.setReason("postloan fraud investigation");
        bo.setRelatedSubjects(relatedSubjects());

        FraudFeedbackResultVo result = service.confirm(bo, 77L, "reviewer");

        assertAll(
            () -> assertEquals(1001L, result.getDecisionId()),
            () -> assertEquals("POSTLOAN", result.getConfirmationSource()),
            () -> assertEquals(5, result.getListEntries().size()),
            () -> assertEquals(5, result.getFeatureFactCount()),
            () -> assertEquals(4, result.getRelationEdgeCount()),
            () -> assertEquals(501L, result.getSampleId()),
            () -> assertEquals(601L, result.getSampleLabelId()),
            () -> assertEquals("FRAUD", result.getSampleLabelType()),
            () -> assertEquals("Y", result.getRejectFlag()),
            () -> assertEquals("APPROVED_PARCELING_V1", result.getRejectInferenceMethod()),
            () -> assertFalse(result.isDuplicate())
        );
        assertEquals(5, insertedEntries.size());
        RiskListEntryBo deviceEntry = insertedEntries.stream()
            .filter(entry -> "DEVICE".equals(entry.getSubjectType())).findFirst().orElseThrow();
        assertAll(
            () -> assertEquals("GRAY", deviceEntry.getListType()),
            () -> assertEquals("OBSERVATION", deviceEntry.getListCategory()),
            () -> assertEquals("NONE", deviceEntry.getStrategyAction()),
            () -> assertEquals("STRATEGY", deviceEntry.getSourceType()),
            () -> assertEquals("FRAUD_CONFIRMED", deviceEntry.getSourceCode()),
            () -> assertEquals("1001", deviceEntry.getSourceRecordId()),
            () -> assertEquals("CONFIRMED_FRAUD", deviceEntry.getReasonCode()),
            () -> assertEquals("FRAUD_FEEDBACK_V1", deviceEntry.getListVersion()),
            () -> assertEquals("ACTIVE", deviceEntry.getEntryStatus()),
            () -> assertEquals("N", deviceEntry.getReviewRequiredFlag()),
            () -> assertEquals("dev-raw", deviceEntry.getSubjectValue()),
            () -> assertEquals(EncryptUtils.encryptBySha256("dev-raw"), deviceEntry.getSubjectHash()),
            () -> assertTrue(deviceEntry.getExpireTime().isAfter(LocalDateTime.now().plusDays(89)))
        );
        assertTrue(insertedEntries.stream().anyMatch(entry -> "CUSTOMER".equals(entry.getSubjectType())
            && "9001".equals(entry.getSubjectValue())));
        assertTrue(insertedEntries.stream().anyMatch(entry -> "PHONE".equals(entry.getSubjectType())
            && "a".repeat(64).equals(entry.getSubjectHash())));
        verify(relationNetworkService, times(4)).maintain(anyLong(), any(), anyLong(),
            eq("FRAUD_FEEDBACK"), eq("1001"), any(), anyMap(), eq("Y"), eq("FRAUD"));
        ArgumentCaptor<RiskFeatureFact> factCaptor = ArgumentCaptor.forClass(RiskFeatureFact.class);
        verify(featureFactService, times(5)).record(factCaptor.capture());
        RiskFeatureFact deviceFact = factCaptor.getAllValues().stream()
            .filter(fact -> "DEVICE".equals(fact.getSubjectType())).findFirst().orElseThrow();
        assertAll(
            () -> assertEquals("RELATION", deviceFact.getFactType()),
            () -> assertEquals("FRAUD_CONFIRMED", deviceFact.getFactCode()),
            () -> assertEquals("FRAUD_FEEDBACK", deviceFact.getSourceType()),
            () -> assertEquals("1001", deviceFact.getSourceId()),
            () -> assertEquals("FRAUD_CONFIRMED:1001:DEVICE:" + EncryptUtils.encryptBySha256("dev-raw"),
                deviceFact.getIdempotencyKey()),
            () -> assertTrue(deviceFact.getValueJson().contains("confirmedFraud"))
        );
        ArgumentCaptor<RiskSampleLabelBo> labelCaptor = ArgumentCaptor.forClass(RiskSampleLabelBo.class);
        verify(sampleLabelService).append(labelCaptor.capture());
        RiskSampleLabelBo label = labelCaptor.getValue();
        assertAll(
            () -> assertEquals("FRAUD", label.getLabelType()),
            () -> assertEquals("CONFIRMED_FRAUD", label.getLabelValue()),
            () -> assertEquals(BigDecimal.ONE, label.getNumericValue()),
            () -> assertEquals("FRAUD:1001", label.getSourceEventId()),
            () -> assertFalse("GOOD".equals(label.getLabelType()))
        );
        verify(decisionSampleFlowService, never()).generateFromDecision(any());
    }

    @Test
    @DisplayName("挑战名单使用MANUAL动作与180天有效期，缺少关联设备时复用决策特征事实")
    void shouldWriteChallengeListAndReuseDecisionFacts() {
        RiskDecision decision = decision();
        decision.setRiskResult("PASS");
        decision.setFinalFlag("Y");
        when(decisionMapper.selectById(1001L)).thenReturn(decision);
        RiskFeatureFact deviceFact = new RiskFeatureFact();
        deviceFact.setSubjectType("DEVICE");
        deviceFact.setSubjectHash("b".repeat(64));
        when(featureFactMapper.selectBySource("DECISION", "1001")).thenReturn(List.of(deviceFact));
        when(listEntryService.queryList(any())).thenReturn(List.of());
        List<RiskListEntryBo> inserted = new ArrayList<>();
        when(listEntryService.insertByBo(any())).thenAnswer(invocation -> {
            RiskListEntryBo entry = invocation.getArgument(0);
            entry.setEntryId(9000L + inserted.size());
            inserted.add(entry);
            return true;
        });
        when(relationNetworkService.maintain(anyLong(), any(), anyLong(), eq("FRAUD_FEEDBACK"), eq("1001"),
            any(), anyMap(), eq("Y"), eq("FRAUD")))
            .thenReturn(new RelationMaintenanceResult(1L, 1, 0, 1, 0, List.of(), List.of()));
        RiskSample passed = new RiskSample();
        passed.setSampleId(502L);
        passed.setSampleStatus("ACTIVE");
        passed.setRejectFlag("N");
        passed.setRejectInferenceMethod("");
        when(sampleMapper.selectByDecisionId(1001L)).thenReturn(List.of(passed));
        when(sampleLabelService.queryBySampleId(502L)).thenReturn(List.of());
        when(yDefMapper.selectLatestPublished()).thenReturn(yDef());
        when(sampleLabelService.append(any())).thenAnswer(invocation -> {
            RiskSampleLabelVo vo = new RiskSampleLabelVo();
            vo.setLabelId(602L);
            vo.setLabelType("FRAUD");
            return vo;
        });
        FraudConfirmationBo bo = new FraudConfirmationBo();
        bo.setDecisionId(1001L);
        bo.setListCategory("CHALLENGE");

        FraudFeedbackResultVo result = service.confirm(bo, 77L, "reviewer");

        RiskListEntryBo deviceEntry = inserted.stream()
            .filter(entry -> "DEVICE".equals(entry.getSubjectType())).findFirst().orElseThrow();
        assertAll(
            () -> assertEquals(2, inserted.size()),
            () -> assertEquals("CHALLENGE", deviceEntry.getListCategory()),
            () -> assertEquals("MANUAL", deviceEntry.getStrategyAction()),
            () -> assertEquals("b".repeat(64), deviceEntry.getSubjectHash()),
            () -> assertTrue(deviceEntry.getExpireTime().isAfter(LocalDateTime.now().plusDays(179))),
            () -> assertEquals("N", result.getRejectFlag()),
            () -> assertEquals("FRAUD", result.getSampleLabelType()),
            () -> assertNotNull(result.getSampleLabelId())
        );
        verify(featureFactService, times(2)).record(any());
    }

    @Test
    @DisplayName("重复确认保持幂等：不重复写名单或追加标签版本")
    void shouldBeIdempotentOnRepeatedConfirmation() {
        RiskDecision decision = decision();
        when(decisionMapper.selectById(1001L)).thenReturn(decision);
        when(featureFactMapper.selectBySource("DECISION", "1001")).thenReturn(List.of());
        Map<String, RiskListEntryVo> existing = new LinkedHashMap<>();
        when(listEntryService.insertByBo(any())).thenAnswer(invocation -> {
            RiskListEntryBo bo = invocation.getArgument(0);
            RiskListEntryVo vo = toVo(bo);
            existing.put(bo.getSubjectType() + ":" + bo.getSubjectHash(), vo);
            return true;
        });
        when(listEntryService.queryList(any())).thenAnswer(invocation -> {
            RiskListEntryBo query = invocation.getArgument(0);
            RiskListEntryVo match = existing.get(query.getSubjectType() + ":" + query.getSubjectHash());
            return match == null ? List.of() : List.of(match);
        });
        when(featureFactService.record(any())).thenAnswer(invocation -> invocation.getArgument(0));
        when(relationNetworkService.maintain(anyLong(), any(), anyLong(), anyString(), anyString(),
            any(), anyMap(), anyString(), anyString()))
            .thenReturn(new RelationMaintenanceResult(1L, 1, 0, 1, 0, List.of(), List.of()));
        when(sampleMapper.selectByDecisionId(1001L)).thenReturn(List.of(rejectedSample()));
        RiskSampleLabelVo fraudLabel = new RiskSampleLabelVo();
        fraudLabel.setLabelId(601L);
        fraudLabel.setSampleId(501L);
        fraudLabel.setLabelType("FRAUD");
        when(sampleLabelService.queryBySampleId(501L)).thenReturn(List.of(fraudLabel));
        when(yDefMapper.selectLatestPublished()).thenReturn(yDef());
        FraudConfirmationBo bo = new FraudConfirmationBo();
        bo.setDecisionId(1001L);
        bo.setRelatedSubjects(relatedSubjects());

        FraudFeedbackResultVo first = service.confirm(bo, 77L, "reviewer");
        FraudFeedbackResultVo second = service.confirm(bo, 77L, "reviewer");

        assertAll(
            () -> assertFalse(first.isDuplicate()),
            () -> assertTrue(second.isDuplicate()),
            () -> assertEquals(601L, second.getSampleLabelId()),
            () -> assertEquals(5, second.getListEntries().size())
        );
        verify(listEntryService, times(5)).insertByBo(any());
        verify(sampleLabelService, never()).append(any());
        verify(decisionSampleFlowService, never()).generateFromDecision(any());
    }

    private RiskDecision decision() {
        RiskDecision decision = new RiskDecision();
        decision.setDecisionId(1001L);
        decision.setCustomerId(9001L);
        decision.setBizId(7001L);
        decision.setSceneCode("CREDIT_APPLY");
        decision.setRiskResult("REJECT");
        decision.setFinalFlag("Y");
        decision.setDecisionTime(DECISION_TIME);
        decision.setSuggestAmount(BigDecimal.valueOf(5000));
        decision.setOfflineDataVersion("V1");
        return decision;
    }

    private Map<String, List<String>> relatedSubjects() {
        Map<String, List<String>> subjects = new LinkedHashMap<>();
        subjects.put("DEVICE", List.of("dev-raw"));
        subjects.put("PHONE", List.of("a".repeat(64)));
        subjects.put("CONTACT", List.of("contact-raw"));
        subjects.put("BANK_ACCOUNT", List.of("clabe-raw"));
        return subjects;
    }

    private RiskSample rejectedSample() {
        RiskSample sample = new RiskSample();
        sample.setSampleId(501L);
        sample.setDecisionId(1001L);
        sample.setSampleStatus("ACTIVE");
        sample.setRejectFlag("Y");
        sample.setRejectInferenceMethod("APPROVED_PARCELING_V1");
        return sample;
    }

    private RiskYDef yDef() {
        RiskYDef yDef = new RiskYDef();
        yDef.setYDefId(30L);
        yDef.setYCode("DPD30");
        yDef.setVersionNo("V1");
        yDef.setYStatus("PUBLISHED");
        return yDef;
    }

    private RiskListEntryVo toVo(RiskListEntryBo bo) {
        RiskListEntryVo vo = new RiskListEntryVo();
        vo.setEntryId(1L);
        vo.setSubjectType(bo.getSubjectType());
        vo.setSubjectHash(bo.getSubjectHash());
        vo.setListCategory(bo.getListCategory());
        return vo;
    }
}
