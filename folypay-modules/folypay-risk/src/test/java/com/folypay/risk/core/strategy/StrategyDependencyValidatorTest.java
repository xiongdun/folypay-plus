package com.folypay.risk.core.strategy;

import cn.hutool.extra.spring.SpringUtil;
import com.folypay.risk.core.rule.ComparisonCondition;
import com.folypay.risk.core.rule.ConditionOperator;
import com.folypay.risk.core.rule.ValueType;
import com.folypay.risk.domain.RiskModelVersion;
import com.folypay.risk.domain.RiskVariable;
import com.folypay.risk.domain.RiskVariableSet;
import com.folypay.risk.domain.RiskVariableSetItem;
import com.folypay.risk.mapper.RiskModelVersionMapper;
import com.folypay.risk.domain.RiskVariableVersion;
import com.folypay.risk.mapper.RiskVariableMapper;
import com.folypay.risk.mapper.RiskVariableSetItemMapper;
import com.folypay.risk.mapper.RiskVariableSetMapper;
import com.folypay.risk.mapper.RiskVariableVersionMapper;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.context.support.StaticApplicationContext;
import tools.jackson.databind.json.JsonMapper;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@DisplayName("策略变量依赖发布检查")
class StrategyDependencyValidatorTest {

    private RiskVariableMapper variableMapper;
    private RiskVariableVersionMapper variableVersionMapper;
    private StrategyDependencyValidator validator;
    private CompiledStrategy strategy;

    @BeforeAll
    static void initializeJson() {
        StaticApplicationContext context = new StaticApplicationContext();
        context.getBeanFactory().registerSingleton("jsonMapper", JsonMapper.builder().build());
        context.refresh();
        new SpringUtil().setApplicationContext(context);
    }

    @BeforeEach
    void setUp() {
        variableMapper = mock(RiskVariableMapper.class);
        variableVersionMapper = mock(RiskVariableVersionMapper.class);
        validator = new StrategyDependencyValidator(variableMapper, variableVersionMapper,
            mock(RiskVariableSetMapper.class), mock(RiskVariableSetItemMapper.class));
        ComparisonCondition amount = ComparisonCondition.of("amount", ValueType.DECIMAL, ConditionOperator.GE, 100);
        strategy = new StrategyCompiler().compile(new StrategyDefinition("risk", "V1", "A",
            List.of(StrategyNode.of("A", "RULE_SET"), StrategyNode.of("B", "LIMIT")),
            List.of(new StrategyEdge("A", "B", amount))));
    }

    @Test
    @DisplayName("未知变量阻止发布并指出变量编码")
    void shouldRejectUnknownVariable() {
        when(variableMapper.selectByCode("amount")).thenReturn(null);
        StrategyValidationException exception = assertThrows(StrategyValidationException.class,
            () -> validator.validate(strategy, null, null));
        assertTrue(exception.getMessage().contains("amount"));
    }

    @Test
    @DisplayName("变量类型不兼容阻止发布")
    void shouldRejectIncompatibleVariableType() {
        RiskVariable variable = enabledVariable();
        RiskVariableVersion version = publishedVersion("STRING");
        when(variableMapper.selectByCode("amount")).thenReturn(variable);
        when(variableVersionMapper.selectByVersion(1L, "V1")).thenReturn(version);

        StrategyValidationException exception = assertThrows(StrategyValidationException.class,
            () -> validator.validate(strategy, null, null));
        assertTrue(exception.getMessage().contains("类型不兼容"));
    }

    @Test
    @DisplayName("已启用且当前版本已发布的兼容变量通过检查")
    void shouldAcceptPublishedCompatibleVariable() {
        RiskVariable variable = enabledVariable();
        RiskVariableVersion version = publishedVersion("NUMBER");
        when(variableMapper.selectByCode("amount")).thenReturn(variable);
        when(variableVersionMapper.selectByVersion(1L, "V1")).thenReturn(version);
        assertDoesNotThrow(() -> validator.validate(strategy, null, null));
    }

    @Test
    @DisplayName("合并变量集缺少反欺诈阶段模型输入变量时给出具体依赖错误")
    void shouldRejectStageModelInputVariableOutsideMergedSet() {
        RiskModelVersionMapper modelMapper = mock(RiskModelVersionMapper.class);
        RiskVariableSetMapper setMapper = mock(RiskVariableSetMapper.class);
        RiskVariableSetItemMapper itemMapper = mock(RiskVariableSetItemMapper.class);
        StrategyDependencyValidator stagedValidator = new StrategyDependencyValidator(variableMapper,
            variableVersionMapper, setMapper, itemMapper, modelMapper);
        RiskModelVersion approved = approvedModel();
        when(modelMapper.selectById(900L)).thenReturn(approved);
        RiskVariableSet set = new RiskVariableSet();
        set.setVariableSetId(20L);
        set.setVersionNo("VS2");
        set.setVersionStatus("PUBLISHED");
        when(setMapper.selectById(20L)).thenReturn(set);
        RiskVariableSetItem creditItem = new RiskVariableSetItem();
        creditItem.setVariableCode("amount");
        creditItem.setVariableVersion("V1");
        creditItem.setVariableVersionId(1L);
        when(itemMapper.selectBySetId(20L)).thenReturn(List.of(creditItem));
        when(variableVersionMapper.selectById(1L)).thenReturn(publishedVersion("NUMBER"));
        CompiledStrategy staged = new StrategyCompiler().compile(new StrategyDefinition("CREDIT_DEFAULT", "V5",
            "fraud_model",
            List.of(StrategyNode.staged("fraud_model", "MODEL", Map.of("modelVersionId", 900L,
                "inputVariables", List.of("fraudSignal")), "FRAUD"),
                StrategyNode.staged("fraud_rule", "RULE_SET", Map.of(), "FRAUD"),
                StrategyNode.staged("credit_rule", "RULE_SET", Map.of(), "CREDIT")),
            List.of(StrategyEdge.between("fraud_model", "fraud_rule")),
            List.of(StrategyStage.of("FRAUD"),
                StrategyStage.gated("CREDIT", "FRAUD", List.of("PASS")))));

        StrategyValidationException exception = assertThrows(StrategyValidationException.class,
            () -> stagedValidator.validate(staged, 20L, "VS2"));
        assertTrue(exception.getMessage().contains("固定变量集之外的变量: fraudSignal"));
    }

    @Test
    @DisplayName("阶段节点引用未批准模型版本或非法名单配置被依赖检查拒绝")
    void shouldRejectUnapprovedModelAndIllegalListConfiguration() {
        RiskModelVersionMapper modelMapper = mock(RiskModelVersionMapper.class);
        StrategyDependencyValidator stagedValidator = new StrategyDependencyValidator(variableMapper,
            variableVersionMapper, mock(RiskVariableSetMapper.class), mock(RiskVariableSetItemMapper.class),
            modelMapper);
        RiskModelVersion draft = approvedModel();
        draft.setApprovalStatus("PENDING");
        draft.setVersionStatus("DRAFT");
        when(modelMapper.selectById(901L)).thenReturn(draft);
        RiskModelVersion approved = approvedModel();
        when(modelMapper.selectById(900L)).thenReturn(approved);
        CompiledStrategy unapprovedModel = new StrategyCompiler().compile(new StrategyDefinition("CREDIT_DEFAULT",
            "V5", "fraud_model",
            List.of(StrategyNode.staged("fraud_model", "MODEL", Map.of("modelVersionId", 901L), "FRAUD"),
                StrategyNode.staged("fraud_rule", "RULE_SET", Map.of(), "FRAUD"),
                StrategyNode.staged("credit_rule", "RULE_SET", Map.of(), "CREDIT")),
            List.of(StrategyEdge.between("fraud_model", "fraud_rule")),
            List.of(StrategyStage.of("FRAUD"), StrategyStage.gated("CREDIT", "FRAUD", List.of("PASS")))));
        CompiledStrategy illegalList = new StrategyCompiler().compile(new StrategyDefinition("CREDIT_DEFAULT",
            "V5", "fraud_list",
            List.of(StrategyNode.staged("fraud_list", "LIST", Map.of("subjectType", "CUSTOMER",
                "listType", "PURPLE", "unavailablePolicy", "BROKEN"), "FRAUD"),
                StrategyNode.staged("fraud_rule", "RULE_SET", Map.of(), "FRAUD"),
                StrategyNode.staged("credit_rule", "RULE_SET", Map.of(), "CREDIT")),
            List.of(StrategyEdge.between("fraud_list", "fraud_rule")),
            List.of(StrategyStage.of("FRAUD"), StrategyStage.gated("CREDIT", "FRAUD", List.of("PASS")))));

        StrategyValidationException modelError = assertThrows(StrategyValidationException.class,
            () -> stagedValidator.validate(unapprovedModel, null, null));
        StrategyValidationException listError = assertThrows(StrategyValidationException.class,
            () -> stagedValidator.validate(illegalList, null, null));
        assertTrue(modelError.getMessage().contains("未批准或不可用"));
        assertTrue(listError.getMessage().contains("名单节点类型非法"));
    }

    private RiskModelVersion approvedModel() {
        RiskModelVersion version = new RiskModelVersion();
        version.setModelVersionId(900L);
        version.setModelId(9L);
        version.setVersionNo("V1");
        version.setVersionStatus("DEPLOYED");
        version.setApprovalStatus("APPROVED");
        return version;
    }

    private RiskVariable enabledVariable() {
        RiskVariable variable = new RiskVariable();
        variable.setVariableId(1L);
        variable.setVariableCode("amount");
        variable.setVariableStatus("ENABLED");
        variable.setCurrentVersion("V1");
        return variable;
    }

    private RiskVariableVersion publishedVersion(String dataType) {
        RiskVariableVersion version = new RiskVariableVersion();
        version.setVariableVersionId(1L);
        version.setVariableId(1L);
        version.setVersionNo("V1");
        version.setVersionStatus("PUBLISHED");
        version.setDataType(dataType);
        return version;
    }
}
