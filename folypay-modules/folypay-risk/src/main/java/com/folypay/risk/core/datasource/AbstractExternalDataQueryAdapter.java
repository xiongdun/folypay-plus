package com.folypay.risk.core.datasource;

import com.folypay.common.core.utils.StringUtils;
import com.folypay.risk.config.properties.RiskExternalDataProperties;
import com.folypay.risk.core.variable.VariableDefinition;
import tools.jackson.databind.json.JsonMapper;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;

/**
 * 外部数据适配器通用框架：校验响应字段白名单与类型、执行字段映射并防止畸形结构写入特征。
 */
public abstract class AbstractExternalDataQueryAdapter implements ExternalDataQueryAdapter {

    private final JsonMapper jsonMapper;
    private final Function<RiskExternalDataProperties.Provider, DataSourceClient> clientFactory;
    private final Map<String, String> fieldAliases;

    protected AbstractExternalDataQueryAdapter(JsonMapper jsonMapper) {
        this(jsonMapper, null, Map.of());
    }

    protected AbstractExternalDataQueryAdapter(JsonMapper jsonMapper,
                                               Function<RiskExternalDataProperties.Provider, DataSourceClient> clientFactory) {
        this(jsonMapper, clientFactory, Map.of());
    }

    protected AbstractExternalDataQueryAdapter(JsonMapper jsonMapper,
                                               Function<RiskExternalDataProperties.Provider, DataSourceClient> clientFactory,
                                               Map<String, String> fieldAliases) {
        this.jsonMapper = Objects.requireNonNull(jsonMapper, "JSON解析器不能为空");
        this.clientFactory = clientFactory;
        this.fieldAliases = fieldAliases == null ? Map.of() : Map.copyOf(fieldAliases);
    }

    /** 响应根对象必须包含的字段及类型。 */
    protected abstract Map<String, FieldType> requiredFields();

    /** 响应根对象允许出现但非必需的字段及类型。 */
    protected abstract Map<String, FieldType> optionalFields();

    /** 供应商接口相对路径。 */
    protected abstract String relativePath();

    @Override
    public DataSourceClient rawClient(RiskExternalDataProperties.Provider config) {
        if (config != null && config.isMockEnabled()) {
            return request -> {
                Map<String, Object> body = mockResponse();
                Instant available = Instant.now().minusSeconds(1);
                return new DataSourceResponse(body, available, available,
                    "MOCK-" + dataSourceCode(), "mock://" + dataSourceCode() + relativePath(), 200);
            };
        }
        if (clientFactory != null) {
            return clientFactory.apply(config);
        }
        return new HttpJsonDataSourceClient(config, jsonMapper, relativePath());
    }

    /** 测试环境的确定性模拟响应；仅在供应商 mock-enabled 开启时使用。 */
    protected Map<String, Object> mockResponse() {
        throw new IllegalStateException("数据源未提供模拟响应: " + dataSourceCode());
    }

    @Override
    public Object validateAndMap(VariableDefinition definition, Object responseValue) {
        validateResponse(responseValue);
        return mapField(definition, responseValue);
    }

    /** 校验响应结构：缺少必填字段、类型不符或出现未批准字段都视为适配异常。 */
    public void validateResponse(Object responseValue) {
        if (!(responseValue instanceof Map<?, ?> map)) {
            throw anomaly("EXTERNAL_RESPONSE_SCHEMA_INVALID", "$", "外部响应不是JSON对象");
        }
        Set<String> allowed = new LinkedHashSet<>(requiredFields().keySet());
        allowed.addAll(optionalFields().keySet());
        for (Map.Entry<?, ?> entry : map.entrySet()) {
            String key = String.valueOf(entry.getKey());
            if (!allowed.contains(key)) {
                throw anomaly("EXTERNAL_RESPONSE_UNEXPECTED_FIELD", key, "外部响应包含未批准字段: " + key);
            }
        }
        for (Map.Entry<String, FieldType> entry : requiredFields().entrySet()) {
            String field = entry.getKey();
            if (!map.containsKey(field) || map.get(field) == null) {
                throw anomaly("EXTERNAL_RESPONSE_MISSING_FIELD", field, "外部响应缺少必填字段: " + field);
            }
            if (!entry.getValue().matches(map.get(field), true)) {
                throw anomaly("EXTERNAL_RESPONSE_FIELD_TYPE_MISMATCH", field,
                    "外部响应字段类型不符: " + field + " 期望 " + entry.getValue());
            }
        }
        for (Map.Entry<String, FieldType> entry : optionalFields().entrySet()) {
            String field = entry.getKey();
            if (map.containsKey(field) && map.get(field) != null
                && !entry.getValue().matches(map.get(field), false)) {
                throw anomaly("EXTERNAL_RESPONSE_FIELD_TYPE_MISMATCH", field,
                    "外部响应字段类型不符: " + field + " 期望 " + entry.getValue());
            }
        }
    }

    private Object mapField(VariableDefinition definition, Object responseValue) {
        Map<?, ?> map = (Map<?, ?>) responseValue;
        String requested = StringUtils.blankToDefault(definition.sourceField(), definition.variableCode());
        String mappedField = fieldAliases.getOrDefault(requested, requested);
        Object value = resolvePath(map, mappedField);
        if (value == null) {
            throw anomaly("EXTERNAL_RESPONSE_MAPPING_FIELD_MISSING", mappedField,
                "外部响应无法映射变量字段: " + definition.variableCode());
        }
        if (!matchesDataType(value, definition.dataType())) {
            throw anomaly("EXTERNAL_RESPONSE_MAPPING_TYPE_MISMATCH", mappedField,
                "外部响应字段与变量类型不符: " + definition.variableCode());
        }
        return value;
    }

    private Object resolvePath(Map<?, ?> map, String path) {
        if (map.containsKey(path)) {
            return map.get(path);
        }
        Object current = map;
        for (String segment : path.split("\\.")) {
            if (!(current instanceof Map<?, ?> segmentMap) || !segmentMap.containsKey(segment)) {
                return null;
            }
            current = segmentMap.get(segment);
        }
        return current;
    }

    private boolean matchesDataType(Object value, String dataType) {
        String type = StringUtils.blankToDefault(dataType, "").toUpperCase();
        return switch (type) {
            case "NUMBER", "DECIMAL", "INTEGER" -> value instanceof Number;
            case "BOOLEAN" -> value instanceof Boolean;
            case "STRING", "DATETIME" -> value instanceof CharSequence;
            case "JSON" -> value instanceof Map<?, ?> || value instanceof Iterable<?> || value instanceof CharSequence;
            default -> false;
        };
    }

    protected static Map<String, String> aliasMap(String... pairs) {
        Map<String, String> result = new LinkedHashMap<>();
        for (int index = 0; index + 1 < pairs.length; index += 2) {
            result.put(pairs[index], pairs[index + 1]);
        }
        return result;
    }

    private DataSourceResponseAnomalyException anomaly(String code, String field, String message) {
        return new DataSourceResponseAnomalyException(code, field, message);
    }

    /** 外部响应字段类型。 */
    public enum FieldType {
        NUMBER, STRING, BOOLEAN, LIST, OBJECT, ANY;

        boolean matches(Object value, boolean required) {
            return switch (this) {
                case NUMBER -> value instanceof Number;
                case STRING -> value instanceof CharSequence text && (!required || !text.toString().isBlank());
                case BOOLEAN -> value instanceof Boolean;
                case LIST -> value instanceof Iterable<?>;
                case OBJECT -> value instanceof Map<?, ?>;
                case ANY -> value != null;
            };
        }
    }
}
