package com.folypay.risk.service;

import cn.hutool.extra.spring.SpringUtil;
import com.folypay.risk.core.variable.VariableDependencyValidator;
import com.folypay.risk.domain.RiskVariableLineage;
import com.folypay.risk.domain.vo.RiskVariableDependencyVo;
import com.folypay.risk.domain.vo.RiskVariableImpactVo;
import com.folypay.risk.mapper.RiskVariableLineageMapper;
import com.folypay.risk.mapper.RiskVariableMapper;
import com.folypay.risk.mapper.RiskVariableVersionMapper;
import com.folypay.risk.service.impl.RiskVariableLineageServiceImpl;
import io.github.linpeilie.Converter;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.context.support.StaticApplicationContext;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * 变量传递下游影响查询离线测试。
 */
@DisplayName("风险变量血缘查询")
class RiskVariableLineageServiceImplTest {

    @BeforeAll
    static void initializeConverter() {
        StaticApplicationContext context = new StaticApplicationContext();
        context.getBeanFactory().registerSingleton("converter", new Converter());
        context.refresh();
        new SpringUtil().setApplicationContext(context);
    }

    @Test
    @DisplayName("下游影响包含传递变量、策略、模型及变量集固定版本")
    void shouldQueryTransitiveDownstreamImpact() {
        RiskVariableLineageMapper lineageMapper = mock(RiskVariableLineageMapper.class);
        RiskVariableLineageServiceImpl service = new RiskVariableLineageServiceImpl(
            lineageMapper, mock(RiskVariableVersionMapper.class), mock(RiskVariableMapper.class),
            new VariableDependencyValidator());
        List<RiskVariableLineage> graph = List.of(
            edge("VARIABLE", "A", "V1", "VARIABLE", "B", "V2"),
            edge("VARIABLE", "B", "V2", "MODEL", "M", "M1"),
            edge("MODEL", "M", "M1", "STRATEGY", "S", "S3"),
            edge("VARIABLE", "B", "V2", "VARIABLE_SET", "VS", "V7"),
            edge("VARIABLE", "UNRELATED", "V1", "VARIABLE", "X", "V1"));
        when(lineageMapper.selectGraph()).thenReturn(graph);

        RiskVariableImpactVo impact = service.queryDownstreamImpact("A");
        Set<String> affectedTypes = impact.affectedNodes().stream()
            .map(RiskVariableDependencyVo::objectType).collect(Collectors.toSet());

        assertAll(
            () -> assertEquals(4, impact.affectedLineages().size()),
            () -> assertEquals(Set.of("VARIABLE", "MODEL", "STRATEGY", "VARIABLE_SET"), affectedTypes),
            () -> assertTrue(impact.affectedNodes().contains(
                new RiskVariableDependencyVo("VARIABLE_SET", "VS", "V7"))),
            () -> assertTrue(impact.affectedNodes().contains(
                new RiskVariableDependencyVo("STRATEGY", "S", "S3"))),
            () -> assertTrue(impact.affectedLineages().stream()
                .noneMatch(item -> "UNRELATED".equals(item.getSourceCode())))
        );
    }

    private RiskVariableLineage edge(String sourceType, String sourceCode, String sourceVersion,
                                     String targetType, String targetCode, String targetVersion) {
        RiskVariableLineage edge = new RiskVariableLineage();
        edge.setVariableVersionId(1L);
        edge.setSourceType(sourceType);
        edge.setSourceCode(sourceCode);
        edge.setSourceVersion(sourceVersion);
        edge.setTargetType(targetType);
        edge.setTargetCode(targetCode);
        edge.setTargetVersion(targetVersion);
        edge.setRelationType("INPUT");
        return edge;
    }
}
