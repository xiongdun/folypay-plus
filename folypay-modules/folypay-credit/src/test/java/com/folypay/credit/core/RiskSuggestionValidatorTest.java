package com.folypay.credit.core;

import com.folypay.credit.domain.CreditApply;
import com.folypay.credit.domain.CreditProduct;
import com.folypay.credit.domain.CreditProductRiskConfig;
import com.folypay.risk.api.domain.RemoteRiskDisposition;
import com.folypay.risk.api.domain.RemoteRiskSuggestion;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

@DisplayName("风险建议校验：定价区间、等级档位、首付/DTI约束与CAT重算")
class RiskSuggestionValidatorTest {

    private final RiskSuggestionValidator validator = new RiskSuggestionValidator(new RepayPlanEngine());
    private CreditApply apply;
    private CreditProduct product;
    private CreditProductRiskConfig config;

    @BeforeEach
    void setUp() {
        apply = new CreditApply();
        apply.setApplyId(1L);
        apply.setApplyAmount(new BigDecimal("5000"));
        apply.setApplyTerm(12);
        apply.setCurrency("MXN");
        apply.setDownPayment(new BigDecimal("500"));

        product = new CreditProduct();
        product.setProductId(10L);
        product.setProductType("INSTALLMENT");
        product.setBizStatus("ON_SHELF");
        product.setCurrency("MXN");
        product.setMinAmount(new BigDecimal("500"));
        product.setMaxAmount(new BigDecimal("50000"));
        product.setMinTerm(3);
        product.setMaxTerm(24);
        product.setInterestRate(new BigDecimal("0.32"));
        product.setCatRate(new BigDecimal("0.35"));
        product.setTaxRate(new BigDecimal("0.16"));
        product.setFeeRate(new BigDecimal("0.02"));
        product.setRepayMethod("EQUAL_INSTALLMENT");
        product.setRiskAutoGrant("Y");

        config = new CreditProductRiskConfig();
        config.setRiskConfigId(88L);
        config.setProductId(10L);
        config.setVersionNo(2);
        config.setBaseRate(new BigDecimal("0.32"));
        config.setMinInterestRate(new BigDecimal("0.20"));
        config.setMaxInterestRate(new BigDecimal("0.45"));
        config.setRiskPremiumCap(new BigDecimal("0.15"));
        config.setRiskGradeRatesJson("{\"A\":0.30,\"B\":0.38}");
        config.setCatCalcVersion("CAT_V2");
        config.setMinAmount(new BigDecimal("500"));
        config.setMaxAmount(new BigDecimal("20000"));
        config.setTrialMinAmount(new BigDecimal("300"));
        config.setTermOptionsJson("[6,12]");
        config.setMinDownPaymentRate(new BigDecimal("0.10"));
        config.setMaxDtiRate(new BigDecimal("0.40"));
        config.setAutoEffectiveFlag("Y");
    }

    @Test
    @DisplayName("风险等级匹配档位形成差异化执行利率并重算CAT、费用与还款预览")
    void shouldApplyGradeRateAndRecalculateCat() {
        RiskResult gradeA = risk("A", new BigDecimal("0.42"), new BigDecimal("4000"), 12,
            "APPROVE_LOW_AMOUNT", "MSG_LOW_AMOUNT");
        RiskResult gradeB = risk("B", new BigDecimal("0.42"), new BigDecimal("4000"), 12,
            "REDUCE_LIMIT", "MSG_REDUCE");

        RiskSuggestionResolution a = validator.resolve(apply, product, config, gradeA, true, new BigDecimal("10000"));
        RiskSuggestionResolution b = validator.resolve(apply, product, config, gradeB, true, new BigDecimal("10000"));

        assertAll(
            () -> assertTrue(a.passed()),
            () -> assertTrue(b.passed()),
            () -> assertEquals("A", a.getRiskGrade()),
            () -> assertEquals("APPROVE_LOW_AMOUNT", a.getDispositionCode()),
            () -> assertEquals("MSG_LOW_AMOUNT", a.getCustomerMessageKey()),
            () -> assertEquals(88L, a.getRiskConfigId()),
            () -> assertEquals(2, a.getRiskConfigVersion()),
            () -> assertEquals(0, new BigDecimal("0.30").compareTo(a.getFinalRate())),
            () -> assertEquals(0, new BigDecimal("0.42").compareTo(a.getSuggestRate())),
            () -> assertEquals(0, new BigDecimal("0.38").compareTo(b.getFinalRate())),
            () -> assertEquals(0, new BigDecimal("4000").compareTo(a.getFinalAmount())),
            () -> assertEquals(12, a.getFinalTerm()),
            () -> assertEquals("CAT_V2", a.getCatCalcVersion()),
            () -> assertEquals("Y", a.getSaleTrialFlag()),
            () -> assertNotNull(a.getFinalCatRate()),
            () -> assertTrue(a.getFinalCatRate().compareTo(BigDecimal.ZERO) > 0),
            () -> assertTrue(b.getFinalCatRate().compareTo(a.getFinalCatRate()) > 0),
            () -> assertNotNull(a.getRepayPlanResult()),
            () -> assertEquals(12, a.getRepayPlanResult().getSchedules().size()),
            () -> assertTrue(a.getRepayPlanResult().getTotalFee().compareTo(BigDecimal.ZERO) > 0),
            () -> assertTrue(a.getRepayPlanResult().getTotalTax().compareTo(BigDecimal.ZERO) > 0),
            () -> assertTrue(a.getMonthlyPayment().compareTo(BigDecimal.ZERO) > 0),
            () -> assertEquals(0, new BigDecimal("0.10").compareTo(a.getDownPaymentRate())),
            () -> assertTrue(a.getDtiRate().compareTo(new BigDecimal("0.40")) <= 0)
        );
    }

    @Test
    @DisplayName("执行利率超出区间、低于下限、超过风险溢价上限时拒绝自动生效")
    void shouldRejectRateOutOfRange() {
        RiskResult tooHigh = risk("C", new BigDecimal("0.50"), new BigDecimal("4000"), 12, "PASS", "MSG_PASS");
        RiskResult tooLow = risk("C", new BigDecimal("0.10"), new BigDecimal("4000"), 12, "PASS", "MSG_PASS");
        config.setRiskPremiumCap(new BigDecimal("0.05"));
        RiskResult premiumExceeded = risk("C", new BigDecimal("0.42"), new BigDecimal("4000"), 12, "PASS",
            "MSG_PASS");

        assertAll(
            () -> assertEquals("执行利率高于产品风险配置上限",
                validator.resolve(apply, product, config, tooHigh, true).getError()),
            () -> assertEquals("执行利率低于产品风险配置下限",
                validator.resolve(apply, product, config, tooLow, true).getError()),
            () -> assertEquals("执行利率超过风险溢价上限",
                validator.resolve(apply, product, config, premiumExceeded, true).getError())
        );
    }

    @Test
    @DisplayName("首付比例不足、月供收入比超限、期限不在档位与未授权自动生效均被拒绝")
    void shouldRejectDownPaymentDtiTermAndAutoEffective() {
        apply.setDownPayment(new BigDecimal("100"));
        RiskResult normal = risk("C", new BigDecimal("0.30"), new BigDecimal("4000"), 12, "PASS", "MSG_PASS");

        assertEquals("首付比例低于产品下限",
            validator.resolve(apply, product, config, normal, true, new BigDecimal("10000")).getError());

        apply.setDownPayment(new BigDecimal("500"));
        assertAll(
            () -> assertEquals("月供收入比超过产品上限",
                validator.resolve(apply, product, config, normal, true, new BigDecimal("1000")).getError()),
            () -> assertEquals("批准期限不在产品允许期限档位内",
                validator.resolve(apply, product, config,
                    risk("C", new BigDecimal("0.30"), new BigDecimal("4000"), 9, "PASS", "MSG_PASS"),
                    true).getError()),
            () -> assertTrue(validator.resolve(apply, product, config, normal, true,
                new BigDecimal("10000")).passed())
        );
        config.setMaxDtiRate(null);
        config.setAutoEffectiveFlag("N");
        assertEquals("产品未授权风险通过后自动授信生效",
            validator.resolve(apply, product, config, normal, true).getError());
        assertTrue(validator.resolve(apply, product, config, normal, false).passed());
    }

    @Test
    @DisplayName("方案选择前零首付占位按产品下限形成待选择方案约束")
    void shouldDefaultUnselectedDownPaymentToProductMinimum() {
        apply.setDownPayment(BigDecimal.ZERO);
        RiskResult normal = risk("A", new BigDecimal("0.32"), new BigDecimal("5000"), 12, "PASS", "MSG_PASS");

        RiskSuggestionResolution resolution = validator.resolve(apply, product, config, normal, true,
            new BigDecimal("10000"));

        assertAll(
            () -> assertTrue(resolution.passed(), resolution.getError()),
            () -> assertEquals(0, new BigDecimal("0.10").compareTo(resolution.getDownPaymentRate())),
            () -> assertEquals(0, new BigDecimal("500.00").compareTo(resolution.getDownPaymentAmount()))
        );
    }

    private RiskResult risk(String grade, BigDecimal rate, BigDecimal amount, Integer term,
                            String dispositionCode, String messageKey) {
        RiskResult risk = new RiskResult();
        risk.setRiskResult("PASS");
        risk.setFinalFlag(true);
        risk.setGrade(grade);
        RemoteRiskSuggestion suggestion = new RemoteRiskSuggestion();
        suggestion.setAmount(amount);
        suggestion.setTerm(term);
        suggestion.setRate(rate);
        suggestion.setRiskGrade(grade);
        risk.setSuggestion(suggestion);
        RemoteRiskDisposition disposition = new RemoteRiskDisposition();
        disposition.setCode(dispositionCode);
        disposition.setPriority(1);
        disposition.setParameters(Map.of("earliestDisburseTime", "2026-12-30T10:00:00"));
        risk.setDispositions(List.of(disposition));
        risk.setExtensions(Map.of("customerMessageKey", messageKey));
        return risk;
    }
}
