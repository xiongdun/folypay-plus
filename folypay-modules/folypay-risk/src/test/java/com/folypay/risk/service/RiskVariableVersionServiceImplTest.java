package com.folypay.risk.service;

import cn.hutool.extra.spring.SpringUtil;
import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.core.utils.MapstructUtils;
import com.folypay.risk.core.cache.RiskDecisionArtifactCache;
import com.folypay.risk.core.variable.VariableDependencyValidator;
import com.folypay.risk.domain.RiskVariable;
import com.folypay.risk.domain.RiskVariableVersion;
import com.folypay.risk.domain.bo.RiskVariableVersionBo;
import com.folypay.risk.domain.vo.RiskVariableVersionVo;
import com.folypay.risk.mapper.RiskVariableLineageMapper;
import com.folypay.risk.mapper.RiskVariableMapper;
import com.folypay.risk.mapper.RiskVariableVersionMapper;
import com.folypay.risk.service.impl.RiskVariableVersionServiceImpl;
import io.github.linpeilie.Converter;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.context.support.StaticApplicationContext;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 变量版本窗口变更、重复请求和并发版本分配离线测试。
 */
@DisplayName("风险变量版本服务")
class RiskVariableVersionServiceImplTest {

    private RiskVariableVersionMapper versionMapper;
    private RiskVariableMapper variableMapper;
    private RiskVariableVersionServiceImpl service;

    @BeforeAll
    static void initializeConverter() {
        StaticApplicationContext context = new StaticApplicationContext();
        context.getBeanFactory().registerSingleton("converter", new Converter());
        context.refresh();
        new SpringUtil().setApplicationContext(context);
    }

    @BeforeEach
    void setUp() {
        versionMapper = mock(RiskVariableVersionMapper.class);
        variableMapper = mock(RiskVariableMapper.class);
        RiskVariableLineageMapper lineageMapper = mock(RiskVariableLineageMapper.class);
        service = new RiskVariableVersionServiceImpl(versionMapper, variableMapper, lineageMapper,
            new VariableDependencyValidator());
        RiskVariable variable = new RiskVariable();
        variable.setVariableId(1L);
        variable.setVariableCode("APPLICATION_COUNT");
        when(variableMapper.selectById(1L)).thenReturn(variable);
    }

    @Test
    @DisplayName("相同版本相同口径的重复请求幂等返回已有版本")
    void shouldReturnExistingVersionForIdenticalDuplicateRequest() {
        RiskVariableVersionBo bo = validVersion("V1", 30);
        RiskVariableVersion existing = MapstructUtils.convert(bo, RiskVariableVersion.class);
        existing.setVariableVersionId(10L);
        existing.setVersionStatus("PUBLISHED");
        when(versionMapper.insert(any(RiskVariableVersion.class)))
            .thenThrow(new DuplicateKeyException("duplicate variable version"));
        when(versionMapper.selectByVersion(1L, "V1")).thenReturn(existing);

        RiskVariableVersionVo result = service.createNewVersion(bo);

        assertAll(
            () -> assertEquals(10L, result.getVariableVersionId()),
            () -> assertEquals("V1", result.getVersionNo()),
            () -> assertEquals(30, result.getWindowValue()),
            () -> assertEquals(10L, bo.getVariableVersionId())
        );
    }

    @Test
    @DisplayName("并发自动分配遇到唯一键冲突时重新取号，两个口径均保留")
    void shouldAllocateDistinctVersionsAfterConcurrentConflict() throws Exception {
        List<RiskVariableVersion> store = new CopyOnWriteArrayList<>();
        CountDownLatch start = new CountDownLatch(1);
        when(versionMapper.selectByVariableId(1L)).thenAnswer(invocation -> List.copyOf(store));
        when(versionMapper.selectByVersion(eq(1L), anyString())).thenAnswer(invocation -> store.stream()
            .filter(item -> item.getVersionNo().equals(invocation.getArgument(1)))
            .findFirst().orElse(null));
        when(versionMapper.insert(any(RiskVariableVersion.class))).thenAnswer(invocation -> {
            RiskVariableVersion candidate = invocation.getArgument(0);
            synchronized (store) {
                boolean duplicate = store.stream().anyMatch(item -> item.getVersionNo().equals(candidate.getVersionNo()));
                if (duplicate) {
                    throw new DuplicateKeyException("duplicate variable version");
                }
                candidate.setVariableVersionId((long) store.size() + 1);
                store.add(candidate);
                return 1;
            }
        });
        ExecutorService executor = Executors.newFixedThreadPool(2);
        try {
            Future<RiskVariableVersionVo> first = executor.submit(() -> createAfterStart(start, 30));
            Future<RiskVariableVersionVo> second = executor.submit(() -> createAfterStart(start, 7));
            start.countDown();
            RiskVariableVersionVo firstResult = first.get(10, TimeUnit.SECONDS);
            RiskVariableVersionVo secondResult = second.get(10, TimeUnit.SECONDS);

            assertAll(
                () -> assertEquals(Set.of("V1", "V2"), Set.of(firstResult.getVersionNo(), secondResult.getVersionNo())),
                () -> assertEquals(2, store.size()),
                () -> assertEquals(Set.of(7, 30), store.stream().map(RiskVariableVersion::getWindowValue)
                    .collect(Collectors.toSet()))
            );
        } finally {
            executor.shutdownNow();
            assertTrue(executor.awaitTermination(10, TimeUnit.SECONDS));
        }
    }

    @Test
    @DisplayName("三十天窗口改七天必须新增版本并保留历史")
    void shouldCreateNewVersionForWindowChange() {
        RiskVariableVersion history = MapstructUtils.convert(validVersion("V1", 30), RiskVariableVersion.class);
        history.setVariableVersionId(1L);
        List<RiskVariableVersion> store = new ArrayList<>(List.of(history));
        when(versionMapper.selectByVariableId(1L)).thenReturn(store);
        when(versionMapper.insert(any(RiskVariableVersion.class))).thenAnswer(invocation -> {
            RiskVariableVersion inserted = invocation.getArgument(0);
            inserted.setVariableVersionId(2L);
            store.add(inserted);
            return 1;
        });

        RiskVariableVersionVo changed = service.createNewVersion(validVersion(null, 7));
        List<RiskVariableVersionVo> historyResult = service.queryByVariableId(1L);

        assertAll(
            () -> assertEquals("V2", changed.getVersionNo()),
            () -> assertEquals(7, changed.getWindowValue()),
            () -> assertEquals(30, history.getWindowValue()),
            () -> assertEquals(2, historyResult.size()),
            () -> assertEquals(30, historyResult.get(0).getWindowValue()),
            () -> assertEquals(7, historyResult.get(1).getWindowValue())
        );
    }

    @Test
    @DisplayName("禁止在原版本上直接修改统计窗口")
    void shouldRejectInPlaceWindowChange() {
        RiskVariableVersion existing = MapstructUtils.convert(validVersion("V1", 30), RiskVariableVersion.class);
        existing.setVariableVersionId(1L);
        when(versionMapper.selectById(1L)).thenReturn(existing);
        RiskVariableVersionBo changed = validVersion("V1", 7);
        changed.setVariableVersionId(1L);

        assertThrows(ServiceException.class, () -> service.updateByBo(changed));
        verify(versionMapper, never()).updateById(any(RiskVariableVersion.class));
        assertEquals(30, existing.getWindowValue());
    }

    @Test
    @DisplayName("已发布变量退役后阻断在线引用并推进共享缓存代际")
    void shouldRetirePublishedVersionAndAdvanceEpoch() {
        RiskVariableVersion published = MapstructUtils.convert(validVersion("V1", 30), RiskVariableVersion.class);
        published.setVariableVersionId(10L);
        published.setVersionStatus("PUBLISHED");
        published.setRemark("初始发布");
        RiskVariable variable = new RiskVariable();
        variable.setVariableId(1L);
        variable.setCurrentVersion("V1");
        variable.setVariableStatus("ENABLED");
        when(versionMapper.selectById(10L)).thenReturn(published);
        when(versionMapper.updateById(any(RiskVariableVersion.class))).thenReturn(1);
        when(variableMapper.selectById(1L)).thenReturn(variable);
        when(variableMapper.updateById(any(RiskVariable.class))).thenReturn(1);
        RiskDecisionArtifactCache cache = mock(RiskDecisionArtifactCache.class);
        ReflectionTestUtils.setField(service, "decisionArtifactCache", cache);

        RiskVariableVersionVo retired = service.retire(10L, "源数据契约已下线");

        assertAll(
            () -> assertEquals("RETIRED", retired.getVersionStatus()),
            () -> assertEquals("", variable.getCurrentVersion()),
            () -> assertEquals("DISABLED", variable.getVariableStatus()),
            () -> assertTrue(retired.getRemark().contains("源数据契约已下线")),
            () -> verify(cache).advanceEpoch("variable-retired:10")
        );
    }

    private RiskVariableVersionVo createAfterStart(CountDownLatch start, int window) throws InterruptedException {
        assertTrue(start.await(10, TimeUnit.SECONDS));
        return service.createNewVersion(validVersion(null, window));
    }

    private RiskVariableVersionBo validVersion(String versionNo, int windowDays) {
        RiskVariableVersionBo bo = new RiskVariableVersionBo();
        bo.setVariableId(1L);
        bo.setVersionNo(versionNo);
        bo.setSourceType("DERIVED");
        bo.setSourceCode("credit_apply");
        bo.setDataType("NUMBER");
        bo.setCalcLogic("{\"function\":\"COUNT\"}");
        bo.setWindowType("SLIDING");
        bo.setWindowValue(windowDays);
        bo.setWindowUnit("DAY");
        bo.setEngineVersion("ENGINE-1");
        bo.setMissingPolicy("WAIT");
        bo.setVersionStatus("DRAFT");
        bo.setValidationStatus("NOT_RUN");
        return bo;
    }
}
