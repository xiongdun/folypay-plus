package com.folypay.risk.service;

import com.folypay.common.mybatis.core.query.QueryBuilder;
import com.folypay.risk.core.variable.CoreVariableCatalog;
import com.folypay.risk.core.variable.FraudVariableCatalog;
import com.folypay.risk.domain.RiskVariable;
import com.folypay.risk.domain.RiskVariableSet;
import com.folypay.risk.domain.RiskVariableVersion;
import com.folypay.risk.mapper.RiskVariableMapper;
import com.folypay.risk.mapper.RiskVariableSetMapper;
import com.folypay.risk.mapper.RiskVariableVersionMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Set;

/** 风险变量目录初始化状态快照；状态只读计算，不创建任务表或补写资产。 */
@Service
@RequiredArgsConstructor
public class RiskProvisioningStatusService {

    private final RiskVariableMapper variableMapper;
    private final RiskVariableVersionMapper variableVersionMapper;
    private final RiskVariableSetMapper variableSetMapper;

    /** 查询反欺诈与核心变量目录的编目、发布及验证覆盖情况。 */
    public ProvisioningStatus queryStatus() {
        CatalogStatus fraud = catalogStatus(FraudVariableCatalog.variableCodes(),
            List.of(FraudVariableCatalog.VARIABLE_SET_CODE));
        CatalogStatus core = catalogStatus(List.copyOf(CoreVariableCatalog.all().keySet()),
            List.of(CoreVariableCatalog.CASH_SET_CODE, CoreVariableCatalog.INSTALLMENT_SET_CODE));
        return new ProvisioningStatus(fraud, core);
    }

    private CatalogStatus catalogStatus(List<String> variableCodes, List<String> setCodes) {
        List<RiskVariable> variables = variableMapper.selectList(QueryBuilder.lambda(RiskVariable.class)
            .in(RiskVariable::getVariableCode, variableCodes)
            .build());
        List<Long> variableIds = variables == null ? List.of() : variables.stream().map(RiskVariable::getVariableId).toList();
        long publishedVersions = 0;
        long validationPassedVersions = 0;
        if (!variableIds.isEmpty()) {
            publishedVersions = variableVersionMapper.selectCount(QueryBuilder.lambda(RiskVariableVersion.class)
                .in(RiskVariableVersion::getVariableId, variableIds)
                .eq(RiskVariableVersion::getVersionStatus, "PUBLISHED")
                .build());
            validationPassedVersions = variableVersionMapper.selectCount(QueryBuilder.lambda(RiskVariableVersion.class)
                .in(RiskVariableVersion::getVariableId, variableIds)
                .eq(RiskVariableVersion::getVersionStatus, "PUBLISHED")
                .eq(RiskVariableVersion::getValidationStatus, "PASSED")
                .build());
        }
        long publishedSets = variableSetMapper.selectCount(QueryBuilder.lambda(RiskVariableSet.class)
            .in(RiskVariableSet::getSetCode, setCodes)
            .eq(RiskVariableSet::getVersionNo, "V1")
            .eq(RiskVariableSet::getVersionStatus, "PUBLISHED")
            .build());
        int expectedDefinitions = variableCodes.size();
        int expectedSets = setCodes.size();
        boolean initialized = variables != null && variables.size() == expectedDefinitions
            && publishedVersions == expectedDefinitions && publishedSets == expectedSets;
        return new CatalogStatus(expectedDefinitions, variables == null ? 0 : variables.size(),
            publishedVersions, validationPassedVersions, expectedSets, publishedSets, initialized);
    }

    /** 单类变量目录的状态；initialized 表示编目完成，不代表全部版本已通过验证。 */
    public record CatalogStatus(int expectedDefinitions, int definitions, long publishedVersions,
                                long validationPassedVersions, int expectedSets, long publishedSets,
                                boolean initialized) {
    }

    /** 风险变量目录初始化状态。 */
    public record ProvisioningStatus(CatalogStatus fraudVariables, CatalogStatus coreVariables) {
    }
}
