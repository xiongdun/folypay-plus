package com.folypay.risk.service;

import cn.hutool.extra.spring.SpringUtil;
import com.folypay.risk.core.variable.FraudVariableCatalog;
import com.folypay.risk.core.variable.VariableDependencyValidator;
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

@DisplayName("反欺诈冻结变量集初始化与发布")
class FraudVariableInitializationTest {

    @BeforeAll
    static void initializeConverter() {
        StaticApplicationContext context = new StaticApplicationContext();
        context.getBeanFactory().registerSingleton("converter", new Converter());
        context.refresh();
        new SpringUtil().setApplicationContext(context);
    }

    @Test
    @DisplayName("幂等创建反欺诈变量定义、V1版本并发布冻结变量集")
    void shouldInitializeFraudVariablesAndFrozenSetIdempotently() {
        Store store = new Store();
        VariableDependencyValidator dependencyValidator = new VariableDependencyValidator();
        RiskVariableLineageServiceImpl lineageService = new RiskVariableLineageServiceImpl(store.lineageMapper(),
            store.versionMapper(), store.variableMapper(), dependencyValidator);
        FraudVariableInitializationService service = new FraudVariableInitializationService(
            store.variableMapper(), store.versionMapper(), store.setMapper(), store.itemMapper(),
            new RiskVariableVersionServiceImpl(store.versionMapper(), store.variableMapper(),
                store.lineageMapper(), dependencyValidator),
            new RiskVariableSetServiceImpl(store.setMapper(), store.itemMapper(), store.versionMapper(),
                lineageService));

        FraudVariableInitializationService.InitializationResult first = service.initialize();
        int variableCount = FraudVariableCatalog.all().size();

        assertAll(
            () -> assertEquals(variableCount, store.variables.size()),
            () -> assertEquals(variableCount, store.versions.size()),
            () -> assertEquals(1, store.sets.size()),
            () -> assertEquals(variableCount, store.items.size()),
            () -> assertTrue(store.variants().stream().allMatch(v ->
                "PUBLISHED".equals(v.getVersionStatus()))),
            () -> assertTrue(store.variables.values().stream().allMatch(v ->
                "V1".equals(v.getCurrentVersion()) && "ENABLED".equals(v.getVariableStatus()))),
            () -> assertTrue(store.sets.values().stream().allMatch(s ->
                "PUBLISHED".equals(s.getVersionStatus()) && s.getArtifactHash() != null
                    && s.getArtifactHash().length() == 64)),
            () -> assertEquals(first.variableSetId(), store.sets.values().iterator().next().getVariableSetId()),
            () -> assertEquals("EXTERNAL", store.variableByCode.get("device_risk_score").getSourceType()),
            () -> assertEquals("OFFLINE", store.variableByCode.get("listScore").getSourceType()),
            () -> assertEquals("OFFLINE",
                store.variableByCode.get("relation_dense_subgraph_size").getSourceType()),
            () -> assertEquals("CONTEXT", store.variableByCode.get("kyc_provider").getSourceType()),
            () -> assertTrue(store.items.values().stream().allMatch(item ->
                "CONTINUE".equals(item.getMissingPolicy()) && "N".equals(item.getRequiredFlag())))
        );

        service.initialize();
        assertAll(
            () -> assertEquals(variableCount, store.variables.size()),
            () -> assertEquals(variableCount, store.versions.size()),
            () -> assertEquals(1, store.sets.size()),
            () -> assertEquals(variableCount, store.items.size())
        );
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

        List<RiskVariableVersion> variants() {
            return new ArrayList<>(versions.values());
        }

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
