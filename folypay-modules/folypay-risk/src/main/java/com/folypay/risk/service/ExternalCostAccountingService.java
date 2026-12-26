package com.folypay.risk.service;

import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.core.utils.StringUtils;
import com.folypay.risk.config.properties.RiskOperationsProperties;
import com.folypay.risk.domain.RiskDecision;
import com.folypay.risk.domain.RiskExternalBudget;
import com.folypay.risk.domain.RiskExternalCostRecord;
import com.folypay.risk.domain.RiskSample;
import com.folypay.risk.domain.RiskSampleLabel;
import com.folypay.risk.domain.bo.CostAttributionQueryBo;
import com.folypay.risk.domain.bo.ExternalCostCallBo;
import com.folypay.risk.domain.vo.BudgetAlertVo;
import com.folypay.risk.domain.vo.ExternalCostItemVo;
import com.folypay.risk.domain.vo.ExternalCostPanelVo;
import com.folypay.risk.mapper.RiskDecisionMapper;
import com.folypay.risk.mapper.RiskExternalBudgetMapper;
import com.folypay.risk.mapper.RiskExternalCostRecordMapper;
import com.folypay.risk.mapper.RiskSampleLabelMapper;
import com.folypay.risk.mapper.RiskSampleMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/** 外部数据成本归因、缓存去重拦截、预算越限告警与通过率/坏账变化 ROI 核算。 */
@Service
@RequiredArgsConstructor
public class ExternalCostAccountingService {

    private final RiskExternalCostRecordMapper costRecordMapper;
    private final RiskExternalBudgetMapper budgetMapper;
    private final RiskDecisionMapper decisionMapper;
    private final RiskSampleMapper sampleMapper;
    private final RiskSampleLabelMapper labelMapper;
    private final RiskOperationsProperties properties;

    /** 记录一次外部调用、缓存命中或重复调用拦截。 */
    public RiskExternalCostRecord recordCall(ExternalCostCallBo bo) {
        if (bo == null || StringUtils.isBlank(bo.getDatasourceCode())) {
            throw new ServiceException("外部数据成本记录缺少数据源编码");
        }
        String requestKey = StringUtils.blankToDefault(bo.getRequestKey(), "").trim();
        RiskExternalCostRecord existing = requestKey.isEmpty() ? null : costRecordMapper.selectByRequestKey(requestKey);
        boolean duplicate = existing != null;
        RiskExternalCostRecord row = new RiskExternalCostRecord();
        row.setCostRecordId(IdWorker.getId());
        row.setDecisionId(bo.getDecisionId());
        row.setProductId(bo.getProductId());
        row.setChannelCode(StringUtils.blankToDefault(bo.getChannelCode(), ""));
        row.setStrategyNodeId(StringUtils.blankToDefault(bo.getStrategyNodeId(), ""));
        row.setNodeCode(StringUtils.blankToDefault(bo.getNodeCode(), ""));
        row.setDatasourceCode(bo.getDatasourceCode().trim());
        row.setBillingMode(StringUtils.blankToDefault(bo.getBillingMode(), "PER_CALL").trim().toUpperCase(Locale.ROOT));
        row.setRequestKey(requestKey);
        row.setCurrency(StringUtils.blankToDefault(bo.getCurrency(), "MXN"));
        row.setCallTime(bo.getCallTime() == null ? LocalDateTime.now() : bo.getCallTime());
        BigDecimal fee = bo.getFeeAmount() == null ? BigDecimal.ZERO : bo.getFeeAmount();
        if (bo.isCacheHit() || duplicate) {
            row.setCacheHit("Y");
            row.setDuplicateBlocked(duplicate ? "Y" : "N");
            row.setFeeAmount(BigDecimal.ZERO);
            BigDecimal saved = bo.getSavedAmount();
            if (saved == null) {
                saved = existing != null && existing.getFeeAmount() != null && existing.getFeeAmount().signum() > 0
                    ? existing.getFeeAmount() : fee;
            }
            row.setSavedAmount(saved == null ? BigDecimal.ZERO : saved);
        } else {
            row.setCacheHit("N");
            row.setDuplicateBlocked("N");
            row.setFeeAmount(fee);
            row.setSavedAmount(bo.getSavedAmount() == null ? BigDecimal.ZERO : bo.getSavedAmount());
        }
        row.setDelFlag("0");
        if (costRecordMapper.insert(row) != 1) {
            throw new ServiceException("外部数据成本记录保存失败");
        }
        return row;
    }

    /** 汇总产品成本、数据源、节点、渠道成本，附带预算告警与外部数据 ROI。 */
    public ExternalCostPanelVo queryCost(CostAttributionQueryBo bo) {
        CostAttributionQueryBo query = bo == null ? new CostAttributionQueryBo() : bo;
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime to = query.getToTime() == null ? now : query.getToTime();
        int windowDays = properties == null ? 7 : Math.max(1, properties.getDefaultWindowDays());
        LocalDateTime from = query.getFromTime() == null ? to.minusDays(windowDays) : query.getFromTime();
        if (!from.isBefore(to)) {
            throw new ServiceException("成本查询开始时间必须早于结束时间");
        }
        LocalDateTime asOf = query.getAsOfTime() == null ? now : query.getAsOfTime();
        List<RiskExternalCostRecord> records = costRecordMapper.selectList(Wrappers.<RiskExternalCostRecord>lambdaQuery()
            .orderByAsc(RiskExternalCostRecord::getCostRecordId));
        List<RiskExternalCostRecord> scoped = new ArrayList<>();
        Set<Long> externalDecisions = new HashSet<>();
        if (records != null) {
            for (RiskExternalCostRecord record : records) {
                if (record == null || record.getCallTime() == null
                    || record.getCallTime().isBefore(from) || record.getCallTime().isAfter(to)) {
                    continue;
                }
                if (query.getProductId() != null && !query.getProductId().equals(record.getProductId())) {
                    continue;
                }
                if (StringUtils.isNotBlank(query.getChannelCode())
                    && !query.getChannelCode().trim().equals(record.getChannelCode())) {
                    continue;
                }
                scoped.add(record);
                if (record.getDecisionId() != null) {
                    externalDecisions.add(record.getDecisionId());
                }
            }
        }
        ExternalCostPanelVo vo = new ExternalCostPanelVo();
        vo.setFromTime(from);
        vo.setToTime(to);
        vo.setTotalCallCount(scoped.size());
        vo.setActualCallCount(scoped.stream().filter(r -> !"Y".equals(r.getCacheHit())).count());
        vo.setCacheHitCount(scoped.stream().filter(r -> "Y".equals(r.getCacheHit())).count());
        vo.setDuplicateBlockedCount(scoped.stream().filter(r -> "Y".equals(r.getDuplicateBlocked())).count());
        BigDecimal totalFee = scoped.stream().map(r -> zero(r.getFeeAmount())).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal savedFee = scoped.stream().map(r -> zero(r.getSavedAmount())).reduce(BigDecimal.ZERO, BigDecimal::add);
        vo.setTotalFee(money(totalFee));
        vo.setSavedFee(money(savedFee));
        vo.setDecisionCount(externalDecisions.size());
        vo.setAverageCostPerDecision(externalDecisions.isEmpty() ? BigDecimal.ZERO.setScale(4, RoundingMode.HALF_UP)
            : totalFee.divide(BigDecimal.valueOf(externalDecisions.size()), 4, RoundingMode.HALF_UP));
        vo.setByDatasource(items(scoped, "DATASOURCE", RiskExternalCostRecord::getDatasourceCode));
        vo.setByNode(items(scoped, "NODE", r -> StringUtils.isBlank(r.getNodeCode())
            ? StringUtils.blankToDefault(r.getStrategyNodeId(), "UNKNOWN") : r.getNodeCode()));
        vo.setByProduct(items(scoped, "PRODUCT", r -> r.getProductId() == null ? "UNKNOWN"
            : String.valueOf(r.getProductId())));
        vo.setByChannel(items(scoped, "CHANNEL", r -> StringUtils.blankToDefault(r.getChannelCode(), "UNKNOWN")));
        List<BudgetAlertVo> budgetAlerts = budgetAlerts(from, to, query.getProductId());
        vo.setBudgetAlerts(budgetAlerts);
        vo.setBudgetAlertRequired(!budgetAlerts.isEmpty());
        fillRoi(vo, query, from, to, asOf, externalDecisions);
        return vo;
    }

    private List<ExternalCostItemVo> items(List<RiskExternalCostRecord> records, String dimension,
                                           java.util.function.Function<RiskExternalCostRecord, String> keyFn) {
        Map<String, ItemAccumulator> groups = new LinkedHashMap<>();
        for (RiskExternalCostRecord record : records) {
            String key = StringUtils.blankToDefault(keyFn.apply(record), "UNKNOWN");
            groups.computeIfAbsent(key, ignored -> new ItemAccumulator()).add(record);
        }
        List<ExternalCostItemVo> result = new ArrayList<>();
        for (Map.Entry<String, ItemAccumulator> entry : groups.entrySet()) {
            ExternalCostItemVo item = new ExternalCostItemVo();
            ItemAccumulator acc = entry.getValue();
            item.setDimension(dimension);
            item.setKey(entry.getKey());
            item.setLabel(entry.getKey());
            item.setCallCount(acc.callCount);
            item.setActualCallCount(acc.actualCallCount);
            item.setCacheHitCount(acc.cacheHitCount);
            item.setDuplicateBlockedCount(acc.duplicateBlockedCount);
            item.setFeeAmount(money(acc.fee));
            item.setSavedAmount(money(acc.saved));
            item.setBillingMode(acc.billingMode);
            result.add(item);
        }
        result.sort(Comparator.comparing(ExternalCostItemVo::getCallCount).reversed()
            .thenComparing(ExternalCostItemVo::getKey));
        return result;
    }

    private List<BudgetAlertVo> budgetAlerts(LocalDateTime from, LocalDateTime to, Long productId) {
        List<RiskExternalBudget> budgets = budgetMapper.selectList(Wrappers.<RiskExternalBudget>lambdaQuery()
            .orderByAsc(RiskExternalBudget::getBudgetId));
        List<BudgetAlertVo> alerts = new ArrayList<>();
        if (budgets == null) {
            return alerts;
        }
        double defaultThreshold = properties == null ? 0.8 : properties.getBudgetAlertThreshold();
        for (RiskExternalBudget budget : budgets) {
            if (budget == null || budget.getBudgetDate() == null
                || budget.getBudgetDate().isBefore(from.toLocalDate())
                || budget.getBudgetDate().isAfter(to.toLocalDate())) {
                continue;
            }
            if (productId != null && budget.getProductId() != null
                && budget.getProductId() != 0L && !productId.equals(budget.getProductId())) {
                continue;
            }
            BigDecimal threshold = budget.getAlertThreshold() == null ? BigDecimal.valueOf(defaultThreshold)
                : budget.getAlertThreshold();
            long used = budget.getUsedCount() == null ? 0L : budget.getUsedCount();
            long quota = budget.getQuotaLimit() == null ? 0L : budget.getQuotaLimit();
            BigDecimal cost = zero(budget.getCostAmount());
            BigDecimal limit = zero(budget.getCostLimit());
            BigDecimal ratio = BigDecimal.ZERO;
            if (quota > 0) {
                ratio = ratio.max(BigDecimal.valueOf(used).divide(BigDecimal.valueOf(quota), 4, RoundingMode.HALF_UP));
            }
            if (limit.signum() > 0) {
                ratio = ratio.max(cost.divide(limit, 4, RoundingMode.HALF_UP));
            }
            String status = StringUtils.blankToDefault(budget.getBudgetStatus(), "ACTIVE");
            boolean alert = "EXCEEDED".equalsIgnoreCase(status) || "THROTTLED".equalsIgnoreCase(status)
                || ratio.compareTo(threshold) >= 0;
            if (!alert) {
                continue;
            }
            BudgetAlertVo vo = new BudgetAlertVo();
            vo.setBudgetId(budget.getBudgetId());
            vo.setDatasourceCode(budget.getDatasourceCode());
            vo.setProductId(budget.getProductId());
            vo.setBudgetDate(budget.getBudgetDate());
            vo.setBudgetStatus(status);
            vo.setAlertLevel("EXCEEDED".equalsIgnoreCase(status) || "EXCEEDED".equalsIgnoreCase(budget.getBudgetStatus())
                ? "CRITICAL" : "WARNING");
            vo.setUsedCount(used);
            vo.setQuotaLimit(quota);
            vo.setCostAmount(money(cost));
            vo.setCostLimit(money(limit));
            vo.setUsageRatio(ratio);
            vo.setMessage("数据源" + budget.getDatasourceCode() + "预算使用率" + ratio + "状态:" + status);
            alerts.add(vo);
        }
        return alerts;
    }

    private void fillRoi(ExternalCostPanelVo vo, CostAttributionQueryBo query, LocalDateTime from,
                         LocalDateTime to, LocalDateTime asOf, Set<Long> externalDecisions) {
        List<RiskDecision> decisions = decisionMapper.selectList(Wrappers.<RiskDecision>lambdaQuery()
            .orderByAsc(RiskDecision::getDecisionId));
        Map<Long, Boolean> matureBad = matureBadByDecision(asOf);
        long withTotal = 0;
        long withoutTotal = 0;
        long withPass = 0;
        long withoutPass = 0;
        long withMature = 0;
        long withoutMature = 0;
        long withBad = 0;
        long withoutBad = 0;
        if (decisions != null) {
            for (RiskDecision decision : decisions) {
                if (decision == null) {
                    continue;
                }
                LocalDateTime time = decision.getDecisionTime() != null ? decision.getDecisionTime()
                    : decision.getRequestTime();
                if (time == null || time.isBefore(from) || time.isAfter(to)) {
                    continue;
                }
                if (query.getProductId() != null && !query.getProductId().equals(decision.getProductId())) {
                    continue;
                }
                if (StringUtils.isNotBlank(query.getChannelCode())
                    && !query.getChannelCode().trim().equals(decision.getChannel())) {
                    continue;
                }
                boolean external = externalDecisions.contains(decision.getDecisionId());
                boolean pass = "PASS".equalsIgnoreCase(StringUtils.blankToDefault(decision.getRiskResult(), ""));
                Boolean bad = matureBad.get(decision.getDecisionId());
                if (external) {
                    withTotal++;
                    if (pass) {
                        withPass++;
                    }
                    if (bad != null) {
                        withMature++;
                        if (bad) {
                            withBad++;
                        }
                    }
                } else {
                    withoutTotal++;
                    if (pass) {
                        withoutPass++;
                    }
                    if (bad != null) {
                        withoutMature++;
                        if (bad) {
                            withoutBad++;
                        }
                    }
                }
            }
        }
        vo.setWithExternalDecisionCount(withTotal);
        vo.setWithoutExternalDecisionCount(withoutTotal);
        vo.setWithExternalPassRate(rate(withPass, withTotal));
        vo.setWithoutExternalPassRate(rate(withoutPass, withoutTotal));
        vo.setPassRateLift(vo.getWithExternalPassRate().subtract(vo.getWithoutExternalPassRate())
            .setScale(4, RoundingMode.HALF_UP));
        vo.setWithExternalMatureSamples(withMature);
        vo.setWithoutExternalMatureSamples(withoutMature);
        vo.setWithExternalBadRate(rate(withBad, withMature));
        vo.setWithoutExternalBadRate(rate(withoutBad, withoutMature));
        vo.setBadRateChange(vo.getWithExternalBadRate().subtract(vo.getWithoutExternalBadRate())
            .setScale(4, RoundingMode.HALF_UP));
    }

    private Map<Long, Boolean> matureBadByDecision(LocalDateTime asOf) {
        List<RiskSample> samples = sampleMapper.selectList(Wrappers.<RiskSample>lambdaQuery()
            .orderByAsc(RiskSample::getSampleId));
        List<RiskSampleLabel> labels = labelMapper.selectList(Wrappers.<RiskSampleLabel>lambdaQuery()
            .orderByAsc(RiskSampleLabel::getLabelVersion));
        Map<Long, List<RiskSampleLabel>> labelsBySample = new HashMap<>();
        if (labels != null) {
            for (RiskSampleLabel label : labels) {
                if (label != null && label.getSampleId() != null) {
                    labelsBySample.computeIfAbsent(label.getSampleId(), ignored -> new ArrayList<>()).add(label);
                }
            }
        }
        Map<Long, Boolean> result = new HashMap<>();
        if (samples != null) {
            for (RiskSample sample : samples) {
                if (sample == null || sample.getDecisionId() == null) {
                    continue;
                }
                boolean mature = false;
                boolean bad = false;
                for (RiskSampleLabel label : labelsBySample.getOrDefault(sample.getSampleId(), List.of())) {
                    if (!isMature(label, sample, asOf)) {
                        continue;
                    }
                    mature = true;
                    if (isBad(label)) {
                        bad = true;
                    }
                }
                if (mature) {
                    result.merge(sample.getDecisionId(), bad, (left, right) -> left || right);
                }
            }
        }
        return result;
    }

    private boolean isMature(RiskSampleLabel label, RiskSample sample, LocalDateTime asOf) {
        if ("MATURE".equalsIgnoreCase(StringUtils.blankToDefault(label.getLabelStatus(), ""))) {
            return true;
        }
        return sample.getPerformanceStartTime() != null && !asOf.isBefore(sample.getPerformanceStartTime().plusDays(30));
    }

    private boolean isBad(RiskSampleLabel label) {
        if (label.getNumericValue() != null && label.getNumericValue().compareTo(BigDecimal.ZERO) > 0) {
            return true;
        }
        String value = StringUtils.blankToDefault(label.getLabelValue(), "").trim().toUpperCase(Locale.ROOT);
        return "BAD".equals(value) || "1".equals(value) || "Y".equals(value)
            || "BAD".equalsIgnoreCase(StringUtils.blankToDefault(label.getLabelType(), ""));
    }

    private BigDecimal zero(BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value;
    }

    private BigDecimal money(BigDecimal value) {
        return zero(value).setScale(2, RoundingMode.HALF_UP);
    }

    private BigDecimal rate(long numerator, long denominator) {
        if (denominator <= 0) {
            return BigDecimal.ZERO.setScale(4, RoundingMode.HALF_UP);
        }
        return BigDecimal.valueOf(numerator).divide(BigDecimal.valueOf(denominator), 4, RoundingMode.HALF_UP);
    }

    private static class ItemAccumulator {
        private long callCount;
        private long actualCallCount;
        private long cacheHitCount;
        private long duplicateBlockedCount;
        private BigDecimal fee = BigDecimal.ZERO;
        private BigDecimal saved = BigDecimal.ZERO;
        private String billingMode = "";

        private void add(RiskExternalCostRecord record) {
            callCount++;
            if ("Y".equals(record.getCacheHit())) {
                cacheHitCount++;
            } else {
                actualCallCount++;
            }
            if ("Y".equals(record.getDuplicateBlocked())) {
                duplicateBlockedCount++;
            }
            fee = fee.add(record.getFeeAmount() == null ? BigDecimal.ZERO : record.getFeeAmount());
            saved = saved.add(record.getSavedAmount() == null ? BigDecimal.ZERO : record.getSavedAmount());
            if (billingMode.isEmpty()) {
                billingMode = StringUtils.blankToDefault(record.getBillingMode(), "");
            }
        }
    }
}
