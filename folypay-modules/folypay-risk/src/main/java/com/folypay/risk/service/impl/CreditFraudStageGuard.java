package com.folypay.risk.service.impl;

import com.folypay.common.core.exception.ServiceException;
import com.folypay.risk.core.strategy.FraudScriptCatalog;
import com.folypay.risk.core.strategy.StrategyDefinition;
import com.folypay.risk.core.strategy.StrategyDefinitionCodec;
import com.folypay.risk.core.strategy.StrategyStage;
import com.folypay.risk.domain.RiskStrategy;
import com.folypay.risk.domain.RiskStrategyVersion;

/**
 * 授信策略反欺诈阶段发布保护：开启后仅允许含 FRAUD 阶段及其 PASS 门控的 CREDIT 版本
 * 进入审批/激活/回滚链路，并禁止独立 FRAUD 场景在线发布。
 */
final class CreditFraudStageGuard {

    private static final StrategyDefinitionCodec CODEC = new StrategyDefinitionCodec();

    private CreditFraudStageGuard() {
    }

    static void assertVersionAllowed(boolean enabled, RiskStrategy strategy, RiskStrategyVersion version,
                                     String operation) {
        if (!enabled) {
            return;
        }
        if (strategy == null || version == null) {
            throw new ServiceException("策略主档或版本不存在，禁止" + operation);
        }
        String sceneCode = strategy.getSceneCode();
        if (FraudScriptCatalog.SCENE_CODE.equalsIgnoreCase(sceneCode)) {
            throw new ServiceException("独立FRAUD场景已并入授信策略，禁止" + operation + ": "
                + strategy.getStrategyCode() + "/" + version.getVersionNo());
        }
        if (!"CREDIT".equalsIgnoreCase(sceneCode)) {
            return;
        }
        StrategyDefinition definition;
        try {
            definition = CODEC.parse(version.getDefinitionJson());
        } catch (RuntimeException exception) {
            throw new ServiceException("授信策略定义无法解析，缺少反欺诈阶段，禁止" + operation + ": "
                + version.getVersionNo(), exception);
        }
        boolean hasFraudStage = definition.stages().stream()
            .anyMatch(stage -> FraudScriptCatalog.STAGE_CODE.equals(stage.code()));
        boolean gatedToCredit = definition.stages().stream()
            .anyMatch(stage -> stage.hasGate()
                && FraudScriptCatalog.STAGE_CODE.equals(stage.gateFromStage())
                && stage.allowedVerdicts().contains("PASS"));
        if (!hasFraudStage || !gatedToCredit) {
            throw new ServiceException("授信策略版本缺少反欺诈阶段或FRAUD->PASS门控，禁止" + operation + ": "
                + strategy.getStrategyCode() + "/" + version.getVersionNo());
        }
    }

    static void assertReleaseAllowed(boolean enabled, RiskStrategy strategy, RiskStrategyVersion version,
                                     String releaseMode, String operation) {
        if (!enabled) {
            return;
        }
        if (strategy == null || version == null) {
            throw new ServiceException("策略主档或版本不存在，禁止" + operation);
        }
        if (FraudScriptCatalog.SCENE_CODE.equalsIgnoreCase(strategy.getSceneCode())
            && "ONLINE".equalsIgnoreCase(releaseMode)) {
            throw new ServiceException("独立FRAUD场景已下线，禁止在线发布: "
                + strategy.getStrategyCode() + "/" + version.getVersionNo());
        }
        if ("CREDIT".equalsIgnoreCase(strategy.getSceneCode())) {
            assertVersionAllowed(true, strategy, version, operation);
        }
    }
}
