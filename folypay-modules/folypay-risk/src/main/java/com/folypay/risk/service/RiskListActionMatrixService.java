package com.folypay.risk.service;

import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.core.utils.StringUtils;
import com.folypay.risk.domain.RiskListFeatureWide;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.List;
import java.util.Locale;

/**
 * 名单等级与产品形态动作矩阵：A 正常审批、B 观察入模、C 加验、D 降额/缩期/低额试放，
 * E 级按当前逾期、确认欺诈与金额给出拒绝候选而非无条件一刀切拒绝。
 */
@Service
public class RiskListActionMatrixService {

    public static final String NORMAL_APPROVE = "NORMAL_APPROVE";
    public static final String OBSERVE = "OBSERVE";
    public static final String MODEL_INPUT = "MODEL_INPUT";
    public static final String STEP_UP = "STEP_UP";
    public static final String STRONG_STEP_UP = "STRONG_STEP_UP";
    public static final String REDUCE_LIMIT = "REDUCE_LIMIT";
    public static final String SHORTEN_TERM = "SHORTEN_TERM";
    public static final String SMALL_TRIAL = "SMALL_TRIAL";
    public static final String MANUAL_REVIEW = "MANUAL_REVIEW";
    public static final String REJECT = "REJECT";

    private static final BigDecimal HIGH_AMOUNT_HARD_REJECT_THRESHOLD = new BigDecimal("10000");

    public ListActionDecision evaluate(RiskListFeatureWide feature, String productType, boolean currentOverdue,
                                       boolean confirmedFraud, BigDecimal amount) {
        if (feature == null || StringUtils.isBlank(feature.getListLevel())) {
            throw new ServiceException("名单动作矩阵缺少评分等级");
        }
        String level = feature.getListLevel().trim().toUpperCase(Locale.ROOT);
        if (!List.of("A", "B", "C", "D", "E").contains(level)) {
            throw new ServiceException("不支持的名单等级: " + feature.getListLevel());
        }
        String product = StringUtils.blankToDefault(productType, "UNKNOWN").trim().toUpperCase(Locale.ROOT);
        BigDecimal amountValue = amount == null ? BigDecimal.ZERO : amount;
        String version = StringUtils.blankToDefault(feature.getScoringVersion(), "UNKNOWN");
        String evidenceVersion = version + ":" + (feature.getFeatureId() == null ? "" : feature.getFeatureId());
        return switch (level) {
            case "A" -> decision(feature, product, NORMAL_APPROVE, List.of(NORMAL_APPROVE), false, false,
                "A 级名单风险极低，正常审批，不增加客户操作", version, evidenceVersion);
            case "B" -> decision(feature, product, OBSERVE, List.of(OBSERVE, MODEL_INPUT), false, false,
                "B 级观察并纳入模型输入，不增加客户操作", version, evidenceVersion);
            case "C" -> decision(feature, product, STEP_UP, List.of(STEP_UP, OBSERVE), false, false,
                "C 级执行加验并持续观察", version, evidenceVersion);
            case "D" -> dLevel(feature, product, version, evidenceVersion);
            default -> eLevel(feature, product, currentOverdue, confirmedFraud, amountValue, version,
                evidenceVersion);
        };
    }

    private ListActionDecision dLevel(RiskListFeatureWide feature, String product, String version,
                                      String evidenceVersion) {
        List<String> actions = "INSTALLMENT".equals(product) || "CREDIT_CARD".equals(product)
            || "REVOLVING".equals(product)
            ? List.of(REDUCE_LIMIT, SHORTEN_TERM, OBSERVE)
            : List.of(REDUCE_LIMIT, SMALL_TRIAL, OBSERVE);
        return decision(feature, product, REDUCE_LIMIT, actions, false, false,
            "D 级执行降额、缩短期限或低额试放并观察", version, evidenceVersion);
    }

    private ListActionDecision eLevel(RiskListFeatureWide feature, String product, boolean currentOverdue,
                                      boolean confirmedFraud, BigDecimal amount, String version,
                                      String evidenceVersion) {
        if (currentOverdue || confirmedFraud) {
            List<String> actions = List.of(REJECT, STRONG_STEP_UP, MANUAL_REVIEW);
            boolean hardReject = confirmedFraud && amount.compareTo(HIGH_AMOUNT_HARD_REJECT_THRESHOLD) >= 0;
            String primary;
            String reason;
            if (hardReject) {
                primary = REJECT;
                reason = "E 级命中确认欺诈且金额达到高风险阈值，拒绝为首选候选";
            } else if (currentOverdue) {
                primary = MANUAL_REVIEW;
                reason = "E 级命中当前逾期，保留拒绝候选并转人工复核或强加验，避免一刀切拒绝";
            } else {
                primary = STRONG_STEP_UP;
                reason = "E 级命中确认欺诈但金额较低，优先强加验或人工复核，拒绝仅作为候选";
            }
            return decision(feature, product, primary, actions, true, hardReject, reason, version, evidenceVersion);
        }
        return decision(feature, product, MANUAL_REVIEW, List.of(MANUAL_REVIEW, REDUCE_LIMIT, SMALL_TRIAL),
            false, false, "E 级但未命中当前逾期或确认欺诈，转人工复核并结合降额/试放控制风险", version,
            evidenceVersion);
    }

    private ListActionDecision decision(RiskListFeatureWide feature, String product, String primary,
                                        List<String> actions, boolean rejectCandidate, boolean allowHardReject,
                                        String reason, String version, String evidenceVersion) {
        return new ListActionDecision(feature.getListLevel(), product, primary, actions, rejectCandidate,
            allowHardReject, reason, version, feature.getFeatureId(), evidenceVersion);
    }
}
