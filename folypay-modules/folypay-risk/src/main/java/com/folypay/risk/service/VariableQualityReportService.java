package com.folypay.risk.service;

import com.folypay.common.core.utils.StringUtils;
import com.folypay.risk.core.variable.VariableQualityAlertPublisher;
import com.folypay.risk.core.variable.VariableQualityBatch;
import com.folypay.risk.core.variable.VariableQualityCalculator;
import com.folypay.risk.core.variable.VariableQualityReport;
import com.folypay.risk.core.variable.VariableQualityReleaseGate;
import com.folypay.risk.domain.RiskVariable;
import com.folypay.risk.domain.RiskVariableVersion;
import com.folypay.risk.mapper.RiskVariableMapper;
import com.folypay.risk.mapper.RiskVariableVersionMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import tools.jackson.databind.json.JsonMapper;

/**
 * 变量质量校验报告服务：计算一致性/空值/异常值/新鲜度/PSI，保存报告到变量版本并发布告警。
 */
@Service
@RequiredArgsConstructor
public class VariableQualityReportService {

    private final VariableQualityCalculator calculator;
    private final VariableQualityReleaseGate releaseGate;
    private final VariableQualityAlertPublisher alertPublisher;
    private final RiskVariableMapper variableMapper;
    private final RiskVariableVersionMapper variableVersionMapper;
    private final JsonMapper jsonMapper;

    /** 执行一次质量校验，持久化验证报告与差异样本，并在越界时发布告警。 */
    public VariableQualityReport evaluate(VariableQualityBatch batch) {
        VariableQualityReport report = calculator.evaluate(batch);
        persist(batch, report);
        if (!report.alerts().isEmpty()) {
            alertPublisher.publish(report);
        }
        return report;
    }

    /** 校验并强制门禁，失败时抛出携带完整报告的门禁异常。 */
    public VariableQualityReport evaluateAndAssert(VariableQualityBatch batch) {
        VariableQualityReport report = evaluate(batch);
        releaseGate.assertAllowed(report);
        return report;
    }

    private void persist(VariableQualityBatch batch, VariableQualityReport report) {
        RiskVariable variable = variableMapper.selectByCode(batch.variableCode());
        if (variable == null || variable.getVariableId() == null) {
            return;
        }
        RiskVariableVersion version = variableVersionMapper.selectByVersion(variable.getVariableId(),
            batch.variableVersion());
        if (version == null) {
            return;
        }
        version.setValidationStatus(report.gatePassed() ? "PASSED" : "FAILED");
        version.setValidationReport(jsonMapper.writeValueAsString(report));
        variableVersionMapper.updateById(version);
    }
}
