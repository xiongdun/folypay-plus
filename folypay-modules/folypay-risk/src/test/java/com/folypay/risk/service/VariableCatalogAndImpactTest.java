package com.folypay.risk.service;

import cn.hutool.extra.spring.SpringUtil;
import com.folypay.risk.core.variable.VariableDependencyValidator;
import com.folypay.risk.domain.RiskModel;
import com.folypay.risk.domain.RiskModelVersion;
import com.folypay.risk.domain.RiskStrategy;
import com.folypay.risk.domain.RiskStrategyVersion;
import com.folypay.risk.domain.RiskVariable;
import com.folypay.risk.domain.RiskVariableLineage;
import com.folypay.risk.domain.RiskVariableSet;
import com.folypay.risk.domain.RiskVariableSetItem;
import com.folypay.risk.domain.RiskVariableVersion;
import com.folypay.risk.domain.bo.RiskVariableCatalogQuery;
import com.folypay.risk.domain.vo.RiskVariableCatalogItemVo;
import com.folypay.risk.domain.vo.RiskVariableDependencyVo;
import com.folypay.risk.domain.vo.RiskVariableImpactVo;
import com.folypay.risk.domain.vo.RiskVariableRetireImpactVo;
import com.folypay.risk.domain.vo.RiskVariableSimilarHintVo;
import com.folypay.risk.mapper.RiskModelMapper;
import com.folypay.risk.mapper.RiskModelVersionMapper;
import com.folypay.risk.mapper.RiskStrategyMapper;
import com.folypay.risk.mapper.RiskStrategyVersionMapper;
import com.folypay.risk.mapper.RiskVariableLineageMapper;
import com.folypay.risk.mapper.RiskVariableMapper;
import com.folypay.risk.mapper.RiskVariableSetItemMapper;
import com.folypay.risk.mapper.RiskVariableSetMapper;
import com.folypay.risk.mapper.RiskVariableVersionMapper;
import com.folypay.risk.service.impl.RiskVariableLineageServiceImpl;
import io.github.linpeilie.Converter;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.context.support.StaticApplicationContext;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@DisplayName("变量目录检索、相似变量提示与影响分析")
class VariableCatalogAndImpactTest {

    @BeforeAll
    static void initializeConverter() {
        StaticApplicationContext context = new StaticApplicationContext();
        context.getBeanFactory().registerSingleton("converter", new Converter());
        context.refresh();
        new SpringUtil().setApplicationContext(context);
    }

    @Test
    @DisplayName("变量目录支持按名称、口径、来源、标签检索与数量限制")
    void shouldSearchCatalogByNameDefinitionSourceAndTags() {
        RiskVariableMapper variableMapper = mock(RiskVariableMapper.class);
        RiskVariableVersionMapper versionMapper = mock(RiskVariableVersionMapper.class);
        when(variableMapper.selectList(any())).thenReturn(List.of(
            variable(1L, "recent_apply_count_30d", "近30天申请次数", "近30天内客户提交的现金消费贷申请次数",
                "OFFLINE", "feature_window", "V1", "tags:application,credit #高频"),
            variable(2L, "bureau_score_30d", "信用报告分", "外部信用报告评分",
                "EXTERNAL", "BUREAU", "V1", "tags:credit"),
            variable(3L, "device_risk_score", "设备风险分", "设备指纹风险评分",
                "EXTERNAL", "DEVICE_FINGERPRINT", "V1", "#高频 tags:device")));
        RiskVariableVersion applyVersion = new RiskVariableVersion();
        applyVersion.setVariableVersionId(100L);
        applyVersion.setVersionNo("V1");
        applyVersion.setCalcLogic("{\"function\":\"WINDOW_COUNT\",\"window\":\"30d\"}");
        when(versionMapper.selectByVersion(1L, "V1")).thenReturn(applyVersion);
        RiskVariableCatalogService service = new RiskVariableCatalogService(variableMapper, versionMapper,
            mock(RiskVariableSetItemMapper.class), mock(RiskVariableSetMapper.class),
            mock(RiskStrategyVersionMapper.class), mock(RiskModelVersionMapper.class), mock(IRiskVariableLineageService.class));

        RiskVariableCatalogQuery byKeyword = new RiskVariableCatalogQuery();
        byKeyword.setKeyword("申请");
        RiskVariableCatalogQuery byTag = new RiskVariableCatalogQuery();
        byTag.setTags(List.of("credit"));
        RiskVariableCatalogQuery bySource = new RiskVariableCatalogQuery();
        bySource.setSourceType("EXTERNAL");
        bySource.setSourceCode("BUREAU");
        RiskVariableCatalogQuery byDefinition = new RiskVariableCatalogQuery();
        byDefinition.setDefinition("报告评分");
        RiskVariableCatalogQuery byCalcLogic = new RiskVariableCatalogQuery();
        byCalcLogic.setDefinition("window_count");
        RiskVariableCatalogQuery limited = new RiskVariableCatalogQuery();
        limited.setTags(List.of("高频"));
        limited.setLimit(1);

        List<RiskVariableCatalogItemVo> keywordHits = service.search(byKeyword);
        List<RiskVariableCatalogItemVo> tagHits = service.search(byTag);
        List<RiskVariableCatalogItemVo> sourceHits = service.search(bySource);
        List<RiskVariableCatalogItemVo> definitionHits = service.search(byDefinition);
        List<RiskVariableCatalogItemVo> calcHits = service.search(byCalcLogic);
        List<RiskVariableCatalogItemVo> limitedHits = service.search(limited);

        assertAll(
            () -> assertEquals(List.of("recent_apply_count_30d"),
                keywordHits.stream().map(RiskVariableCatalogItemVo::variableCode).toList()),
            () -> assertEquals(List.of("recent_apply_count_30d", "bureau_score_30d"),
                tagHits.stream().map(RiskVariableCatalogItemVo::variableCode).toList()),
            () -> assertEquals(java.util.Set.of("application", "credit", "高频"),
                java.util.Set.copyOf(tagHits.getFirst().tags())),
            () -> assertEquals(List.of("bureau_score_30d"),
                sourceHits.stream().map(RiskVariableCatalogItemVo::variableCode).toList()),
            () -> assertEquals(List.of("bureau_score_30d"),
                definitionHits.stream().map(RiskVariableCatalogItemVo::variableCode).toList()),
            () -> assertEquals(List.of("recent_apply_count_30d"),
                calcHits.stream().map(RiskVariableCatalogItemVo::variableCode).toList()),
            () -> assertEquals(1, limitedHits.size()),
            () -> assertEquals("recent_apply_count_30d", limitedHits.getFirst().variableCode())
        );
    }

    @Test
    @DisplayName("创建相似变量时提示候选变量、定义与匹配原因")
    void shouldHintSimilarVariablesForReuse() {
        RiskVariableMapper variableMapper = mock(RiskVariableMapper.class);
        RiskVariableVersionMapper versionMapper = mock(RiskVariableVersionMapper.class);
        when(variableMapper.selectList(any())).thenReturn(List.of(
            variable(1L, "recent_apply_count_30d", "近30天申请次数", "近30天内客户提交的现金消费贷申请次数",
                "OFFLINE", "feature_window", "V1", "tags:application"),
            variable(2L, "bureau_score_30d", "信用报告分", "外部信用报告评分",
                "EXTERNAL", "BUREAU", "V1", "")));
        RiskVariableVersion applyVersion = new RiskVariableVersion();
        applyVersion.setVariableVersionId(100L);
        applyVersion.setVersionNo("V1");
        applyVersion.setCalcLogic("{\"function\":\"WINDOW_COUNT\",\"window\":\"30d\"}");
        when(versionMapper.selectByVersion(1L, "V1")).thenReturn(applyVersion);
        RiskVariableCatalogService service = new RiskVariableCatalogService(variableMapper, versionMapper,
            mock(RiskVariableSetItemMapper.class), mock(RiskVariableSetMapper.class),
            mock(RiskStrategyVersionMapper.class), mock(RiskModelVersionMapper.class), mock(IRiskVariableLineageService.class));

        List<RiskVariableSimilarHintVo> hints = service.similarHints("近7天申请次数",
            "近7天内客户提交的现金消费贷申请次数", "OFFLINE", "feature_window",
            "{\"function\":\"WINDOW_COUNT\",\"window\":\"7d\"}", 5);

        assertFalse(hints.isEmpty());
        RiskVariableSimilarHintVo first = hints.getFirst();
        assertAll(
            () -> assertEquals("recent_apply_count_30d", first.variableCode()),
            () -> assertTrue(first.similarityScore().signum() > 0),
            () -> assertTrue(first.matchReasons().contains("NAME_SIMILAR")),
            () -> assertTrue(first.matchReasons().contains("DEFINITION_SIMILAR")),
            () -> assertTrue(first.matchReasons().contains("CALC_LOGIC_SIMILAR")),
            () -> assertTrue(first.matchReasons().contains("SAME_SOURCE")),
            () -> assertEquals("近30天内外客户提交的现金消费贷申请次数".replace("外", ""),
                first.businessDefinition())
        );
    }

    @Test
    @DisplayName("影响分析补充变量集、策略与模型，并输出下线阻断清单")
    void shouldListVariableSetStrategyModelImpactAndRetireBlockers() {
        RiskVariableMapper variableMapper = mock(RiskVariableMapper.class);
        RiskVariableVersionMapper versionMapper = mock(RiskVariableVersionMapper.class);
        RiskVariableSetItemMapper itemMapper = mock(RiskVariableSetItemMapper.class);
        RiskVariableSetMapper setMapper = mock(RiskVariableSetMapper.class);
        RiskStrategyVersionMapper strategyVersionMapper = mock(RiskStrategyVersionMapper.class);
        RiskModelVersionMapper modelVersionMapper = mock(RiskModelVersionMapper.class);
        RiskStrategyMapper strategyMapper = mock(RiskStrategyMapper.class);
        RiskModelMapper modelMapper = mock(RiskModelMapper.class);
        IRiskVariableLineageService lineageService = mock(IRiskVariableLineageService.class);
        RiskVariableCatalogService service = new RiskVariableCatalogService(variableMapper, versionMapper,
            itemMapper, setMapper, strategyVersionMapper, modelVersionMapper, lineageService);
        ReflectionTestUtils.setField(service, "strategyMapper", strategyMapper);
        ReflectionTestUtils.setField(service, "modelMapper", modelMapper);
        RiskVariable variable = variable(1L, "A", "变量A", "定义A", "OFFLINE", "feature_window", "V1", "");
        when(variableMapper.selectByCode("A")).thenReturn(variable);
        RiskVariableVersion version = new RiskVariableVersion();
        version.setVariableVersionId(100L);
        version.setVersionNo("V1");
        when(versionMapper.selectByVersion(1L, "V1")).thenReturn(version);
        RiskVariableSetItem item = new RiskVariableSetItem();
        item.setItemId(1L);
        item.setVariableSetId(10L);
        item.setVariableCode("A");
        item.setVariableVersion("V1");
        item.setVariableVersionId(100L);
        when(itemMapper.selectByVariableVersionId(100L)).thenReturn(List.of(item));
        RiskVariableSet set = new RiskVariableSet();
        set.setVariableSetId(10L);
        set.setSetCode("SET_A");
        set.setVersionNo("VS1");
        set.setVersionStatus("PUBLISHED");
        when(setMapper.selectById(10L)).thenReturn(set);
        RiskStrategyVersion strategyVersion = new RiskStrategyVersion();
        strategyVersion.setStrategyVersionId(300L);
        strategyVersion.setStrategyId(50L);
        strategyVersion.setVersionNo("S1");
        strategyVersion.setVersionStatus("PUBLISHED");
        when(strategyVersionMapper.selectByVariableSet(10L, "VS1")).thenReturn(List.of(strategyVersion));
        RiskModelVersion modelVersion = new RiskModelVersion();
        modelVersion.setModelVersionId(400L);
        modelVersion.setModelId(60L);
        modelVersion.setVersionNo("M1");
        modelVersion.setVersionStatus("DEPLOYED");
        when(modelVersionMapper.selectByVariableSet(10L, "VS1")).thenReturn(List.of(modelVersion));
        RiskStrategy strategy = new RiskStrategy();
        strategy.setStrategyId(50L);
        strategy.setStrategyCode("STRATEGY_A");
        when(strategyMapper.selectById(50L)).thenReturn(strategy);
        RiskModel model = new RiskModel();
        model.setModelId(60L);
        model.setModelCode("MODEL_A");
        when(modelMapper.selectById(60L)).thenReturn(model);
        when(lineageService.queryDownstreamImpact("A")).thenReturn(new RiskVariableImpactVo("A",
            List.of(new RiskVariableDependencyVo("VARIABLE", "B", "V2")), List.of(),
            List.of(new RiskVariableDependencyVo("VARIABLE", "B", "V2")), List.of(), List.of(), List.of()));

        RiskVariableRetireImpactVo impact = service.retireImpact("A", null);

        assertAll(
            () -> assertEquals("V1", impact.variableVersion()),
            () -> assertEquals(100L, impact.variableVersionId()),
            () -> assertEquals(List.of(new RiskVariableDependencyVo("VARIABLE", "B", "V2")),
                impact.downstreamVariables()),
            () -> assertEquals(List.of(new RiskVariableDependencyVo("VARIABLE_SET", "SET_A", "VS1")),
                impact.variableSets()),
            () -> assertEquals(List.of(new RiskVariableDependencyVo("STRATEGY", "STRATEGY_A", "S1")),
                impact.strategies()),
            () -> assertEquals(List.of(new RiskVariableDependencyVo("MODEL", "MODEL_A", "M1")),
                impact.models()),
            () -> assertFalse(impact.safeToRetire()),
            () -> assertTrue(impact.blockers().contains("VARIABLE_SET:SET_A:VS1(PUBLISHED)")),
            () -> assertTrue(impact.blockers().contains("STRATEGY:STRATEGY_A:S1(PUBLISHED)")),
            () -> assertTrue(impact.blockers().contains("MODEL:MODEL_A:M1(DEPLOYED)"))
        );
        assertThrows(com.folypay.common.core.exception.ServiceException.class,
            () -> service.retireImpact("MISSING", null));
    }

    @Test
    @DisplayName("下游影响分析基于变量集明细补充变量集、策略与模型节点")
    void shouldDeriveVariableSetStrategyModelImpactsFromLineage() {
        RiskVariableLineageMapper lineageMapper = mock(RiskVariableLineageMapper.class);
        RiskVariableSetItemMapper itemMapper = mock(RiskVariableSetItemMapper.class);
        RiskVariableSetMapper setMapper = mock(RiskVariableSetMapper.class);
        RiskStrategyVersionMapper strategyVersionMapper = mock(RiskStrategyVersionMapper.class);
        RiskModelVersionMapper modelVersionMapper = mock(RiskModelVersionMapper.class);
        RiskStrategyMapper strategyMapper = mock(RiskStrategyMapper.class);
        RiskModelMapper modelMapper = mock(RiskModelMapper.class);
        RiskVariableLineageServiceImpl service = new RiskVariableLineageServiceImpl(lineageMapper,
            mock(RiskVariableVersionMapper.class), mock(RiskVariableMapper.class), new VariableDependencyValidator());
        ReflectionTestUtils.setField(service, "variableSetItemMapper", itemMapper);
        ReflectionTestUtils.setField(service, "variableSetMapper", setMapper);
        ReflectionTestUtils.setField(service, "strategyVersionMapper", strategyVersionMapper);
        ReflectionTestUtils.setField(service, "strategyMapper", strategyMapper);
        ReflectionTestUtils.setField(service, "modelVersionMapper", modelVersionMapper);
        ReflectionTestUtils.setField(service, "modelMapper", modelMapper);
        RiskVariableLineage edge = new RiskVariableLineage();
        edge.setLineageId(1L);
        edge.setVariableVersionId(1L);
        edge.setSourceType("VARIABLE");
        edge.setSourceCode("A");
        edge.setSourceVersion("V1");
        edge.setTargetType("VARIABLE");
        edge.setTargetCode("B");
        edge.setTargetVersion("V2");
        edge.setRelationType("DERIVE");
        when(lineageMapper.selectGraph()).thenReturn(List.of(edge));
        List<RiskVariableSetItem> items = new ArrayList<>();
        items.add(item(10L, "A", "V1"));
        items.add(item(20L, "B", "V2"));
        when(itemMapper.selectList(any())).thenReturn(items);
        when(setMapper.selectById(10L)).thenReturn(set(10L, "SET_A", "VS1"));
        when(setMapper.selectById(20L)).thenReturn(set(20L, "SET_B", "VS2"));
        RiskStrategyVersion strategyVersion = new RiskStrategyVersion();
        strategyVersion.setStrategyVersionId(300L);
        strategyVersion.setStrategyId(50L);
        strategyVersion.setVersionNo("S1");
        when(strategyVersionMapper.selectByVariableSet(10L, "VS1")).thenReturn(List.of(strategyVersion));
        RiskModelVersion modelVersion = new RiskModelVersion();
        modelVersion.setModelVersionId(400L);
        modelVersion.setModelId(60L);
        modelVersion.setVersionNo("M1");
        when(modelVersionMapper.selectByVariableSet(20L, "VS2")).thenReturn(List.of(modelVersion));
        RiskStrategy strategy = new RiskStrategy();
        strategy.setStrategyId(50L);
        strategy.setStrategyCode("STRATEGY_A");
        when(strategyMapper.selectById(50L)).thenReturn(strategy);
        RiskModel model = new RiskModel();
        model.setModelId(60L);
        model.setModelCode("MODEL_A");
        when(modelMapper.selectById(60L)).thenReturn(model);

        RiskVariableImpactVo impact = service.queryDownstreamImpact("A");

        assertAll(
            () -> assertEquals(List.of(new RiskVariableDependencyVo("VARIABLE", "B", "V2")),
                impact.downstreamVariables()),
            () -> assertTrue(impact.variableSets().contains(
                new RiskVariableDependencyVo("VARIABLE_SET", "SET_A", "VS1"))),
            () -> assertTrue(impact.variableSets().contains(
                new RiskVariableDependencyVo("VARIABLE_SET", "SET_B", "VS2"))),
            () -> assertTrue(impact.strategies().contains(
                new RiskVariableDependencyVo("STRATEGY", "STRATEGY_A", "S1"))),
            () -> assertTrue(impact.models().contains(
                new RiskVariableDependencyVo("MODEL", "MODEL_A", "M1"))),
            () -> assertTrue(impact.affectedNodes().contains(
                new RiskVariableDependencyVo("STRATEGY", "STRATEGY_A", "S1")))
        );
    }

    private RiskVariable variable(Long id, String code, String name, String definition, String sourceType,
                                  String sourceCode, String currentVersion, String remark) {
        RiskVariable variable = new RiskVariable();
        variable.setVariableId(id);
        variable.setVariableCode(code);
        variable.setVariableName(name);
        variable.setBusinessDefinition(definition);
        variable.setDataType("NUMBER");
        variable.setSourceType(sourceType);
        variable.setSourceCode(sourceCode);
        variable.setCurrentVersion(currentVersion);
        variable.setVariableStatus("ENABLED");
        variable.setRemark(remark);
        return variable;
    }

    private RiskVariableSetItem item(Long setId, String code, String version) {
        RiskVariableSetItem item = new RiskVariableSetItem();
        item.setVariableSetId(setId);
        item.setVariableCode(code);
        item.setVariableVersion(version);
        return item;
    }

    private RiskVariableSet set(Long id, String code, String version) {
        RiskVariableSet set = new RiskVariableSet();
        set.setVariableSetId(id);
        set.setSetCode(code);
        set.setVersionNo(version);
        set.setVersionStatus("PUBLISHED");
        return set;
    }
}
