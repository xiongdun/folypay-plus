package com.folypay.risk.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.core.utils.StringUtils;
import com.folypay.risk.config.properties.RiskOperationsProperties;
import com.folypay.risk.domain.RiskDecision;
import com.folypay.risk.domain.RiskReviewTask;
import com.folypay.risk.domain.bo.FunnelDashboardQueryBo;
import com.folypay.risk.domain.vo.FunnelDashboardVo;
import com.folypay.risk.domain.vo.FunnelStageVo;
import com.folypay.risk.domain.vo.FunnelTrendPointVo;
import com.folypay.risk.domain.vo.ReviewBacklogVo;
import com.folypay.risk.mapper.RiskDecisionMapper;
import com.folypay.risk.mapper.RiskReviewTaskMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.DayOfWeek;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.time.temporal.WeekFields;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** 风控业务漏斗统计：按产品/渠道/门店/客群/策略版本聚合结果分布、时长、趋势与复审积压。 */
@Service
@RequiredArgsConstructor
public class RiskFunnelDashboardService {

    private static final Set<String> ACTIVE_REVIEW_STATUSES = Set.of("PENDING", "CLAIMED", "IN_REVIEW",
        "WAITING_SUPPLEMENT", "PENDING_SECOND_REVIEW", "TIMEOUT");
    private static final Set<String> GRANULARITIES = Set.of("DAY", "WEEK", "MONTH");

    private final RiskDecisionMapper decisionMapper;
    private final RiskReviewTaskMapper reviewTaskMapper;
    private final RiskOperationsProperties properties;

    public FunnelDashboardVo query(FunnelDashboardQueryBo bo) {
        FunnelDashboardQueryBo query = normalize(bo);
        List<RiskDecision> decisions = decisionMapper.selectList(Wrappers.<RiskDecision>lambdaQuery()
            .orderByAsc(RiskDecision::getDecisionId));
        Bucket total = new Bucket();
        Map<String, Bucket> buckets = new LinkedHashMap<>();
        if (decisions != null) {
            for (RiskDecision decision : decisions) {
                if (decision == null || !matches(decision, query)) {
                    continue;
                }
                Classification classification = classify(decision);
                LocalDateTime time = decisionTime(decision);
                total.add(classification, decision.getCostTime());
                if (time != null) {
                    String key = bucketKey(time, query.getGranularity());
                    buckets.computeIfAbsent(key, ignored -> new Bucket()).add(classification, decision.getCostTime());
                }
            }
        }
        FunnelDashboardVo vo = new FunnelDashboardVo();
        vo.setTotalCount(total.total);
        vo.setPassCount(total.pass);
        vo.setRejectCount(total.reject);
        vo.setManualCount(total.manual);
        vo.setSupplementCount(total.supplement);
        vo.setWaitingCount(total.waiting);
        vo.setFailedCount(total.failed);
        vo.setPassRate(rate(total.pass, total.total));
        vo.setRejectRate(rate(total.reject, total.total));
        vo.setManualRate(rate(total.manual, total.total));
        vo.setSupplementRate(rate(total.supplement, total.total));
        vo.setWaitingRate(rate(total.waiting, total.total));
        vo.setFailureRate(rate(total.failed, total.total));
        vo.setAverageCostMs(total.averageCostMs());
        vo.setFunnelStages(stages(total));
        vo.setTrend(trend(buckets));
        vo.setReviewBacklog(backlog());
        return vo;
    }

    private FunnelDashboardQueryBo normalize(FunnelDashboardQueryBo bo) {
        FunnelDashboardQueryBo query = bo == null ? new FunnelDashboardQueryBo() : bo;
        int defaultDays = properties == null ? 7 : Math.max(1, properties.getDefaultWindowDays());
        int maxDays = properties == null ? 366 : Math.max(defaultDays, properties.getMaxWindowDays());
        if (query.getToTime() == null) {
            query.setToTime(LocalDateTime.now());
        }
        if (query.getFromTime() == null) {
            query.setFromTime(query.getToTime().minusDays(defaultDays));
        }
        if (!query.getFromTime().isBefore(query.getToTime())) {
            throw new ServiceException("漏斗查询开始时间必须早于结束时间");
        }
        if (Duration.between(query.getFromTime(), query.getToTime()).toDays() > maxDays) {
            throw new ServiceException("漏斗查询时间范围不能超过 " + maxDays + " 天");
        }
        String granularity = StringUtils.blankToDefault(query.getGranularity(), "DAY").trim().toUpperCase(Locale.ROOT);
        if (!GRANULARITIES.contains(granularity)) {
            throw new ServiceException("趋势粒度仅支持DAY、WEEK或MONTH");
        }
        query.setGranularity(granularity);
        return query;
    }

    private boolean matches(RiskDecision decision, FunnelDashboardQueryBo query) {
        LocalDateTime time = decisionTime(decision);
        if (time == null || time.isBefore(query.getFromTime()) || time.isAfter(query.getToTime())) {
            return false;
        }
        return (query.getProductId() == null || query.getProductId().equals(decision.getProductId()))
            && (StringUtils.isBlank(query.getChannel()) || query.getChannel().trim().equals(decision.getChannel()))
            && (StringUtils.isBlank(query.getStoreCode())
            || query.getStoreCode().trim().equals(decision.getStoreCode()))
            && (StringUtils.isBlank(query.getCustomerGroup())
            || query.getCustomerGroup().trim().equals(decision.getCustomerGroup()))
            && (StringUtils.isBlank(query.getStrategyVersion())
            || query.getStrategyVersion().trim().equals(decision.getStrategyVersion()));
    }

    private LocalDateTime decisionTime(RiskDecision decision) {
        return decision.getDecisionTime() != null ? decision.getDecisionTime() : decision.getRequestTime();
    }

    private Classification classify(RiskDecision decision) {
        String process = StringUtils.blankToDefault(decision.getProcessStatus(), "");
        String result = StringUtils.blankToDefault(decision.getRiskResult(), "");
        if (StringUtils.isNotBlank(decision.getErrorCode()) || "FAIL".equalsIgnoreCase(process)
            || "FAILED".equalsIgnoreCase(process) || "ERROR".equalsIgnoreCase(process)) {
            return Classification.FAILED;
        }
        if ("PASS".equalsIgnoreCase(result)) {
            return Classification.PASS;
        }
        if ("REJECT".equalsIgnoreCase(result)) {
            return Classification.REJECT;
        }
        if ("MANUAL".equalsIgnoreCase(result)) {
            return Classification.MANUAL;
        }
        if ("SUPPLEMENT".equalsIgnoreCase(result)) {
            return Classification.SUPPLEMENT;
        }
        if ("WAITING".equalsIgnoreCase(process) || "WAITING_DATA".equalsIgnoreCase(process)
            || "PROCESSING".equalsIgnoreCase(process) || "PENDING".equalsIgnoreCase(process)
            || StringUtils.isNotBlank(decision.getWaitReason())) {
            return Classification.WAITING;
        }
        return Classification.WAITING;
    }

    private String bucketKey(LocalDateTime time, String granularity) {
        return switch (granularity) {
            case "WEEK" -> {
                int week = time.get(WeekFields.ISO.weekOfWeekBasedYear());
                yield time.get(WeekFields.ISO.weekBasedYear()) + "-W" + String.format("%02d", week);
            }
            case "MONTH" -> YearMonth.from(time).toString();
            default -> time.toLocalDate().toString();
        };
    }

    private List<FunnelStageVo> stages(Bucket total) {
        List<FunnelStageVo> stages = new ArrayList<>();
        stages.add(stage("APPLY", total.total, total.total));
        stages.add(stage("PASS", total.pass, total.total));
        stages.add(stage("REJECT", total.reject, total.total));
        stages.add(stage("MANUAL", total.manual, total.total));
        stages.add(stage("SUPPLEMENT", total.supplement, total.total));
        stages.add(stage("WAITING", total.waiting, total.total));
        stages.add(stage("FAILED", total.failed, total.total));
        return stages;
    }

    private FunnelStageVo stage(String name, long count, long total) {
        FunnelStageVo stage = new FunnelStageVo();
        stage.setStage(name);
        stage.setCount(count);
        stage.setRate(rate(count, total));
        return stage;
    }

    private List<FunnelTrendPointVo> trend(Map<String, Bucket> buckets) {
        List<FunnelTrendPointVo> points = new ArrayList<>();
        BigDecimal previousPassRate = null;
        for (Map.Entry<String, Bucket> entry : buckets.entrySet().stream()
            .sorted(Map.Entry.comparingByKey()).toList()) {
            Bucket bucket = entry.getValue();
            FunnelTrendPointVo point = new FunnelTrendPointVo();
            point.setBucket(entry.getKey());
            point.setTotalCount(bucket.total);
            point.setPassCount(bucket.pass);
            point.setRejectCount(bucket.reject);
            point.setManualCount(bucket.manual);
            point.setSupplementCount(bucket.supplement);
            point.setWaitingCount(bucket.waiting);
            point.setFailedCount(bucket.failed);
            point.setPassRate(rate(bucket.pass, bucket.total));
            point.setAverageCostMs(bucket.averageCostMs());
            point.setPassRateChange(previousPassRate == null ? BigDecimal.ZERO
                : point.getPassRate().subtract(previousPassRate).setScale(4, RoundingMode.HALF_UP));
            previousPassRate = point.getPassRate();
            points.add(point);
        }
        return points;
    }

    private ReviewBacklogVo backlog() {
        List<RiskReviewTask> tasks = reviewTaskMapper.selectList(Wrappers.<RiskReviewTask>lambdaQuery()
            .in(RiskReviewTask::getTaskStatus, ACTIVE_REVIEW_STATUSES));
        ReviewBacklogVo vo = new ReviewBacklogVo();
        LocalDateTime now = LocalDateTime.now();
        long longest = 0;
        if (tasks != null) {
            for (RiskReviewTask task : tasks) {
                if (task == null) {
                    continue;
                }
                String assignee = task.getAssigneeId() == null ? "UNASSIGNED" : String.valueOf(task.getAssigneeId());
                vo.getAssigneeDistribution().merge(assignee, 1L, Long::sum);
                vo.getStatusDistribution().merge(StringUtils.blankToDefault(task.getTaskStatus(), "UNKNOWN"),
                    1L, Long::sum);
                if (task.getCreateTime() != null) {
                    longest = Math.max(longest, Math.max(0, Duration.between(task.getCreateTime(), now).toMinutes()));
                }
            }
        }
        long countThreshold = properties == null ? 50 : properties.getReviewBacklogCountThreshold();
        long waitThreshold = properties == null ? 120 : properties.getReviewBacklogWaitMinutes();
        vo.setPendingCount(tasks == null ? 0 : tasks.size());
        vo.setLongestWaitMinutes(longest);
        vo.setCountThreshold(countThreshold);
        vo.setWaitThresholdMinutes(waitThreshold);
        vo.setBacklogAlert(vo.getPendingCount() > countThreshold || longest > waitThreshold);
        return vo;
    }

    private BigDecimal rate(long numerator, long denominator) {
        if (denominator <= 0) {
            return BigDecimal.ZERO.setScale(4, RoundingMode.HALF_UP);
        }
        return BigDecimal.valueOf(numerator).divide(BigDecimal.valueOf(denominator), 4, RoundingMode.HALF_UP);
    }

    private enum Classification {
        PASS, REJECT, MANUAL, SUPPLEMENT, WAITING, FAILED
    }

    private static class Bucket {
        private long total;
        private long pass;
        private long reject;
        private long manual;
        private long supplement;
        private long waiting;
        private long failed;
        private long costSum;
        private long costCount;

        private void add(Classification classification, Long costTime) {
            total++;
            switch (classification) {
                case PASS -> pass++;
                case REJECT -> reject++;
                case MANUAL -> manual++;
                case SUPPLEMENT -> supplement++;
                case WAITING -> waiting++;
                case FAILED -> failed++;
            }
            if (costTime != null) {
                costSum += costTime;
                costCount++;
            }
        }

        private BigDecimal averageCostMs() {
            return costCount == 0 ? BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP)
                : BigDecimal.valueOf(costSum).divide(BigDecimal.valueOf(costCount), 2, RoundingMode.HALF_UP);
        }
    }
}
