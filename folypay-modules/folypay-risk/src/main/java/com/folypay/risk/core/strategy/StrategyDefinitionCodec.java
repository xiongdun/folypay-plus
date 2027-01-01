package com.folypay.risk.core.strategy;

import com.folypay.risk.core.rule.ComparisonCondition;
import com.folypay.risk.core.rule.Condition;
import com.folypay.risk.core.rule.ConditionCanonicalizer;
import com.folypay.risk.core.rule.ConditionOperator;
import com.folypay.risk.core.rule.LogicalCondition;
import com.folypay.risk.core.rule.LogicalOperator;
import com.folypay.risk.core.rule.ValueType;
import org.springframework.stereotype.Component;
import tools.jackson.core.type.TypeReference;

import java.math.BigDecimal;
import tools.jackson.databind.json.JsonMapper;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 策略管理接口与不可变 DAG 定义之间的受约束 JSON 编解码器。
 */
@Component
public class StrategyDefinitionCodec {

    private final JsonMapper jsonMapper;

    public StrategyDefinitionCodec() {
        this(JsonMapper.builder().build());
    }

    public StrategyDefinitionCodec(JsonMapper jsonMapper) {
        this.jsonMapper = jsonMapper;
    }

    /**
     * 将结构化定义序列化为 JSON，条件树使用明确的 kind 判别字段。
     *
     * @param definition 策略定义
     * @return 策略定义 JSON
     */
    public String toJson(StrategyDefinition definition) {
        if (definition == null) {
            return null;
        }
        return jsonMapper.writeValueAsString(new DefinitionDocument(definition.strategyId(), definition.version(),
            definition.entryNodeId(), definition.nodes(), definition.edges().stream().map(this::edgeDocument).toList(),
            definition.stages().isEmpty() ? null : definition.stages()));
    }

    /**
     * 解析策略定义，不允许任意 SQL、脚本或多态类名进入运行对象。
     *
     * @param content 策略定义 JSON
     * @return 待编译 DAG
     */
    public StrategyDefinition parse(String content) {
        try {
            Map<String, Object> root = jsonMapper.readValue(content, new TypeReference<>() {
            });
            root = decimalValues(root);
            List<StrategyNode> nodes = new ArrayList<>();
            for (Map<String, Object> item : mapList(root.get("nodes"))) {
                nodes.add(new StrategyNode(text(item.get("nodeId")), text(item.get("nodeType")),
                    objectMap(item.get("configuration")), text(item.get("stage"))));
            }
            List<StrategyEdge> edges = new ArrayList<>();
            for (Map<String, Object> item : mapList(root.get("edges"))) {
                edges.add(new StrategyEdge(text(item.get("fromNodeId")), text(item.get("toNodeId")),
                    parseCondition(item.get("condition"))));
            }
            List<StrategyStage> stages = new ArrayList<>();
            for (Map<String, Object> item : mapList(root.get("stages"))) {
                List<String> allowed = new ArrayList<>();
                for (Object verdict : objectList(item.get("allowedVerdicts"))) {
                    if (verdict != null) {
                        allowed.add(verdict.toString());
                    }
                }
                stages.add(new StrategyStage(text(item.get("code")), text(item.get("gateFromStage")), allowed));
            }
            return new StrategyDefinition(text(root.get("strategyId")), text(root.get("version")),
                text(root.get("entryNodeId")), nodes, edges, stages);
        } catch (StrategyValidationException exception) {
            throw exception;
        } catch (RuntimeException exception) {
            throw new StrategyValidationException("策略定义 JSON 不合法: " + exception.getMessage(), exception);
        }
    }

    private EdgeDocument edgeDocument(StrategyEdge edge) {
        return new EdgeDocument(edge.fromNodeId(), edge.toNodeId(),
            edge.condition() == null ? null : ConditionCanonicalizer.canonicalize(edge.condition()));
    }

    /** 解析策略节点或边中的受约束结构化条件。 */
    public Condition parseCondition(Object value) {
        if (value == null) {
            return null;
        }
        Map<String, Object> document = objectMap(value);
        String kind = text(document.get("kind"));
        if (kind == null && document.get("variableCode") != null) {
            kind = "COMPARISON";
        } else if (kind == null && document.get("children") != null) {
            kind = "LOGICAL";
        }
        if ("COMPARISON".equals(kind)) {
            return new ComparisonCondition(text(document.get("variableCode")),
                ValueType.valueOf(text(document.get("valueType"))),
                ConditionOperator.valueOf(text(document.get("operator"))), objectList(document.get("operands")));
        }
        if ("LOGICAL".equals(kind)) {
            List<Condition> children = new ArrayList<>();
            for (Object child : objectList(document.get("children"))) {
                children.add(parseCondition(child));
            }
            return new LogicalCondition(LogicalOperator.valueOf(text(document.get("operator"))), children);
        }
        throw new StrategyValidationException("未知条件类型: " + kind);
    }

    private Map<String, Object> decimalValues(Map<String, Object> source) {
        Map<String, Object> result = new java.util.LinkedHashMap<>();
        source.forEach((key, value) -> result.put(key, decimalValue(value)));
        return result;
    }

    private Object decimalValue(Object value) {
        if (value instanceof Double || value instanceof Float) {
            return new BigDecimal(value.toString());
        }
        if (value instanceof Map<?, ?> map) {
            Map<String, Object> result = new java.util.LinkedHashMap<>();
            map.forEach((key, nested) -> result.put(key.toString(), decimalValue(nested)));
            return result;
        }
        if (value instanceof List<?> list) {
            return list.stream().map(this::decimalValue).toList();
        }
        return value;
    }

    private String text(Object value) {
        return value == null ? null : value.toString();
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> objectMap(Object value) {
        if (value == null) {
            return Map.of();
        }
        if (value instanceof Map<?, ?> map) {
            return (Map<String, Object>) map;
        }
        throw new StrategyValidationException("策略 JSON 节点必须为对象");
    }

    private List<Map<String, Object>> mapList(Object value) {
        List<Map<String, Object>> result = new ArrayList<>();
        for (Object item : objectList(value)) {
            result.add(objectMap(item));
        }
        return result;
    }

    @SuppressWarnings("unchecked")
    private List<Object> objectList(Object value) {
        if (value == null) {
            return List.of();
        }
        if (value instanceof List<?> list) {
            return (List<Object>) list;
        }
        throw new StrategyValidationException("策略 JSON 节点必须为数组");
    }

    private record DefinitionDocument(String strategyId, String version, String entryNodeId,
                                      List<StrategyNode> nodes, List<EdgeDocument> edges,
                                      List<StrategyStage> stages) {
    }

    private record EdgeDocument(String fromNodeId, String toNodeId, Map<String, Object> condition) {
    }
}
