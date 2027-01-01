package com.folypay.risk.service;

import cn.hutool.extra.spring.SpringUtil;
import com.folypay.common.core.exception.ServiceException;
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
import com.folypay.risk.core.strategy.StrategyEdge;
import com.folypay.risk.core.strategy.StrategyExecutor;
import com.folypay.risk.core.strategy.StrategyNode;
import com.folypay.risk.core.strategy.StrategyRegressionReport;
import com.folypay.risk.core.strategy.StrategyRegressionSample;
import com.folypay.risk.core.strategy.StrategyRegressionService;
import com.folypay.risk.core.strategy.StrategyStage;
import com.folypay.risk.domain.RiskStrategy;
import com.folypay.risk.domain.RiskStrategyVersion;
import com.folypay.risk.domain.bo.RiskStrategyVersionBo;
import com.folypay.risk.domain.vo.RiskStrategyVersionVo;
import com.folypay.risk.mapper.RiskStrategyMapper;
import com.folypay.risk.mapper.RiskStrategyVersionMapper;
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
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DisplayName("风险策略版本不可变与发布门禁")
class RiskStrategyVersionServiceImplTest {

    private final StrategyCompiler compiler = new StrategyCompiler();
    private final StrategyDefinitionCodec codec = new StrategyDefinitionCodec();
    private final StrategyExecutor executor = new StrategyExecutor();
    private RiskStrategyVersionMapper versionMapper;
    private RiskStrategyMapper strategyMapper;
    private IRiskStrategyNodeService nodeService;
    private StrategyDependencyValidator dependencyValidator;
    private RiskStrategyVersionServiceImpl service;

    @BeforeAll
    static void initializeUtilities() {
        StaticApplicationContext context = new StaticApplicationContext();
        context.getBeanFactory().registerSingleton("converter", new Converter());
        context.getBeanFactory().registerSingleton("jsonMapper", JsonMapper.builder().build());
        context.refresh();
        new SpringUtil().setApplicationContext(context);
    }

    @BeforeEach
    void setUp() {
        versionMapper = mock(RiskStrategyVersionMapper.class);
        strategyMapper = mock(RiskStrategyMapper.class);
        nodeService = mock(IRiskStrategyNodeService.class);
        dependencyValidator = mock(StrategyDependencyValidator.class);
        service = new RiskStrategyVersionServiceImpl(versionMapper, strategyMapper, nodeService, compiler, codec,
            dependencyValidator, new StrategyRegressionService());
        RiskStrategy strategy = new RiskStrategy();
        strategy.setStrategyId(1L);
        strategy.setStrategyCode("risk");
        strategy.setSceneCode("CREDIT");
        when(strategyMapper.selectById(1L)).thenReturn(strategy);
    }

    @Test
    @DisplayName("已发布版本不能原地修改，必须创建新草稿")
    void shouldRejectPublishedVersionMutation() {
        RiskStrategyVersion published = version("V1", "100", "PUBLISHED");
        when(versionMapper.selectById(1L)).thenReturn(published);
        RiskStrategyVersionBo update = new RiskStrategyVersionBo();
        update.setStrategyVersionId(1L);
        update.setStrategyId(1L);
        update.setVersionNo("V1");
        update.setDefinitionJson(codec.toJson(definition("V1", "200")));

        assertThrows(ServiceException.class, () -> service.updateByBo(update));
        verify(versionMapper, never()).updateById(any(RiskStrategyVersion.class));
        assertTrue(published.getDefinitionJson().contains("100"));
    }

    @Test
    @DisplayName("历史样本差异越界保存失败报告且发布复核拒绝上线")
    void shouldBlockReleaseWhenRegressionDifferenceExceedsGate() {
        RiskStrategyVersion candidate = version("V2", "200", "DRAFT");
        candidate.setStaticCheckStatus("PASSED");
        candidate.setDependencyCheckStatus("PASSED");
        candidate.setArtifactHash(compiler.compile(definition("V2", "200")).artifactHash());
        when(versionMapper.selectById(1L)).thenReturn(candidate);
        when(versionMapper.updateById(any(RiskStrategyVersion.class))).thenReturn(1);
        CompiledStrategy baseline = compiler.compile(definition("V1", "100"));
        Map<String, Object> variables = Map.of("amount", new BigDecimal("150"));
        StrategyRegressionSample sample = new StrategyRegressionSample("S1", variables,
            executor.execute(baseline, variables));

        StrategyRegressionReport report = service.runRegression(1L, List.of(sample), BigDecimal.ZERO);
        candidate.setVersionStatus("APPROVED");

        assertAll(
            () -> assertFalse(report.passed()),
            () -> assertEquals("FAILED", candidate.getRegressionStatus()),
            () -> assertTrue(candidate.getDiffSummary().contains("S1")),
            () -> assertThrows(ServiceException.class, () -> service.assertPublishable(1L, false))
        );
    }

    @Test
    @DisplayName("静态依赖回归全部通过后才允许审批和发布复核")
    void shouldApproveOnlyAfterAllGatesPass() {
        RiskStrategyVersion candidate = version("V1", "100", "DRAFT");
        candidate.setStaticCheckStatus("PASSED");
        candidate.setDependencyCheckStatus("PASSED");
        candidate.setRegressionStatus("PASSED");
        candidate.setArtifactHash(compiler.compile(definition("V1", "100")).artifactHash());
        when(versionMapper.selectById(1L)).thenReturn(candidate);
        when(versionMapper.updateById(any(RiskStrategyVersion.class))).thenReturn(1);

        RiskStrategyVersionVo approved = service.approve(1L, "approver", "ok");
        service.assertPublishable(1L, false);

        assertAll(
            () -> assertEquals("APPROVED", approved.getVersionStatus()),
            () -> assertEquals("APPROVED", candidate.getVersionStatus())
        );
    }

    @Test
    @DisplayName("草稿修改会清空旧制品和全部门禁状态")
    void shouldInvalidateGatesWhenDraftChanges() {
        RiskStrategyVersion draft = version("V1", "100", "DRAFT");
        draft.setStaticCheckStatus("PASSED");
        draft.setDependencyCheckStatus("PASSED");
        draft.setRegressionStatus("PASSED");
        draft.setArtifactHash("old-hash");
        when(versionMapper.selectById(1L)).thenReturn(draft);
        when(versionMapper.updateById(any(RiskStrategyVersion.class))).thenReturn(1);
        RiskStrategyVersionBo update = new RiskStrategyVersionBo();
        update.setStrategyVersionId(1L);
        update.setStrategyId(1L);
        update.setVersionNo("V1");
        update.setDefinitionJson(codec.toJson(definition("V1", "200")));
        update.setEngineVersion("ENGINE-1");

        service.updateByBo(update);

        assertAll(
            () -> assertEquals("NOT_RUN", draft.getStaticCheckStatus()),
            () -> assertEquals("NOT_RUN", draft.getDependencyCheckStatus()),
            () -> assertEquals("NOT_RUN", draft.getRegressionStatus()),
            () -> assertEquals("", draft.getArtifactHash()),
            () -> assertTrue(draft.getDefinitionJson().contains("200"))
        );
    }

    @Test
    @DisplayName("复制已发布版本生成独立草稿且历史定义不变")
    void shouldCopyPublishedVersionIntoIndependentDraft() {
        RiskStrategyVersion published = version("V1", "100", "PUBLISHED");
        String historicalDefinition = published.getDefinitionJson();
        when(versionMapper.selectById(1L)).thenReturn(published);
        when(versionMapper.selectByStrategyId(1L)).thenReturn(List.of(published));
        when(versionMapper.insert(any(RiskStrategyVersion.class))).thenReturn(1);

        RiskStrategyVersionVo draft = service.copyForEdit(1L, "调整阈值");

        assertAll(
            () -> assertEquals("V2", draft.getVersionNo()),
            () -> assertEquals("DRAFT", draft.getVersionStatus()),
            () -> assertFalse(draft.getStrategyVersionId().equals(1L)),
            () -> assertEquals("调整阈值", draft.getChangeSummary()),
            () -> assertEquals("V2", codec.parse(draft.getDefinitionJson()).version()),
            () -> assertEquals(historicalDefinition, published.getDefinitionJson()),
            () -> assertEquals("PUBLISHED", published.getVersionStatus())
        );
    }

    @Test
    @DisplayName("含阶段策略版本完成校验、回归与审批并保留阶段定义")
    void shouldValidateRegressAndApproveStagedVersion() {
        StrategyDefinition staged = stagedDefinition("V1");
        RiskStrategyVersion candidate = new RiskStrategyVersion();
        candidate.setStrategyVersionId(1L);
        candidate.setStrategyId(1L);
        candidate.setVersionNo("V1");
        candidate.setVersionStatus("DRAFT");
        candidate.setDefinitionJson(codec.toJson(staged));
        candidate.setEngineVersion("ENGINE-1");
        candidate.setStaticCheckStatus("NOT_RUN");
        candidate.setDependencyCheckStatus("NOT_RUN");
        candidate.setRegressionStatus("NOT_RUN");
        when(versionMapper.selectById(1L)).thenReturn(candidate);
        when(versionMapper.updateById(any(RiskStrategyVersion.class))).thenReturn(1);

        service.validateVersion(1L);
        Map<String, Object> variables = Map.of("amount", new BigDecimal("150"));
        StrategyRegressionSample sample = new StrategyRegressionSample("S1", variables,
            executor.execute(compiler.compile(staged), variables));
        service.runRegression(1L, List.of(sample), BigDecimal.ZERO);
        RiskStrategyVersionVo approved = service.approve(1L, "approver", "ok");

        assertAll(
            () -> assertTrue(candidate.getDefinitionJson().contains("FRAUD")),
            () -> assertEquals("PASSED", candidate.getStaticCheckStatus()),
            () -> assertEquals("PASSED", candidate.getDependencyCheckStatus()),
            () -> assertEquals("PASSED", candidate.getRegressionStatus()),
            () -> assertEquals("APPROVED", approved.getVersionStatus())
        );
        service.assertPublishable(1L, false);
    }

    @Test
    @DisplayName("复制含阶段版本时保留阶段声明供后续新版本审批")
    void shouldPreserveStagesWhenCopyingStagedVersion() {
        RiskStrategyVersion published = version("V1", "100", "PUBLISHED");
        published.setDefinitionJson(codec.toJson(stagedDefinition("V1")));
        when(versionMapper.selectById(1L)).thenReturn(published);
        when(versionMapper.selectByStrategyId(1L)).thenReturn(List.of(published));
        when(versionMapper.insert(any(RiskStrategyVersion.class))).thenReturn(1);

        RiskStrategyVersionVo draft = service.copyForEdit(1L, "copy staged");
        StrategyDefinition parsed = codec.parse(draft.getDefinitionJson());

        assertAll(
            () -> assertEquals("V2", parsed.version()),
            () -> assertEquals(List.of("FRAUD"), parsed.stages().stream().map(StrategyStage::code).toList()),
            () -> assertEquals("FRAUD", parsed.nodes().getFirst().stage())
        );
    }

    @Test
    @DisplayName("开启反欺诈阶段保护后授信版本审批与发布复核必须声明FRAUD阶段及PASS门控")
    void shouldRequireFraudStageWhenCreditFraudStageGuardEnabled() {
        ReflectionTestUtils.setField(service, "creditFraudStageRequired", true);
        RiskStrategyVersion legacy = version("V1", "100", "DRAFT");
        legacy.setStaticCheckStatus("PASSED");
        legacy.setDependencyCheckStatus("PASSED");
        legacy.setRegressionStatus("PASSED");
        legacy.setArtifactHash(compiler.compile(definition("V1", "100")).artifactHash());
        when(versionMapper.selectById(1L)).thenReturn(legacy);
        when(versionMapper.updateById(any(RiskStrategyVersion.class))).thenReturn(1);

        ServiceException legacyError = assertThrows(ServiceException.class,
            () -> service.approve(1L, "approver", "ok"));

        StrategyDefinition staged = new StrategyDefinition("risk", "V3", "A",
            List.of(StrategyNode.staged("A", "RULE_SET", Map.of("ruleSetId", 1), "FRAUD"),
                StrategyNode.staged("C", "RULE_SET", Map.of("ruleSetId", 2), "FRAUD"),
                StrategyNode.staged("B", "LIMIT", Map.of(), "CREDIT")),
            List.of(StrategyEdge.between("A", "C")),
            List.of(StrategyStage.of("FRAUD"),
                StrategyStage.gated("CREDIT", "FRAUD", List.of("PASS"))));
        RiskStrategyVersion allowed = new RiskStrategyVersion();
        allowed.setStrategyVersionId(1L);
        allowed.setStrategyId(1L);
        allowed.setVersionNo("V3");
        allowed.setVersionStatus("DRAFT");
        allowed.setDefinitionJson(codec.toJson(staged));
        allowed.setEngineVersion("ENGINE-1");
        allowed.setStaticCheckStatus("PASSED");
        allowed.setDependencyCheckStatus("PASSED");
        allowed.setRegressionStatus("PASSED");
        allowed.setArtifactHash(compiler.compile(staged).artifactHash());
        when(versionMapper.selectById(1L)).thenReturn(allowed);

        RiskStrategyVersionVo approved = service.approve(1L, "approver", "ok");
        RiskStrategy fraudStrategy = new RiskStrategy();
        fraudStrategy.setStrategyId(2L);
        fraudStrategy.setStrategyCode("FRAUD_DEFAULT");
        fraudStrategy.setSceneCode("FRAUD");
        when(strategyMapper.selectById(2L)).thenReturn(fraudStrategy);
        RiskStrategyVersion fraudVersion = version("V3", "100", "PUBLISHED");
        fraudVersion.setStrategyId(2L);
        fraudVersion.setDefinitionJson(codec.toJson(staged));
        when(versionMapper.selectById(2L)).thenReturn(fraudVersion);
        ServiceException fraudError = assertThrows(ServiceException.class,
            () -> service.assertPublishable(2L, false));

        assertAll(
            () -> assertTrue(legacyError.getMessage().contains("反欺诈阶段"), legacyError::getMessage),
            () -> assertEquals("APPROVED", approved.getVersionStatus()),
            () -> assertTrue(fraudError.getMessage().contains("FRAUD"), fraudError::getMessage)
        );
    }

    private StrategyDefinition stagedDefinition(String versionNo) {
        return new StrategyDefinition("risk", versionNo, "A",
            List.of(StrategyNode.staged("A", "RULE_SET", Map.of("ruleSetId", 1), "FRAUD"),
                StrategyNode.staged("B", "LIMIT", Map.of(), "FRAUD")),
            List.of(StrategyEdge.between("A", "B")),
            List.of(StrategyStage.of("FRAUD")));
    }

    private RiskStrategyVersion version(String versionNo, String threshold, String status) {
        RiskStrategyVersion version = new RiskStrategyVersion();
        version.setStrategyVersionId(1L);
        version.setStrategyId(1L);
        version.setVersionNo(versionNo);
        version.setVersionStatus(status);
        version.setDefinitionJson(codec.toJson(definition(versionNo, threshold)));
        version.setEngineVersion("ENGINE-1");
        version.setStaticCheckStatus("NOT_RUN");
        version.setDependencyCheckStatus("NOT_RUN");
        version.setRegressionStatus("NOT_RUN");
        return version;
    }

    private StrategyDefinition definition(String versionNo, String threshold) {
        ComparisonCondition route = ComparisonCondition.of("amount", ValueType.DECIMAL,
            ConditionOperator.LT, threshold);
        return new StrategyDefinition("risk", versionNo, "A",
            List.of(StrategyNode.of("A", "RULE_SET"), StrategyNode.of("B", "LIMIT"),
                StrategyNode.of("C", "LIMIT")),
            List.of(new StrategyEdge("A", "B", route),
                new StrategyEdge("A", "C", LogicalCondition.of(LogicalOperator.NOT, route))));
    }
}
