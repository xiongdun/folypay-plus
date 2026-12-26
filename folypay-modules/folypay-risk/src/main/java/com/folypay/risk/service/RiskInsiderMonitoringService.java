package com.folypay.risk.service;

import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.folypay.common.core.domain.PageResult;
import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.core.utils.StringUtils;
import com.folypay.common.encrypt.utils.EncryptUtils;
import com.folypay.common.mybatis.core.page.PageQuery;
import com.folypay.common.mybatis.core.query.QueryBuilder;
import com.folypay.risk.api.domain.FraudSignalCodes;
import com.folypay.risk.api.domain.RemoteRiskDecisionBo;
import com.folypay.risk.config.properties.RiskFraudProperties;
import com.folypay.risk.domain.RiskDecision;
import com.folypay.risk.domain.RiskEvent;
import com.folypay.risk.domain.RiskInsiderAlert;
import com.folypay.risk.domain.RiskInsiderFact;
import com.folypay.risk.domain.bo.RiskInsiderAlertBo;
import com.folypay.risk.domain.bo.RiskInsiderFactBo;
import com.folypay.risk.domain.bo.RiskInsiderReviewBo;
import com.folypay.risk.domain.vo.RiskInsiderAlertDetailVo;
import com.folypay.risk.domain.vo.RiskInsiderAlertVo;
import com.folypay.risk.domain.vo.RiskInsiderMetricVo;
import com.folypay.risk.mapper.RiskInsiderAlertMapper;
import com.folypay.risk.mapper.RiskInsiderFactMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 门店、员工与业务员经手指标统计、内部勾结预警、复核及决策信号供给。
 *
 * <p>只对门店/员工/业务员标识做哈希引用，样本清单中的客户信息加密保存并在无敏感权限时脱敏返回；
 * 日志与异常消息不输出姓名、证件号、手机号等明文敏感数据。</p>
 */
@Service
@RequiredArgsConstructor
public class RiskInsiderMonitoringService {

    private static final String SUBJECT_EMPLOYEE = "EMPLOYEE";
    private static final String SUBJECT_STORE = "STORE";
    private static final String ALERT_INSIDER = "INSIDER_COLLUSION";
    private static final String ALERT_OFF_HOURS = "OFF_HOURS_CONCENTRATED_OPERATION";
    private static final String STATUS_OPEN = "OPEN";
    private static final String STATUS_CLOSED = "CLOSED";
    private static final String REVIEW_PENDING = "PENDING";
    private static final String REVIEW_CLAIMED = "CLAIMED";
    private static final String REVIEW_CONFIRMED = "CONFIRMED";
    private static final String REVIEW_DISMISSED = "DISMISSED";
    private static final String YES = "Y";
    private static final String NO = "N";
    private static final int SAMPLE_LIMIT = 50;
    private static final BigDecimal ZERO = BigDecimal.ZERO.setScale(4, RoundingMode.HALF_UP);

    private final RiskInsiderFactMapper factMapper;
    private final RiskInsiderAlertMapper alertMapper;
    private final JsonMapper jsonMapper;
    private final RiskFraudProperties properties;

    /**
     * 在决策执行前把员工/门店经手偏离指标与确认勾结标志写入固定快照，供欺诈剧本引用。
     */
    public void enrichSnapshot(RemoteRiskDecisionBo request) {
        if (request == null || request.getContextSnapshot() == null || request.getContextSnapshot().isEmpty()) {
            return;
        }
        Map<String, Object> snapshot = request.getContextSnapshot();
        LocalDateTime decisionTime = request.getOccurredAt() == null ? LocalDateTime.now() : request.getOccurredAt();
        SubjectContext context = extractContext(snapshot, decisionTime);
        if (!context.hasSubject()) {
            return;
        }
        LocalDateTime windowStart = decisionTime.minusDays(properties.getInsiderWindowDays());
        List<RiskInsiderFact> facts = loadFacts(windowStart, decisionTime);
        Subject primary = context.employeeSubject() != null ? context.employeeSubject() : context.storeSubject();
        if (primary == null) {
            return;
        }
        Metrics metrics = metricsFor(primary, facts, decisionTime);
        Map<String, Object> signals = new LinkedHashMap<>();
        if (context.employeeRefHash() != null) {
            signals.put(FraudSignalCodes.EMPLOYEE_REF_HASH, context.employeeRefHash());
        }
        if (context.storeRefHash() != null) {
            signals.put(FraudSignalCodes.STORE_REF_HASH, context.storeRefHash());
        }
        if (metrics.handledCount() > 0) {
            signals.put(FraudSignalCodes.OFF_HOURS_OPERATION_COUNT_7D, (long) metrics.offHoursCount7d());
            signals.put(FraudSignalCodes.CUSTOMER_CONCENTRATION_RATIO, metrics.concentrationRatio());
        }
        if (metrics.passRateDeviation() != null) {
            signals.put(FraudSignalCodes.EMPLOYEE_PASS_RATE_DEVIATION, metrics.passRateDeviation());
        }
        if (metrics.badDebtRateDeviation() != null) {
            signals.put(FraudSignalCodes.EMPLOYEE_BAD_RATE_DEVIATION, metrics.badDebtRateDeviation());
        }
        signals.put(FraudSignalCodes.INSIDER_CONFIRMED_FLAG, confirmedAlertExists(primary, context));
        snapshot.putAll(signals);
    }

    /**
     * 记录一笔经手申请事实，并在保存后计算对象指标与内部勾结预警。
     */
    @Transactional(rollbackFor = Exception.class)
    public RiskInsiderFact recordFact(RiskInsiderFactBo bo) {
        if (bo == null) {
            throw new ServiceException("经手事实不能为空");
        }
        String employeeKey = firstText(bo.getEmployeeId(), bo.getEmployeeNo(), bo.getEmployeeName(),
            bo.getSalespersonId(), bo.getSalespersonName());
        String storeKey = firstText(bo.getStoreId(), bo.getStoreNo(), bo.getStoreName());
        if (employeeKey == null && storeKey == null) {
            throw new ServiceException("门店与员工标识不能同时为空");
        }
        RiskInsiderFact existing = bo.getDecisionId() == null ? null : findByDecision(bo.getDecisionId());
        RiskInsiderFact fact = existing == null ? new RiskInsiderFact() : existing;
        if (existing == null) {
            fact.setFactId(IdWorker.getId());
            fact.setFactNo("RIF-" + fact.getFactId());
            fact.setDelFlag("0");
            fact.setSource(StringUtils.blankToDefault(bo.getSource(), "DECISION"));
        } else if (StringUtils.isNotBlank(bo.getSource())) {
            fact.setSource(bo.getSource());
        }
        fact.setDecisionId(bo.getDecisionId());
        fact.setApplyId(bo.getApplyId());
        fact.setCustomerId(bo.getCustomerId());
        fact.setSceneCode(bo.getSceneCode());
        fact.setProductId(bo.getProductId());
        fact.setStoreId(text(bo.getStoreId()));
        fact.setStoreNo(text(bo.getStoreNo()));
        fact.setStoreName(text(bo.getStoreName()));
        fact.setEmployeeId(text(bo.getEmployeeId()));
        fact.setEmployeeNo(text(bo.getEmployeeNo()));
        fact.setEmployeeName(text(bo.getEmployeeName()));
        fact.setSalespersonId(text(bo.getSalespersonId()));
        fact.setSalespersonName(text(bo.getSalespersonName()));
        fact.setOperateTime(bo.getOperateTime() == null ? LocalDateTime.now() : bo.getOperateTime());
        String result = normalize(bo.getDecisionResult());
        fact.setDecisionResult(result);
        fact.setFinalFlag(StringUtils.isBlank(bo.getFinalFlag()) ? NO : normalize(bo.getFinalFlag()));
        String passFlag = StringUtils.isBlank(bo.getPassFlag())
            ? ("PASS".equals(result) ? YES : NO) : normalize(bo.getPassFlag());
        fact.setPassFlag(passFlag);
        fact.setApprovedAmount(bo.getApprovedAmount());
        fact.setOutcomeStatus(StringUtils.blankToDefault(normalize(bo.getOutcomeStatus()), "PENDING"));
        fact.setOverdueFlag(normalizeFlag(bo.getOverdueFlag()));
        fact.setBadDebtFlag(normalizeFlag(bo.getBadDebtFlag()));
        fact.setOffHoursFlag(StringUtils.isBlank(bo.getOffHoursFlag())
            ? (isOffHours(fact.getOperateTime()) ? YES : NO) : normalize(bo.getOffHoursFlag()));
        fact.setKeyFieldEditCount(bo.getKeyFieldEditCount() == null ? 0 : Math.max(0, bo.getKeyFieldEditCount()));
        fact.setBatchKey(text(bo.getBatchKey()));
        if (existing == null) {
            try {
                if (factMapper.insert(fact) <= 0) {
                    throw new ServiceException("经手事实保存失败");
                }
            } catch (DuplicateKeyException exception) {
                RiskInsiderFact concurrent = findByDecision(fact.getDecisionId());
                if (concurrent == null) {
                    throw exception;
                }
                fact = concurrent;
                copyMutable(fact, bo);
                if (factMapper.updateById(fact) <= 0) {
                    throw new ServiceException("经手事实更新失败");
                }
            }
        } else if (factMapper.updateById(fact) <= 0) {
            throw new ServiceException("经手事实更新失败");
        }
        evaluateAlerts(fact, LocalDateTime.now());
        return fact;
    }

    /** 按决策结果记录经手事实。 */
    public RiskInsiderFact recordDecision(RiskDecision decision, Map<String, Object> snapshot) {
        if (decision == null || snapshot == null || snapshot.isEmpty()) {
            return null;
        }
        LocalDateTime operateTime = decision.getDecisionTime() == null
            ? (decision.getRequestTime() == null ? LocalDateTime.now() : decision.getRequestTime())
            : decision.getDecisionTime();
        SubjectContext context = extractContext(snapshot, operateTime);
        if (!context.hasSubject()) {
            return null;
        }
        RiskInsiderFactBo bo = new RiskInsiderFactBo();
        bo.setDecisionId(decision.getDecisionId());
        bo.setApplyId(decision.getBizId());
        bo.setCustomerId(decision.getCustomerId());
        bo.setSceneCode(decision.getSceneCode());
        bo.setProductId(decision.getProductId());
        bo.setStoreId(context.storeId());
        bo.setStoreNo(context.storeNo());
        bo.setStoreName(context.storeName());
        bo.setEmployeeId(context.employeeId());
        bo.setEmployeeNo(context.employeeNo());
        bo.setEmployeeName(context.employeeName());
        bo.setSalespersonId(context.salespersonId());
        bo.setSalespersonName(context.salespersonName());
        bo.setOperateTime(context.operateTime() == null ? operateTime : context.operateTime());
        bo.setDecisionResult(decision.getRiskResult());
        bo.setFinalFlag(decision.getFinalFlag());
        bo.setPassFlag("PASS".equalsIgnoreCase(StringUtils.blankToDefault(decision.getRiskResult(), "")) ? YES : NO);
        bo.setApprovedAmount(decision.getSuggestAmount());
        bo.setOutcomeStatus("PENDING");
        bo.setOverdueFlag(NO);
        bo.setBadDebtFlag(NO);
        bo.setKeyFieldEditCount(context.keyFieldEditCount());
        bo.setBatchKey(context.batchKey());
        bo.setSource("RISK_DECISION");
        return recordFact(bo);
    }

    /** 人工复审最终结论变化后刷新经手事实通过标志。 */
    public void updateDecisionResult(Long decisionId, String riskResult, String finalFlag) {
        if (decisionId == null) {
            return;
        }
        RiskInsiderFact fact = findByDecision(decisionId);
        if (fact == null) {
            return;
        }
        String result = normalize(riskResult);
        fact.setDecisionResult(result);
        fact.setFinalFlag(StringUtils.isBlank(finalFlag) ? NO : normalize(finalFlag));
        fact.setPassFlag("PASS".equals(result) ? YES : NO);
        if (factMapper.updateById(fact) <= 0) {
            throw new ServiceException("经手事实更新失败");
        }
        evaluateAlerts(fact, LocalDateTime.now());
    }

    /** 贷后事件回流后更新经手申请表现，逾期与核销/坏账分别标记。 */
    public void recordOutcome(RiskEvent event) {
        if (event == null || event.getCustomerId() == null || StringUtils.isBlank(event.getEventType())) {
            return;
        }
        String eventType = event.getEventType().toUpperCase(Locale.ROOT);
        boolean badDebt = "WRITTEN_OFF".equals(eventType);
        boolean overdue = "OVERDUE".equals(eventType);
        if (!badDebt && !overdue) {
            return;
        }
        List<RiskInsiderFact> facts = factMapper.selectList(QueryBuilder.lambda(RiskInsiderFact.class)
            .eq(RiskInsiderFact::getCustomerId, event.getCustomerId())
            .eq(RiskInsiderFact::getPassFlag, YES)
            .orderByDesc(RiskInsiderFact::getOperateTime)
            .orderByDesc(RiskInsiderFact::getFactId)
            .build());
        if (facts == null || facts.isEmpty()) {
            return;
        }
        for (RiskInsiderFact fact : facts) {
            if (fact == null) {
                continue;
            }
            if (badDebt) {
                fact.setOutcomeStatus("BAD_DEBT");
                fact.setBadDebtFlag(YES);
            } else if (!YES.equals(fact.getBadDebtFlag())) {
                fact.setOutcomeStatus("OVERDUE");
                fact.setOverdueFlag(YES);
            } else {
                continue;
            }
            if (factMapper.updateById(fact) <= 0) {
                throw new ServiceException("经手事实表现更新失败");
            }
            evaluateAlerts(fact, LocalDateTime.now());
            break;
        }
    }

    /** 分页查询内部勾结预警，列表默认脱敏监测对象标识。 */
    public PageResult<RiskInsiderAlertVo> queryAlerts(RiskInsiderAlertBo bo, PageQuery pageQuery) {
        RiskInsiderAlertBo queryBo = bo == null ? new RiskInsiderAlertBo() : bo;
        Page<RiskInsiderAlert> page = alertMapper.selectPage(pageQuery.build(),
            QueryBuilder.lambda(RiskInsiderAlert.class)
                .likeIfText(RiskInsiderAlert::getAlertNo, queryBo.getAlertNo())
                .eqIfText(RiskInsiderAlert::getAlertType, queryBo.getAlertType())
                .eqIfText(RiskInsiderAlert::getSubjectType, queryBo.getSubjectType())
                .eqIfText(RiskInsiderAlert::getSubjectRefHash, queryBo.getSubjectRefHash())
                .eqIfText(RiskInsiderAlert::getAlertLevel, queryBo.getAlertLevel())
                .eqIfText(RiskInsiderAlert::getAlertStatus, queryBo.getAlertStatus())
                .eqIfText(RiskInsiderAlert::getReviewStatus, queryBo.getReviewStatus())
                .eqIfPresent(RiskInsiderAlert::getAssigneeId, queryBo.getAssigneeId())
                .between(queryBo.getBeginTime() != null && queryBo.getEndTime() != null,
                    RiskInsiderAlert::getFirstDetectedTime, queryBo.getBeginTime(), queryBo.getEndTime())
                .ge(queryBo.getBeginTime() != null && queryBo.getEndTime() == null,
                    RiskInsiderAlert::getFirstDetectedTime, queryBo.getBeginTime())
                .le(queryBo.getBeginTime() == null && queryBo.getEndTime() != null,
                    RiskInsiderAlert::getFirstDetectedTime, queryBo.getEndTime())
                .orderByDesc(RiskInsiderAlert::getLastDetectedTime)
                .orderByDesc(RiskInsiderAlert::getAlertId)
                .build());
        List<RiskInsiderAlertVo> records = page.getRecords().stream()
            .map(alert -> toVo(alert, false))
            .toList();
        return PageResult.build(records, page.getTotal());
    }

    /** 查询预警详情；无敏感权限时样本清单与监测对象标识脱敏。 */
    public RiskInsiderAlertDetailVo queryAlertDetail(Long alertId, boolean sensitiveAllowed) {
        RiskInsiderAlert alert = requiredAlert(alertId);
        Map<String, Object> metrics = parseMap(alert.getComparisonMetrics());
        Map<String, Object> evidence = parseMap(alert.getEvidenceData());
        List<Map<String, Object>> samples = samples(evidence);
        if (!sensitiveAllowed) {
            samples = samples.stream().map(this::maskSample).toList();
        }
        RiskInsiderAlertDetailVo detail = new RiskInsiderAlertDetailVo();
        detail.setAlert(toVo(alert, sensitiveAllowed));
        detail.setComparisonMetrics(metrics);
        detail.setSamples(samples);
        detail.setSensitiveMasked(!sensitiveAllowed);
        return detail;
    }

    /** 按对象类型查询经手指标。 */
    public List<RiskInsiderMetricVo> queryMetrics(String subjectType, LocalDateTime from, LocalDateTime to,
                                                   boolean sensitiveAllowed) {
        LocalDateTime end = to == null ? LocalDateTime.now() : to;
        LocalDateTime start = from == null ? end.minusDays(properties.getInsiderWindowDays()) : from;
        List<RiskInsiderFact> facts = loadFacts(start, end);
        Map<String, List<RiskInsiderFact>> groups = new LinkedHashMap<>();
        for (RiskInsiderFact fact : facts) {
            if (fact == null) {
                continue;
            }
            for (Subject subject : subjects(fact)) {
                if (StringUtils.isNotBlank(subjectType) && !subject.type().equalsIgnoreCase(subjectType)) {
                    continue;
                }
                groups.computeIfAbsent(subject.groupKey(), ignored -> new ArrayList<>()).add(fact);
            }
        }
        List<RiskInsiderMetricVo> result = new ArrayList<>(groups.size());
        for (Subject subject : subjectIndex(facts)) {
            if (StringUtils.isNotBlank(subjectType) && !subject.type().equalsIgnoreCase(subjectType)) {
                continue;
            }
            List<RiskInsiderFact> subjectFacts = groups.getOrDefault(subject.groupKey(), List.of());
            Metrics metrics = metricsFor(subject, facts, end);
            RiskInsiderMetricVo vo = new RiskInsiderMetricVo();
            vo.setSubjectType(subject.type());
            vo.setSubjectKey(sensitiveAllowed ? subject.key() : maskRef(subject.key()));
            vo.setSubjectRefHash(subject.refHash());
            vo.setHandledCount(metrics.handledCount());
            vo.setPassCount(metrics.passCount());
            vo.setBadDebtCount(metrics.badDebtCount());
            vo.setPassRate(metrics.passRate());
            vo.setBadDebtRate(metrics.badDebtRate());
            vo.setPeerPassRate(metrics.peerPassRate());
            vo.setPeerBadDebtRate(metrics.peerBadDebtRate());
            vo.setPassRateDeviation(metrics.passRateDeviation());
            vo.setBadDebtRateDeviation(metrics.badDebtRateDeviation());
            vo.setOffHoursCount7d(metrics.offHoursCount7d());
            vo.setCustomerConcentrationRatio(metrics.concentrationRatio());
            vo.setKeyFieldEditCount(metrics.keyFieldEditCount7d());
            vo.setSampleCount(subjectFacts.size());
            result.add(vo);
        }
        result.sort(Comparator.comparing(RiskInsiderMetricVo::getPassRateDeviation,
            Comparator.nullsLast(Comparator.reverseOrder())));
        return result;
    }

    /** 认领预警，避免重复认领或已关闭预警被重新认领。 */
    @Transactional(rollbackFor = Exception.class)
    public RiskInsiderAlertVo claim(Long alertId, Long operatorId, String operatorName) {
        requireOperator(operatorId);
        RiskInsiderAlert alert = requiredAlert(alertId);
        if (isReviewed(alert)) {
            throw new ServiceException("预警已完成复核，不能重复认领");
        }
        if (REVIEW_CLAIMED.equals(alert.getReviewStatus()) && Objects.equals(alert.getAssigneeId(), operatorId)) {
            return toVo(alert, false);
        }
        if (REVIEW_CLAIMED.equals(alert.getReviewStatus()) && alert.getAssigneeId() != null) {
            throw new ServiceException("预警已被其他人员认领");
        }
        LocalDateTime now = LocalDateTime.now();
        boolean updated = alertMapper.update(null, Wrappers.<RiskInsiderAlert>lambdaUpdate()
            .eq(RiskInsiderAlert::getAlertId, alertId)
            .eq(RiskInsiderAlert::getReviewStatus, REVIEW_PENDING)
            .set(RiskInsiderAlert::getReviewStatus, REVIEW_CLAIMED)
            .set(RiskInsiderAlert::getAssigneeId, operatorId)
            .set(RiskInsiderAlert::getAssigneeName, operatorName)
            .set(RiskInsiderAlert::getClaimTime, now)) > 0;
        if (!updated) {
            throw new ServiceException("预警认领冲突，请刷新后重试");
        }
        alert.setReviewStatus(REVIEW_CLAIMED);
        alert.setAssigneeId(operatorId);
        alert.setAssigneeName(operatorName);
        alert.setClaimTime(now);
        return toVo(alert, false);
    }

    /** 提交复核结论；仅认领人或未被他人认领时允许操作，确认勾结用于后续决策硬拦截。 */
    @Transactional(rollbackFor = Exception.class)
    public RiskInsiderAlertDetailVo review(Long alertId, RiskInsiderReviewBo bo, Long operatorId,
                                           String operatorName, boolean sensitiveAllowed) {
        requireOperator(operatorId);
        if (bo == null || StringUtils.isBlank(bo.getResult())) {
            throw new ServiceException("复核结论不能为空");
        }
        String result = normalize(bo.getResult());
        if (!REVIEW_CONFIRMED.equals(result) && !REVIEW_DISMISSED.equals(result)) {
            throw new ServiceException("复核结论仅支持CONFIRMED或DISMISSED");
        }
        RiskInsiderAlert alert = requiredAlert(alertId);
        if (isReviewed(alert)) {
            if (result.equals(alert.getReviewResult())) {
                return queryAlertDetail(alertId, sensitiveAllowed);
            }
            throw new ServiceException("预警已完成复核，不能修改结论");
        }
        if (alert.getAssigneeId() != null && !Objects.equals(alert.getAssigneeId(), operatorId)) {
            throw new ServiceException("仅预警认领人可提交复核结论");
        }
        LocalDateTime now = LocalDateTime.now();
        alert.setAssigneeId(operatorId);
        alert.setAssigneeName(StringUtils.blankToDefault(operatorName, alert.getAssigneeName()));
        alert.setReviewStatus(result);
        alert.setReviewResult(result);
        alert.setReviewOpinion(StringUtils.substring(StringUtils.blankToDefault(bo.getOpinion(), ""), 0, 1000));
        alert.setReviewTime(now);
        alert.setAlertStatus(STATUS_CLOSED);
        alert.setClosedTime(now);
        if (alertMapper.updateById(alert) <= 0) {
            throw new ServiceException("预警复核保存失败");
        }
        return queryAlertDetail(alertId, sensitiveAllowed);
    }

    private void evaluateAlerts(RiskInsiderFact fact, LocalDateTime now) {
        List<Subject> subjects = subjects(fact);
        if (subjects.isEmpty()) {
            return;
        }
        LocalDateTime end = now;
        LocalDateTime windowStart = end.minusDays(properties.getInsiderWindowDays());
        List<RiskInsiderFact> facts = loadFacts(windowStart, end);
        if (facts.isEmpty()) {
            facts = List.of(fact);
        }
        for (Subject subject : subjects) {
            Metrics metrics = metricsFor(subject, facts, end);
            boolean deviationAlert = metrics.handledCount() >= properties.getInsiderMinSamples()
                && metrics.peerSubjectCount() > 0
                && metrics.passRateDeviation() != null
                && metrics.badDebtRateDeviation() != null
                && metrics.passRateDeviation().compareTo(properties.getInsiderPassRateDeviationThreshold()) >= 0
                && metrics.badDebtRateDeviation().compareTo(properties.getInsiderBadRateDeviationThreshold()) >= 0;
            boolean offHoursAlert = metrics.offHoursCount7d() >= properties.getInsiderOffHoursMinCount()
                && (metrics.concentrationRatio().compareTo(properties.getInsiderConcentrationThreshold()) >= 0
                || metrics.keyFieldEditCount7d() >= properties.getInsiderKeyFieldEditThreshold());
            if (deviationAlert) {
                upsertAlert(subject, fact, metrics, ALERT_INSIDER, "HIGH", "PASS_AND_BAD_RATE_DEVIATION", now);
            }
            if (offHoursAlert) {
                String level = metrics.concentrationRatio().compareTo(properties.getInsiderConcentrationThreshold()) >= 0
                    && metrics.keyFieldEditCount7d() >= properties.getInsiderKeyFieldEditThreshold()
                    ? "HIGH" : "MEDIUM";
                upsertAlert(subject, fact, metrics, ALERT_OFF_HOURS, level, "OFF_HOURS_CONCENTRATED", now);
            }
        }
    }

    private void upsertAlert(Subject subject, RiskInsiderFact trigger, Metrics metrics, String alertType,
                             String level, String detectionReason, LocalDateTime now) {
        LocalDateTime windowEnd = now;
        LocalDateTime windowStart = windowEnd.minusDays(properties.getInsiderWindowDays());
        List<RiskInsiderFact> allFacts = loadFacts(windowStart, windowEnd);
        List<RiskInsiderFact> subjectFacts = subjectFacts(allFacts, subject);
        if (subjectFacts.isEmpty()) {
            subjectFacts = List.of(trigger);
        }
        List<Map<String, Object>> samples = subjectFacts.stream()
            .sorted(Comparator.comparing(RiskInsiderFact::getOperateTime,
                Comparator.nullsLast(Comparator.reverseOrder())))
            .limit(SAMPLE_LIMIT)
            .map(this::sample)
            .toList();
        Map<String, Object> metricsMap = metricsMap(subject, metrics, windowStart, windowEnd, detectionReason);
        Map<String, Object> evidence = new LinkedHashMap<>();
        evidence.put("detectionReason", detectionReason);
        evidence.put("windowStart", windowStart.toString());
        evidence.put("windowEnd", windowEnd.toString());
        evidence.put("sampleCount", subjectFacts.size());
        evidence.put("samples", samples);
        String metricsJson = jsonMapper.writeValueAsString(metricsMap);
        String evidenceJson = jsonMapper.writeValueAsString(evidence);
        RiskInsiderAlert existing = alertMapper.selectOne(QueryBuilder.lambda(RiskInsiderAlert.class)
            .eq(RiskInsiderAlert::getSubjectType, subject.type())
            .eq(RiskInsiderAlert::getSubjectKey, subject.key())
            .eq(RiskInsiderAlert::getAlertType, alertType)
            .ne(RiskInsiderAlert::getAlertStatus, STATUS_CLOSED)
            .orderByDesc(RiskInsiderAlert::getAlertId)
            .last("limit 1")
            .build());
        RiskInsiderAlert alert = existing == null ? new RiskInsiderAlert() : existing;
        if (existing == null) {
            alert.setAlertId(IdWorker.getId());
            alert.setAlertNo("RIA-" + alert.getAlertId());
            alert.setAlertStatus(STATUS_OPEN);
            alert.setReviewStatus(REVIEW_PENDING);
            alert.setFirstDetectedTime(now);
            alert.setVersion(0);
            alert.setDelFlag("0");
        }
        alert.setAlertType(alertType);
        alert.setSubjectType(subject.type());
        alert.setSubjectKey(subject.key());
        alert.setSubjectRefHash(subject.refHash());
        alert.setStoreRefHash(subject.storeRefHash());
        alert.setEmployeeRefHash(subject.employeeRefHash());
        alert.setAlertLevel(level);
        alert.setWindowStartTime(windowStart);
        alert.setWindowEndTime(windowEnd);
        alert.setHandledCount(metrics.handledCount());
        alert.setPassCount(metrics.passCount());
        alert.setBadDebtCount(metrics.badDebtCount());
        alert.setPassRate(metrics.passRate());
        alert.setBadDebtRate(metrics.badDebtRate());
        alert.setPeerPassRate(metrics.peerPassRate());
        alert.setPeerBadDebtRate(metrics.peerBadDebtRate());
        alert.setPassRateDeviation(metrics.passRateDeviation());
        alert.setBadDebtRateDeviation(metrics.badDebtRateDeviation());
        alert.setOffHoursCount7d(metrics.offHoursCount7d());
        alert.setCustomerConcentrationRatio(metrics.concentrationRatio());
        alert.setKeyFieldEditCount(metrics.keyFieldEditCount7d());
        alert.setComparisonMetrics(metricsJson);
        alert.setEvidenceData(evidenceJson);
        alert.setLastDetectedTime(now);
        if (existing == null) {
            if (alertMapper.insert(alert) <= 0) {
                throw new ServiceException("内部勾结预警保存失败");
            }
        } else if (alertMapper.updateById(alert) <= 0) {
            throw new ServiceException("内部勾结预警更新失败");
        }
    }

    private Metrics metricsFor(Subject subject, List<RiskInsiderFact> allFacts, LocalDateTime now) {
        LocalDateTime windowStart = now.minusDays(properties.getInsiderWindowDays());
        List<RiskInsiderFact> facts = allFacts == null ? List.of() : allFacts.stream()
            .filter(Objects::nonNull)
            .filter(fact -> fact.getOperateTime() != null)
            .filter(fact -> !fact.getOperateTime().isBefore(windowStart) && !fact.getOperateTime().isAfter(now))
            .toList();
        List<RiskInsiderFact> subjectFacts = subjectFacts(facts, subject);
        int handled = subjectFacts.size();
        int pass = (int) subjectFacts.stream().filter(this::isPassed).count();
        int badDebt = (int) subjectFacts.stream().filter(this::isBadDebt).count();
        BigDecimal passRate = ratio(pass, handled);
        BigDecimal badDebtRate = ratio(badDebt, pass);
        BigDecimal peerPassRate = null;
        BigDecimal peerBadDebtRate = null;
        int peerSubjects = 0;
        Map<String, List<RiskInsiderFact>> peerFacts = facts.stream()
            .filter(fact -> !matches(subject, fact))
            .flatMap(fact -> subjects(fact).stream()
                .filter(peer -> peer.type().equals(subject.type()))
                .map(peer -> Map.entry(peer.groupKey(), fact)))
            .collect(Collectors.groupingBy(Map.Entry::getKey, LinkedHashMap::new,
                Collectors.mapping(Map.Entry::getValue, Collectors.toList())));
        BigDecimal passSum = ZERO;
        BigDecimal badSum = ZERO;
        for (List<RiskInsiderFact> group : peerFacts.values()) {
            if (group.size() < properties.getInsiderMinSamples()) {
                continue;
            }
            int groupPass = (int) group.stream().filter(this::isPassed).count();
            int groupBad = (int) group.stream().filter(this::isBadDebt).count();
            passSum = passSum.add(ratio(groupPass, group.size()));
            badSum = badSum.add(ratio(groupBad, groupPass));
            peerSubjects++;
        }
        if (peerSubjects > 0) {
            peerPassRate = passSum.divide(BigDecimal.valueOf(peerSubjects), 4, RoundingMode.HALF_UP);
            peerBadDebtRate = badSum.divide(BigDecimal.valueOf(peerSubjects), 4, RoundingMode.HALF_UP);
        }
        BigDecimal passDeviation = handled >= properties.getInsiderMinSamples() && peerPassRate != null
            ? passRate.subtract(peerPassRate).setScale(4, RoundingMode.HALF_UP) : null;
        BigDecimal badDeviation = handled >= properties.getInsiderMinSamples() && peerBadDebtRate != null
            ? badDebtRate.subtract(peerBadDebtRate).setScale(4, RoundingMode.HALF_UP) : null;
        LocalDateTime sevenDaysAgo = now.minusDays(7);
        int offHours = (int) subjectFacts.stream()
            .filter(fact -> YES.equals(fact.getOffHoursFlag()))
            .filter(fact -> fact.getOperateTime() != null && !fact.getOperateTime().isBefore(sevenDaysAgo))
            .count();
        int edits = subjectFacts.stream()
            .filter(fact -> fact.getOperateTime() != null && !fact.getOperateTime().isBefore(sevenDaysAgo))
            .mapToInt(fact -> fact.getKeyFieldEditCount() == null ? 0 : fact.getKeyFieldEditCount())
            .sum();
        BigDecimal concentration = concentration(subjectFacts);
        return new Metrics(handled, pass, badDebt, passRate, badDebtRate, peerPassRate, peerBadDebtRate,
            passDeviation, badDeviation, offHours, concentration, edits, peerSubjects);
    }

    private BigDecimal concentration(List<RiskInsiderFact> facts) {
        if (facts.isEmpty()) {
            return ZERO;
        }
        Map<String, Long> counts = facts.stream().collect(Collectors.groupingBy(fact -> {
            if (StringUtils.isNotBlank(fact.getBatchKey())) {
                return "B:" + fact.getBatchKey();
            }
            return "C:" + (fact.getCustomerId() == null ? "UNKNOWN" : fact.getCustomerId());
        }, LinkedHashMap::new, Collectors.counting()));
        long max = counts.values().stream().mapToLong(Long::longValue).max().orElse(0L);
        return ratio((int) max, facts.size());
    }

    private Map<String, Object> metricsMap(Subject subject, Metrics metrics, LocalDateTime start, LocalDateTime end,
                                           String detectionReason) {
        Map<String, Object> value = new LinkedHashMap<>();
        value.put("subjectType", subject.type());
        value.put("subjectRefHash", subject.refHash());
        value.put("storeRefHash", subject.storeRefHash());
        value.put("employeeRefHash", subject.employeeRefHash());
        value.put("windowStart", start.toString());
        value.put("windowEnd", end.toString());
        value.put("detectionReason", detectionReason);
        value.put("handledCount", metrics.handledCount());
        value.put("passCount", metrics.passCount());
        value.put("badDebtCount", metrics.badDebtCount());
        value.put("passRate", metrics.passRate());
        value.put("badDebtRate", metrics.badDebtRate());
        value.put("peerPassRate", metrics.peerPassRate());
        value.put("peerBadDebtRate", metrics.peerBadDebtRate());
        value.put("passRateDeviation", metrics.passRateDeviation());
        value.put("badDebtRateDeviation", metrics.badDebtRateDeviation());
        value.put("peerSubjectCount", metrics.peerSubjectCount());
        value.put("offHoursCount7d", metrics.offHoursCount7d());
        value.put("customerConcentrationRatio", metrics.concentrationRatio());
        value.put("keyFieldEditCount7d", metrics.keyFieldEditCount7d());
        value.put("minSamples", properties.getInsiderMinSamples());
        value.put("passRateDeviationThreshold", properties.getInsiderPassRateDeviationThreshold());
        value.put("badRateDeviationThreshold", properties.getInsiderBadRateDeviationThreshold());
        value.put("offHoursMinCount", properties.getInsiderOffHoursMinCount());
        value.put("concentrationThreshold", properties.getInsiderConcentrationThreshold());
        value.put("keyFieldEditThreshold", properties.getInsiderKeyFieldEditThreshold());
        return value;
    }

    private SubjectContext extractContext(Map<String, Object> snapshot, LocalDateTime defaultTime) {
        Map<String, Object> store = mapValue(snapshot.get("storeContext"));
        Function<String, Object> finder = key -> {
            if (store != null && store.get(key) != null) {
                return store.get(key);
            }
            Object direct = snapshot.get(key);
            if (direct != null) {
                return direct;
            }
            Map<String, Object> nestedInfo = mapValue(store == null
                ? snapshot.get("applyInfo") : store.get("applyInfo"));
            if (nestedInfo != null && nestedInfo.get(key) != null) {
                return nestedInfo.get(key);
            }
            Map<String, Object> rootInfo = mapValue(snapshot.get("applyInfo"));
            return rootInfo == null ? null : rootInfo.get(key);
        };
        String storeId = str(finder.apply("storeId"));
        String storeNo = str(finder.apply("storeNo"));
        String storeName = str(finder.apply("storeName"));
        String employeeId = str(finder.apply("employeeId"));
        String employeeNo = str(finder.apply("employeeNo"));
        String employeeName = str(finder.apply("employeeName"));
        if (employeeId == null && employeeNo == null && employeeName == null) {
            employeeId = str(finder.apply("handlerId"));
            employeeNo = str(finder.apply("handlerNo"));
            employeeName = str(finder.apply("handlerName"));
        }
        String salespersonId = str(finder.apply("salespersonId"));
        String salespersonName = str(finder.apply("salespersonName"));
        if (salespersonId == null && salespersonName == null) {
            salespersonId = str(finder.apply("salesId"));
            salespersonName = str(finder.apply("salesName"));
        }
        LocalDateTime operateTime = dateTime(finder.apply("operateTime"));
        if (operateTime == null) {
            operateTime = dateTime(finder.apply("operationTime"));
        }
        if (operateTime == null) {
            operateTime = defaultTime;
        }
        Integer keyEdits = integer(finder.apply("keyFieldEditCount"));
        if (keyEdits == null) {
            keyEdits = integer(snapshot.get("field_change_count"));
        }
        String batchKey = firstText(str(finder.apply("batchKey")), str(finder.apply("batchNo")),
            str(finder.apply("batchId")));
        return new SubjectContext(storeId, storeNo, storeName, employeeId, employeeNo, employeeName,
            salespersonId, salespersonName, operateTime, keyEdits, batchKey);
    }

    private boolean confirmedAlertExists(Subject subject, SubjectContext context) {
        String key = subject.key();
        List<RiskInsiderAlert> alerts = alertMapper.selectList(QueryBuilder.lambda(RiskInsiderAlert.class)
            .eq(RiskInsiderAlert::getSubjectType, subject.type())
            .eq(RiskInsiderAlert::getSubjectKey, key)
            .eq(RiskInsiderAlert::getReviewResult, REVIEW_CONFIRMED)
            .orderByDesc(RiskInsiderAlert::getAlertId)
            .last("limit 1")
            .build());
        if (alerts != null && !alerts.isEmpty()) {
            return true;
        }
        if (context != null && !SUBJECT_EMPLOYEE.equals(subject.type())) {
            return false;
        }
        return false;
    }

    private List<RiskInsiderFact> loadFacts(LocalDateTime from, LocalDateTime to) {
        List<RiskInsiderFact> facts = factMapper.selectList(QueryBuilder.lambda(RiskInsiderFact.class)
            .ge(RiskInsiderFact::getOperateTime, from)
            .le(RiskInsiderFact::getOperateTime, to)
            .orderByDesc(RiskInsiderFact::getOperateTime)
            .orderByDesc(RiskInsiderFact::getFactId)
            .build());
        return facts == null ? List.of() : facts;
    }

    private List<Subject> subjects(RiskInsiderFact fact) {
        List<Subject> result = new ArrayList<>();
        if (fact == null) {
            return result;
        }
        String employeeKey = firstText(fact.getEmployeeId(), fact.getEmployeeNo(), fact.getEmployeeName(),
            fact.getSalespersonId(), fact.getSalespersonName());
        String storeKey = firstText(fact.getStoreId(), fact.getStoreNo(), fact.getStoreName());
        String storeHash = storeKey == null ? null : refHash(SUBJECT_STORE, storeKey);
        String employeeHash = employeeKey == null ? null : refHash(SUBJECT_EMPLOYEE, employeeKey);
        if (employeeKey != null) {
            result.add(new Subject(SUBJECT_EMPLOYEE, employeeKey, employeeHash, storeHash, employeeHash));
        }
        if (storeKey != null) {
            result.add(new Subject(SUBJECT_STORE, storeKey, storeHash, storeHash, employeeHash));
        }
        return result;
    }

    private List<Subject> subjectIndex(List<RiskInsiderFact> facts) {
        Map<String, Subject> index = new LinkedHashMap<>();
        for (RiskInsiderFact fact : facts) {
            for (Subject subject : subjects(fact)) {
                index.putIfAbsent(subject.groupKey(), subject);
            }
        }
        return new ArrayList<>(index.values());
    }

    private List<RiskInsiderFact> subjectFacts(List<RiskInsiderFact> facts, Subject subject) {
        if (facts == null) {
            return List.of();
        }
        return facts.stream().filter(fact -> matches(subject, fact)).toList();
    }

    private boolean matches(Subject subject, RiskInsiderFact fact) {
        return subjects(fact).stream().anyMatch(item -> item.groupKey().equals(subject.groupKey()));
    }

    private boolean isPassed(RiskInsiderFact fact) {
        return YES.equals(fact.getPassFlag())
            || "PASS".equalsIgnoreCase(StringUtils.blankToDefault(fact.getDecisionResult(), ""));
    }

    private boolean isBadDebt(RiskInsiderFact fact) {
        return YES.equals(fact.getBadDebtFlag()) || "BAD_DEBT".equalsIgnoreCase(fact.getOutcomeStatus());
    }

    private Map<String, Object> sample(RiskInsiderFact fact) {
        Map<String, Object> sample = new LinkedHashMap<>();
        sample.put("factId", fact.getFactId());
        sample.put("decisionId", fact.getDecisionId());
        sample.put("applyId", fact.getApplyId());
        sample.put("customerId", fact.getCustomerId());
        sample.put("decisionResult", fact.getDecisionResult());
        sample.put("passFlag", fact.getPassFlag());
        sample.put("outcomeStatus", fact.getOutcomeStatus());
        sample.put("approvedAmount", fact.getApprovedAmount());
        sample.put("operateTime", fact.getOperateTime() == null ? null : fact.getOperateTime().toString());
        sample.put("offHoursFlag", fact.getOffHoursFlag());
        sample.put("keyFieldEditCount", fact.getKeyFieldEditCount());
        sample.put("batchKey", fact.getBatchKey());
        return sample;
    }

    private Map<String, Object> maskSample(Map<String, Object> sample) {
        Map<String, Object> masked = new LinkedHashMap<>(sample);
        masked.put("decisionId", maskId(sample.get("decisionId")));
        masked.put("applyId", maskId(sample.get("applyId")));
        masked.put("customerId", maskId(sample.get("customerId")));
        masked.put("batchKey", maskId(sample.get("batchKey")));
        masked.put("masked", true);
        return masked;
    }

    private String maskId(Object value) {
        if (value == null) {
            return null;
        }
        return "H-" + EncryptUtils.encryptBySha256("ID|" + value).substring(0, 16);
    }

    private RiskInsiderAlert requiredAlert(Long alertId) {
        RiskInsiderAlert alert = alertId == null ? null : alertMapper.selectById(alertId);
        if (alert == null) {
            throw new ServiceException("内部勾结预警不存在:" + alertId);
        }
        return alert;
    }

    private RiskInsiderFact findByDecision(Long decisionId) {
        return factMapper.selectOne(QueryBuilder.lambda(RiskInsiderFact.class)
            .eq(RiskInsiderFact::getDecisionId, decisionId)
            .last("limit 1")
            .build());
    }

    private void copyMutable(RiskInsiderFact fact, RiskInsiderFactBo bo) {
        fact.setOperateTime(bo.getOperateTime() == null ? LocalDateTime.now() : bo.getOperateTime());
        fact.setDecisionResult(normalize(bo.getDecisionResult()));
        fact.setFinalFlag(StringUtils.isBlank(bo.getFinalFlag()) ? NO : normalize(bo.getFinalFlag()));
        fact.setPassFlag(StringUtils.isBlank(bo.getPassFlag())
            ? ("PASS".equals(normalize(bo.getDecisionResult())) ? YES : NO) : normalize(bo.getPassFlag()));
    }

    private RiskInsiderAlertVo toVo(RiskInsiderAlert alert, boolean sensitiveAllowed) {
        RiskInsiderAlertVo vo = new RiskInsiderAlertVo();
        vo.setAlertId(alert.getAlertId());
        vo.setAlertNo(alert.getAlertNo());
        vo.setAlertType(alert.getAlertType());
        vo.setSubjectType(alert.getSubjectType());
        vo.setSubjectKey(sensitiveAllowed ? alert.getSubjectKey() : maskRef(alert.getSubjectKey()));
        vo.setSubjectRefHash(alert.getSubjectRefHash());
        vo.setStoreRefHash(alert.getStoreRefHash());
        vo.setEmployeeRefHash(alert.getEmployeeRefHash());
        vo.setAlertLevel(alert.getAlertLevel());
        vo.setAlertStatus(alert.getAlertStatus());
        vo.setReviewStatus(alert.getReviewStatus());
        vo.setAssigneeId(alert.getAssigneeId());
        vo.setAssigneeName(alert.getAssigneeName());
        vo.setWindowStartTime(alert.getWindowStartTime());
        vo.setWindowEndTime(alert.getWindowEndTime());
        vo.setHandledCount(alert.getHandledCount());
        vo.setPassCount(alert.getPassCount());
        vo.setBadDebtCount(alert.getBadDebtCount());
        vo.setPassRate(alert.getPassRate());
        vo.setBadDebtRate(alert.getBadDebtRate());
        vo.setPeerPassRate(alert.getPeerPassRate());
        vo.setPeerBadDebtRate(alert.getPeerBadDebtRate());
        vo.setPassRateDeviation(alert.getPassRateDeviation());
        vo.setBadDebtRateDeviation(alert.getBadDebtRateDeviation());
        vo.setOffHoursCount7d(alert.getOffHoursCount7d());
        vo.setCustomerConcentrationRatio(alert.getCustomerConcentrationRatio());
        vo.setKeyFieldEditCount(alert.getKeyFieldEditCount());
        vo.setFirstDetectedTime(alert.getFirstDetectedTime());
        vo.setLastDetectedTime(alert.getLastDetectedTime());
        vo.setClaimTime(alert.getClaimTime());
        vo.setReviewTime(alert.getReviewTime());
        vo.setClosedTime(alert.getClosedTime());
        vo.setReviewResult(alert.getReviewResult());
        vo.setReviewOpinion(alert.getReviewOpinion());
        return vo;
    }

    private Map<String, Object> parseMap(String json) {
        if (StringUtils.isBlank(json)) {
            return new LinkedHashMap<>();
        }
        try {
            Map<String, Object> value = jsonMapper.readValue(json, new TypeReference<LinkedHashMap<String, Object>>() {
            });
            return value == null ? new LinkedHashMap<>() : value;
        } catch (RuntimeException exception) {
            throw new ServiceException("内部勾结预警证据格式非法");
        }
    }

    @SuppressWarnings("unchecked")
    private List<Map<String, Object>> samples(Map<String, Object> evidence) {
        Object value = evidence.get("samples");
        if (!(value instanceof List<?> list)) {
            return new ArrayList<>();
        }
        List<Map<String, Object>> result = new ArrayList<>();
        for (Object item : list) {
            if (item instanceof Map<?, ?> map) {
                result.add((Map<String, Object>) map);
            }
        }
        return result;
    }

    private Map<String, Object> mapValue(Object value) {
        if (!(value instanceof Map<?, ?> map)) {
            return null;
        }
        Map<String, Object> result = new LinkedHashMap<>();
        map.forEach((key, item) -> result.put(String.valueOf(key), item));
        return result;
    }

    private String firstText(String... values) {
        return firstNonBlank(values);
    }

    private static String firstNonBlank(String... values) {
        for (String value : values) {
            if (StringUtils.isNotBlank(value)) {
                return value.trim();
            }
        }
        return null;
    }

    private String text(String value) {
        return StringUtils.isBlank(value) ? null : value.trim();
    }

    private String str(Object value) {
        return value == null || StringUtils.isBlank(value.toString()) ? null : value.toString().trim();
    }

    private Integer integer(Object value) {
        if (value == null || StringUtils.isBlank(value.toString())) {
            return null;
        }
        try {
            return new BigDecimal(value.toString()).intValue();
        } catch (NumberFormatException exception) {
            return null;
        }
    }

    private LocalDateTime dateTime(Object value) {
        if (value instanceof LocalDateTime time) {
            return time;
        }
        if (value == null || StringUtils.isBlank(value.toString())) {
            return null;
        }
        try {
            return LocalDateTime.parse(value.toString());
        } catch (DateTimeParseException exception) {
            return null;
        }
    }

    private String normalize(String value) {
        return value == null ? "" : value.trim().toUpperCase(Locale.ROOT);
    }

    private String normalizeFlag(String value) {
        String normalized = normalize(value);
        if (YES.equals(normalized) || "TRUE".equals(normalized) || "1".equals(normalized)) {
            return YES;
        }
        return NO;
    }

    private boolean isOffHours(LocalDateTime time) {
        if (time == null) {
            return false;
        }
        int hour = time.getHour();
        int start = properties.getInsiderOffHoursStartHour();
        int end = properties.getInsiderOffHoursEndHour();
        if (start == end) {
            return false;
        }
        if (start > end) {
            return hour >= start || hour < end;
        }
        return hour >= start && hour < end;
    }

    private BigDecimal ratio(int numerator, int denominator) {
        if (denominator <= 0) {
            return ZERO;
        }
        return BigDecimal.valueOf(numerator).divide(BigDecimal.valueOf(denominator), 4, RoundingMode.HALF_UP);
    }

    private String refHash(String type, String key) {
        return EncryptUtils.encryptBySha256(type + "|" + key);
    }

    private String maskRef(String value) {
        if (StringUtils.isBlank(value)) {
            return "";
        }
        if (value.length() <= 2) {
            return "***";
        }
        return value.substring(0, 1) + "***" + value.substring(value.length() - 1);
    }

    private boolean isReviewed(RiskInsiderAlert alert) {
        return REVIEW_CONFIRMED.equals(alert.getReviewStatus()) || REVIEW_DISMISSED.equals(alert.getReviewStatus())
            || STATUS_CLOSED.equals(alert.getAlertStatus());
    }

    private void requireOperator(Long operatorId) {
        if (operatorId == null) {
            throw new ServiceException("操作人不能为空");
        }
    }

    private record Subject(String type, String key, String refHash, String storeRefHash, String employeeRefHash) {
        String groupKey() {
            return type + ":" + key;
        }
    }

    private record Metrics(int handledCount, int passCount, int badDebtCount, BigDecimal passRate,
                           BigDecimal badDebtRate, BigDecimal peerPassRate, BigDecimal peerBadDebtRate,
                           BigDecimal passRateDeviation, BigDecimal badDebtRateDeviation, int offHoursCount7d,
                           BigDecimal concentrationRatio, int keyFieldEditCount7d, int peerSubjectCount) {
    }

    private record SubjectContext(String storeId, String storeNo, String storeName, String employeeId,
                                  String employeeNo, String employeeName, String salespersonId,
                                  String salespersonName, LocalDateTime operateTime, Integer keyFieldEditCount,
                                  String batchKey) {
        boolean hasSubject() {
            return employeeSubject() != null || storeSubject() != null;
        }

        Subject employeeSubject() {
            String key = firstNonBlank(employeeId, employeeNo, employeeName, salespersonId, salespersonName);
            return key == null ? null : new Subject(SUBJECT_EMPLOYEE, key,
                EncryptUtils.encryptBySha256(SUBJECT_EMPLOYEE + "|" + key), null,
                EncryptUtils.encryptBySha256(SUBJECT_EMPLOYEE + "|" + key));
        }

        Subject storeSubject() {
            String key = firstNonBlank(storeId, storeNo, storeName);
            return key == null ? null : new Subject(SUBJECT_STORE, key,
                EncryptUtils.encryptBySha256(SUBJECT_STORE + "|" + key),
                EncryptUtils.encryptBySha256(SUBJECT_STORE + "|" + key), null);
        }

        String employeeRefHash() {
            return employeeSubject() == null ? null : employeeSubject().refHash();
        }

        String storeRefHash() {
            return storeSubject() == null ? null : storeSubject().refHash();
        }
    }
}
