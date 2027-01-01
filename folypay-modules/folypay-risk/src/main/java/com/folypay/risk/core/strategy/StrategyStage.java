package com.folypay.risk.core.strategy;

import java.util.List;
import java.util.Locale;

/**
 * 策略阶段声明。阶段按声明顺序执行，除首个阶段外可声明基于更早阶段结论的进入门控。
 *
 * @param code            阶段编码，策略内唯一
 * @param gateFromStage   门控引用的更早阶段编码，可为空
 * @param allowedVerdicts 允许进入本阶段的门控阶段结论集合
 */
public record StrategyStage(String code, String gateFromStage, List<String> allowedVerdicts) {

    public StrategyStage {
        code = normalize(code);
        gateFromStage = normalize(gateFromStage);
        allowedVerdicts = allowedVerdicts == null ? List.of() : allowedVerdicts.stream()
            .filter(value -> value != null && !value.isBlank())
            .map(StrategyStage::normalize)
            .distinct()
            .sorted()
            .toList();
    }

    /**
     * 创建无门控的阶段声明。
     *
     * @param code 阶段编码
     * @return 阶段声明
     */
    public static StrategyStage of(String code) {
        return new StrategyStage(code, null, List.of());
    }

    /**
     * 创建带结论门控的阶段声明。
     *
     * @param code            阶段编码
     * @param gateFromStage   引用的更早阶段编码
     * @param allowedVerdicts 允许进入的阶段结论
     * @return 阶段声明
     */
    public static StrategyStage gated(String code, String gateFromStage, List<String> allowedVerdicts) {
        return new StrategyStage(code, gateFromStage, allowedVerdicts);
    }

    /** 是否存在进入门控。 */
    public boolean hasGate() {
        return gateFromStage != null;
    }

    private static String normalize(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed.toUpperCase(Locale.ROOT);
    }
}
