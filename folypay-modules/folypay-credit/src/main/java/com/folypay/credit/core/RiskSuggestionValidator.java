package com.folypay.credit.core;

import com.folypay.common.core.utils.StringUtils;
import com.folypay.credit.domain.CreditApply;
import com.folypay.credit.domain.CreditProduct;
import com.folypay.credit.domain.CreditProductRiskConfig;
import com.folypay.credit.domain.LoanContract;
import com.folypay.credit.enums.ProductStatusEnum;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * 风险额度、期限、定价建议的 credit 产品约束校验。
 *
 * @author xiongdun
 * @since 2026/12/15
 */
@Component
public class RiskSuggestionValidator {

    private final RepayPlanEngine repayPlanEngine;
    private final JsonMapper jsonMapper = JsonMapper.builder().build();

    public RiskSuggestionValidator() {
        this(new RepayPlanEngine());
    }

    @Autowired
    public RiskSuggestionValidator(RepayPlanEngine repayPlanEngine) {
        this.repayPlanEngine = repayPlanEngine == null ? new RepayPlanEngine() : repayPlanEngine;
    }

    /**
     * 按产品风险配置解析风险建议，校验定价区间/等级档位、额度期限、首付、月供收入比与自动生效授权，
     * 并按最终执行利率重算 CAT、费用与还款预览。
     */
    public RiskSuggestionResolution resolve(CreditApply apply, CreditProduct product,
                                            CreditProductRiskConfig config, RiskResult risk,
                                            boolean automatic) {
        return resolve(apply, product, config, risk, automatic, null);
    }

    /**
     * 按产品风险配置解析风险建议；monthlyIncome 为空时仅跳过月供收入比校验，仍重算 CAT。
     */
    public RiskSuggestionResolution resolve(CreditApply apply, CreditProduct product,
                                            CreditProductRiskConfig config, RiskResult risk,
                                            boolean automatic, BigDecimal monthlyIncome) {
        RiskSuggestionResolution resolution = new RiskSuggestionResolution();
        if (product == null) {
            resolution.setError("授信产品不存在");
            return resolution;
        }
        if (StringUtils.notEquals(ProductStatusEnum.ON_SHELF.getCode(), product.getBizStatus())) {
            resolution.setError("授信产品未上架");
            return resolution;
        }
        LocalDateTime now = LocalDateTime.now();
        if (product.getEffectiveDate() != null && product.getEffectiveDate().isAfter(now)) {
            resolution.setError("授信产品尚未生效");
            return resolution;
        }
        if (product.getExpireDate() != null && product.getExpireDate().isBefore(now)) {
            resolution.setError("授信产品已失效");
            return resolution;
        }
        if (StringUtils.isNotBlank(product.getCurrency())
            && StringUtils.notEquals(product.getCurrency(), apply.getCurrency())) {
            resolution.setError("申请币种与产品币种不一致");
            return resolution;
        }
        if (risk == null) {
            resolution.setError("风险结果不存在");
            return resolution;
        }
        BigDecimal suggestAmount = risk.effectiveSuggestAmount();
        if (suggestAmount == null || suggestAmount.signum() <= 0) {
            resolution.setError("风险建议额度缺失或无效");
            return resolution;
        }
        BigDecimal finalAmount = suggestAmount;
        Integer finalTerm = risk.suggestTerm() != null ? risk.suggestTerm() : apply.getApplyTerm();
        if (finalTerm == null || finalTerm <= 0) {
            resolution.setError("批准期限缺失或无效");
            return resolution;
        }
        if (product.getMinAmount() != null && finalAmount.compareTo(product.getMinAmount()) < 0) {
            resolution.setError("批准额度低于产品下限");
            return resolution;
        }
        if (product.getMaxAmount() != null && finalAmount.compareTo(product.getMaxAmount()) > 0) {
            resolution.setError("批准额度超过产品上限");
            return resolution;
        }
        if (product.getMinTerm() != null && finalTerm < product.getMinTerm()) {
            resolution.setError("批准期限低于产品下限");
            return resolution;
        }
        if (product.getMaxTerm() != null && finalTerm > product.getMaxTerm()) {
            resolution.setError("批准期限超过产品上限");
            return resolution;
        }
        if (config != null) {
            if (config.getMinAmount() != null && finalAmount.compareTo(config.getMinAmount()) < 0) {
                resolution.setError("批准额度低于产品风险配置下限");
                return resolution;
            }
            if (config.getMaxAmount() != null && finalAmount.compareTo(config.getMaxAmount()) > 0) {
                resolution.setError("批准额度超过产品风险配置上限");
                return resolution;
            }
            List<Integer> termOptions = parseTermOptions(config.getTermOptionsJson());
            if (!termOptions.isEmpty() && !termOptions.contains(finalTerm)) {
                resolution.setError("批准期限不在产品允许期限档位内");
                return resolution;
            }
        }
        String grade = risk.effectiveRiskGrade();
        BigDecimal tierRate = gradeRate(config, grade);
        BigDecimal suggestedRate = risk.effectiveSuggestRate();
        if (suggestedRate == null && config != null) {
            suggestedRate = config.getBaseRate();
        }
        if (suggestedRate == null && product.getInterestRate() != null) {
            suggestedRate = product.getInterestRate();
        }
        BigDecimal finalRate = tierRate != null ? tierRate : suggestedRate;
        if (finalRate == null || finalRate.signum() < 0) {
            resolution.setError("风险建议利率或最终批准利率缺失");
            return resolution;
        }
        if (config != null) {
            if (config.getMinInterestRate() != null && finalRate.compareTo(config.getMinInterestRate()) < 0) {
                resolution.setError("执行利率低于产品风险配置下限");
                return resolution;
            }
            if (config.getMaxInterestRate() != null && finalRate.compareTo(config.getMaxInterestRate()) > 0) {
                resolution.setError("执行利率高于产品风险配置上限");
                return resolution;
            }
            if (config.getBaseRate() != null && config.getRiskPremiumCap() != null
                && finalRate.compareTo(config.getBaseRate().add(config.getRiskPremiumCap())) > 0) {
                resolution.setError("执行利率超过风险溢价上限");
                return resolution;
            }
        } else {
            if (product.getInterestRate() == null || finalRate.compareTo(product.getInterestRate()) != 0) {
                resolution.setError("批准利率不符合产品利率约束");
                return resolution;
            }
        }
        BigDecimal downPaymentRate = risk.suggestDownPaymentRate();
        BigDecimal downPaymentAmount = risk.suggestDownPaymentAmount();
        if (downPaymentRate == null && downPaymentAmount != null && apply.getApplyAmount() != null
            && apply.getApplyAmount().signum() > 0) {
            downPaymentRate = downPaymentAmount.divide(apply.getApplyAmount(), 6, RoundingMode.HALF_UP);
        }
        if (downPaymentRate == null && apply.getDownPayment() != null && apply.getApplyAmount() != null
            && apply.getApplyAmount().signum() > 0) {
            downPaymentRate = apply.getDownPayment().divide(apply.getApplyAmount(), 6, RoundingMode.HALF_UP);
            downPaymentAmount = apply.getDownPayment();
        }
        if (config != null && config.getMinDownPaymentRate() != null) {
            // 代客分期在风控核准时尚未选择方案，零首付是占位值；先按产品下限形成待客户选择的方案约束。
            if (downPaymentRate == null || downPaymentRate.signum() == 0) {
                downPaymentRate = config.getMinDownPaymentRate();
                downPaymentAmount = null;
            }
            if (downPaymentRate == null || downPaymentRate.compareTo(config.getMinDownPaymentRate()) < 0) {
                resolution.setError("首付比例低于产品下限");
                return resolution;
            }
        }
        String dispositionCode = StringUtils.blankToDefault(risk.primaryDispositionCode(),
            StringUtils.blankToDefault(risk.getRiskResult(), "PASS"));
        String messageKey = StringUtils.blankToDefault(risk.customerMessageKey(),
            "CREDIT_RESULT_" + dispositionCode);
        String repayMethod = StringUtils.blankToDefault(product.getRepayMethod(), "EQUAL_INSTALLMENT");
        LoanContract preview = new LoanContract();
        preview.setPrincipal(finalAmount);
        preview.setLoanTerm(finalTerm);
        preview.setInterestRate(finalRate);
        preview.setRepayMethod(repayMethod);
        preview.setDisburseTime(now);
        RepayPlanResult plan;
        try {
            plan = repayPlanEngine.generate(preview, product.getTaxRate(), product.getFeeRate());
        } catch (RuntimeException exception) {
            resolution.setError("还款计划与CAT重算失败:" + exception.getMessage());
            return resolution;
        }
        BigDecimal monthlyPayment = plan.getSchedules() == null || plan.getSchedules().isEmpty()
            ? plan.getTotalAmount().divide(BigDecimal.valueOf(finalTerm), 2, RoundingMode.HALF_UP)
            : plan.getSchedules().get(0).getRemainAmount();
        BigDecimal dtiRate = null;
        if (config != null && config.getMaxDtiRate() != null && monthlyIncome != null
            && monthlyIncome.signum() > 0) {
            dtiRate = monthlyPayment.divide(monthlyIncome, 6, RoundingMode.HALF_UP);
            if (dtiRate.compareTo(config.getMaxDtiRate()) > 0) {
                resolution.setError("月供收入比超过产品上限");
                return resolution;
            }
        }
        boolean allowedAutomatic = config != null ? "Y".equals(config.getAutoEffectiveFlag())
            : "Y".equals(product.getRiskAutoGrant());
        if (automatic && !allowedAutomatic) {
            resolution.setError("产品未授权风险通过后自动授信生效");
            return resolution;
        }
        resolution.setRiskGrade(grade);
        resolution.setDispositionCode(dispositionCode);
        resolution.setCustomerMessageKey(messageKey);
        resolution.setRiskConfigId(config == null ? null : config.getRiskConfigId());
        resolution.setRiskConfigVersion(config == null ? null : config.getVersionNo());
        resolution.setSuggestAmount(suggestAmount);
        resolution.setSuggestTerm(risk.suggestTerm() != null ? risk.suggestTerm() : apply.getApplyTerm());
        resolution.setSuggestRate(suggestedRate);
        resolution.setFinalAmount(finalAmount);
        resolution.setFinalTerm(finalTerm);
        resolution.setFinalRate(finalRate);
        resolution.setFinalCatRate(plan.getCatRate());
        resolution.setCatCalcVersion(config == null ? "CAT_V1" : StringUtils.blankToDefault(config.getCatCalcVersion(),
            "CAT_V1"));
        resolution.setMonthlyPayment(monthlyPayment);
        resolution.setDtiRate(dtiRate);
        resolution.setDownPaymentRate(downPaymentRate);
        resolution.setDownPaymentAmount(downPaymentAmount != null ? downPaymentAmount
            : downPaymentRate == null ? null : apply.getApplyAmount() == null ? null
            : apply.getApplyAmount().multiply(downPaymentRate).setScale(2, RoundingMode.HALF_UP));
        resolution.setEarliestDisburseTime(risk.effectiveEarliestDisburseTime());
        resolution.setAutoEffective(automatic && allowedAutomatic);
        resolution.setSaleTrialFlag("APPROVE_LOW_AMOUNT".equals(dispositionCode) ? "Y" : "N");
        resolution.setRepayPlanResult(plan);
        return resolution;
    }

    private BigDecimal gradeRate(CreditProductRiskConfig config, String grade) {
        if (config == null || StringUtils.isBlank(config.getRiskGradeRatesJson())
            || StringUtils.isBlank(grade)) {
            return null;
        }
        try {
            Map<String, Object> grades = jsonMapper.readValue(config.getRiskGradeRatesJson(),
                new TypeReference<>() {
                });
            if (grades == null) {
                return null;
            }
            Object rate = grades.get(grade);
            return rate == null ? null : new BigDecimal(rate.toString());
        } catch (RuntimeException exception) {
            return null;
        }
    }

    private List<Integer> parseTermOptions(String termOptionsJson) {
        if (StringUtils.isBlank(termOptionsJson)) {
            return List.of();
        }
        try {
            List<Integer> terms = jsonMapper.readValue(termOptionsJson, new TypeReference<>() {
            });
            return terms == null ? List.of() : terms;
        } catch (RuntimeException exception) {
            return List.of();
        }
    }

    /**
     * 校验建议及最终批准值。
     *
     * @return null表示通过，否则为可审计的失败原因
     */
    public String validate(CreditApply apply, CreditProduct product, RiskResult risk,
                           BigDecimal approveAmount, Integer approveTerm, BigDecimal approveRate,
                           boolean automatic) {
        if (product == null) {
            return "授信产品不存在";
        }
        if (StringUtils.notEquals(ProductStatusEnum.ON_SHELF.getCode(), product.getBizStatus())) {
            return "授信产品未上架";
        }
        LocalDateTime now = LocalDateTime.now();
        if (product.getEffectiveDate() != null && product.getEffectiveDate().isAfter(now)) {
            return "授信产品尚未生效";
        }
        if (product.getExpireDate() != null && product.getExpireDate().isBefore(now)) {
            return "授信产品已失效";
        }
        if (StringUtils.isNotBlank(product.getCurrency())
            && StringUtils.notEquals(product.getCurrency(), apply.getCurrency())) {
            return "申请币种与产品币种不一致";
        }
        if (risk.getSuggestAmount() == null || risk.getSuggestAmount().signum() <= 0) {
            return "风险建议额度缺失或无效";
        }
        if (approveAmount == null || approveAmount.signum() <= 0) {
            return "最终批准额度缺失或无效";
        }
        if (product.getMinAmount() != null && approveAmount.compareTo(product.getMinAmount()) < 0) {
            return "批准额度低于产品下限";
        }
        if (product.getMaxAmount() != null && approveAmount.compareTo(product.getMaxAmount()) > 0) {
            return "批准额度超过产品上限";
        }
        if (approveTerm == null || approveTerm <= 0) {
            return "批准期限缺失或无效";
        }
        if (product.getMinTerm() != null && approveTerm < product.getMinTerm()) {
            return "批准期限低于产品下限";
        }
        if (product.getMaxTerm() != null && approveTerm > product.getMaxTerm()) {
            return "批准期限超过产品上限";
        }
        if (risk.getRate() == null || risk.getRate().signum() < 0 || approveRate == null) {
            return "风险建议利率或最终批准利率缺失";
        }
        if (product.getInterestRate() == null || approveRate.compareTo(product.getInterestRate()) != 0) {
            return "批准利率不符合产品利率约束";
        }
        if (automatic && !"Y".equals(product.getRiskAutoGrant())) {
            return "产品未授权风险通过后自动授信生效";
        }
        return null;
    }
}
