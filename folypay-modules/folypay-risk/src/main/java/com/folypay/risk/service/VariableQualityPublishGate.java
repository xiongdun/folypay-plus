package com.folypay.risk.service;

import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.core.utils.StringUtils;
import com.folypay.risk.core.strategy.CompiledStrategy;
import com.folypay.risk.core.strategy.StrategyDependencyValidator;
import com.folypay.risk.core.strategy.StrategyValidationException;
import com.folypay.risk.core.variable.VariableQualityGateException;
import com.folypay.risk.core.variable.VariableQualityReport;
import com.folypay.risk.core.variable.VariableQualityReleaseGate;
import com.folypay.risk.domain.RiskVariableSet;
import com.folypay.risk.domain.RiskVariableSetItem;
import com.folypay.risk.domain.RiskVariableVersion;
import com.folypay.risk.mapper.RiskVariableSetItemMapper;
import com.folypay.risk.mapper.RiskVariableSetMapper;
import com.folypay.risk.mapper.RiskVariableVersionMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * 策略/模型发布变量质量门禁：检查固定变量集中每个变量版本的最新质量报告，越界时阻止发布并展示差异样本。
 */
@Component
public class VariableQualityPublishGate {

    private final RiskVariableSetMapper variableSetMapper;
    private final RiskVariableSetItemMapper variableSetItemMapper;
    private final RiskVariableVersionMapper variableVersionMapper;
    private final VariableQualityReleaseGate releaseGate;
    private final JsonMapper jsonMapper;
    private final StrategyDependencyValidator dependencyValidator;

    public VariableQualityPublishGate(RiskVariableSetMapper variableSetMapper,
                                      RiskVariableSetItemMapper variableSetItemMapper,
                                      RiskVariableVersionMapper variableVersionMapper,
                                      VariableQualityReleaseGate releaseGate,
                                      JsonMapper jsonMapper) {
        this(variableSetMapper, variableSetItemMapper, variableVersionMapper, releaseGate, jsonMapper, null);
    }

    @Autowired
    public VariableQualityPublishGate(RiskVariableSetMapper variableSetMapper,
                                      RiskVariableSetItemMapper variableSetItemMapper,
                                      RiskVariableVersionMapper variableVersionMapper,
                                      VariableQualityReleaseGate releaseGate,
                                      JsonMapper jsonMapper,
                                      StrategyDependencyValidator dependencyValidator) {
        this.variableSetMapper = variableSetMapper;
        this.variableSetItemMapper = variableSetItemMapper;
        this.variableVersionMapper = variableVersionMapper;
        this.releaseGate = releaseGate;
        this.jsonMapper = jsonMapper;
        this.dependencyValidator = dependencyValidator;
    }

    /**
     * 校验固定变量集质量门禁，并核对策略全部阶段节点引用的变量、名单与已批准模型版本。
     *
     * @param strategy           已编译策略
     * @param variableSetId      策略固定的变量集ID
     * @param variableSetVersion 策略固定的变量集版本号
     */
    public void assertPublishable(CompiledStrategy strategy, Long variableSetId, String variableSetVersion) {
        assertPublishable(variableSetId, variableSetVersion);
        if (strategy == null) {
            return;
        }
        if (dependencyValidator == null) {
            throw new ServiceException("策略发布未配置依赖校验器，禁止跳过阶段依赖与模型版本检查");
        }
        try {
            dependencyValidator.validate(strategy, variableSetId, variableSetVersion);
        } catch (StrategyValidationException exception) {
            throw new ServiceException("策略阶段依赖校验未通过: " + exception.getMessage(), exception);
        }
    }

    /**
     * 校验固定变量集下全部变量版本质量门禁。
     *
     * @param variableSetId      策略或模型固定的变量集ID
     * @param variableSetVersion 策略或模型固定的变量集版本号
     */
    public void assertPublishable(Long variableSetId, String variableSetVersion) {
        if (variableSetId == null || StringUtils.isBlank(variableSetVersion)) {
            throw new ServiceException("策略或模型版本未固定变量集，禁止跳过变量质量门禁");
        }
        RiskVariableSet variableSet = variableSetMapper.selectById(variableSetId);
        if (variableSet == null || !Objects.equals(variableSet.getVersionNo(), variableSetVersion)) {
            throw new ServiceException("固定变量集不存在或版本不一致，禁止发布: " + variableSetId + ":"
                + variableSetVersion);
        }
        List<RiskVariableSetItem> items = variableSetItemMapper.selectBySetId(variableSetId);
        if (items.isEmpty()) {
            throw new ServiceException("固定变量集没有变量明细，禁止发布: " + variableSetId);
        }
        List<String> failures = new ArrayList<>();
        for (RiskVariableSetItem item : items) {
            String label = item.getVariableCode() + ":" + item.getVariableVersion();
            RiskVariableVersion version = item.getVariableVersionId() == null ? null
                : variableVersionMapper.selectById(item.getVariableVersionId());
            if (version == null || !Objects.equals(version.getVersionNo(), item.getVariableVersion())) {
                failures.add(label + " VERSION_MISSING");
                continue;
            }
            VariableQualityReport report = parseReport(label, version.getValidationReport());
            if (!"PASSED".equals(version.getValidationStatus()) || report == null || !report.gatePassed()) {
                failures.add(failureDetail(label, version.getValidationStatus(), report));
                continue;
            }
            try {
                releaseGate.assertAllowed(report);
            } catch (VariableQualityGateException exception) {
                failures.add(failureDetail(label, version.getValidationStatus(), exception.getReport()));
            }
        }
        if (!failures.isEmpty()) {
            throw new ServiceException("变量质量门禁未通过，禁止发布: " + String.join("; ", failures));
        }
    }

    private VariableQualityReport parseReport(String label, String reportJson) {
        if (StringUtils.isBlank(reportJson)) {
            return null;
        }
        try {
            return jsonMapper.readValue(reportJson, VariableQualityReport.class);
        } catch (RuntimeException exception) {
            return new VariableQualityReport(label.substring(0, label.indexOf(':')),
                label.substring(label.indexOf(':') + 1), 0, List.of(), null, null, null, null,
                List.of("QUALITY_REPORT_INVALID"), false);
        }
    }

    private String failureDetail(String label, String status, VariableQualityReport report) {
        StringBuilder detail = new StringBuilder(label).append(" status=")
            .append(StringUtils.blankToDefault(status, "NOT_RUN"));
        if (report != null) {
            detail.append(" alerts=").append(report.alerts());
            if (!report.differences().isEmpty()) {
                detail.append(" differences=").append(report.differences().stream()
                    .map(difference -> difference.sampleId() + "(online=" + difference.onlineValue()
                        + ",offline=" + difference.offlineValue() + ")").toList());
            }
        }
        return detail.toString();
    }
}
