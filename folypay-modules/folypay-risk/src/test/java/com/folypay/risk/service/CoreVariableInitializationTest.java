package com.folypay.risk.service;

import cn.hutool.extra.spring.SpringUtil;
import com.folypay.risk.core.variable.CoreVariableCatalog;
import com.folypay.risk.core.variable.CoreVariableOfflineResult;
import com.folypay.risk.core.variable.FeatureWindowCalculator;
import com.folypay.risk.core.variable.VariableDependencyValidator;
import com.folypay.risk.domain.RiskFeatureFact;
import com.folypay.risk.domain.RiskVariable;
import com.folypay.risk.domain.RiskVariableLineage;
import com.folypay.risk.domain.RiskVariableSet;
import com.folypay.risk.domain.RiskVariableSetItem;
import com.folypay.risk.domain.RiskVariableVersion;
import com.folypay.risk.mapper.RiskVariableLineageMapper;
import com.folypay.risk.mapper.RiskVariableMapper;
import com.folypay.risk.mapper.RiskVariableSetItemMapper;
import com.folypay.risk.mapper.RiskVariableSetMapper;
import com.folypay.risk.mapper.RiskVariableVersionMapper;
import com.folypay.risk.service.impl.RiskVariableLineageServiceImpl;
import com.folypay.risk.service.impl.RiskVariableSetServiceImpl;
import com.folypay.risk.service.impl.RiskVariableVersionServiceImpl;
import io.github.linpeilie.Converter;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.context.support.StaticApplicationContext;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@DisplayName("现金消费贷与消费分期首批核心变量初始化与离线计算")
class CoreVariableInitializationTest {

    @BeforeAll
    static void initializeConverter() {
        StaticApplicationContext context = new StaticApplicationContext();
        context.getBeanFactory().registerSingleton("converter", new Converter());
        context.refresh();
        new SpringUtil().setApplicationContext(context);
    }

    @Test
    @DisplayName("幂等初始化核心变量定义、版本、依赖血缘与两个产品变量集并完成发布")
    void shouldInitializeCoreVariablesAndSetsIdempotently() {
        Store store = new Store();
        CoreVariableInitializationService service = new CoreVariableInitializationService(
            store.variableMapper(), store.versionMapper(), store.setMapper(), store.itemMapper(),
            store.lineageMapper(), new RiskVariableVersionServiceImpl(store.versionMapper(), store.variableMapper(),
                store.lineageMapper(), new VariableDependencyValidator()),
            new RiskVariableSetServiceImpl(store.setMapper(), store.itemMapper(), store.versionMapper(),
                new RiskVariableLineageServiceImpl(store.lineageMapper(), store.versionMapper(),
                    store.variableMapper(), new VariableDependencyValidator())),
            new RiskVariableLineageServiceImpl(store.lineageMapper(), store.versionMapper(),
                store.variableMapper(), new VariableDependencyValidator()));

        CoreVariableInitializationService.InitializationResult first = service.initialize();
        int variableCount = CoreVariableCatalog.all().size();
        int itemCount = CoreVariableCatalog.productCodes(CoreVariableCatalog.PRODUCT_CASH).size()
            + CoreVariableCatalog.productCodes(CoreVariableCatalog.PRODUCT_INSTALLMENT).size();
        List<RiskVariableLineage> derivedEdges = store.lineages.stream()
            .filter(edge -> "VARIABLE".equals(edge.getTargetType())).toList();

        assertAll(
            () -> assertEquals(variableCount, store.variables.size()),
            () -> assertEquals(variableCount, store.versions.size()),
            () -> assertEquals(2, store.sets.size()),
            () -> assertEquals(itemCount, store.items.size()),
            () -> assertEquals(5, derivedEdges.size()),
            () -> assertTrue(store.versions.values().stream().allMatch(v -> "PUBLISHED".equals(v.getVersionStatus()))),
            () -> assertTrue(store.variables.values().stream().allMatch(v -> "V1".equals(v.getCurrentVersion())
                && "ENABLED".equals(v.getVariableStatus()))),
            () -> assertTrue(store.sets.values().stream().allMatch(s -> "PUBLISHED".equals(s.getVersionStatus())
                && s.getArtifactHash() != null && s.getArtifactHash().length() == 64)),
            () -> assertTrue(first.variableSetIdsByProduct().containsKey(CoreVariableCatalog.PRODUCT_CASH)),
            () -> assertTrue(first.variableSetIdsByProduct().containsKey(CoreVariableCatalog.PRODUCT_INSTALLMENT))
        );

        // 依赖血缘覆盖派生变量依赖且无环
        assertAll(
            () -> assertTrue(derivedEdges.stream().anyMatch(edge -> "monthlyDebt".equals(edge.getSourceCode())
                && "debt_to_income_ratio".equals(edge.getTargetCode()))),
            () -> assertTrue(derivedEdges.stream().anyMatch(edge -> "monthlyIncome".equals(edge.getSourceCode())
                && "debt_to_income_ratio".equals(edge.getTargetCode()))),
            () -> assertTrue(derivedEdges.stream().anyMatch(edge -> "monthlyInstallment".equals(edge.getSourceCode())
                && "installment_income_ratio".equals(edge.getTargetCode()))),
            () -> assertTrue(derivedEdges.stream().anyMatch(edge -> "recent_apply_count_30d".equals(edge.getSourceCode())
                && "recent_apply_avg_per_day_30d".equals(edge.getTargetCode())))
        );

        service.initialize();
        assertAll(
            () -> assertEquals(variableCount, store.variables.size()),
            () -> assertEquals(variableCount, store.versions.size()),
            () -> assertEquals(2, store.sets.size()),
            () -> assertEquals(itemCount, store.items.size()),
            () -> assertEquals(5, derivedEdges.size())
        );
        assertEquals(5L, store.lineages.stream().filter(edge -> "VARIABLE".equals(edge.getTargetType())).count());
    }

    @Test
    @DisplayName("典型样本离线计算结果符合现金消费贷与消费分期核心变量口径且排除观察时点后事实")
    void shouldCalculateTypicalSampleResultsForBothProducts() {
        LocalDateTime observation = LocalDateTime.of(2026, 12, 20, 10, 0);
        List<RiskFeatureFact> facts = new ArrayList<>();
        // 近7天3笔
        for (int index = 0; index < 3; index++) {
            facts.add(applicationFact(observation.minusDays(6 - index), new BigDecimal("1000")));
        }
        // 7-30天9笔，近30天合计12笔
        for (int index = 0; index < 9; index++) {
            facts.add(applicationFact(observation.minusDays(20).plusHours(index), new BigDecimal("1000")));
        }
        // 30-90天28笔，近90天合计40笔
        for (int index = 0; index < 28; index++) {
            facts.add(applicationFact(observation.minusDays(40 + index), new BigDecimal("1000")));
        }
        // 决策时点之后的申请与之后才可用的事实不得入窗
        facts.add(applicationFact(observation.plusDays(1), new BigDecimal("9999")));
        RiskFeatureFact lateAvailable = applicationFact(observation.minusDays(1), new BigDecimal("9999"));
        lateAvailable.setAvailableTime(observation.plusHours(1));
        facts.add(lateAvailable);
        Map<String, BigDecimal> context = Map.of(
            "monthlyDebt", new BigDecimal("3000"),
            "monthlyIncome", new BigDecimal("12000"),
            "monthlyInstallment", new BigDecimal("1500"));
        CoreVariableOfflineCalculationService service = new CoreVariableOfflineCalculationService(
            new FeatureWindowCalculator(), JsonMapper.builder().build());

        CoreVariableOfflineResult count7 = service.calculate("recent_apply_count_7d", facts, context, observation);
        CoreVariableOfflineResult count30 = service.calculate("recent_apply_count_30d", facts, context, observation);
        CoreVariableOfflineResult count90 = service.calculate("recent_apply_count_90d", facts, context, observation);
        CoreVariableOfflineResult amount30 = service.calculate("recent_apply_amount_30d", facts, context, observation);
        CoreVariableOfflineResult avgPerDay = service.calculate("recent_apply_avg_per_day_30d", facts, context, observation);
        CoreVariableOfflineResult debtRatio = service.calculate("debt_to_income_ratio", facts, context, observation);
        CoreVariableOfflineResult installmentRatio = service.calculate("installment_income_ratio", facts, context,
            observation);
        CoreVariableOfflineResult external = service.calculate("bureau_score", facts, context, observation);
        CoreVariableOfflineResult missingRatio = service.calculate("debt_to_income_ratio", facts, Map.of(), observation);
        CoreVariableOfflineResult zeroCount = service.calculate("recent_apply_count_7d", List.of(), context,
            observation);

        assertAll(
            () -> assertDecimal("3", count7.value()),
            () -> assertDecimal("12", count30.value()),
            () -> assertDecimal("40", count90.value()),
            () -> assertDecimal("12000", amount30.value()),
            () -> assertDecimal("0.400000", avgPerDay.value()),
            () -> assertDecimal("0.250000", debtRatio.value()),
            () -> assertDecimal("0.125000", installmentRatio.value()),
            () -> assertEquals("NORMAL", count7.qualityStatus()),
            () -> assertEquals("NORMAL", amount30.qualityStatus()),
            () -> assertEquals("MISSING", external.qualityStatus()),
            () -> assertEquals("NOT_APPLICABLE", external.missingReason()),
            () -> assertEquals("MISSING", missingRatio.qualityStatus()),
            () -> assertEquals("NOT_COLLECTED", missingRatio.missingReason()),
            () -> assertDecimal("0", zeroCount.value()),
            () -> assertEquals("NORMAL", zeroCount.qualityStatus())
        );
    }

    private void assertDecimal(String expected, Object actual) {
        assertEquals(0, new BigDecimal(expected).compareTo(new BigDecimal(String.valueOf(actual))));
    }

    private RiskFeatureFact applicationFact(LocalDateTime eventTime, BigDecimal amount) {
        RiskFeatureFact fact = new RiskFeatureFact();
        fact.setFactId((long) Math.abs(eventTime.hashCode()));
        fact.setSubjectType("CUSTOMER");
        fact.setSubjectHash("customer-hash");
        fact.setFactType("APPLICATION");
        fact.setFactCode("CASH_LOAN");
        fact.setEventTime(eventTime);
        fact.setAvailableTime(eventTime.plusMinutes(1));
        fact.setAmount(amount);
        fact.setCountValue(BigDecimal.ONE);
        fact.setDelFlag("0");
        return fact;
    }

    private static final class Store {
        private final Map<Long, RiskVariable> variables = new LinkedHashMap<>();
        private final Map<String, RiskVariable> variableByCode = new LinkedHashMap<>();
        private final Map<Long, RiskVariableVersion> versions = new LinkedHashMap<>();
        private final Map<String, RiskVariableVersion> versionByVarVersion = new LinkedHashMap<>();
        private final Map<Long, RiskVariableSet> sets = new LinkedHashMap<>();
        private final Map<String, RiskVariableSet> setByCodeVersion = new LinkedHashMap<>();
        private final Map<Long, RiskVariableSetItem> items = new LinkedHashMap<>();
        private final List<RiskVariableLineage> lineages = new ArrayList<>();
        private final AtomicLong ids = new AtomicLong(1000);

        RiskVariableMapper variableMapper() {
            RiskVariableMapper mapper = mock(RiskVariableMapper.class);
            when(mapper.selectByCode(anyString())).thenAnswer(inv -> variableByCode.get(inv.getArgument(0)));
            when(mapper.selectById(anyLong())).thenAnswer(inv -> variables.get(inv.getArgument(0)));
            when(mapper.insert(any(RiskVariable.class))).thenAnswer(inv -> {
                RiskVariable variable = inv.getArgument(0);
                variables.put(variable.getVariableId(), variable);
                variableByCode.put(variable.getVariableCode(), variable);
                return 1;
            });
            when(mapper.updateById(any(RiskVariable.class))).thenAnswer(inv -> {
                RiskVariable variable = inv.getArgument(0);
                variables.put(variable.getVariableId(), variable);
                variableByCode.put(variable.getVariableCode(), variable);
                return 1;
            });
            return mapper;
        }

        RiskVariableVersionMapper versionMapper() {
            RiskVariableVersionMapper mapper = mock(RiskVariableVersionMapper.class);
            when(mapper.selectById(anyLong())).thenAnswer(inv -> versions.get(inv.getArgument(0)));
            when(mapper.selectByVersion(anyLong(), anyString())).thenAnswer(inv -> versionByVarVersion.get(
                inv.getArgument(0) + ":" + inv.getArgument(1)));
            when(mapper.selectByVariableId(anyLong())).thenAnswer(inv -> versions.values().stream()
                .filter(version -> version.getVariableId().equals(inv.getArgument(0))).toList());
            when(mapper.insert(any(RiskVariableVersion.class))).thenAnswer(inv -> {
                RiskVariableVersion version = inv.getArgument(0);
                versions.put(version.getVariableVersionId(), version);
                versionByVarVersion.put(version.getVariableId() + ":" + version.getVersionNo(), version);
                return 1;
            });
            when(mapper.updateById(any(RiskVariableVersion.class))).thenAnswer(inv -> {
                RiskVariableVersion version = inv.getArgument(0);
                versions.put(version.getVariableVersionId(), version);
                versionByVarVersion.put(version.getVariableId() + ":" + version.getVersionNo(), version);
                return 1;
            });
            return mapper;
        }

        RiskVariableSetMapper setMapper() {
            RiskVariableSetMapper mapper = mock(RiskVariableSetMapper.class);
            when(mapper.selectByVersion(anyString(), anyString())).thenAnswer(inv -> setByCodeVersion.get(
                inv.getArgument(0) + ":" + inv.getArgument(1)));
            when(mapper.selectById(anyLong())).thenAnswer(inv -> sets.get(inv.getArgument(0)));
            when(mapper.insert(any(RiskVariableSet.class))).thenAnswer(inv -> {
                RiskVariableSet set = inv.getArgument(0);
                sets.put(set.getVariableSetId(), set);
                setByCodeVersion.put(set.getSetCode() + ":" + set.getVersionNo(), set);
                return 1;
            });
            when(mapper.updateById(any(RiskVariableSet.class))).thenAnswer(inv -> {
                RiskVariableSet set = inv.getArgument(0);
                sets.put(set.getVariableSetId(), set);
                setByCodeVersion.put(set.getSetCode() + ":" + set.getVersionNo(), set);
                return 1;
            });
            return mapper;
        }

        RiskVariableSetItemMapper itemMapper() {
            RiskVariableSetItemMapper mapper = mock(RiskVariableSetItemMapper.class);
            when(mapper.selectBySetId(anyLong())).thenAnswer(inv -> items.values().stream()
                .filter(item -> item.getVariableSetId().equals(inv.getArgument(0))).toList());
            when(mapper.insert(any(RiskVariableSetItem.class))).thenAnswer(inv -> {
                RiskVariableSetItem item = inv.getArgument(0);
                items.put(item.getItemId(), item);
                return 1;
            });
            return mapper;
        }

        RiskVariableLineageMapper lineageMapper() {
            RiskVariableLineageMapper mapper = mock(RiskVariableLineageMapper.class);
            when(mapper.selectGraph()).thenAnswer(inv -> new ArrayList<>(lineages));
            when(mapper.selectList(any())).thenAnswer(inv -> new ArrayList<>(lineages));
            when(mapper.insert(any(RiskVariableLineage.class))).thenAnswer(inv -> {
                RiskVariableLineage lineage = inv.getArgument(0);
                if (lineage.getLineageId() == null) {
                    lineage.setLineageId(ids.incrementAndGet());
                }
                lineages.add(lineage);
                return 1;
            });
            return mapper;
        }
    }
}
