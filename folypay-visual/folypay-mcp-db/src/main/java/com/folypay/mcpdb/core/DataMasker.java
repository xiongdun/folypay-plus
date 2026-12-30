package com.folypay.mcpdb.core;

import com.folypay.common.sensitive.core.SensitiveStrategy;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * 按列名对查询结果进行脱敏，复用 {@link SensitiveStrategy}
 *
 * @author xiongdun
 * @since 2026/12/29
 */
public class DataMasker {

    private static final Set<String> CHINESE_NAME_COLUMNS = Set.of("realname", "custname", "customername");

    private final Map<String, SensitiveStrategy> extraRules;

    /**
     * 构造脱敏器
     *
     * @param extraRules 额外规则：列名 -> SensitiveStrategy 枚举名
     * @author xiongdun
     * @since 2026/12/29
     */
    public DataMasker(Map<String, String> extraRules) {
        this.extraRules = new LinkedHashMap<>();
        if (extraRules == null) {
            return;
        }
        extraRules.forEach((column, strategyName) -> {
            if (column == null || column.isBlank() || strategyName == null || strategyName.isBlank()) {
                return;
            }
            try {
                this.extraRules.put(normalize(column), SensitiveStrategy.valueOf(strategyName.trim().toUpperCase(Locale.ROOT)));
            } catch (IllegalArgumentException e) {
                throw new IllegalStateException("无效的脱敏策略: " + strategyName + "（列 " + column + "）", e);
            }
        });
    }

    /**
     * 查询列名对应的脱敏策略
     *
     * @param column 列名
     * @return 脱敏策略
     * @author xiongdun
     * @since 2026/12/29
     */
    public Optional<SensitiveStrategy> strategyFor(String column) {
        if (column == null || column.isBlank()) {
            return Optional.empty();
        }
        String key = normalize(column);
        SensitiveStrategy configured = extraRules.get(key);
        if (configured != null) {
            return Optional.of(configured);
        }
        return Optional.ofNullable(builtInStrategy(key));
    }

    /**
     * 对单元格值脱敏
     *
     * @param column 列名
     * @param value  原始值
     * @return 脱敏后的值，未命中的列返回原值
     * @author xiongdun
     * @since 2026/12/29
     */
    public Object mask(String column, Object value) {
        if (value == null) {
            return null;
        }
        Optional<SensitiveStrategy> strategy = strategyFor(column);
        if (strategy.isEmpty()) {
            return value;
        }
        if (value instanceof byte[]) {
            return "***";
        }
        return strategy.get().desensitizer().apply(String.valueOf(value));
    }

    /**
     * 内置脱敏规则匹配
     *
     * @param key 归一化列名
     * @return 脱敏策略
     * @author xiongdun
     * @since 2026/12/29
     */
    private SensitiveStrategy builtInStrategy(String key) {
        if (key.contains("phone") || key.contains("mobile") || key.equals("tel")) {
            return SensitiveStrategy.PHONE;
        }
        if (key.contains("idcard") || key.contains("certno") || key.equals("idno") || key.equals("idnumber")) {
            return SensitiveStrategy.ID_CARD;
        }
        if (key.contains("bankcard") || key.contains("cardno") || key.contains("accountno") || key.contains("bankaccount")) {
            return SensitiveStrategy.BANK_CARD;
        }
        if (key.contains("password") || key.contains("passwd") || key.equals("pwd")) {
            return SensitiveStrategy.PASSWORD;
        }
        if (key.contains("token") || key.contains("secret") || key.contains("privatekey")
            || key.contains("accesskey") || key.contains("apikey")) {
            return SensitiveStrategy.MASK_HIGH_SECURITY;
        }
        if (key.contains("email")) {
            return SensitiveStrategy.EMAIL;
        }
        if (CHINESE_NAME_COLUMNS.contains(key)) {
            return SensitiveStrategy.CHINESE_NAME;
        }
        return null;
    }

    /**
     * 归一化列名：转小写并移除下划线等非字母数字字符
     *
     * @param column 列名
     * @return 归一化列名
     * @author xiongdun
     * @since 2026/12/29
     */
    static String normalize(String column) {
        return column.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]", "");
    }
}
