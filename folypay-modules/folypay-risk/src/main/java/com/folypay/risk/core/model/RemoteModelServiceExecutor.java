package com.folypay.risk.core.model;

import com.folypay.common.core.utils.StringUtils;
import com.folypay.common.encrypt.utils.EncryptUtils;
import com.folypay.risk.config.properties.RiskModelServiceProperties;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpTimeoutException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * PMML 与机器学习模型服务公共执行契约：固定模型版本、制品哈希与服务版本，
 * 校验输入契约与服务输出结构，保留逐项贡献、原因码和实际服务版本，不以默认分数代替失败。
 */
public abstract class RemoteModelServiceExecutor implements ModelExecutor {

    private final RiskModelServiceProperties properties;
    private final JsonMapper jsonMapper;
    private final String modelType;

    protected RemoteModelServiceExecutor(RiskModelServiceProperties properties, JsonMapper jsonMapper,
                                         String modelType) {
        if (properties == null || jsonMapper == null) {
            throw new IllegalArgumentException("模型服务配置与 JsonMapper 不能为 null");
        }
        this.properties = properties;
        this.jsonMapper = jsonMapper;
        this.modelType = modelType;
    }

    @Override
    public String supportedModelType() {
        return modelType;
    }

    protected RiskModelServiceProperties properties() {
        return properties;
    }

    /** 子类可追加模型类型级开关校验。 */
    protected void assertTypeEnabled() {
    }

    @Override
    public ModelExecutionResult execute(ModelExecutionRequest request) {
        ModelMetadata metadata = validateRequest(request);
        assertTypeEnabled();
        assertServiceConfigured();
        String artifactContent = request.artifactContent();
        if (!metadata.artifactHash().trim().equalsIgnoreCase(EncryptUtils.encryptBySha256(artifactContent))) {
            throw new ModelExecutionException("模型制品哈希不匹配，拒绝执行: " + metadata.modelCode());
        }
        Contract contract = parseContract(artifactContent);
        if (StringUtils.isBlank(metadata.serviceVersion())
            || !contract.serviceVersion().equalsIgnoreCase(metadata.serviceVersion().trim())) {
            throw new ModelConfigurationException("模型服务版本不匹配: 登记=" + metadata.serviceVersion()
                + ", 制品契约=" + contract.serviceVersion());
        }
        if (StringUtils.isNotBlank(contract.modelType())
            && !modelType.equalsIgnoreCase(contract.modelType().trim())) {
            throw new ModelConfigurationException("模型制品契约类型不匹配: 期望=" + modelType
                + ", 契约=" + contract.modelType());
        }
        ModelInputContractValidator.validate(request.inputs(), contract.inputContract());
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("modelCode", metadata.modelCode());
        payload.put("modelType", modelType);
        payload.put("modelVersion", metadata.modelVersion());
        payload.put("variableSetCode", metadata.variableSetCode());
        payload.put("variableSetVersion", metadata.variableSetVersion());
        payload.put("artifactHash", metadata.artifactHash());
        payload.put("serviceVersion", contract.serviceVersion());
        payload.put("inputs", new LinkedHashMap<>(request.inputs()));
        String responseBody = post(metadata, payload);
        return parseResponse(metadata, contract, responseBody);
    }

    private ModelMetadata validateRequest(ModelExecutionRequest request) {
        if (request == null) {
            throw new ModelExecutionException("模型执行请求不能为 null");
        }
        ModelMetadata metadata = request.metadata();
        if (metadata == null) {
            throw new ModelExecutionException("模型元数据不能为 null");
        }
        requireText(metadata.modelCode(), "模型编码");
        requireText(metadata.modelVersion(), "模型版本");
        requireText(metadata.variableSetCode(), "变量集编码");
        requireText(metadata.variableSetVersion(), "变量集版本");
        requireText(metadata.artifactHash(), "模型制品哈希");
        String artifactHash = metadata.artifactHash().trim();
        requireText(metadata.modelType(), "模型类型");
        if (!modelType.equalsIgnoreCase(metadata.modelType().trim())) {
            throw new ModelExecutionException("模型类型不受支持: " + metadata.modelType());
        }
        if (!artifactHash.matches("(?i)[0-9a-f]{64}")) {
            throw new ModelExecutionException("模型制品哈希必须为 64 位 SHA-256 十六进制值");
        }
        if (!metadata.approved()) {
            throw new ModelExecutionException("模型版本尚未批准，拒绝执行: " + metadata.modelCode());
        }
        if (StringUtils.isBlank(request.artifactContent())) {
            throw new ModelExecutionException("模型制品内容不能为空");
        }
        if (request.inputs() == null) {
            throw new ModelExecutionException("模型输入 Map 不能为 null");
        }
        return metadata;
    }

    private void assertServiceConfigured() {
        if (!properties.isEnabled()) {
            throw new ModelConfigurationException("模型服务未启用，拒绝调用: " + modelType);
        }
        requireText(properties.getProvider(), "模型服务供应商");
        requireText(properties.getBaseUrl(), "模型服务地址");
        requireText(properties.getToken(), "模型服务凭证");
        if (properties.getConnectTimeout() == null || properties.getConnectTimeout().isNegative()
            || properties.getConnectTimeout().isZero()) {
            throw new ModelConfigurationException("模型服务连接超时配置非法");
        }
        if (properties.getRequestTimeout() == null || properties.getRequestTimeout().isNegative()
            || properties.getRequestTimeout().isZero()) {
            throw new ModelConfigurationException("模型服务请求超时配置非法");
        }
    }

    private Contract parseContract(String artifactContent) {
        try {
            JsonNode root = jsonMapper.readTree(artifactContent);
            if (root == null || !root.isObject()) {
                throw new ModelConfigurationException("模型服务契约制品必须为 JSON 对象");
            }
            String serviceVersion = text(root, "serviceVersion");
            if (StringUtils.isBlank(serviceVersion)) {
                throw new ModelConfigurationException("模型服务契约缺少 serviceVersion");
            }
            String contractType = text(root, "modelType");
            if (StringUtils.isNotBlank(contractType) && !modelType.equalsIgnoreCase(contractType.trim())) {
                throw new ModelConfigurationException("模型服务契约 modelType 不匹配: " + contractType);
            }
            JsonNode schema = root.get("inputContract");
            if (schema == null || !schema.isArray() || schema.isEmpty()) {
                throw new ModelConfigurationException("模型服务契约缺少 inputContract");
            }
            List<InputVariableSpec> specs = new ArrayList<>();
            for (JsonNode item : schema) {
                if (item == null || !item.isObject()) {
                    throw new ModelConfigurationException("模型服务契约 inputContract 元素非法");
                }
                String code = text(item, "code");
                if (StringUtils.isBlank(code)) {
                    throw new ModelConfigurationException("模型服务契约输入变量缺少 code");
                }
                String type = StringUtils.blankToDefault(text(item, "type"), "NUMBER");
                boolean required = item.has("required") && item.get("required").booleanValue();
                BigDecimal min = number(item, "min");
                BigDecimal max = number(item, "max");
                Set<String> allowed = new LinkedHashSet<>();
                JsonNode allowedNode = item.get("allowedValues");
                if (allowedNode != null) {
                    if (!allowedNode.isArray()) {
                        throw new ModelConfigurationException("模型服务契约 allowedValues 必须为数组");
                    }
                    for (JsonNode value : allowedNode) {
                        allowed.add(value.asString());
                    }
                }
                specs.add(new InputVariableSpec(code.trim(), type.trim().toUpperCase(Locale.ROOT), required, min,
                    max, allowed));
            }
            Integer scoreScale = root.has("scoreScale") && root.get("scoreScale").isNumber()
                ? root.get("scoreScale").asInt() : 4;
            if (scoreScale < 0 || scoreScale > 8) {
                throw new ModelConfigurationException("模型服务契约 scoreScale 必须在 0-8 之间");
            }
            List<String> allowedGrades = new ArrayList<>();
            JsonNode gradesNode = root.get("allowedGrades");
            if (gradesNode != null) {
                if (!gradesNode.isArray()) {
                    throw new ModelConfigurationException("模型服务契约 allowedGrades 必须为数组");
                }
                for (JsonNode grade : gradesNode) {
                    if (!grade.isString() || StringUtils.isBlank(grade.asString())) {
                        throw new ModelConfigurationException("模型服务契约 allowedGrades 元素非法");
                    }
                    allowedGrades.add(grade.asString().trim().toUpperCase(Locale.ROOT));
                }
            }
            return new Contract(serviceVersion.trim(), contractType, List.copyOf(specs), scoreScale,
                List.copyOf(allowedGrades));
        } catch (ModelExecutionException exception) {
            throw exception;
        } catch (RuntimeException exception) {
            throw new ModelConfigurationException("模型服务契约制品解析失败", exception);
        }
    }

    private String post(ModelMetadata metadata, Map<String, Object> payload) {
        String baseUrl = properties.getBaseUrl().trim().replaceAll("/+$", "");
        String url = baseUrl + "/v1/models/" + encode(metadata.modelCode()) + "/versions/"
            + encode(metadata.modelVersion()) + "/predict";
        Duration timeout = properties.getRequestTimeout();
        HttpRequest httpRequest;
        try {
            httpRequest = HttpRequest.newBuilder(URI.create(url))
                .timeout(timeout)
                .header("Authorization", "Bearer " + properties.getToken().trim())
                .header("Content-Type", "application/json")
                .header("Accept", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(jsonMapper.writeValueAsString(payload),
                    StandardCharsets.UTF_8))
                .build();
        } catch (RuntimeException exception) {
            throw new ModelConfigurationException("模型服务地址或请求构造失败: " + url, exception);
        }
        HttpClient client = HttpClient.newBuilder().connectTimeout(properties.getConnectTimeout()).build();
        try {
            HttpResponse<String> response = client.send(httpRequest, HttpResponse.BodyHandlers.ofString(
                StandardCharsets.UTF_8));
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                throw new ModelExecutionException("模型服务返回非成功状态: " + response.statusCode()
                    + ", model=" + metadata.modelCode() + ":" + metadata.modelVersion());
            }
            return response.body();
        } catch (HttpTimeoutException exception) {
            throw new ModelExecutionException("模型服务调用超时: " + timeout.toMillis() + "ms, model="
                + metadata.modelCode() + ":" + metadata.modelVersion(), exception);
        } catch (IOException exception) {
            if (hasTimeoutCause(exception)) {
                throw new ModelExecutionException("模型服务调用超时: " + timeout.toMillis() + "ms, model="
                    + metadata.modelCode() + ":" + metadata.modelVersion(), exception);
            }
            throw new ModelExecutionException("模型服务调用失败: " + exception.getMessage(), exception);
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new ModelExecutionException("模型服务调用被中断", exception);
        }
    }

    private boolean hasTimeoutCause(Throwable throwable) {
        Throwable current = throwable;
        while (current != null) {
            if (current instanceof java.util.concurrent.TimeoutException) {
                return true;
            }
            current = current.getCause();
        }
        return false;
    }

    private ModelExecutionResult parseResponse(ModelMetadata metadata, Contract contract, String responseBody) {
        if (StringUtils.isBlank(responseBody)) {
            throw new ModelExecutionException("模型服务返回空响应，拒绝采用默认分数");
        }
        try {
            JsonNode root = jsonMapper.readTree(responseBody);
            if (root == null || !root.isObject()) {
                throw new ModelExecutionException("模型服务响应必须为 JSON 对象");
            }
            String responseServiceVersion = text(root, "serviceVersion");
            if (StringUtils.isBlank(responseServiceVersion)
                || !contract.serviceVersion().equalsIgnoreCase(responseServiceVersion.trim())) {
                throw new ModelExecutionException("模型服务响应版本不匹配: 期望=" + contract.serviceVersion()
                    + ", 实际=" + responseServiceVersion);
            }
            String responseHash = text(root, "artifactHash");
            if (StringUtils.isNotBlank(responseHash)
                && !metadata.artifactHash().equalsIgnoreCase(responseHash.trim())) {
                throw new ModelExecutionException("模型服务响应制品哈希不匹配");
            }
            String responseVersion = text(root, "modelVersion");
            if (StringUtils.isNotBlank(responseVersion) && !metadata.modelVersion().equals(responseVersion.trim())) {
                throw new ModelExecutionException("模型服务响应模型版本不匹配: 期望=" + metadata.modelVersion()
                    + ", 实际=" + responseVersion);
            }
            String responseCode = text(root, "modelCode");
            if (StringUtils.isNotBlank(responseCode) && !metadata.modelCode().equals(responseCode.trim())) {
                throw new ModelExecutionException("模型服务响应模型编码不匹配");
            }
            JsonNode scoreNode = root.get("score");
            if (scoreNode == null || !scoreNode.isNumber()) {
                throw new ModelExecutionException("模型服务响应缺少数值 score");
            }
            BigDecimal score = scoreNode.decimalValue().setScale(contract.scoreScale(), RoundingMode.HALF_UP);
            String grade = text(root, "grade");
            if (StringUtils.isBlank(grade)) {
                throw new ModelExecutionException("模型服务响应缺少 grade");
            }
            grade = grade.trim().toUpperCase(Locale.ROOT);
            if (!contract.allowedGrades().isEmpty() && !contract.allowedGrades().contains(grade)) {
                throw new ModelExecutionException("模型服务响应等级不在批准范围: " + grade);
            }
            List<String> reasonCodes = new ArrayList<>();
            JsonNode reasonsNode = root.get("reasonCodes");
            if (reasonsNode != null) {
                if (!reasonsNode.isArray()) {
                    throw new ModelExecutionException("模型服务响应 reasonCodes 必须为数组");
                }
                for (JsonNode reason : reasonsNode) {
                    if (reason.isString() && StringUtils.isNotBlank(reason.asString())) {
                        reasonCodes.add(reason.asString());
                    }
                }
            }
            List<ModelContribution> contributions = new ArrayList<>();
            JsonNode contributionsNode = root.get("contributions");
            if (contributionsNode != null) {
                if (!contributionsNode.isArray()) {
                    throw new ModelExecutionException("模型服务响应 contributions 必须为数组");
                }
                for (JsonNode item : contributionsNode) {
                    if (item == null || !item.isObject()) {
                        throw new ModelExecutionException("模型服务响应贡献项必须为对象");
                    }
                    String variableCode = text(item, "variableCode");
                    if (StringUtils.isBlank(variableCode)) {
                        throw new ModelExecutionException("模型服务响应贡献项缺少 variableCode");
                    }
                    BigDecimal contribution = number(item, "contribution");
                    if (contribution == null) {
                        throw new ModelExecutionException("模型服务响应贡献项缺少数值 contribution: " + variableCode);
                    }
                    String binCode = StringUtils.blankToDefault(text(item, "binCode"), "SERVICE");
                    BigDecimal binScore = number(item, "binScore");
                    BigDecimal weight = number(item, "weight");
                    boolean missing = item.has("missing") && item.get("missing").booleanValue();
                    contributions.add(new ModelContribution(variableCode.trim(), binCode,
                        binScore == null ? contribution : binScore,
                        weight == null ? BigDecimal.ONE : weight,
                        contribution, StringUtils.blankToDefault(text(item, "reasonCode"), ""), missing));
                }
            }
            return new ModelExecutionResult(metadata, score, grade, reasonCodes, contributions,
                contract.serviceVersion());
        } catch (ModelExecutionException exception) {
            throw exception;
        } catch (RuntimeException exception) {
            throw new ModelExecutionException("模型服务响应解析失败", exception);
        }
    }

    private String text(JsonNode node, String field) {
        JsonNode value = node.get(field);
        return value == null || value.isNull() ? null : value.asString();
    }

    private BigDecimal number(JsonNode node, String field) {
        JsonNode value = node.get(field);
        if (value == null || value.isNull()) {
            return null;
        }
        if (!value.isNumber()) {
            throw new ModelConfigurationException("字段必须为数值: " + field);
        }
        return value.decimalValue();
    }

    private void requireText(String value, String name) {
        if (StringUtils.isBlank(value)) {
            throw new ModelConfigurationException(name + "不能为空");
        }
    }

    private String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8).replace("+", "%20");
    }

    private record Contract(
        String serviceVersion,
        String modelType,
        List<InputVariableSpec> inputContract,
        int scoreScale,
        List<String> allowedGrades
    ) {
    }
}
