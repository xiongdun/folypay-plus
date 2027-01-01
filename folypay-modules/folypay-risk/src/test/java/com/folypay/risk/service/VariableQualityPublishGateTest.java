package com.folypay.risk.service;

import cn.hutool.extra.spring.SpringUtil;
import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.encrypt.utils.EncryptUtils;
import com.folypay.risk.core.model.ModelValidationGate;
import com.folypay.risk.core.rule.ComparisonCondition;
import com.folypay.risk.core.rule.ConditionOperator;
import com.folypay.risk.core.rule.LogicalCondition;
import com.folypay.risk.core.rule.LogicalOperator;
import com.folypay.risk.core.rule.ValueType;
import com.folypay.risk.core.strategy.CompiledStrategy;
import com.folypay.risk.core.strategy.StrategyCompiler;
import com.folypay.risk.core.strategy.StrategyDefinition;
import com.folypay.risk.core.strategy.StrategyDefinitionCodec;
import com.folypay.risk.core.strategy.StrategyDependencyValidator;
import com.folypay.risk.core.strategy.StrategyValidationException;
import com.folypay.risk.core.strategy.StrategyEdge;
import com.folypay.risk.core.strategy.StrategyNode;
import com.folypay.risk.core.strategy.StrategyRegressionService;
import com.folypay.risk.core.variable.VariableDifference;
import com.folypay.risk.core.variable.VariableQualityBatch;
import com.folypay.risk.core.variable.VariableQualityCalculator;
import com.folypay.risk.core.variable.VariableQualityGateException;
import com.folypay.risk.core.variable.VariableQualityPolicy;
import com.folypay.risk.core.variable.VariableQualityReleaseGate;
import com.folypay.risk.core.variable.VariableQualityReport;
import com.folypay.risk.core.variable.VariableQualitySample;
import com.folypay.risk.domain.RiskModel;
import com.folypay.risk.domain.RiskModelValidation;
import com.folypay.risk.domain.RiskModelVersion;
import com.folypay.risk.domain.RiskStrategy;
import com.folypay.risk.domain.RiskStrategyVersion;
import com.folypay.risk.domain.RiskVariable;
import com.folypay.risk.domain.RiskVariableSet;
import com.folypay.risk.domain.RiskVariableSetItem;
import com.folypay.risk.domain.RiskVariableVersion;
import com.folypay.risk.domain.RiskYDef;
import com.folypay.risk.job.RiskVariableQualityJob;
import com.folypay.risk.mapper.RiskModelMapper;
import com.folypay.risk.mapper.RiskModelValidationMapper;
import com.folypay.risk.mapper.RiskModelVersionMapper;
import com.folypay.risk.mapper.RiskStrategyMapper;
import com.folypay.risk.mapper.RiskStrategyVersionMapper;
import com.folypay.risk.mapper.RiskVariableMapper;
import com.folypay.risk.mapper.RiskVariableSetItemMapper;
import com.folypay.risk.mapper.RiskVariableSetMapper;
import com.folypay.risk.mapper.RiskVariableVersionMapper;
import com.folypay.risk.mapper.RiskYDefMapper;
import com.folypay.risk.service.impl.RiskModelVersionServiceImpl;
import com.folypay.risk.service.impl.RiskStrategyVersionServiceImpl;
import io.github.linpeilie.Converter;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.context.support.StaticApplicationContext;
import org.springframework.test.util.ReflectionTestUtils;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DisplayName("变量质量门禁接入策略与模型发布")
class VariableQualityPublishGateTest {

    private static final Instant NOW = Instant.parse("2026-12-20T10:00:00Z");
    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final VariableQualityPolicy POLICY = new VariableQualityPolicy(
        new BigDecimal("0.01"), Duration.ofMinutes(10), new BigDecimal("0.10"),
        new BigDecimal("0.10"), new BigDecimal("0.10"), BigDecimal.ZERO, new BigDecimal("100"));

    @BeforeAll
    static void initializeConverter() {
        StaticApplicationContext context = new StaticApplicationContext();
        context.getBeanFactory().registerSingleton("converter", new Converter());
        context.getBeanFactory().registerSingleton("jsonMapper", JSON);
        context.refresh();
        new SpringUtil().setApplicationContext(context);
    }

    @Test
    @DisplayName("变量版本质量越界输出差异样本与告警并阻止发布，通过后允许发布")
    void shouldBlockPublishWhenQualityGateFailsWithDifferenceSamples() {
        RiskVariableSetMapper setMapper = mock(RiskVariableSetMapper.class);
        RiskVariableSetItemMapper itemMapper = mock(RiskVariableSetItemMapper.class);
        RiskVariableVersionMapper versionMapper = mock(RiskVariableVersionMapper.class);
        VariableQualityPublishGate gate = new VariableQualityPublishGate(setMapper, itemMapper, versionMapper,
            new VariableQualityReleaseGate(), JSON);
        RiskVariableSet set = new RiskVariableSet();
        set.setVariableSetId(20L);
        set.setVersionNo("VS1");
        RiskVariableSetItem item = new RiskVariableSetItem();
        item.setVariableCode("bureauScore");
        item.setVariableVersion("V2");
        item.setVariableVersionId(100L);
        RiskVariableVersion version = new RiskVariableVersion();
        version.setVariableVersionId(100L);
        version.setVersionNo("V2");
        when(setMapper.selectById(20L)).thenReturn(set);
        when(itemMapper.selectBySetId(20L)).thenReturn(List.of(item));
        when(versionMapper.selectById(100L)).thenReturn(version);

        VariableQualityReport failed = failedReport();
        version.setValidationStatus("FAILED");
        version.setValidationReport(JSON.writeValueAsString(failed));

        ServiceException exception = assertThrows(ServiceException.class,
            () -> gate.assertPublishable(20L, "VS1"));

        assertAll(
            () -> assertTrue(exception.getMessage().contains("变量质量门禁未通过")),
            () -> assertTrue(exception.getMessage().contains("bureauScore:V2")),
            () -> assertTrue(exception.getMessage().contains("ONLINE_OFFLINE_MISMATCH")),
            () -> assertTrue(exception.getMessage().contains("difference")),
            () -> assertTrue(exception.getMessage().contains("offline="))
        );

        version.setValidationStatus("PASSED");
        version.setValidationReport(JSON.writeValueAsString(passedReport()));
        assertDoesNotThrow(() -> gate.assertPublishable(20L, "VS1"));

        version.setValidationReport("");
        assertThrows(ServiceException.class, () -> gate.assertPublishable(20L, "VS1"));
        version.setValidationStatus("PASSED");
        version.setValidationReport(JSON.writeValueAsString(passedReport()));
        assertThrows(ServiceException.class, () -> gate.assertPublishable(20L, "WRONG"));
    }

    @Test
    @DisplayName("策略发布门禁同时拒绝未批准模型与阶段非法依赖并透出具体原因")
    void shouldBlockStrategyPublishWhenStageDependencyFails() {
        RiskVariableSetMapper setMapper = mock(RiskVariableSetMapper.class);
        RiskVariableSetItemMapper itemMapper = mock(RiskVariableSetItemMapper.class);
        RiskVariableVersionMapper versionMapper = mock(RiskVariableVersionMapper.class);
        StrategyDependencyValidator dependencyValidator = mock(StrategyDependencyValidator.class);
        VariableQualityPublishGate gate = new VariableQualityPublishGate(setMapper, itemMapper, versionMapper,
            new VariableQualityReleaseGate(), JSON, dependencyValidator);
        RiskVariableSet set = new RiskVariableSet();
        set.setVariableSetId(20L);
        set.setVersionNo("VS2");
        RiskVariableSetItem item = new RiskVariableSetItem();
        item.setVariableCode("bureauScore");
        item.setVariableVersion("V2");
        item.setVariableVersionId(100L);
        RiskVariableVersion version = new RiskVariableVersion();
        version.setVariableVersionId(100L);
        version.setVersionNo("V2");
        version.setValidationStatus("PASSED");
        version.setValidationReport(JSON.writeValueAsString(passedReport()));
        when(setMapper.selectById(20L)).thenReturn(set);
        when(itemMapper.selectBySetId(20L)).thenReturn(List.of(item));
        when(versionMapper.selectById(100L)).thenReturn(version);
        CompiledStrategy strategy = new StrategyCompiler().compile(new StrategyDefinition("CREDIT_DEFAULT", "V5",
            "rule", List.of(StrategyNode.of("rule", "RULE_SET")), List.of()));
        doThrow(new StrategyValidationException("策略阶段节点引用了未批准或不可用的模型版本: fraud_model/901"))
            .when(dependencyValidator).validate(strategy, 20L, "VS2");

        ServiceException exception = assertThrows(ServiceException.class,
            () -> gate.assertPublishable(strategy, 20L, "VS2"));
        assertTrue(exception.getMessage().contains("策略阶段节点引用了未批准或不可用的模型版本"));
    }

    @Test
    @DisplayName("质量任务保存报告与差异样本并发布一次告警")
    void shouldPersistReportAndPublishAlertOnQualityFailure() {
        RiskVariableMapper variableMapper = mock(RiskVariableMapper.class);
        RiskVariableVersionMapper versionMapper = mock(RiskVariableVersionMapper.class);
        RiskVariable variable = new RiskVariable();
        variable.setVariableId(5L);
        RiskVariableVersion version = new RiskVariableVersion();
        version.setVariableVersionId(100L);
        version.setVersionNo("V2");
        when(variableMapper.selectByCode("bureauScore")).thenReturn(variable);
        when(versionMapper.selectByVersion(5L, "V2")).thenReturn(version);
        when(versionMapper.updateById(any(RiskVariableVersion.class))).thenReturn(1);
        List<VariableQualityReport> alerts = new ArrayList<>();
        VariableQualityReportService reportService = new VariableQualityReportService(
            new VariableQualityCalculator(), new VariableQualityReleaseGate(), alerts::add,
            variableMapper, versionMapper, JSON);

        VariableQualityReport failed = reportService.evaluate(failedBatch());

        assertAll(
            () -> assertTrue(!failed.gatePassed()),
            () -> assertEquals("FAILED", version.getValidationStatus()),
            () -> assertTrue(version.getValidationReport().contains("\"sampleId\":\"difference\"")),
            () -> assertEquals(1, alerts.size())
        );
        VariableQualityReport passed = reportService.evaluate(passedBatch());
        assertAll(
            () -> assertTrue(passed.gatePassed()),
            () -> assertEquals("PASSED", version.getValidationStatus()),
            () -> assertEquals(1, alerts.size())
        );
        assertThrows(VariableQualityGateException.class, () -> reportService.evaluateAndAssert(failedBatch()));

        RiskVariableQualityJob job = new RiskVariableQualityJob(new VariableQualityCalculator(), alerts::add, JSON);
        ReflectionTestUtils.setField(job, "reportService", reportService);
        VariableQualityReport jobReport = job.execute(failedBatch());
        assertAll(
            () -> assertTrue(!jobReport.gatePassed()),
            () -> assertEquals("FAILED", version.getValidationStatus()),
            () -> assertEquals(3, alerts.size())
        );
    }

    @Test
    @DisplayName("策略审批与发布复核在变量质量未通过时阻止发布")
    void shouldBlockStrategyApproveAndPublishWhenQualityGateFails() {
        RiskStrategyVersionMapper versionMapper = mock(RiskStrategyVersionMapper.class);
        RiskStrategyMapper strategyMapper = mock(RiskStrategyMapper.class);
        StrategyCompiler compiler = new StrategyCompiler();
        StrategyDefinitionCodec codec = new StrategyDefinitionCodec();
        VariableQualityPublishGate gate = mock(VariableQualityPublishGate.class);
        RiskStrategyVersionServiceImpl service = new RiskStrategyVersionServiceImpl(versionMapper, strategyMapper,
            mock(IRiskStrategyNodeService.class), compiler, codec, mock(StrategyDependencyValidator.class),
            new StrategyRegressionService());
        ReflectionTestUtils.setField(service, "variableQualityPublishGate", gate);
        RiskStrategy strategy = new RiskStrategy();
        strategy.setStrategyId(1L);
        strategy.setStrategyCode("risk");
        strategy.setSceneCode("CREDIT");
        when(strategyMapper.selectById(1L)).thenReturn(strategy);
        RiskStrategyVersion version = strategyVersion(codec, compiler);
        when(versionMapper.selectById(1L)).thenReturn(version);
        when(versionMapper.updateById(any(RiskStrategyVersion.class))).thenReturn(1);
        doThrow(new ServiceException("变量质量门禁未通过: bureauScore:V2")).when(gate)
            .assertPublishable(any(CompiledStrategy.class), any(), any());

        assertAll(
            () -> assertThrows(ServiceException.class, () -> service.approve(1L, "approver", "ok")),
            () -> assertThrows(ServiceException.class, () -> service.assertPublishable(1L, false)),
            () -> assertEquals("DRAFT", version.getVersionStatus())
        );
        verify(versionMapper, never()).updateById(any(RiskStrategyVersion.class));
    }

    @Test
    @DisplayName("模型批准与部署在变量质量未通过时阻止发布")
    void shouldBlockModelApproveAndDeployWhenQualityGateFails() {
        String artifact = "{\"baseScore\":500}";
        String artifactHash = EncryptUtils.encryptBySha256(artifact);
        RiskModelVersionMapper versionMapper = mock(RiskModelVersionMapper.class);
        RiskModelMapper modelMapper = mock(RiskModelMapper.class);
        RiskYDefMapper yDefMapper = mock(RiskYDefMapper.class);
        RiskModelValidationMapper validationMapper = mock(RiskModelValidationMapper.class);
        VariableQualityPublishGate gate = mock(VariableQualityPublishGate.class);
        RiskModelVersionServiceImpl service = new RiskModelVersionServiceImpl(versionMapper, modelMapper,
            yDefMapper, validationMapper, new ModelValidationGate(JSON));
        ReflectionTestUtils.setField(service, "variableQualityPublishGate", gate);
        RiskModelVersion version = modelVersion(artifact, artifactHash);
        RiskModel model = new RiskModel();
        model.setModelId(10L);
        model.setModelCode("FRAUD");
        model.setAlgorithmType("SCORECARD");
        when(versionMapper.selectById(1L)).thenReturn(version);
        when(modelMapper.selectById(10L)).thenReturn(model);
        when(validationMapper.selectList(any())).thenReturn(List.of(modelValidation(artifactHash)));
        when(versionMapper.updateById(any(RiskModelVersion.class))).thenReturn(1);
        when(modelMapper.updateById(any(RiskModel.class))).thenReturn(1);
        doThrow(new ServiceException("变量质量门禁未通过: bureauScore:V2")).when(gate)
            .assertPublishable(20L, "VS1");

        assertThrows(ServiceException.class, () -> service.approve(1L, 99L, "ok", artifact));
        assertAll(
            () -> assertEquals("DRAFT", version.getVersionStatus()),
            () -> verify(versionMapper, never()).updateById(any(RiskModelVersion.class))
        );

        org.mockito.Mockito.reset(gate);
        version.setVersionStatus("APPROVED");
        version.setApprovalStatus("APPROVED");
        version.setApprovedBy(99L);
        version.setApprovedTime(LocalDateTime.of(2026, 4, 1, 0, 0));
        doThrow(new ServiceException("变量质量门禁未通过: bureauScore:V2")).when(gate)
            .assertPublishable(20L, "VS1");
        assertThrows(ServiceException.class, () -> service.deploy(1L));
        assertAll(
            () -> assertEquals("APPROVED", version.getVersionStatus()),
            () -> verify(modelMapper, never()).updateById(any(RiskModel.class))
        );
    }

    private RiskVariableVersion versionNode(RiskVariableVersion version, RiskVariableSetItem item) {
        return version;
    }

    private RiskStrategyVersion strategyVersion(StrategyDefinitionCodec codec, StrategyCompiler compiler) {
        ComparisonCondition route = ComparisonCondition.of("amount", ValueType.DECIMAL,
            ConditionOperator.LT, "100");
        StrategyDefinition definition = new StrategyDefinition("risk", "V1", "A",
            List.of(StrategyNode.of("A", "RULE_SET"), StrategyNode.of("B", "LIMIT"),
                StrategyNode.of("C", "LIMIT")),
            List.of(new StrategyEdge("A", "B", route),
                new StrategyEdge("A", "C", LogicalCondition.of(LogicalOperator.NOT, route))));
        RiskStrategyVersion version = new RiskStrategyVersion();
        version.setStrategyVersionId(1L);
        version.setStrategyId(1L);
        version.setVersionNo("V1");
        version.setVersionStatus("DRAFT");
        version.setDefinitionJson(codec.toJson(definition));
        version.setEngineVersion("ENGINE-1");
        version.setVariableSetId(20L);
        version.setVariableSetVersion("VS1");
        version.setStaticCheckStatus("PASSED");
        version.setDependencyCheckStatus("PASSED");
        version.setRegressionStatus("PASSED");
        version.setArtifactHash(compiler.compile(definition).artifactHash());
        return version;
    }

    private RiskModelVersion modelVersion(String artifact, String artifactHash) {
        RiskModelVersion value = new RiskModelVersion();
        value.setModelVersionId(1L);
        value.setModelId(10L);
        value.setVersionNo("V1");
        value.setVersionStatus("DRAFT");
        value.setApprovalStatus("PENDING");
        value.setAlgorithmType("SCORECARD");
        value.setVariableSetId(20L);
        value.setVariableSetVersion("VS1");
        value.setYDefId(30L);
        value.setArtifactType("SCORECARD_JSON");
        value.setArtifactUri("memory://model/fraud/v1");
        value.setArtifactHash(artifactHash);
        value.setEngineVersion("ENGINE-1");
        value.setConfigJson(artifact);
        value.setDeveloperId(7L);
        value.setTrainingStartTime(LocalDateTime.of(2026, 1, 1, 0, 0));
        value.setTrainingEndTime(LocalDateTime.of(2026, 2, 1, 0, 0));
        value.setTrainingSampleCount(1000L);
        return value;
    }

    private RiskModelValidation modelValidation(String artifactHash) {
        RiskModelValidation value = new RiskModelValidation();
        value.setValidationId(100L);
        value.setValidationNo("VAL-V1-001");
        value.setModelVersionId(1L);
        value.setValidationType("INDEPENDENT");
        value.setValidatorId(8L);
        value.setDeveloperId(7L);
        value.setIndependentFlag("Y");
        value.setSampleCount(500L);
        value.setSampleStartTime(LocalDateTime.of(2026, 3, 1, 0, 0));
        value.setSampleEndTime(LocalDateTime.of(2026, 4, 1, 0, 0));
        value.setOotFlag("Y");
        value.setDiscriminationMetric(new BigDecimal("0.42"));
        value.setStabilityMetric(new BigDecimal("0.05"));
        value.setCalibrationMetric(new BigDecimal("0.02"));
        value.setOotStatus("PASSED");
        value.setDiscriminationStatus("PASSED");
        value.setStabilityStatus("PASSED");
        value.setCalibrationStatus("PASSED");
        value.setExplainabilityStatus("PASSED");
        value.setFairnessStatus("PASSED");
        value.setValidationStatus("PASSED");
        value.setReportUri("memory://validation/VAL-V1-001");
        value.setReportHash("b".repeat(64));
        value.setConclusion("全部独立验证门禁通过");
        value.setValidatedTime(LocalDateTime.of(2026, 4, 2, 0, 0));
        value.setMetricsJson("{\"artifactHash\":\"" + artifactHash + "\","
            + "\"auc\":0.82,\"ks\":0.42,\"psi\":0.05,\"calibrationError\":0.02,"
            + "\"explanationCoverage\":0.96,\"fairnessGap\":0.03,"
            + "\"minAuc\":0.70,\"minKs\":0.20,\"maxPsi\":0.10,\"maxCalibrationError\":0.05,"
            + "\"minExplanationCoverage\":0.90,\"maxFairnessGap\":0.05}");
        return value;
    }

    private VariableQualityBatch failedBatch() {
        List<VariableQualitySample> samples = List.of(
            sample("same", "10.00", "10.00"),
            sample("difference", "20.00", "20.02"),
            sample("null", null, "30.00"),
            sample("stale", "40.00", "40.00"),
            sample("outlier", "999.00", "999.00"));
        return new VariableQualityBatch("bureauScore", "V2", samples,
            List.of(decimal("0"), decimal("1"), decimal("2"), decimal("3")),
            List.of(decimal("90"), decimal("91"), decimal("92"), decimal("93")), POLICY, NOW);
    }

    private VariableQualityReport failedReport() {
        return new VariableQualityCalculator().evaluate(failedBatch());
    }

    private VariableQualityBatch passedBatch() {
        List<VariableQualitySample> samples = List.of(sample("ok", "10", "10"), sample("zero", "0", "0"));
        List<BigDecimal> distribution = List.of(decimal("0"), decimal("10"));
        return new VariableQualityBatch("bureauScore", "V2", samples, distribution, distribution, POLICY, NOW);
    }

    private VariableQualityReport passedReport() {
        return new VariableQualityCalculator().evaluate(passedBatch());
    }

    private VariableQualitySample sample(String id, String online, String offline) {
        Instant available = NOW.minus(Duration.ofMinutes(1));
        if ("stale".equals(id)) {
            available = NOW.minus(Duration.ofHours(2));
        }
        return new VariableQualitySample(id, online == null ? null : decimal(online),
            offline == null ? null : decimal(offline), available.minus(Duration.ofMinutes(1)), available, available);
    }

    private BigDecimal decimal(String value) {
        return new BigDecimal(value);
    }
}
