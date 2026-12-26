package com.folypay.risk.service;

import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.core.utils.StringUtils;
import com.folypay.risk.domain.RiskDecisionFeature;
import com.folypay.risk.domain.RiskEvent;
import com.folypay.risk.domain.RiskSample;
import com.folypay.risk.domain.RiskSampleLabel;
import com.folypay.risk.domain.RiskYDef;
import com.folypay.risk.mapper.RiskDecisionFeatureMapper;
import com.folypay.risk.mapper.RiskEventMapper;
import com.folypay.risk.mapper.RiskSampleLabelMapper;
import com.folypay.risk.mapper.RiskSampleMapper;
import com.folypay.risk.mapper.RiskYDefMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

/**
 * 样本标签自动计算与成熟：按产品 Y 定义（超短贷 DPD/分期 FPD、Ever DPD、Max DPD）从贷后事件计算，
 * 基于决策特征可用时点自动完成时点校验，维护未成熟、成熟、灰样本与失效状态并版本化追加。
 */
@Slf4j
@RequiredArgsConstructor
@Service
public class RiskSampleLabelCalculationService {

    private static final int DEFAULT_LIMIT = 100;
    private static final int DEFAULT_DPD_THRESHOLD = 30;

    private final RiskSampleMapper sampleMapper;
    private final RiskSampleLabelMapper labelMapper;
    private final RiskYDefMapper yDefMapper;
    private final RiskEventMapper eventMapper;
    private final RiskDecisionFeatureMapper featureMapper;
    private final JsonMapper jsonMapper;

    /**
     * 计算到期标签并成熟，时点校验失败、灰样本与未成熟样本不进入训练可用状态。
     */
    @Transactional(rollbackFor = Exception.class)
    public int calculateAndMature(LocalDateTime now, int limit) {
        if (now == null) {
            throw new ServiceException("标签计算与成熟时间不能为空");
        }
        int maxRows = Math.max(1, Math.min(limit <= 0 ? DEFAULT_LIMIT : limit, 500));
        List<RiskSampleLabel> pending = labelMapper.selectPendingCalculation(maxRows);
        if (pending == null || pending.isEmpty()) {
            return 0;
        }
        int changed = 0;
        for (RiskSampleLabel current : pending) {
            if (current == null || current.getSampleId() == null || current.getYDefId() == null) {
                continue;
            }
            RiskSample sample = sampleMapper.selectById(current.getSampleId());
            if (sample == null || !"ACTIVE".equals(sample.getSampleStatus())
                || "Y".equals(sample.getRejectFlag())) {
                continue;
            }
            RiskSampleLabel latest = labelMapper.selectLatestBySampleAndYDef(current.getSampleId(),
                current.getYDefId());
            if (latest == null || !Objects.equals(latest.getLabelId(), current.getLabelId())) {
                continue;
            }
            RiskYDef yDef = yDefMapper.selectById(current.getYDefId());
            if (yDef == null) {
                continue;
            }
            String pointInTime = evaluatePointInTime(sample);
            if (!Objects.equals(pointInTime, sample.getPointInTimeStatus())) {
                sample.setPointInTimeStatus(pointInTime);
                sample.setUpdateTime(now);
                if (sampleMapper.updateById(sample) <= 0) {
                    throw new ServiceException("样本时点校验状态保存失败: " + sample.getSampleId());
                }
            }
            if (!"PASSED".equals(pointInTime)) {
                continue;
            }
            LabelComputation computation = compute(sample, yDef, now);
            if (applied(latest, computation)) {
                continue;
            }
            RiskSampleLabel next = nextVersion(latest, computation, now);
            if (labelMapper.insert(next) <= 0) {
                throw new ServiceException("样本标签计算版本保存失败: " + sample.getSampleId());
            }
            changed++;
        }
        return changed;
    }

    /**
     * 基于决策特征 availableTime 与该样本观察点自动判定时点校验状态。
     */
    public String evaluatePointInTime(RiskSample sample) {
        if (sample == null || sample.getDecisionId() == null || sample.getObservationTime() == null) {
            return "FAILED";
        }
        List<RiskDecisionFeature> features = featureMapper.selectByDecisionId(sample.getDecisionId());
        if (features == null || features.isEmpty()) {
            return "FAILED";
        }
        for (RiskDecisionFeature feature : features) {
            if (feature == null || feature.getAvailableTime() == null
                || feature.getAvailableTime().isAfter(sample.getObservationTime())) {
                return "FAILED";
            }
        }
        return "PASSED";
    }

    /** 仅成熟且非灰、非拒绝推断、时点校验通过的观测样本允许进入正式训练集。 */
    public boolean isTrainingEligible(RiskSample sample, RiskSampleLabel label) {
        return sample != null && label != null
            && "ACTIVE".equals(sample.getSampleStatus())
            && "N".equals(sample.getRejectFlag())
            && "PASSED".equals(sample.getPointInTimeStatus())
            && "MATURE".equals(label.getLabelStatus())
            && ("GOOD".equals(label.getLabelType()) || "BAD".equals(label.getLabelType()))
            && "N".equals(label.getRejectInferenceFlag());
    }

    public LabelComputation compute(RiskSample sample, RiskYDef yDef, LocalDateTime now) {
        Map<String, Object> definition = parseDefinition(yDef);
        String productType = productType(yDef, definition);
        int badThreshold = intValue(definition, "badDpdThreshold",
            intValue(definition, "dpdThreshold", DEFAULT_DPD_THRESHOLD));
        int everThreshold = intValue(definition, "everDpdThreshold", badThreshold);
        Integer fpdBadThreshold = nullableInt(definition, "fpdBadThreshold");
        Integer expireAfterDays = nullableInt(definition, "expireAfterDays");
        LocalDateTime performanceEnd = sample.getPerformanceEndTime();
        LocalDateTime evaluationEnd = performanceEnd == null ? sample.getObservationTime() : performanceEnd;
        List<RiskEvent> events = sample.getLoanContractId() == null ? List.of()
            : eventMapper.selectByLoanContractUntil(sample.getLoanContractId(), now);
        LabelEventMetrics metrics = eventMetrics(events == null ? List.of() : events);
        String metricsJson = metricsJson(metrics, productType, badThreshold, everThreshold);
        if (evaluationEnd != null && now.isBefore(evaluationEnd)) {
            return new LabelComputation("INDETERMINATE", "IMMATURE", "", null, null, "", metrics.lastEventId(),
                "表现期未结束", metrics);
        }
        if (metrics.grey()) {
            return new LabelComputation("INDETERMINATE", "GREY", metricsJson, decimal(metrics.maxDpd()),
                evaluationEnd, metrics.greyReason(), metrics.lastEventId(), "灰样本: " + metrics.greyReason(),
                metrics);
        }
        if (expireAfterDays != null && evaluationEnd != null
            && now.isAfter(evaluationEnd.plusDays(expireAfterDays)) && !metrics.settled()
            && !metrics.writtenOff()) {
            return new LabelComputation("INDETERMINATE", "INVALID", metricsJson, decimal(metrics.maxDpd()),
                evaluationEnd, "LABEL_EXPIRED", metrics.lastEventId(), "表现期后超过有效期仍无最终状态",
                metrics);
        }
        boolean bad;
        boolean good;
        if ("INSTALLMENT".equals(productType)) {
            bad = metrics.writtenOff() || metrics.maxDpd() >= everThreshold
                || (fpdBadThreshold != null && metrics.fpd() != null && metrics.fpd() >= fpdBadThreshold);
            good = !bad && metrics.settled() && metrics.maxDpd() < everThreshold;
        } else {
            bad = metrics.writtenOff() || metrics.maxDpd() >= badThreshold;
            good = !bad && metrics.settled() && metrics.maxDpd() < badThreshold;
        }
        if (bad) {
            return new LabelComputation("BAD", "MATURE", metricsJson, decimal(metrics.maxDpd()), evaluationEnd, "",
                metrics.lastEventId(), "命中坏样本口径", metrics);
        }
        if (good) {
            return new LabelComputation("GOOD", "MATURE", metricsJson, decimal(metrics.maxDpd()), evaluationEnd, "",
                metrics.lastEventId(), "命中好样本口径", metrics);
        }
        return new LabelComputation("INDETERMINATE", "MATURE", metricsJson, decimal(metrics.maxDpd()),
            evaluationEnd, "", metrics.lastEventId(), "表现期结束但缺少最终还款或逾期状态", metrics);
    }

    private LabelEventMetrics eventMetrics(List<RiskEvent> events) {
        int maxDpd = 0;
        boolean settled = false;
        boolean writtenOff = false;
        boolean grey = false;
        String greyReason = "";
        LocalDateTime disbursedTime = null;
        LocalDateTime firstDueTime = null;
        Integer firstDueDpd = null;
        BigDecimal unpaidRatio = null;
        String lastEventId = "";
        List<RiskEvent> sorted = new ArrayList<>(events);
        sorted.sort(Comparator.comparing((RiskEvent event) -> event.getOccurredTime() == null
            ? LocalDateTime.MIN : event.getOccurredTime()));
        for (RiskEvent event : sorted) {
            if (event == null) {
                continue;
            }
            String type = StringUtils.blankToDefault(event.getEventType(), "").toUpperCase(Locale.ROOT);
            if (StringUtils.isNotBlank(event.getEventId())) {
                lastEventId = event.getEventId();
            }
            Map<String, Object> payload = parsePayload(event.getPayloadData());
            String reason = greyReason(type, event, payload);
            if (StringUtils.isNotBlank(reason) && !grey) {
                grey = true;
                greyReason = reason;
            }
            if ("OVERDUE".equals(type) || "OVERDUE_CORRECTED".equals(type)
                || "WRITTEN_OFF".equals(type) || "COLLECTION_RESULT".equals(type)) {
                Integer days = overdueDays(event, payload);
                if (days != null) {
                    maxDpd = Math.max(maxDpd, days);
                    LocalDateTime due = event.getDueTime() != null ? event.getDueTime() : event.getOccurredTime();
                    if (firstDueDpd == null || (due != null && firstDueTime != null && due.isBefore(firstDueTime))
                        || (firstDueTime == null && due != null)) {
                        firstDueTime = due;
                        firstDueDpd = days;
                    }
                }
            }
            if ("LOAN_DISBURSED".equals(type) && disbursedTime == null) {
                disbursedTime = event.getOccurredTime();
            }
            if ("SETTLED".equals(type) || booleanValue(payload.get("settled"))
                || booleanValue(payload.get("finalRepayment"))) {
                settled = true;
            }
            if ("WRITTEN_OFF".equals(type) || booleanValue(payload.get("writtenOff"))) {
                writtenOff = true;
            }
            BigDecimal ratio = ratio(payload);
            if (ratio != null) {
                unpaidRatio = ratio;
            }
        }
        Integer fpd = firstDueDpd;
        return new LabelEventMetrics(fpd, maxDpd, maxDpd, unpaidRatio, settled, writtenOff, grey, greyReason,
            disbursedTime, lastEventId);
    }

    private String greyReason(String type, RiskEvent event, Map<String, Object> payload) {
        if (booleanValue(payload.get("grayFlag")) || booleanValue(payload.get("greyFlag"))
            || booleanValue(payload.get("extended")) || booleanValue(payload.get("extension"))
            || booleanValue(payload.get("restructured")) || booleanValue(payload.get("partialPayment"))
            || booleanValue(payload.get("partialRepayment")) || booleanValue(payload.get("deferred"))) {
            return StringUtils.blankToDefault(text(payload.get("grayReason")),
                StringUtils.blankToDefault(text(payload.get("greyReason")), "EXTENDED_OR_PARTIAL"));
        }
        String grayReason = text(payload.get("grayReason"));
        if (StringUtils.isNotBlank(grayReason)) {
            return grayReason;
        }
        String status = text(payload.get("sampleStatus"));
        if ("GREY".equalsIgnoreCase(status)) {
            return "GREY_STATUS";
        }
        if (event != null && StringUtils.isNotBlank(event.getCollectionResult())) {
            String result = event.getCollectionResult().toUpperCase(Locale.ROOT);
            if (result.contains("EXTEND") || result.contains("RESTRUCTURE") || result.contains("PARTIAL")) {
                return result;
            }
        }
        return null;
    }

    private Integer overdueDays(RiskEvent event, Map<String, Object> payload) {
        if (event.getOverdueDays() != null) {
            return event.getOverdueDays();
        }
        Object value = payload.get("overdueDays");
        if (value == null || value.toString().isBlank()) {
            return null;
        }
        try {
            return new BigDecimal(value.toString()).intValue();
        } catch (NumberFormatException exception) {
            return null;
        }
    }

    private BigDecimal ratio(Map<String, Object> payload) {
        Object ratio = payload.get("unpaidRatio");
        if (ratio != null) {
            try {
                return new BigDecimal(ratio.toString());
            } catch (NumberFormatException ignored) {
                return null;
            }
        }
        Integer unpaid = intOrNull(payload.get("unpaidSchedules"));
        Integer total = intOrNull(payload.get("totalSchedules"));
        if (unpaid != null && total != null && total > 0) {
            return BigDecimal.valueOf(unpaid).divide(BigDecimal.valueOf(total), 4, RoundingMode.HALF_UP);
        }
        return null;
    }

    private String metricsJson(LabelEventMetrics metrics, String productType, int badThreshold, int everThreshold) {
        Map<String, Object> value = new LinkedHashMap<>();
        value.put("productType", productType);
        value.put("fpd", metrics.fpd());
        value.put("maxDpd", metrics.maxDpd());
        value.put("everDpd", metrics.everDpd());
        value.put("unpaidRatio", metrics.unpaidRatio());
        value.put("settled", metrics.settled());
        value.put("writtenOff", metrics.writtenOff());
        value.put("badDpdThreshold", badThreshold);
        value.put("everDpdThreshold", everThreshold);
        return jsonMapper.writeValueAsString(value);
    }

    private boolean applied(RiskSampleLabel latest, LabelComputation computation) {
        return Objects.equals(StringUtils.blankToDefault(latest.getLabelType(), ""), computation.labelType())
            && Objects.equals(StringUtils.blankToDefault(latest.getLabelStatus(), ""), computation.labelStatus())
            && Objects.equals(StringUtils.blankToDefault(latest.getLabelValue(), ""), computation.labelValue())
            && Objects.equals(StringUtils.blankToDefault(latest.getInvalidateReason(), ""),
            computation.invalidateReason());
    }

    private RiskSampleLabel nextVersion(RiskSampleLabel latest, LabelComputation computation, LocalDateTime now) {
        RiskSampleLabel next = new RiskSampleLabel();
        next.setSampleId(latest.getSampleId());
        next.setYDefId(latest.getYDefId());
        next.setYCode(latest.getYCode());
        next.setYVersion(latest.getYVersion());
        next.setLabelVersion(latest.getLabelVersion() == null ? 1 : latest.getLabelVersion() + 1);
        next.setLabelType(computation.labelType());
        next.setLabelValue(computation.labelValue());
        next.setNumericValue(computation.numericValue());
        next.setLabelStatus(computation.labelStatus());
        next.setObservationTime(latest.getObservationTime());
        next.setPerformanceStartTime(latest.getPerformanceStartTime());
        next.setPerformanceEndTime(latest.getPerformanceEndTime());
        next.setMatureTime(computation.matureTime());
        next.setMaturityCheckTime(now);
        next.setInvalidateReason(StringUtils.blankToDefault(computation.invalidateReason(), ""));
        next.setSourceEventId(StringUtils.blankToDefault(computation.sourceEventId(), ""));
        next.setRejectInferenceFlag("N");
        next.setRemark(StringUtils.blankToDefault(computation.remark(), ""));
        next.setDelFlag("0");
        next.setCreateTime(now);
        next.setUpdateTime(now);
        return next;
    }

    private Map<String, Object> parseDefinition(RiskYDef yDef) {
        if (yDef == null || StringUtils.isBlank(yDef.getDefinitionJson())) {
            return Map.of();
        }
        try {
            Map<String, Object> parsed = jsonMapper.readValue(yDef.getDefinitionJson(), new TypeReference<>() {
            });
            return parsed == null ? Map.of() : parsed;
        } catch (RuntimeException exception) {
            throw new ServiceException("Y定义口径JSON无法解析: " + yDef.getYDefId(), exception);
        }
    }

    private Map<String, Object> parsePayload(String payloadData) {
        if (StringUtils.isBlank(payloadData)) {
            return Map.of();
        }
        try {
            Map<String, Object> parsed = jsonMapper.readValue(payloadData, new TypeReference<>() {
            });
            return parsed == null ? Map.of() : parsed;
        } catch (RuntimeException exception) {
            return Map.of();
        }
    }

    private String productType(RiskYDef yDef, Map<String, Object> definition) {
        String product = text(definition.get("productType"));
        if (StringUtils.isBlank(product)) {
            product = text(definition.get("product"));
        }
        if (StringUtils.isBlank(product)) {
            String code = StringUtils.blankToDefault(yDef.getYCode(), "");
            product = code.toUpperCase(Locale.ROOT).contains("INSTALL") ? "INSTALLMENT" : "SHORT_LOAN";
        }
        return product.trim().toUpperCase(Locale.ROOT);
    }

    private int intValue(Map<String, Object> map, String key, int fallback) {
        Integer value = nullableInt(map, key);
        return value == null ? fallback : value;
    }

    private Integer nullableInt(Map<String, Object> map, String key) {
        if (map == null || map.get(key) == null || map.get(key).toString().isBlank()) {
            return null;
        }
        try {
            return new BigDecimal(map.get(key).toString()).intValue();
        } catch (NumberFormatException exception) {
            return null;
        }
    }

    private Integer intOrNull(Object value) {
        if (value == null || value.toString().isBlank()) {
            return null;
        }
        try {
            return new BigDecimal(value.toString()).intValue();
        } catch (NumberFormatException exception) {
            return null;
        }
    }

    private boolean booleanValue(Object value) {
        if (value instanceof Boolean bool) {
            return bool;
        }
        return value != null && ("Y".equalsIgnoreCase(value.toString()) || "true".equalsIgnoreCase(value.toString()));
    }

    private String text(Object value) {
        return value == null ? null : value.toString();
    }

    private BigDecimal decimal(Integer value) {
        return value == null ? null : BigDecimal.valueOf(value);
    }
}
