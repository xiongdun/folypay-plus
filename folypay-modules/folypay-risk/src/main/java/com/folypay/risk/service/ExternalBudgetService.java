package com.folypay.risk.service;

import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.core.utils.StringUtils;
import com.folypay.risk.config.properties.RiskExternalDataProperties;
import com.folypay.risk.domain.RiskExternalBudget;
import com.folypay.risk.mapper.RiskExternalBudgetMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;

/**
 * 外部数据预算配额占用、释放与超限判定；占用通过数据库原子更新保证并发不超卖。
 */
@Service
@RequiredArgsConstructor
public class ExternalBudgetService {

    private static final BigDecimal DEFAULT_THRESHOLD = new BigDecimal("0.8");

    private final RiskExternalBudgetMapper budgetMapper;

    /**
     * 为一次外部调用预留配额与预算成本。
     *
     * @return 预留结果；不允许时调用方不得发起外部调用
     */
    public Reservation reserve(String datasourceCode, String sceneCode, Long productId, BigDecimal feeAmount,
                               RiskExternalDataProperties.Provider config, Instant now) {
        if (StringUtils.isBlank(datasourceCode)) {
            throw new ServiceException("外部数据预算缺少数据源编码");
        }
        BigDecimal fee = feeAmount == null ? BigDecimal.ZERO : feeAmount;
        String scene = StringUtils.blankToDefault(sceneCode, "");
        Long product = productId == null ? 0L : productId;
        Instant at = now == null ? Instant.now() : now;
        LocalDate budgetDate = LocalDate.ofInstant(at, ZoneOffset.UTC);
        LocalDateTime localNow = LocalDateTime.ofInstant(at, ZoneOffset.UTC);
        RiskExternalBudget budget = budgetMapper.selectEffective(datasourceCode, "DAILY", budgetDate, scene, product);
        if (budget == null) {
            budget = createIfConfigured(datasourceCode, scene, product, budgetDate, config);
        }
        if (budget == null) {
            return Reservation.unlimited(fee);
        }
        if ("EXCEEDED".equalsIgnoreCase(budget.getBudgetStatus())) {
            return denied(budget, fee, "BUDGET_EXCEEDED");
        }
        long quota = budget.getQuotaLimit() == null ? 0L : budget.getQuotaLimit();
        BigDecimal costLimit = budget.getCostLimit() == null ? BigDecimal.ZERO : budget.getCostLimit();
        long used = budget.getUsedCount() == null ? 0L : budget.getUsedCount();
        BigDecimal cost = budget.getCostAmount() == null ? BigDecimal.ZERO : budget.getCostAmount();
        if (quota > 0 && used >= quota) {
            markExceeded(budget, localNow);
            return denied(budget, fee, "QUOTA_EXCEEDED");
        }
        if (costLimit.signum() > 0 && cost.add(fee).compareTo(costLimit) > 0) {
            markExceeded(budget, localNow);
            return denied(budget, fee, "COST_EXCEEDED");
        }
        int affected = budgetMapper.tryConsume(budget.getBudgetId(), fee, localNow);
        if (affected != 1) {
            return denied(budget, fee, "BUDGET_EXCEEDED");
        }
        long newUsed = used + 1;
        BigDecimal newCost = cost.add(fee);
        boolean limitReached = quota > 0 && newUsed >= quota
            || costLimit.signum() > 0 && newCost.compareTo(costLimit) >= 0;
        BigDecimal threshold = budget.getAlertThreshold() == null ? DEFAULT_THRESHOLD : budget.getAlertThreshold();
        boolean alertRequired = limitReached || thresholdReached(newUsed, quota, newCost, costLimit, threshold);
        String status = limitReached ? "EXCEEDED" : alertRequired ? "THROTTLED" : "ACTIVE";
        String reason = limitReached ? "BUDGET_REACHED" : alertRequired ? "BUDGET_THRESHOLD_REACHED" : "";
        return new Reservation(budget.getBudgetId(), true, alertRequired, alertRequired && !limitReached,
            status, reason, newUsed, quota, newCost, costLimit, fee);
    }

    /** 未实际发起外部调用时释放已占用的配额与费用。 */
    public void release(Reservation reservation, Instant now) {
        if (reservation == null || !reservation.allowed() || reservation.budgetId() == null) {
            return;
        }
        Instant at = now == null ? Instant.now() : now;
        budgetMapper.release(reservation.budgetId(), reservation.feeAmount(),
            LocalDateTime.ofInstant(at, ZoneOffset.UTC));
    }

    private RiskExternalBudget createIfConfigured(String datasourceCode, String scene, Long product,
                                                  LocalDate budgetDate,
                                                  RiskExternalDataProperties.Provider config) {
        if (config == null) {
            return null;
        }
        long quota = config.getDailyQuota();
        BigDecimal costLimit = config.getDailyBudget() == null ? BigDecimal.ZERO : config.getDailyBudget();
        if (quota <= 0 && costLimit.signum() <= 0) {
            return null;
        }
        RiskExternalBudget budget = new RiskExternalBudget();
        budget.setDatasourceCode(datasourceCode);
        budget.setPeriodType("DAILY");
        budget.setBudgetDate(budgetDate);
        budget.setSceneCode(scene);
        budget.setProductId(product);
        budget.setQuotaLimit(quota);
        budget.setUsedCount(0L);
        budget.setCostLimit(costLimit);
        budget.setCostAmount(BigDecimal.ZERO);
        budget.setAlertThreshold(config.getAlertThreshold() == null ? DEFAULT_THRESHOLD : config.getAlertThreshold());
        budget.setBudgetStatus("ACTIVE");
        budget.setDelFlag("0");
        try {
            if (budgetMapper.insert(budget) == 1) {
                return budget;
            }
        } catch (DuplicateKeyException exception) {
            return budgetMapper.selectEffective(datasourceCode, "DAILY", budgetDate, scene, product);
        }
        return budgetMapper.selectEffective(datasourceCode, "DAILY", budgetDate, scene, product);
    }

    private boolean thresholdReached(long used, long quota, BigDecimal cost, BigDecimal costLimit,
                                     BigDecimal threshold) {
        if (threshold == null || threshold.signum() <= 0) {
            return false;
        }
        boolean quotaRatio = quota > 0 && BigDecimal.valueOf(used)
            .divide(BigDecimal.valueOf(quota), 6, RoundingMode.HALF_UP).compareTo(threshold) >= 0;
        boolean costRatio = costLimit.signum() > 0 && cost
            .divide(costLimit, 6, RoundingMode.HALF_UP).compareTo(threshold) >= 0;
        return quotaRatio || costRatio;
    }

    private void markExceeded(RiskExternalBudget budget, LocalDateTime now) {
        if ("EXCEEDED".equalsIgnoreCase(budget.getBudgetStatus())) {
            return;
        }
        budget.setBudgetStatus("EXCEEDED");
        budget.setUpdateTime(now);
        budgetMapper.updateById(budget);
    }

    private Reservation denied(RiskExternalBudget budget, BigDecimal fee, String reason) {
        return new Reservation(budget.getBudgetId(), false, true, false, "EXCEEDED", reason,
            budget.getUsedCount() == null ? 0L : budget.getUsedCount(),
            budget.getQuotaLimit() == null ? 0L : budget.getQuotaLimit(),
            budget.getCostAmount() == null ? BigDecimal.ZERO : budget.getCostAmount(),
            budget.getCostLimit() == null ? BigDecimal.ZERO : budget.getCostLimit(), fee);
    }

    /** 预算预留结果。 */
    public record Reservation(Long budgetId, boolean allowed, boolean alertRequired, boolean throttled,
                              String budgetStatus, String reason, long usedCount, long quotaLimit,
                              BigDecimal costAmount, BigDecimal costLimit, BigDecimal feeAmount) {

        static Reservation unlimited(BigDecimal fee) {
            return new Reservation(null, true, false, false, "ACTIVE", "", 0L, 0L,
                BigDecimal.ZERO, BigDecimal.ZERO, fee);
        }
    }
}
