package com.folypay.risk.service;

import com.folypay.common.core.exception.ServiceException;
import com.folypay.risk.api.domain.FraudSignalCodes;
import com.folypay.risk.api.domain.RemoteRiskDecisionBo;
import com.folypay.risk.config.properties.RiskFraudProperties;
import com.folypay.risk.domain.RiskEvent;
import com.folypay.risk.domain.RiskInsiderAlert;
import com.folypay.risk.domain.RiskInsiderFact;
import com.folypay.risk.domain.bo.RiskInsiderFactBo;
import com.folypay.risk.domain.bo.RiskInsiderReviewBo;
import com.folypay.risk.domain.vo.RiskInsiderAlertDetailVo;
import com.folypay.risk.domain.vo.RiskInsiderAlertVo;
import com.folypay.risk.mapper.RiskInsiderAlertMapper;
import com.folypay.risk.mapper.RiskInsiderFactMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("门店与员工经手指标、内部勾结预警与复核权限")
class RiskInsiderMonitoringServiceTest {

    @Mock
    private RiskInsiderFactMapper factMapper;
    @Mock
    private RiskInsiderAlertMapper alertMapper;

    private final JsonMapper jsonMapper = JsonMapper.builder().build();
    private final RiskFraudProperties properties = new RiskFraudProperties();
    private RiskInsiderMonitoringService service;

    @BeforeEach
    void setUp() {
        service = new RiskInsiderMonitoringService(factMapper, alertMapper, jsonMapper, properties);
    }

    @Test
    @DisplayName("员工通过率与坏账率同时高于同岗均值时生成预警并保留对比指标与样本清单")
    void shouldAlertWhenPassRateAndBadDebtRateBothDeviate() {
        LocalDateTime now = LocalDateTime.now();
        List<RiskInsiderFact> facts = new ArrayList<>();
        for (int index = 0; index < 5; index++) {
            facts.add(fact("EMP-TARGET", index + 1, index < 3, YES, now.minusDays(index + 1L)));
        }
        for (String peer : List.of("EMP-PEER-1", "EMP-PEER-2")) {
            for (int index = 0; index < 5; index++) {
                facts.add(fact(peer, 100 + index, index < 1, index < 2 ? YES : NO,
                    now.minusDays(index + 1L)));
            }
        }
        when(factMapper.selectOne(any())).thenReturn(null);
        when(factMapper.selectList(any())).thenReturn(facts);
        when(factMapper.insert(any(RiskInsiderFact.class))).thenReturn(1);
        when(alertMapper.selectOne(any())).thenReturn(null);
        when(alertMapper.insert(any(RiskInsiderAlert.class))).thenReturn(1);

        service.recordFact(command("EMP-TARGET", now.minusDays(1)));

        ArgumentCaptor<RiskInsiderAlert> captor = ArgumentCaptor.forClass(RiskInsiderAlert.class);
        verify(alertMapper).insert(captor.capture());
        RiskInsiderAlert alert = captor.getValue();
        Map<String, Object> metrics = jsonMapper.readValue(alert.getComparisonMetrics(),
            new TypeReference<LinkedHashMap<String, Object>>() {
            });
        Map<String, Object> evidence = jsonMapper.readValue(alert.getEvidenceData(),
            new TypeReference<LinkedHashMap<String, Object>>() {
            });
        List<?> samples = (List<?>) evidence.get("samples");
        assertAll(
            () -> assertEquals("INSIDER_COLLUSION", alert.getAlertType()),
            () -> assertEquals("EMPLOYEE", alert.getSubjectType()),
            () -> assertEquals("HIGH", alert.getAlertLevel()),
            () -> assertEquals("OPEN", alert.getAlertStatus()),
            () -> assertEquals("PENDING", alert.getReviewStatus()),
            () -> assertEquals(5, alert.getHandledCount()),
            () -> assertEquals(5, alert.getPassCount()),
            () -> assertEquals(3, alert.getBadDebtCount()),
            () -> assertEquals(0, new BigDecimal("1.0000").compareTo(alert.getPassRate())),
            () -> assertEquals(0, new BigDecimal("0.6000").compareTo(alert.getBadDebtRate())),
            () -> assertEquals(0, new BigDecimal("0.4000").compareTo(alert.getPeerPassRate())),
            () -> assertEquals(0, new BigDecimal("0.5000").compareTo(alert.getPeerBadDebtRate())),
            () -> assertEquals(0, new BigDecimal("0.6000").compareTo(alert.getPassRateDeviation())),
            () -> assertEquals(0, new BigDecimal("0.1000").compareTo(alert.getBadDebtRateDeviation())),
            () -> assertEquals(5, samples.size()),
            () -> assertEquals(0, new BigDecimal("0.4000").compareTo(
                new BigDecimal(String.valueOf(metrics.get("peerPassRate"))))),
            () -> assertNotNull(alert.getSubjectRefHash()),
            () -> assertNotNull(alert.getEmployeeRefHash()),
            () -> assertFalse(alert.getComparisonMetrics().contains("EMP-TARGET")),
            () -> assertFalse(alert.getEvidenceData().contains("EMP-TARGET"))
        );
    }

    @Test
    @DisplayName("非工作时间集中处理同批客户时记录异常操作证据并触发复核")
    void shouldAlertOffHoursConcentratedOperations() {
        LocalDateTime now = LocalDateTime.now();
        List<RiskInsiderFact> facts = new ArrayList<>();
        for (int index = 0; index < 3; index++) {
            RiskInsiderFact fact = fact("EMP-OFF", 200 + index, false, NO, now.minusHours(index + 1L));
            fact.setOffHoursFlag(YES);
            fact.setBatchKey("BATCH-01");
            facts.add(fact);
        }
        when(factMapper.selectOne(any())).thenReturn(null);
        when(factMapper.selectList(any())).thenReturn(facts);
        when(factMapper.insert(any(RiskInsiderFact.class))).thenReturn(1);
        when(alertMapper.selectOne(any())).thenReturn(null);
        when(alertMapper.insert(any(RiskInsiderAlert.class))).thenReturn(1);

        RiskInsiderFactBo bo = command("EMP-OFF", now.minusHours(1));
        bo.setOffHoursFlag(YES);
        bo.setBatchKey("BATCH-01");
        service.recordFact(bo);

        ArgumentCaptor<RiskInsiderAlert> captor = ArgumentCaptor.forClass(RiskInsiderAlert.class);
        verify(alertMapper).insert(captor.capture());
        RiskInsiderAlert alert = captor.getValue();
        Map<String, Object> evidence = jsonMapper.readValue(alert.getEvidenceData(),
            new TypeReference<LinkedHashMap<String, Object>>() {
            });
        assertAll(
            () -> assertEquals("OFF_HOURS_CONCENTRATED_OPERATION", alert.getAlertType()),
            () -> assertEquals("MEDIUM", alert.getAlertLevel()),
            () -> assertEquals(3, alert.getOffHoursCount7d()),
            () -> assertEquals(0, new BigDecimal("1.0000").compareTo(alert.getCustomerConcentrationRatio())),
            () -> assertEquals("OFF_HOURS_CONCENTRATED", evidence.get("detectionReason")),
            () -> assertEquals(3, ((List<?>) evidence.get("samples")).size())
        );
    }

    @Test
    @DisplayName("非工作时间反复修改关键字段即使客户分散也触发复核")
    void shouldAlertOffHoursRepeatedKeyFieldEdits() {
        LocalDateTime now = LocalDateTime.now();
        List<RiskInsiderFact> facts = new ArrayList<>();
        for (int index = 0; index < 3; index++) {
            RiskInsiderFact fact = fact("EMP-EDIT", 300 + index, false, NO, now.minusHours(index + 1L));
            fact.setOffHoursFlag(YES);
            fact.setKeyFieldEditCount(1);
            facts.add(fact);
        }
        when(factMapper.selectOne(any())).thenReturn(null);
        when(factMapper.selectList(any())).thenReturn(facts);
        when(factMapper.insert(any(RiskInsiderFact.class))).thenReturn(1);
        when(alertMapper.selectOne(any())).thenReturn(null);
        when(alertMapper.insert(any(RiskInsiderAlert.class))).thenReturn(1);

        RiskInsiderFactBo bo = command("EMP-EDIT", now.minusHours(1));
        bo.setOffHoursFlag(YES);
        bo.setKeyFieldEditCount(1);
        service.recordFact(bo);

        ArgumentCaptor<RiskInsiderAlert> captor = ArgumentCaptor.forClass(RiskInsiderAlert.class);
        verify(alertMapper).insert(captor.capture());
        RiskInsiderAlert alert = captor.getValue();
        assertAll(
            () -> assertEquals("OFF_HOURS_CONCENTRATED_OPERATION", alert.getAlertType()),
            () -> assertEquals(3, alert.getKeyFieldEditCount()),
            () -> assertTrue(alert.getCustomerConcentrationRatio().compareTo(new BigDecimal("0.5")) < 0)
        );
    }

    @Test
    @DisplayName("决策快照注入经手偏离指标、非工作时间次数、集中度和确认勾结标志")
    void shouldEnrichSnapshotWithInsiderSignalsAndConfirmedFlag() {
        LocalDateTime now = LocalDateTime.now();
        List<RiskInsiderFact> facts = new ArrayList<>();
        for (int index = 0; index < 5; index++) {
            RiskInsiderFact target = fact("EMP-C", 400 + index, index < 3, YES, now.minusDays(index + 1L));
            target.setOffHoursFlag(YES);
            facts.add(target);
        }
        for (String peer : List.of("EMP-P1", "EMP-P2")) {
            for (int index = 0; index < 5; index++) {
                facts.add(fact(peer, 500 + index, index < 1, index < 2 ? YES : NO,
                    now.minusDays(index + 1L)));
            }
        }
        RiskInsiderAlert confirmed = new RiskInsiderAlert();
        confirmed.setAlertId(1L);
        confirmed.setAlertType("INSIDER_COLLUSION");
        confirmed.setSubjectType("EMPLOYEE");
        confirmed.setSubjectKey("EMP-C");
        confirmed.setReviewResult("CONFIRMED");
        when(factMapper.selectList(any())).thenReturn(facts);
        when(alertMapper.selectList(any())).thenReturn(List.of(confirmed));

        RemoteRiskDecisionBo request = new RemoteRiskDecisionBo();
        request.setOccurredAt(now);
        Map<String, Object> storeContext = new LinkedHashMap<>();
        storeContext.put("storeId", "S-1");
        storeContext.put("employeeId", "EMP-C");
        request.getContextSnapshot().put("storeContext", storeContext);

        service.enrichSnapshot(request);

        Map<String, Object> snapshot = request.getContextSnapshot();
        assertAll(
            () -> assertNotNull(snapshot.get(FraudSignalCodes.EMPLOYEE_REF_HASH)),
            () -> assertNotNull(snapshot.get(FraudSignalCodes.STORE_REF_HASH)),
            () -> assertTrue((Boolean) snapshot.get(FraudSignalCodes.INSIDER_CONFIRMED_FLAG)),
            () -> assertEquals(0, new BigDecimal("0.6000").compareTo(
                (BigDecimal) snapshot.get(FraudSignalCodes.EMPLOYEE_PASS_RATE_DEVIATION))),
            () -> assertEquals(0, new BigDecimal("0.1000").compareTo(
                (BigDecimal) snapshot.get(FraudSignalCodes.EMPLOYEE_BAD_RATE_DEVIATION))),
            () -> assertEquals(5L, snapshot.get(FraudSignalCodes.OFF_HOURS_OPERATION_COUNT_7D)),
            () -> assertNotNull(snapshot.get(FraudSignalCodes.CUSTOMER_CONCENTRATION_RATIO))
        );
    }

    @Test
    @DisplayName("贷后核销事件回流更新经手申请为坏账，逾期仅标记逾期不直接记为坏账")
    void shouldUpdateOutcomeForOverdueAndWrittenOffEvents() {
        RiskInsiderFact fact = fact("EMP-OUT", 700, false, YES, LocalDateTime.now().minusDays(2));
        fact.setPassFlag(YES);
        fact.setBadDebtFlag(NO);
        fact.setOutcomeStatus("PENDING");
        when(factMapper.selectList(any())).thenReturn(List.of(fact));
        when(factMapper.updateById(any(RiskInsiderFact.class))).thenReturn(1);

        RiskEvent overdue = new RiskEvent();
        overdue.setEventType("OVERDUE");
        overdue.setCustomerId(700L);
        service.recordOutcome(overdue);
        assertAll(
            () -> assertEquals("OVERDUE", fact.getOutcomeStatus()),
            () -> assertEquals(YES, fact.getOverdueFlag()),
            () -> assertEquals(NO, fact.getBadDebtFlag())
        );

        RiskEvent writtenOff = new RiskEvent();
        writtenOff.setEventType("WRITTEN_OFF");
        writtenOff.setCustomerId(700L);
        service.recordOutcome(writtenOff);
        assertAll(
            () -> assertEquals("BAD_DEBT", fact.getOutcomeStatus()),
            () -> assertEquals(YES, fact.getBadDebtFlag())
        );
    }

    @Test
    @DisplayName("预警认领与复核拒绝越权人员并保留复核轨迹")
    void shouldRejectUnauthorizedClaimAndReview() {
        RiskInsiderAlert alert = alert(900L);
        alert.setReviewStatus("CLAIMED");
        alert.setAlertStatus("OPEN");
        alert.setAssigneeId(100L);
        alert.setAssigneeName("reviewer-a");
        when(alertMapper.selectById(900L)).thenReturn(alert);

        ServiceException claimError = assertThrows(ServiceException.class,
            () -> service.claim(900L, 200L, "reviewer-b"));
        assertTrue(claimError.getMessage().contains("其他人员"));

        RiskInsiderReviewBo bo = new RiskInsiderReviewBo();
        bo.setResult("CONFIRMED");
        bo.setOpinion("越权尝试");
        ServiceException reviewError = assertThrows(ServiceException.class,
            () -> service.review(900L, bo, 200L, "reviewer-b", false));
        assertTrue(reviewError.getMessage().contains("认领人"));

        when(alertMapper.selectById(900L)).thenReturn(alert);
        when(alertMapper.update(isNull(), any())).thenReturn(1);
        when(alertMapper.updateById(any(RiskInsiderAlert.class))).thenReturn(1);
        RiskInsiderAlertVo claimed = service.claim(900L, 100L, "reviewer-a");
        RiskInsiderAlertDetailVo reviewed = service.review(900L, bo, 100L, "reviewer-a", false);
        assertAll(
            () -> assertEquals("CLAIMED", claimed.getReviewStatus()),
            () -> assertEquals("CONFIRMED", reviewed.getAlert().getReviewStatus()),
            () -> assertEquals("CONFIRMED", reviewed.getAlert().getReviewResult()),
            () -> assertEquals("CLOSED", reviewed.getAlert().getAlertStatus())
        );
    }

    @Test
    @DisplayName("无敏感权限查看详情时样本清单与监测对象脱敏，有权限返回原始值")
    void shouldMaskSensitiveDetailWithoutPermission() {
        RiskInsiderAlert alert = alert(800L);
        alert.setSubjectType("EMPLOYEE");
        alert.setSubjectKey("EMP-SECRET");
        alert.setComparisonMetrics("{\"handledCount\":1,\"subjectRefHash\":\"hash-1\"}");
        alert.setEvidenceData("{\"samples\":[{\"decisionId\":777,\"applyId\":888,\"customerId\":999,"
            + "\"decisionResult\":\"PASS\"}]}");
        when(alertMapper.selectById(800L)).thenReturn(alert);

        RiskInsiderAlertDetailVo masked = service.queryAlertDetail(800L, false);
        RiskInsiderAlertDetailVo raw = service.queryAlertDetail(800L, true);
        assertAll(
            () -> assertTrue(masked.isSensitiveMasked()),
            () -> assertTrue(masked.getAlert().getSubjectKey().contains("***")),
            () -> assertEquals(Boolean.TRUE, masked.getSamples().get(0).get("masked")),
            () -> assertTrue(String.valueOf(masked.getSamples().get(0).get("customerId")).startsWith("H-")),
            () -> assertFalse(masked.getSamples().get(0).get("customerId").equals(999)),
            () -> assertFalse(raw.isSensitiveMasked()),
            () -> assertEquals("EMP-SECRET", raw.getAlert().getSubjectKey()),
            () -> assertEquals("999", String.valueOf(raw.getSamples().get(0).get("customerId")))
        );
    }

    private RiskInsiderFact fact(String employeeId, long customerId, boolean badDebt, String passFlag,
                                 LocalDateTime operateTime) {
        RiskInsiderFact fact = new RiskInsiderFact();
        fact.setFactId(customerId * 10);
        fact.setDecisionId(customerId + 10000);
        fact.setApplyId(customerId + 20000);
        fact.setCustomerId(customerId);
        fact.setEmployeeId(employeeId);
        fact.setOperateTime(operateTime);
        fact.setDecisionResult(YES.equals(passFlag) ? "PASS" : "REJECT");
        fact.setPassFlag(passFlag);
        fact.setOutcomeStatus(badDebt ? "BAD_DEBT" : "PENDING");
        fact.setOverdueFlag(NO);
        fact.setBadDebtFlag(badDebt ? YES : NO);
        fact.setOffHoursFlag(NO);
        fact.setKeyFieldEditCount(0);
        fact.setDelFlag("0");
        return fact;
    }

    private RiskInsiderFactBo command(String employeeId, LocalDateTime operateTime) {
        RiskInsiderFactBo bo = new RiskInsiderFactBo();
        bo.setDecisionId(999999L);
        bo.setApplyId(888888L);
        bo.setCustomerId(777777L);
        bo.setEmployeeId(employeeId);
        bo.setOperateTime(operateTime);
        bo.setDecisionResult("PASS");
        bo.setFinalFlag(YES);
        bo.setPassFlag(YES);
        bo.setSource("RISK_DECISION");
        return bo;
    }

    private RiskInsiderAlert alert(Long alertId) {
        RiskInsiderAlert alert = new RiskInsiderAlert();
        alert.setAlertId(alertId);
        alert.setAlertNo("RIA-" + alertId);
        alert.setAlertType("INSIDER_COLLUSION");
        alert.setSubjectType("EMPLOYEE");
        alert.setSubjectKey("EMP-UNKNOWN");
        alert.setAlertLevel("HIGH");
        alert.setAlertStatus("OPEN");
        alert.setReviewStatus("PENDING");
        alert.setComparisonMetrics("{}");
        alert.setEvidenceData("{\"samples\":[]}");
        alert.setDelFlag("0");
        return alert;
    }

    private static final String YES = "Y";
    private static final String NO = "N";
}
