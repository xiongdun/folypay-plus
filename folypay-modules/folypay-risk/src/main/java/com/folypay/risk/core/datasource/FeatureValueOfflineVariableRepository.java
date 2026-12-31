package com.folypay.risk.core.datasource;

import com.folypay.common.core.utils.StringUtils;
import com.folypay.risk.core.variable.OfflineVariableRepository;
import com.folypay.risk.core.variable.CoreVariableCatalog;
import com.folypay.risk.core.variable.FeatureWindowCalculator;
import com.folypay.risk.core.variable.FeatureWindowResult;
import com.folypay.risk.core.variable.FeatureWindowSpec;
import com.folypay.risk.core.variable.SubjectKeyResolver;
import com.folypay.risk.core.variable.VariableSnapshot;
import com.folypay.risk.domain.RiskFeatureFact;
import com.folypay.risk.domain.RiskFeatureValue;
import com.folypay.risk.domain.RiskListFeatureWide;
import com.folypay.risk.enums.MissingReason;
import com.folypay.risk.mapper.RiskFeatureFactMapper;
import com.folypay.risk.mapper.RiskFeatureValueMapper;
import com.folypay.risk.service.RelationNetworkMetrics;
import com.folypay.risk.service.RelationNetworkQueryService;
import com.folypay.risk.service.RelationVariableCodes;
import com.folypay.risk.service.RiskListFeatureScoringService;
import com.folypay.risk.service.RiskListVariableCodes;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * 基于 risk_feature_value 的固定版本离线变量仓库，只读取观察时点与可用时点均不晚于决策时点的快照。
 */
@Component
public class FeatureValueOfflineVariableRepository implements OfflineVariableRepository {

    private final RiskFeatureValueMapper featureValueMapper;
    private final RelationNetworkQueryService relationNetworkQueryService;
    private final RiskListFeatureScoringService listFeatureScoringService;
    private final RiskFeatureFactMapper featureFactMapper;
    private final FeatureWindowCalculator featureWindowCalculator;

    public FeatureValueOfflineVariableRepository(RiskFeatureValueMapper featureValueMapper) {
        this(featureValueMapper, null, null);
    }

    public FeatureValueOfflineVariableRepository(RiskFeatureValueMapper featureValueMapper,
                                                 RelationNetworkQueryService relationNetworkQueryService) {
        this(featureValueMapper, relationNetworkQueryService, null, null, null);
    }

    @Autowired
    public FeatureValueOfflineVariableRepository(RiskFeatureValueMapper featureValueMapper,
                                                 RelationNetworkQueryService relationNetworkQueryService,
                                                 RiskListFeatureScoringService listFeatureScoringService,
                                                 RiskFeatureFactMapper featureFactMapper,
                                                 FeatureWindowCalculator featureWindowCalculator) {
        this.featureValueMapper = featureValueMapper;
        this.relationNetworkQueryService = relationNetworkQueryService;
        this.listFeatureScoringService = listFeatureScoringService;
        this.featureFactMapper = featureFactMapper;
        this.featureWindowCalculator = featureWindowCalculator;
    }

    public FeatureValueOfflineVariableRepository(RiskFeatureValueMapper featureValueMapper,
                                                 RelationNetworkQueryService relationNetworkQueryService,
                                                 RiskListFeatureScoringService listFeatureScoringService) {
        this(featureValueMapper, relationNetworkQueryService, listFeatureScoringService, null, null);
    }

    @Override
    public VariableSnapshot find(String variableCode, String calculationVersion, String subjectKey,
                                 String dataVersion) {
        return findAsOf(variableCode, calculationVersion, subjectKey, dataVersion, Instant.now());
    }

    @Override
    public VariableSnapshot findAsOf(String variableCode, String calculationVersion, String subjectKey,
                                     String dataVersion, Instant asOf) {
        if (StringUtils.isBlank(variableCode) || StringUtils.isBlank(calculationVersion)
            || StringUtils.isBlank(subjectKey) || asOf == null) {
            return VariableSnapshot.missing(MissingReason.NOT_COLLECTED);
        }
        SubjectKeyResolver.SubjectKey subject = SubjectKeyResolver.resolve(subjectKey);
        LocalDateTime asOfLocal = LocalDateTime.ofInstant(asOf, ZoneOffset.UTC);
        if (RelationVariableCodes.isRelationVariable(variableCode)) {
            return relationVariable(variableCode, subject, asOf, asOfLocal);
        }
        if (RiskListVariableCodes.isListVariable(variableCode)) {
            return listVariable(variableCode, subject, asOf, asOfLocal);
        }
        RiskFeatureValue value = featureValueMapper.selectPointInTime(variableCode, calculationVersion,
            subject.type(), subject.hash(), StringUtils.blankToDefault(dataVersion, ""), asOfLocal);
        if (value == null) {
            VariableSnapshot calculated = calculateWindowFallback(variableCode, subject, asOf, asOfLocal);
            return calculated == null ? VariableSnapshot.missing(MissingReason.NOT_COLLECTED) : calculated;
        }
        Instant eventTime = value.getObservationTime() == null ? null
            : value.getObservationTime().toInstant(ZoneOffset.UTC);
        Instant availableTime = value.getAvailableTime() == null ? null
            : value.getAvailableTime().toInstant(ZoneOffset.UTC);
        if ("MISSING".equalsIgnoreCase(StringUtils.blankToDefault(value.getQualityStatus(), ""))) {
            return new VariableSnapshot(null, eventTime, availableTime, missingReason(value.getMissingReason()));
        }
        Object typed = typedValue(value);
        if (typed == null) {
            return new VariableSnapshot(null, eventTime, availableTime, missingReason(value.getMissingReason()));
        }
        return VariableSnapshot.present(typed, eventTime, availableTime);
    }

    /**
     * 无预计算快照时，按与离线批任务相同的窗口口径从已可用事实计算。
     * 对 COUNT/SUM 的无事实主体得到明确零值，而不是把“没有历史申请”误记为未采集。
     */
    private VariableSnapshot calculateWindowFallback(String variableCode, SubjectKeyResolver.SubjectKey subject,
                                                     Instant asOf, LocalDateTime asOfLocal) {
        if (featureFactMapper == null || featureWindowCalculator == null
            || !CoreVariableCatalog.all().containsKey(variableCode)) {
            return null;
        }
        FeatureWindowSpec spec = CoreVariableCatalog.definition(variableCode).windowSpec();
        if (spec == null) {
            return null;
        }
        LocalDateTime earliest = asOfLocal.minus(spec.window()).minus(spec.baselineWindow());
        List<RiskFeatureFact> facts = featureFactMapper.selectWindow(subject.type(), subject.hash(),
            spec.factType(), earliest, asOfLocal);
        FeatureWindowResult result = featureWindowCalculator.calculate(spec, facts, asOfLocal);
        return result.value() == null ? null : VariableSnapshot.present(result.value(), asOf, asOf);
    }

    private VariableSnapshot relationVariable(String variableCode, SubjectKeyResolver.SubjectKey subject,
                                              Instant asOf, LocalDateTime asOfLocal) {
        if (relationNetworkQueryService == null || !"CUSTOMER".equals(subject.type())) {
            return VariableSnapshot.missing(MissingReason.NOT_APPLICABLE);
        }
        RelationNetworkMetrics metrics = relationNetworkQueryService.calculate(subject.type(), subject.hash(),
            asOfLocal);
        if (metrics == null || !metrics.known()) {
            return VariableSnapshot.missing(MissingReason.NOT_COLLECTED);
        }
        Object value = RelationVariableCodes.valueOf(variableCode, metrics);
        return VariableSnapshot.present(value, asOf, asOf);
    }

    private VariableSnapshot listVariable(String variableCode, SubjectKeyResolver.SubjectKey subject,
                                          Instant asOf, LocalDateTime asOfLocal) {
        if (listFeatureScoringService == null || !"CUSTOMER".equals(subject.type())) {
            return VariableSnapshot.missing(MissingReason.NOT_APPLICABLE);
        }
        RiskListFeatureWide feature = listFeatureScoringService.latestFeature(subject.type(), subject.hash(),
            asOfLocal, null);
        if (feature == null) {
            return VariableSnapshot.missing(MissingReason.NOT_COLLECTED);
        }
        Map<String, Object> variables = listFeatureScoringService.variables(feature);
        Object value = variables.get(variableCode);
        if (value == null) {
            return VariableSnapshot.missing(MissingReason.NOT_COLLECTED);
        }
        return VariableSnapshot.present(value, asOf, asOf);
    }

    private Object typedValue(RiskFeatureValue value) {
        String dataType = StringUtils.blankToDefault(value.getDataType(), "").toUpperCase(Locale.ROOT);
        return switch (dataType) {
            case "NUMBER", "DECIMAL", "INTEGER" -> value.getValueNumber();
            case "STRING", "DATETIME" -> value.getValueString();
            case "BOOLEAN" -> booleanValue(value.getValueBool());
            case "JSON" -> value.getValueJson();
            default -> null;
        };
    }

    private Boolean booleanValue(String raw) {
        if (raw == null) {
            return null;
        }
        String normalized = raw.trim().toUpperCase(Locale.ROOT);
        if ("Y".equals(normalized) || "TRUE".equals(normalized) || "1".equals(normalized)) {
            return Boolean.TRUE;
        }
        if ("N".equals(normalized) || "FALSE".equals(normalized) || "0".equals(normalized)) {
            return Boolean.FALSE;
        }
        return null;
    }

    private MissingReason missingReason(String code) {
        if (StringUtils.isBlank(code) || "NONE".equalsIgnoreCase(code)) {
            return MissingReason.NOT_COLLECTED;
        }
        try {
            return MissingReason.valueOf(code.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException exception) {
            return MissingReason.NOT_COLLECTED;
        }
    }

}
