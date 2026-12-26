package com.folypay.risk.core.variable;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 现金消费贷与消费分期首批核心变量定义、变量集口径及离线窗口配置。
 */
public final class CoreVariableCatalog {

    /** 现金消费贷产品类型。 */
    public static final String PRODUCT_CASH = "CASH";
    /** 消费分期产品类型。 */
    public static final String PRODUCT_INSTALLMENT = "INSTALLMENT";
    /** 现金消费贷核心变量集编码。 */
    public static final String CASH_SET_CODE = "CORE_CASH_LOAN_VARIABLES";
    /** 消费分期核心变量集编码。 */
    public static final String INSTALLMENT_SET_CODE = "CORE_INSTALLMENT_VARIABLES";
    /** 首批核心变量版本号。 */
    public static final String INITIAL_VERSION = "V1";

    private static final Map<String, CoreVariableDefinition> DEFINITIONS = definitions();

    private CoreVariableCatalog() {
    }

    public static CoreVariableDefinition definition(String variableCode) {
        CoreVariableDefinition definition = DEFINITIONS.get(variableCode);
        if (definition == null) {
            throw new IllegalArgumentException("未知核心变量: " + variableCode);
        }
        return definition;
    }

    public static Map<String, CoreVariableDefinition> all() {
        return DEFINITIONS;
    }

    public static List<CoreVariableDefinition> forProduct(String productType) {
        return productCodes(productType).stream().map(DEFINITIONS::get).toList();
    }

    public static List<String> productCodes(String productType) {
        return switch (productType == null ? "" : productType.toUpperCase()) {
            case PRODUCT_CASH -> List.of(
                "monthlyDebt", "monthlyIncome",
                "recent_apply_count_7d", "recent_apply_count_30d", "recent_apply_amount_30d",
                "debt_to_income_ratio",
                "bureau_score", "blacklist_hit", "device_risk_score", "multi_institution_count_30d");
            case PRODUCT_INSTALLMENT -> List.of(
                "monthlyDebt", "monthlyIncome", "monthlyInstallment",
                "recent_apply_count_30d", "recent_apply_count_90d", "recent_apply_amount_30d",
                "recent_apply_avg_per_day_30d", "debt_to_income_ratio", "installment_income_ratio",
                "bureau_score", "blacklist_hit", "device_risk_score", "multi_institution_count_30d");
            default -> throw new IllegalArgumentException("不支持的核心变量产品类型: " + productType);
        };
    }

    public static String setCode(String productType) {
        return switch (productType == null ? "" : productType.toUpperCase()) {
            case PRODUCT_CASH -> CASH_SET_CODE;
            case PRODUCT_INSTALLMENT -> INSTALLMENT_SET_CODE;
            default -> throw new IllegalArgumentException("不支持的核心变量产品类型: " + productType);
        };
    }

    public static String setCodeOfVariable(String variableCode, String productType) {
        String code = setCode(productType);
        return code;
    }

    private static Map<String, CoreVariableDefinition> definitions() {
        Map<String, CoreVariableDefinition> map = new LinkedHashMap<>();
        add(map, context("monthlyDebt", "月供负债", "客户月度应还款总额", 2));
        add(map, context("monthlyIncome", "月收入", "客户月度可验证收入", 2));
        add(map, context("monthlyInstallment", "分期月供", "消费分期申请对应月供金额", 2));
        add(map, sharedContext("applyAmount", "申请金额", "本次授信申请金额", 2));
        add(map, sharedContext("riskAmountLimit", "风险额度上限", "本次申请可批准的额度上限", 2));
        add(map, sharedContext("baseRate", "基础利率", "产品基础年化利率", 6));
        add(map, sharedContext("riskPremium", "风险溢价", "风险定价附加溢价", 6));
        add(map, new CoreVariableDefinition("productType", "产品类型", "授信产品类型（CASH/INSTALLMENT）",
            "STRING", "CONTEXT", "REQUEST", "{}", "NONE", 0, "NONE", 0, 0, null, List.of(), "FAIL",
            Set.of(), null));
        add(map, offlineWindow("recent_apply_count_7d", "近7天申请次数", "近7天客户提交的申请次数",
            "NUMBER", 0, 0, FeatureWindowSpec.Statistic.COUNT, Duration.ofDays(7), Duration.ofDays(30), "FIXED", 7, "DAY"));
        add(map, offlineWindow("recent_apply_count_30d", "近30天申请次数", "近30天客户提交的申请次数",
            "NUMBER", 0, 0, FeatureWindowSpec.Statistic.COUNT, Duration.ofDays(30), Duration.ofDays(30), "FIXED", 30, "DAY"));
        add(map, offlineWindow("recent_apply_count_90d", "近90天申请次数", "近90天客户提交的申请次数",
            "NUMBER", 0, 0, FeatureWindowSpec.Statistic.COUNT, Duration.ofDays(90), Duration.ofDays(90), "FIXED", 90, "DAY"));
        add(map, offlineWindow("recent_apply_amount_30d", "近30天申请金额", "近30天客户提交的申请金额合计",
            "DECIMAL", 18, 2, FeatureWindowSpec.Statistic.SUM, Duration.ofDays(30), Duration.ofDays(30), "FIXED", 30, "DAY"));
        add(map, new CoreVariableDefinition("recent_apply_avg_per_day_30d", "近30天日均申请次数",
            "近30天日均申请次数（按30天归一化）", "NUMBER", "DERIVED", "recent_apply_count_30d",
            "{\"dependencies\":[\"recent_apply_count_30d\"],\"expression\":{\"operator\":\"DIVIDE\","
                + "\"left\":{\"reference\":\"recent_apply_count_30d\"},\"right\":{\"constant\":30}}}",
            "NONE", 0, "NONE", 0, 6, null, List.of("recent_apply_count_30d"), "FAIL",
            Set.of(PRODUCT_INSTALLMENT), null));
        add(map, ratio("debt_to_income_ratio", "月供收入比", "月供负债与月收入比率",
            List.of("monthlyDebt", "monthlyIncome"), Set.of(PRODUCT_CASH, PRODUCT_INSTALLMENT)));
        add(map, ratio("installment_income_ratio", "分期月供收入比", "分期月供与月收入比率",
            List.of("monthlyInstallment", "monthlyIncome"), Set.of(PRODUCT_INSTALLMENT)));
        add(map, external("bureau_score", "信用报告评分", "Buró de Crédito 信用报告评分",
            "NUMBER", "BUREAU_CREDIT_REPORT", "{\"sourceField\":\"score\"}"));
        add(map, external("blacklist_hit", "黑名单命中", "外部黑名单/名单是否命中",
            "BOOLEAN", "BLACKLIST_QUERY", "{\"sourceField\":\"hit\"}"));
        add(map, external("device_risk_score", "设备风险评分", "设备指纹风险评分",
            "NUMBER", "DEVICE_FINGERPRINT_QUERY", "{\"sourceField\":\"riskScore\"}"));
        add(map, external("multi_institution_count_30d", "近30天多头机构数", "近30天多头借贷机构数",
            "NUMBER", "MULTI_BORROWING_QUERY", "{\"sourceField\":\"institutionCount\"}"));
        return Map.copyOf(map);
    }

    private static void add(Map<String, CoreVariableDefinition> map, CoreVariableDefinition definition) {
        map.put(definition.variableCode(), definition);
    }

    private static CoreVariableDefinition context(String code, String name, String definition, int scale) {
        return new CoreVariableDefinition(code, name, definition, "NUMBER", "CONTEXT", "REQUEST", "{}",
            "NONE", 0, "NONE", 18, scale, null, List.of(), "FAIL",
            Set.of(PRODUCT_CASH, PRODUCT_INSTALLMENT), null);
    }

    private static CoreVariableDefinition sharedContext(String code, String name, String definition, int scale) {
        return new CoreVariableDefinition(code, name, definition, "NUMBER", "CONTEXT", "REQUEST", "{}",
            "NONE", 0, "NONE", 18, scale, null, List.of(), "FAIL", Set.of(), null);
    }

    private static CoreVariableDefinition offlineWindow(String code, String name, String definition, String dataType,
                                                        int precision, int scale, FeatureWindowSpec.Statistic statistic,
                                                        Duration window, Duration baseline, String windowType,
                                                        int windowValue, String windowUnit) {
        String calcLogic = "{\"function\":\"WINDOW_" + statistic.name() + "\",\"factType\":\"APPLICATION\","
            + "\"windowDays\":" + window.toDays() + ",\"baselineDays\":" + baseline.toDays() + "}";
        FeatureWindowSpec spec = new FeatureWindowSpec(code, INITIAL_VERSION, "APPLICATION", statistic,
            window, baseline, 4);
        return new CoreVariableDefinition(code, name, definition, dataType, "OFFLINE", "risk_feature_fact",
            calcLogic, windowType, windowValue, windowUnit, precision, scale, null, List.of(), "FAIL",
            Set.of(PRODUCT_CASH, PRODUCT_INSTALLMENT), spec);
    }

    private static CoreVariableDefinition ratio(String code, String name, String definition,
                                                List<String> dependencies, Set<String> products) {
        String args = String.join(",", dependencies.stream()
            .map(dep -> "{\"reference\":\"" + dep + "\"}").toList());
        String calcLogic = "{\"dependencies\":[\"" + String.join("\",\"", dependencies)
            + "\"],\"expression\":{\"function\":\"RATIO\",\"arguments\":[" + args
            + "],\"options\":{\"scale\":6}}}";
        return new CoreVariableDefinition(code, name, definition, "NUMBER", "DERIVED", code, calcLogic,
            "NONE", 0, "NONE", 18, 6, new BigDecimal("100"), dependencies, "FAIL", products, null);
    }

    private static CoreVariableDefinition external(String code, String name, String definition, String dataType,
                                                   String sourceCode, String calcLogic) {
        return new CoreVariableDefinition(code, name, definition, dataType, "EXTERNAL", sourceCode, calcLogic,
            "NONE", 0, "NONE", 18, 6, new BigDecimal("100"), List.of(), "FAIL",
            Set.of(PRODUCT_CASH, PRODUCT_INSTALLMENT), null);
    }

    /**
     * 核心变量定义。
     */
    public record CoreVariableDefinition(
        String variableCode,
        String variableName,
        String businessDefinition,
        String dataType,
        String sourceType,
        String sourceCode,
        String calcLogic,
        String windowType,
        Integer windowValue,
        String windowUnit,
        Integer numericPrecision,
        Integer numericScale,
        BigDecimal consistencyTolerance,
        List<String> dependencies,
        String missingPolicy,
        Set<String> productTypes,
        FeatureWindowSpec windowSpec
    ) {
        public CoreVariableDefinition {
            dependencies = dependencies == null ? List.of() : List.copyOf(dependencies);
            productTypes = productTypes == null ? Set.of() : Set.copyOf(productTypes);
            consistencyTolerance = consistencyTolerance == null ? BigDecimal.ZERO : consistencyTolerance;
        }

        public boolean offlineComputable() {
            return "OFFLINE".equals(sourceType) || "DERIVED".equals(sourceType) || "CONTEXT".equals(sourceType);
        }
    }
}
