package com.folypay.risk.core.variable;

import com.folypay.risk.domain.RiskVariableLineage;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 变量与模型直接与间接循环依赖离线测试。
 */
@DisplayName("变量依赖循环检测")
class VariableDependencyValidatorTest {

    private final VariableDependencyValidator validator = new VariableDependencyValidator();

    @Test
    @DisplayName("直接自依赖返回明确循环路径")
    void shouldRejectDirectCycle() {
        VariableDependencyException exception = assertThrows(VariableDependencyException.class,
            () -> validator.assertNoCycle(List.of(), edge("VARIABLE", "A", "VARIABLE", "A")));

        assertAll(
            () -> assertEquals(VariableDependencyException.ERROR_CODE, exception.getErrorCode()),
            () -> assertEquals(List.of("VARIABLE:A", "VARIABLE:A"), exception.getCyclePath()),
            () -> assertTrue(exception.getMessage().contains("VARIABLE:A"))
        );
    }

    @Test
    @DisplayName("变量与模型形成的间接循环在新增最后一条边时被阻止")
    void shouldRejectIndirectVariableModelCycle() {
        List<RiskVariableLineage> existing = List.of(
            edge("VARIABLE", "A", "VARIABLE", "B"),
            edge("VARIABLE", "B", "MODEL", "M"));
        RiskVariableLineage closingEdge = edge("MODEL", "M", "VARIABLE", "A");

        VariableDependencyException exception = assertThrows(VariableDependencyException.class,
            () -> validator.assertNoCycle(existing, closingEdge));

        assertAll(
            () -> assertEquals(exception.getCyclePath().getFirst(), exception.getCyclePath().getLast()),
            () -> assertTrue(exception.getCyclePath().contains("VARIABLE:A")),
            () -> assertTrue(exception.getCyclePath().contains("MODEL:M")),
            () -> assertEquals(4, exception.getCyclePath().size())
        );
    }

    private RiskVariableLineage edge(String sourceType, String sourceCode, String targetType, String targetCode) {
        RiskVariableLineage edge = new RiskVariableLineage();
        edge.setVariableVersionId(1L);
        edge.setSourceType(sourceType);
        edge.setSourceCode(sourceCode);
        edge.setSourceVersion("V1");
        edge.setTargetType(targetType);
        edge.setTargetCode(targetCode);
        edge.setTargetVersion("V1");
        edge.setRelationType("INPUT");
        return edge;
    }
}
