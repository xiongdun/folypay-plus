package com.folypay.risk.service;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.folypay.risk.domain.RiskVariable;
import com.folypay.risk.domain.RiskVariableSet;
import com.folypay.risk.domain.RiskVariableVersion;
import com.folypay.risk.mapper.RiskVariableMapper;
import com.folypay.risk.mapper.RiskVariableSetMapper;
import com.folypay.risk.mapper.RiskVariableVersionMapper;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.LongStream;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.junit.jupiter.api.Assertions.assertNotNull;

@DisplayName("风险变量目录初始化状态可观测")
class RiskProvisioningStatusServiceTest {

    @BeforeAll
    static void initTableInfo() {
        MybatisConfiguration configuration = new MybatisConfiguration();
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(configuration, "variable"), RiskVariable.class);
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(configuration, "version"), RiskVariableVersion.class);
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(configuration, "set"), RiskVariableSet.class);
    }

    @Test
    void initializationEntryPointsShouldRollbackOnAnyException() throws Exception {
        assertAll(
            () -> assertRollback(FraudVariableInitializationService.class.getMethod("initialize")),
            () -> assertRollback(CoreVariableInitializationService.class.getMethod("initialize")),
            () -> assertRollback(FirstBatchCreditAdmissionProvisioningService.class.getMethod("provision",
                FirstBatchCreditAdmissionProvisioningService.ProvisionCommand.class))
        );
    }

    @Test
    void shouldDistinguishPublishedCatalogFromValidatedVersions() {
        RiskVariableMapper variableMapper = mock(RiskVariableMapper.class);
        RiskVariableVersionMapper versionMapper = mock(RiskVariableVersionMapper.class);
        RiskVariableSetMapper setMapper = mock(RiskVariableSetMapper.class);
        when(variableMapper.selectList(any())).thenReturn(variables(61), variables(19));
        when(versionMapper.selectCount(any())).thenReturn(61L, 0L, 19L, 5L);
        when(setMapper.selectCount(any())).thenReturn(1L, 2L);

        RiskProvisioningStatusService.ProvisioningStatus status =
            new RiskProvisioningStatusService(variableMapper, versionMapper, setMapper).queryStatus();

        assertAll(
            () -> assertTrue(status.fraudVariables().initialized()),
            () -> assertEquals(61, status.fraudVariables().publishedVersions()),
            () -> assertEquals(0, status.fraudVariables().validationPassedVersions()),
            () -> assertTrue(status.coreVariables().initialized()),
            () -> assertEquals(19, status.coreVariables().publishedVersions()),
            () -> assertEquals(5, status.coreVariables().validationPassedVersions()),
            () -> assertEquals(2, status.coreVariables().publishedSets())
        );
    }

    @Test
    void shouldReportPartiallyInitializedCoreCatalogAsNotReady() {
        RiskVariableMapper variableMapper = mock(RiskVariableMapper.class);
        RiskVariableVersionMapper versionMapper = mock(RiskVariableVersionMapper.class);
        RiskVariableSetMapper setMapper = mock(RiskVariableSetMapper.class);
        when(variableMapper.selectList(any())).thenReturn(variables(61), variables(5));
        when(versionMapper.selectCount(any())).thenReturn(61L, 0L, 5L, 5L);
        when(setMapper.selectCount(any())).thenReturn(1L, 0L);

        RiskProvisioningStatusService.ProvisioningStatus status =
            new RiskProvisioningStatusService(variableMapper, versionMapper, setMapper).queryStatus();

        assertAll(
            () -> assertFalse(status.coreVariables().initialized()),
            () -> assertEquals(19, status.coreVariables().expectedDefinitions()),
            () -> assertEquals(5, status.coreVariables().definitions()),
            () -> assertEquals(0, status.coreVariables().publishedSets())
        );
    }

    private List<RiskVariable> variables(int count) {
        return LongStream.rangeClosed(1, count).mapToObj(id -> {
            RiskVariable variable = new RiskVariable();
            variable.setVariableId(id);
            return variable;
        }).toList();
    }

    private void assertRollback(java.lang.reflect.Method method) {
        Transactional transactional = method.getAnnotation(Transactional.class);
        assertNotNull(transactional);
        assertTrue(List.of(transactional.rollbackFor()).contains(Exception.class));
    }
}
