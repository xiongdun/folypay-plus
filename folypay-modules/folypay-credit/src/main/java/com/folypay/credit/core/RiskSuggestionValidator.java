package com.folypay.credit.core;

import com.folypay.common.core.utils.StringUtils;
import com.folypay.credit.domain.CreditApply;
import com.folypay.credit.domain.CreditProduct;
import com.folypay.credit.enums.ProductStatusEnum;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 风险额度、期限、定价建议的 credit 产品约束校验。
 *
 * @author xiongdun
 * @since 2026/12/15
 */
@Component
public class RiskSuggestionValidator {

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
