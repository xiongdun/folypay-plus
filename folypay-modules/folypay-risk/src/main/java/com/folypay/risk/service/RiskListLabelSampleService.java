package com.folypay.risk.service;

import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.core.utils.StringUtils;
import com.folypay.risk.domain.RiskListLabelSample;
import com.folypay.risk.mapper.RiskListLabelSampleMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * 名单样本标签成熟度评估：按短贷/分期口径分别定义表现期与坏样本阈值，
 * 灰样本与未成熟样本不得混入成熟好样本，并排除时点穿越样本。
 */
@RequiredArgsConstructor
@Service
public class RiskListLabelSampleService {

    /** 短贷：30 天表现期，最大逾期 >= 7 天为坏样本。 */
    public static final LabelCaliber SHORT_LOAN = new LabelCaliber("SHORT_LOAN", 30, 7);

    /** 分期：90 天表现期，最大逾期 >= 30 天为坏样本。 */
    public static final LabelCaliber INSTALLMENT = new LabelCaliber("INSTALLMENT", 90, 30);

    private static final Map<String, LabelCaliber> CALIBERS = Map.of(
        SHORT_LOAN.sampleType(), SHORT_LOAN,
        INSTALLMENT.sampleType(), INSTALLMENT);

    private final RiskListLabelSampleMapper labelSampleMapper;

    public LabelCaliber caliberFor(String sampleType) {
        String normalized = StringUtils.blankToDefault(sampleType, "").trim().toUpperCase(Locale.ROOT);
        LabelCaliber caliber = CALIBERS.get(normalized);
        if (caliber == null) {
            throw new ServiceException("不支持的样本口径: " + sampleType);
        }
        return caliber;
    }

    /**
     * 按时点与口径评估标签状态、好坏标记、最大逾期与成熟时间。
     */
    public RiskListLabelSample evaluate(RiskListLabelSample input, LocalDateTime asOf, int currentOverdueDays,
                                        boolean greyFlag) {
        if (input == null) {
            throw new ServiceException("名单样本不能为空");
        }
        if (StringUtils.isBlank(input.getSubjectType()) || StringUtils.isBlank(input.getSubjectHash())) {
            throw new ServiceException("名单样本缺少主体类型或主体哈希");
        }
        if (input.getObservationTime() == null) {
            throw new ServiceException("名单样本缺少观察时点");
        }
        if (asOf == null) {
            throw new ServiceException("名单样本评估缺少时点");
        }
        LabelCaliber caliber = caliberFor(input.getSampleType());
        input.setSampleType(caliber.sampleType());
        LocalDateTime performanceStart = input.getPerformanceStartTime() == null
            ? input.getObservationTime() : input.getPerformanceStartTime();
        LocalDateTime performanceEnd = input.getPerformanceEndTime() == null
            ? performanceStart.plusDays(caliber.performanceDays()) : input.getPerformanceEndTime();
        input.setPerformanceStartTime(performanceStart);
        input.setPerformanceEndTime(performanceEnd);
        int overdue = Math.max(0, currentOverdueDays);
        int previousMax = input.getMaxOverdueDays() == null ? 0 : input.getMaxOverdueDays();
        int maxOverdue = Math.max(previousMax, Math.max(overdue, input.getOverdueDays() == null ? 0
            : input.getOverdueDays()));
        input.setOverdueDays(overdue);
        input.setMaxOverdueDays(maxOverdue);

        boolean leakage = input.getObservationTime().isAfter(asOf) || performanceStart.isAfter(asOf);
        if (leakage) {
            input.setPointInTimeStatus("FAILED");
            input.setLabelStatus("INVALID");
            input.setGoodBadFlag("");
            input.setMaturedTime(null);
            return input;
        }
        input.setPointInTimeStatus("PASSED");
        boolean grey = greyFlag || "GREY".equalsIgnoreCase(StringUtils.blankToDefault(input.getLabelStatus(), ""))
            || "GREY".equalsIgnoreCase(StringUtils.blankToDefault(input.getGoodBadFlag(), ""));
        if (grey) {
            input.setLabelStatus("GREY");
            input.setGoodBadFlag("GREY");
            input.setMaturedTime(null);
            return input;
        }
        if (asOf.isBefore(performanceEnd)) {
            input.setLabelStatus("IMMATURE");
            input.setGoodBadFlag("");
            input.setMaturedTime(null);
            return input;
        }
        input.setLabelStatus("MATURE");
        input.setGoodBadFlag(maxOverdue >= caliber.badOverdueDays() ? "BAD" : "GOOD");
        input.setMaturedTime(performanceEnd);
        return input;
    }

    /**
     * 评估并按 (hitFactId, sampleType, observationTime) 幂等保存，标签状态变化时原地更新成熟结果。
     */
    public RiskListLabelSample evaluateAndRecord(RiskListLabelSample input, LocalDateTime asOf,
                                                 int currentOverdueDays, boolean greyFlag) {
        RiskListLabelSample evaluated = evaluate(input, asOf, currentOverdueDays, greyFlag);
        RiskListLabelSample existing = evaluated.getHitFactId() == null ? null
            : labelSampleMapper.selectByUnique(evaluated.getHitFactId(), evaluated.getSampleType(),
            evaluated.getObservationTime());
        LocalDateTime now = LocalDateTime.now();
        evaluated.setUpdateTime(now);
        if (existing != null) {
            evaluated.setLabelSampleId(existing.getLabelSampleId());
            evaluated.setCreateTime(existing.getCreateTime());
            if (labelSampleMapper.updateById(evaluated) <= 0) {
                throw new ServiceException("名单样本标签更新失败");
            }
            return evaluated;
        }
        evaluated.setLabelSampleId(IdWorker.getId());
        evaluated.setCreateTime(now);
        evaluated.setDelFlag("0");
        try {
            if (labelSampleMapper.insert(evaluated) <= 0) {
                throw new ServiceException("名单样本标签保存失败");
            }
            return evaluated;
        } catch (DuplicateKeyException exception) {
            RiskListLabelSample concurrent = labelSampleMapper.selectByUnique(evaluated.getHitFactId(),
                evaluated.getSampleType(), evaluated.getObservationTime());
            if (concurrent != null) {
                evaluated.setLabelSampleId(concurrent.getLabelSampleId());
                labelSampleMapper.updateById(evaluated);
                return evaluated;
            }
            throw new ServiceException("名单样本标签唯一键冲突", exception);
        }
    }

    /**
     * 汇总成熟样本指标：未成熟、灰样本、时点穿越及失效样本不计入成熟分母。
     */
    public ListLabelMetrics matureMetrics(List<RiskListLabelSample> samples, LocalDateTime asOf) {
        if (asOf == null) {
            throw new ServiceException("样本指标评估缺少时点");
        }
        List<RiskListLabelSample> rows = samples == null ? List.of() : samples;
        int mature = 0;
        int immature = 0;
        int grey = 0;
        int leakage = 0;
        int bad = 0;
        int good = 0;
        for (RiskListLabelSample sample : rows) {
            if (sample == null || "1".equals(sample.getDelFlag())) {
                continue;
            }
            if (sample.getObservationTime() != null && sample.getObservationTime().isAfter(asOf)) {
                leakage++;
                continue;
            }
            if ("FAILED".equalsIgnoreCase(StringUtils.blankToDefault(sample.getPointInTimeStatus(), ""))) {
                leakage++;
                continue;
            }
            String status = StringUtils.blankToDefault(sample.getLabelStatus(), "").toUpperCase(Locale.ROOT);
            if ("GREY".equals(status) || "GREY".equalsIgnoreCase(StringUtils.blankToDefault(
                sample.getGoodBadFlag(), ""))) {
                grey++;
                continue;
            }
            if ("IMMATURE".equals(status)) {
                immature++;
                continue;
            }
            if (!"MATURE".equals(status)) {
                continue;
            }
            mature++;
            String flag = StringUtils.blankToDefault(sample.getGoodBadFlag(), "").toUpperCase(Locale.ROOT);
            if ("BAD".equals(flag)) {
                bad++;
            } else if ("GOOD".equals(flag)) {
                good++;
            }
        }
        BigDecimal badRate = mature == 0 ? BigDecimal.ZERO.setScale(4, RoundingMode.HALF_UP)
            : BigDecimal.valueOf(bad).divide(BigDecimal.valueOf(mature), 4, RoundingMode.HALF_UP);
        return new ListLabelMetrics(rows.size(), mature, immature, grey, leakage, bad, good, badRate);
    }

    public record LabelCaliber(String sampleType, int performanceDays, int badOverdueDays) {
    }
}
