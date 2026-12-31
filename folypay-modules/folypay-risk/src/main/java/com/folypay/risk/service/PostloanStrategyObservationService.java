package com.folypay.risk.service;

import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.core.utils.StringUtils;
import com.folypay.common.mybatis.core.query.QueryBuilder;
import com.folypay.risk.config.properties.RiskPostloanProperties;
import com.folypay.risk.domain.RiskCollectionOutcome;
import com.folypay.risk.domain.RiskPostloanStrategyDiff;
import com.folypay.risk.domain.RiskPostloanStrategyVersion;
import com.folypay.risk.mapper.RiskCollectionOutcomeMapper;
import com.folypay.risk.mapper.RiskPostloanStrategyDiffMapper;
import com.folypay.risk.mapper.RiskPostloanStrategyVersionMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/** 贷后候选版本差异聚合与成熟效果观察。 */
@Service
@RequiredArgsConstructor
public class PostloanStrategyObservationService {

    private static final int MAX_RANGE_DAYS = 366;
    private static final int AGGREGATE_SAMPLE_LIMIT = 5000;
    private final RiskPostloanStrategyVersionMapper versionMapper;
    private final RiskPostloanStrategyDiffMapper diffMapper;
    private final RiskCollectionOutcomeMapper outcomeMapper;
    private final RiskPostloanProperties properties;
    private final JsonMapper jsonMapper = JsonMapper.builder().build();

    /** 查询候选版本的有界差异聚合、样本和成熟状态。 */
    public ObservationVo observe(Long versionId, LocalDateTime from, LocalDateTime to, int limit) {
        RiskPostloanStrategyVersion version = versionId == null ? null : versionMapper.selectById(versionId);
        if (version == null) {
            throw new ServiceException("贷后策略版本不存在: " + versionId);
        }
        LocalDateTime end = to == null ? LocalDateTime.now() : to;
        LocalDateTime start = from == null ? end.minusDays(Math.max(1, properties.getObservationDays())) : from;
        if (start.isAfter(end) || Duration.between(start, end).toDays() > MAX_RANGE_DAYS) {
            throw new ServiceException("贷后策略观察时间范围非法或超过366天");
        }
        int boundedLimit = Math.min(100, Math.max(1, limit));
        var query = QueryBuilder.lambda(RiskPostloanStrategyDiff.class)
            .eq(RiskPostloanStrategyDiff::getCandidateVersionId, versionId)
            .ge(RiskPostloanStrategyDiff::getOccurredTime, start)
            .le(RiskPostloanStrategyDiff::getOccurredTime, end)
            .orderByDesc(RiskPostloanStrategyDiff::getOccurredTime);
        Long total = diffMapper.selectCount(query.build());
        List<RiskPostloanStrategyDiff> rows = diffMapper.selectList(query.last("limit " + AGGREGATE_SAMPLE_LIMIT).build());
        if (rows == null) {
            rows = List.of();
        }
        long changed = 0;
        long different = 0;
        long failed = 0;
        long levelChanged = 0;
        long actionChanged = 0;
        long escalated = 0;
        long deescalated = 0;
        LocalDateTime latest = null;
        for (RiskPostloanStrategyDiff row : rows) {
            Map<String, Object> diff = readMap(row.getDiffJson());
            if (Boolean.TRUE.equals(diff.get("changed"))) {
                changed++;
                different++;
                String champion = text(diff.get("championLevel"));
                String candidate = text(diff.get("candidateLevel"));
                if (!Objects.equals(champion, candidate)) {
                    levelChanged++;
                    int delta = rank(candidate) - rank(champion);
                    escalated += delta > 0 ? 1 : 0;
                    deescalated += delta < 0 ? 1 : 0;
                }
                if (!Objects.equals(diff.get("championActions"), diff.get("candidateActions"))) {
                    actionChanged++;
                }
            }
            if (StringUtils.isNotBlank(row.getDiffJson()) && row.getDiffJson().contains("failed")) {
                failed++;
            }
            if (latest == null && row.getOccurredTime() != null) {
                latest = row.getOccurredTime();
            }
        }
        LocalDateTime matureAt = version.getEffectiveTime() == null ? null
            : version.getEffectiveTime().plusDays(Math.max(1, properties.getObservationDays()));
        boolean timeMature = matureAt != null && !end.isBefore(matureAt);
        List<RiskCollectionOutcome> outcomes = outcomeMapper.selectList(QueryBuilder
            .lambda(RiskCollectionOutcome.class).eq(RiskCollectionOutcome::getStrategyVersion, version.getVersionNo())
            .ge(RiskCollectionOutcome::getOccurredTime, start).le(RiskCollectionOutcome::getOccurredTime, end).build());
        outcomes = outcomes == null ? List.of() : outcomes;
        long matureOutcomes = outcomes.stream().filter(outcome -> outcome.getObservationEndTime() != null
            && !end.isBefore(outcome.getObservationEndTime())).count();
        boolean outcomesPresent = !outcomes.isEmpty();
        String readiness = !timeMature ? "OBSERVATION_IMMATURE" : !outcomesPresent ? "OUTCOME_MISSING"
            : matureOutcomes == 0 ? "OUTCOME_IMMATURE" : "MATURE_FOR_REVIEW";
        long remainingDays = matureAt != null && end.isBefore(matureAt) ? Duration.between(end, matureAt).toDays() + 1 : 0;
        Map<String, Object> summary = new LinkedHashMap<>();
        summary.put("hitCount", total == null ? rows.size() : total);
        summary.put("differentCount", different);
        summary.put("changeRate", rows.isEmpty() ? 0 : round(changed / (double) rows.size()));
        summary.put("levelChangedCount", levelChanged);
        summary.put("actionChangedCount", actionChanged);
        summary.put("escalatedCount", escalated);
        summary.put("deescalatedCount", deescalated);
        summary.put("failedCount", failed);
        summary.put("latestOccurredTime", latest);
        summary.put("truncated", total != null && total > AGGREGATE_SAMPLE_LIMIT);
        summary.put("maturityStatus", readiness);
        summary.put("matureAt", matureAt);
        summary.put("remainingDays", remainingDays);
        summary.put("outcomeCount", outcomes.size());
        summary.put("matureOutcomeCount", matureOutcomes);
        summary.put("promotionConclusionAllowed", false);
        List<DiffSampleVo> samples = rows.stream().limit(boundedLimit).map(row -> new DiffSampleVo(row.getDiffId(),
            row.getEventId(), row.getCustomerId(), row.getLoanContractId(), row.getCandidateMode(), row.getAppliedFlag(),
            row.getOccurredTime(), readMap(row.getDiffJson()))).toList();
        return new ObservationVo(summary, samples);
    }

    private Map<String, Object> readMap(String json) {
        if (StringUtils.isBlank(json)) {
            return Map.of();
        }
        try {
            Map<String, Object> result = jsonMapper.readValue(json, new TypeReference<>() {
            });
            return result == null ? Map.of() : result;
        } catch (RuntimeException exception) {
            return Map.of();
        }
    }

    private int rank(String level) {
        return switch (StringUtils.blankToDefault(level, "")) {
            case "MEDIUM" -> 2;
            case "HIGH" -> 3;
            case "CRITICAL" -> 4;
            default -> 1;
        };
    }

    private String text(Object value) {
        return value == null ? "" : String.valueOf(value);
    }

    private double round(double value) {
        return Math.round(value * 10000d) / 10000d;
    }

    /** 观察摘要；promotionConclusionAllowed固定false，系统只给证据不自动晋级。 */
    public record ObservationVo(Map<String, Object> summary, List<DiffSampleVo> samples) {
    }

    /** 有界差异样本。 */
    public record DiffSampleVo(Long diffId, String eventId, Long customerId, Long loanContractId, String candidateMode,
                               String appliedFlag, LocalDateTime occurredTime, Map<String, Object> diff) {
    }
}
