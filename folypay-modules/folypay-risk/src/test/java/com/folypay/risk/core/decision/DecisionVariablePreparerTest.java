package com.folypay.risk.core.decision;

import com.folypay.risk.core.variable.VariableResolutionEngine;
import com.folypay.risk.domain.RiskVariableSet;
import com.folypay.risk.domain.RiskVariableSetItem;
import com.folypay.risk.domain.RiskVariableVersion;
import com.folypay.risk.enums.VariableSource;
import com.folypay.risk.mapper.RiskVariableSetItemMapper;
import com.folypay.risk.mapper.RiskVariableSetMapper;
import com.folypay.risk.mapper.RiskVariableVersionMapper;
import com.folypay.risk.service.IRiskModelVersionService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@DisplayName("冻结变量集在线解析")
class DecisionVariablePreparerTest {

    private final RiskVariableSetMapper setMapper = mock(RiskVariableSetMapper.class);
    private final RiskVariableSetItemMapper itemMapper = mock(RiskVariableSetItemMapper.class);
    private final RiskVariableVersionMapper versionMapper = mock(RiskVariableVersionMapper.class);

    @Test
    @DisplayName("派生解析器覆盖请求同名字段且未声明字段不能进入策略")
    void shouldResolveOnlyDeclaredVariablesThroughEngine() {
        RiskVariableSet set = new RiskVariableSet();
        set.setVariableSetId(200L);
        set.setVersionNo("VS1");
        set.setVersionStatus("PUBLISHED");
        when(setMapper.selectById(200L)).thenReturn(set);
        RiskVariableSetItem base = item(1L, 1001L, "baseScore", "V1");
        RiskVariableSetItem adjusted = item(2L, 1002L, "adjustedScore", "V1");
        when(itemMapper.selectBySetId(200L)).thenReturn(List.of(base, adjusted));
        String derivedLogic = """
            {"dependencies":["baseScore"],"expression":{"operator":"SUBTRACT",
             "left":{"reference":"baseScore"},"right":{"constant":20}}}
            """;
        when(versionMapper.selectByIds(any())).thenReturn(List.of(
            version(1001L, "CONTEXT", "REQUEST", null),
            version(1002L, "DERIVED", "adjustedScore", derivedLogic)));
        DecisionContext context = DecisionVersionResolverTest.context();
        context.getDecision().setVariableSetId(200L);
        context.setVersion(new DecisionVersion("SV1", 1L, "VS1", "OFFLINE-V1", "ENGINE-1", "HASH"));
        context.getRequest().getContextSnapshot().put("baseScore", Double.valueOf(800));
        context.getRequest().getContextSnapshot().put("adjustedScore", new BigDecimal("1"));
        context.getRequest().getContextSnapshot().put("undeclaredBypass", new BigDecimal("999999"));

        DecisionVariablePreparer preparer = new DecisionVariablePreparer(setMapper, itemMapper, versionMapper,
            mock(IRiskModelVersionService.class), JsonMapper.builder().build(), List.of(),
            mock(ObjectProvider.class), mock(ObjectProvider.class));
        Map<String, Object> resolved = preparer.prepare(context);

        assertAll(
            () -> assertEquals(2, resolved.size()),
            () -> assertEquals(0, new BigDecimal("800").compareTo((BigDecimal) resolved.get("baseScore"))),
            () -> assertEquals(0, new BigDecimal("780").compareTo((BigDecimal) resolved.get("adjustedScore"))),
            () -> assertFalse(resolved.containsKey("undeclaredBypass")),
            () -> assertFalse(resolved.containsKey("fraudScore")),
            () -> assertEquals(VariableSource.DERIVED,
                context.getResolvedVariables().get("adjustedScore").source()),
            () -> assertTrue(hasVariableResolutionEngine(preparer))
        );
    }

    private boolean hasVariableResolutionEngine(DecisionVariablePreparer preparer) {
        return java.util.Arrays.stream(DecisionVariablePreparer.class.getDeclaredFields())
            .anyMatch(field -> field.getType() == VariableResolutionEngine.class);
    }

    private RiskVariableSetItem item(Long id, Long versionId, String code, String version) {
        RiskVariableSetItem item = new RiskVariableSetItem();
        item.setItemId(id);
        item.setVariableSetId(200L);
        item.setVariableVersionId(versionId);
        item.setVariableCode(code);
        item.setVariableVersion(version);
        item.setRequiredFlag("Y");
        item.setMissingPolicy("FAIL");
        return item;
    }

    private RiskVariableVersion version(Long id, String source, String sourceCode, String logic) {
        RiskVariableVersion version = new RiskVariableVersion();
        version.setVariableVersionId(id);
        version.setVersionNo("V1");
        version.setVersionStatus("PUBLISHED");
        version.setDataType("NUMBER");
        version.setSourceType(source);
        version.setSourceCode(sourceCode);
        version.setCalcLogic(logic);
        return version;
    }
}
