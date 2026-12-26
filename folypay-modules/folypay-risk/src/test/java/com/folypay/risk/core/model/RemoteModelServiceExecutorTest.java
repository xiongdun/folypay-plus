package com.folypay.risk.core.model;

import com.folypay.common.encrypt.utils.EncryptUtils;
import com.folypay.risk.config.properties.RiskModelServiceProperties;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.math.BigDecimal;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@DisplayName("PMML/机器学习模型服务执行契约：输入校验、服务版本、贡献保存与超时")
class RemoteModelServiceExecutorTest {

    private static final String ML_CONTRACT = """
        {
          "serviceVersion": "mlsvc-v2",
          "modelType": "ML_SERVICE",
          "scoreScale": 2,
          "inputContract": [
            {"code": "age", "type": "INTEGER", "required": true, "min": 18, "max": 70},
            {"code": "region", "type": "STRING", "required": true, "allowedValues": ["MX", "US"]},
            {"code": "income", "type": "NUMBER", "required": false, "min": 0, "max": 100000}
          ],
          "allowedGrades": ["LOW", "MEDIUM", "HIGH"]
        }
        """;
    private static final String PMML_CONTRACT = """
        {
          "serviceVersion": "pmml-v1",
          "modelType": "PMML",
          "scoreScale": 2,
          "inputContract": [{"code": "age", "type": "INTEGER", "required": true, "min": 18, "max": 70}],
          "allowedGrades": ["LOW", "HIGH"]
        }
        """;

    private final JsonMapper jsonMapper = JsonMapper.builder().build();
    private HttpServer server;
    private final AtomicReference<String> responseBody = new AtomicReference<>();
    private final AtomicReference<String> requestBody = new AtomicReference<>();
    private final AtomicReference<String> authorization = new AtomicReference<>();
    private volatile long delayMillis = 0;

    @BeforeEach
    void startServer() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/v1/models/", exchange -> {
            requestBody.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            authorization.set(exchange.getRequestHeaders().getFirst("Authorization"));
            if (delayMillis > 0) {
                try {
                    Thread.sleep(delayMillis);
                } catch (InterruptedException exception) {
                    Thread.currentThread().interrupt();
                }
            }
            byte[] body = responseBody.get().getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, body.length);
            exchange.getResponseBody().write(body);
            exchange.close();
        });
        server.start();
    }

    @AfterEach
    void stopServer() {
        server.stop(0);
    }

    @Test
    @DisplayName("机器学习模型服务按固定契约执行并返回分数、等级、原因码与逐项贡献")
    void shouldExecuteMlServiceWithContract() {
        String hash = EncryptUtils.encryptBySha256(ML_CONTRACT);
        responseBody.set(mlResponse(hash, "mlsvc-v2", 720.126, "MEDIUM", List.of("R_AGE", "R_REGION")));
        MachineLearningModelExecutor executor = new MachineLearningModelExecutor(properties(true, true,
            Duration.ofSeconds(2)), jsonMapper);
        Map<String, Object> inputs = new LinkedHashMap<>();
        inputs.put("age", 32);
        inputs.put("region", "MX");
        inputs.put("income", new BigDecimal("12000.50"));

        ModelExecutionResult result = executor.execute(new ModelExecutionRequest(
            metadata("app-model", "ML_SERVICE", "V1", hash, true, "mlsvc-v2"), ML_CONTRACT, inputs));

        assertAll(
            () -> assertEquals("ML_SERVICE", executor.supportedModelType()),
            () -> assertTrue(executor.supports("ml_service")),
            () -> assertEquals(0, new BigDecimal("720.13").compareTo(result.score())),
            () -> assertEquals("MEDIUM", result.grade()),
            () -> assertEquals("mlsvc-v2", result.serviceVersion()),
            () -> assertEquals(List.of("R_AGE", "R_REGION"), result.reasonCodes()),
            () -> assertEquals(1, result.contributions().size()),
            () -> assertEquals("age", result.contributions().getFirst().variableCode()),
            () -> assertEquals(0, new BigDecimal("60").compareTo(result.contributions().getFirst().contribution())),
            () -> assertEquals("Bearer test-token", authorization.get()),
            () -> assertTrue(requestBody.get().contains(hash)),
            () -> assertTrue(requestBody.get().contains("mlsvc-v2")),
            () -> assertTrue(requestBody.get().contains("\"age\":32"))
        );
    }

    @Test
    @DisplayName("PMML 模型服务需开启 PMML 开关并按契约执行")
    void shouldExecutePmmlOnlyWhenEnabled() {
        String hash = EncryptUtils.encryptBySha256(PMML_CONTRACT);
        responseBody.set(pmmlResponse(hash));
        PmmlModelExecutor disabled = new PmmlModelExecutor(properties(true, false, Duration.ofSeconds(2)), jsonMapper);
        ModelExecutionRequest request = new ModelExecutionRequest(
            metadata("pmml-model", "PMML", "V2", hash, true, "pmml-v1"), PMML_CONTRACT, Map.of("age", 30));
        assertTrue(assertThrows(ModelConfigurationException.class, () -> disabled.execute(request))
            .getMessage().contains("PMML"));

        PmmlModelExecutor enabled = new PmmlModelExecutor(properties(true, true, Duration.ofSeconds(2)), jsonMapper);
        ModelExecutionResult result = enabled.execute(request);

        assertAll(
            () -> assertEquals("PMML", enabled.supportedModelType()),
            () -> assertEquals("HIGH", result.grade()),
            () -> assertEquals("pmml-v1", result.serviceVersion()),
            () -> assertNotNull(result.contributions())
        );
    }

    @Test
    @DisplayName("输入变量缺失、类型不符、越界或枚举非法时拒绝执行，不以默认分数继续")
    void shouldRejectInputContractViolations() {
        String hash = EncryptUtils.encryptBySha256(ML_CONTRACT);
        responseBody.set(mlResponse(hash, "mlsvc-v2", 700, "MEDIUM", List.of()));
        MachineLearningModelExecutor executor = new MachineLearningModelExecutor(properties(true, true,
            Duration.ofSeconds(2)), jsonMapper);
        ModelMetadata metadata = metadata("app-model", "ML_SERVICE", "V1", hash, true, "mlsvc-v2");

        ModelExecutionException missing = assertThrows(ModelExecutionException.class, () -> executor.execute(
            new ModelExecutionRequest(metadata, ML_CONTRACT, Map.of("region", "MX"))));
        ModelExecutionException typeMismatch = assertThrows(ModelExecutionException.class, () -> executor.execute(
            new ModelExecutionRequest(metadata, ML_CONTRACT, Map.of("age", "abc", "region", "MX"))));
        ModelExecutionException outOfRange = assertThrows(ModelExecutionException.class, () -> executor.execute(
            new ModelExecutionRequest(metadata, ML_CONTRACT, Map.of("age", 90, "region", "MX"))));
        ModelExecutionException invalidEnum = assertThrows(ModelExecutionException.class, () -> executor.execute(
            new ModelExecutionRequest(metadata, ML_CONTRACT, Map.of("age", 30, "region", "BR"))));
        ModelExecutionException unknown = assertThrows(ModelExecutionException.class, () -> executor.execute(
            new ModelExecutionRequest(metadata, ML_CONTRACT, Map.of("age", 30, "region", "MX", "extra", 1))));

        assertAll(
            () -> assertTrue(missing.getMessage().contains("缺少必填变量")),
            () -> assertTrue(typeMismatch.getMessage().contains("类型不符")),
            () -> assertTrue(outOfRange.getMessage().contains("越界")),
            () -> assertTrue(invalidEnum.getMessage().contains("枚举不合法")),
            () -> assertTrue(unknown.getMessage().contains("未声明变量"))
        );
    }

    @Test
    @DisplayName("制品哈希、服务版本、审批状态和响应版本不匹配均拒绝执行")
    void shouldRejectHashVersionAndApprovalMismatch() {
        String hash = EncryptUtils.encryptBySha256(ML_CONTRACT);
        responseBody.set(mlResponse(hash, "mlsvc-v2", 700, "MEDIUM", List.of()));
        MachineLearningModelExecutor executor = new MachineLearningModelExecutor(properties(true, true,
            Duration.ofSeconds(2)), jsonMapper);
        Map<String, Object> inputs = Map.of("age", 30, "region", "MX");

        assertTrue(assertThrows(ModelExecutionException.class, () -> executor.execute(new ModelExecutionRequest(
            metadata("app-model", "ML_SERVICE", "V1", hash, false, "mlsvc-v2"), ML_CONTRACT, inputs)))
            .getMessage().contains("尚未批准"));
        assertTrue(assertThrows(ModelExecutionException.class, () -> executor.execute(new ModelExecutionRequest(
            metadata("app-model", "ML_SERVICE", "V1", hash, true, "mlsvc-v2"), ML_CONTRACT + " ", inputs)))
            .getMessage().contains("哈希不匹配"));
        assertTrue(assertThrows(ModelConfigurationException.class, () -> executor.execute(new ModelExecutionRequest(
            metadata("app-model", "ML_SERVICE", "V1", hash, true, "mlsvc-v1"), ML_CONTRACT, inputs)))
            .getMessage().contains("服务版本不匹配"));

        responseBody.set(mlResponse(hash, "mlsvc-v1", 700, "MEDIUM", List.of()));
        assertTrue(assertThrows(ModelExecutionException.class, () -> executor.execute(new ModelExecutionRequest(
            metadata("app-model", "ML_SERVICE", "V1", hash, true, "mlsvc-v2"), ML_CONTRACT, inputs)))
            .getMessage().contains("响应版本不匹配"));
        responseBody.set(mlResponse(hash, "mlsvc-v2", 700, "CRITICAL", List.of()));
        assertTrue(assertThrows(ModelExecutionException.class, () -> executor.execute(new ModelExecutionRequest(
            metadata("app-model", "ML_SERVICE", "V1", hash, true, "mlsvc-v2"), ML_CONTRACT, inputs)))
            .getMessage().contains("等级不在批准范围"));
    }

    @Test
    @DisplayName("模型服务超时抛出真实超时错误，不采用默认分数")
    void shouldFailOnTimeout() {
        String hash = EncryptUtils.encryptBySha256(ML_CONTRACT);
        responseBody.set(mlResponse(hash, "mlsvc-v2", 700, "MEDIUM", List.of()));
        delayMillis = 300;
        MachineLearningModelExecutor executor = new MachineLearningModelExecutor(
            properties(true, true, Duration.ofMillis(30)), jsonMapper);

        ModelExecutionException exception = assertThrows(ModelExecutionException.class, () -> executor.execute(
            new ModelExecutionRequest(metadata("app-model", "ML_SERVICE", "V1", hash, true, "mlsvc-v2"),
                ML_CONTRACT, Map.of("age", 30, "region", "MX"))));

        assertTrue(exception.getMessage().contains("超时"));
    }

    @Test
    @DisplayName("模型服务未启用或缺少配置时显式失败")
    void shouldFailWhenServiceDisabledOrMisconfigured() {
        String hash = EncryptUtils.encryptBySha256(ML_CONTRACT);
        RiskModelServiceProperties disabled = new RiskModelServiceProperties();
        MachineLearningModelExecutor executor = new MachineLearningModelExecutor(disabled, jsonMapper);

        ModelExecutionException exception = assertThrows(ModelConfigurationException.class, () -> executor.execute(
            new ModelExecutionRequest(metadata("app-model", "ML_SERVICE", "V1", hash, true, "mlsvc-v2"),
                ML_CONTRACT, Map.of("age", 30, "region", "MX"))));
        assertTrue(exception.getMessage().contains("未启用"));
    }

    private RiskModelServiceProperties properties(boolean enabled, boolean pmmlEnabled, Duration requestTimeout) {
        RiskModelServiceProperties properties = new RiskModelServiceProperties();
        properties.setEnabled(enabled);
        properties.setProvider("ml-gateway");
        properties.setBaseUrl("http://127.0.0.1:" + server.getAddress().getPort());
        properties.setToken("test-token");
        properties.setPmmlEnabled(pmmlEnabled);
        properties.setConnectTimeout(Duration.ofSeconds(1));
        properties.setRequestTimeout(requestTimeout);
        return properties;
    }

    private ModelMetadata metadata(String code, String type, String version, String hash, boolean approved,
                                   String serviceVersion) {
        return new ModelMetadata(code, type, version, "VS1", "V1", hash, approved, serviceVersion);
    }

    private String mlResponse(String hash, String serviceVersion, double score, String grade,
                              List<String> reasons) {
        Map<String, Object> response = new LinkedHashMap<>();
        response.put("score", score);
        response.put("grade", grade);
        response.put("serviceVersion", serviceVersion);
        response.put("artifactHash", hash);
        response.put("modelCode", "app-model");
        response.put("modelVersion", "V1");
        response.put("reasonCodes", reasons);
        response.put("contributions", List.of(Map.of("variableCode", "age", "binCode", "ADULT",
            "binScore", 30, "weight", 2, "contribution", 60, "reasonCode", "R_AGE")));
        return jsonMapper.writeValueAsString(response);
    }

    private String pmmlResponse(String hash) {
        Map<String, Object> response = new LinkedHashMap<>();
        response.put("score", 650);
        response.put("grade", "HIGH");
        response.put("serviceVersion", "pmml-v1");
        response.put("artifactHash", hash);
        response.put("modelCode", "pmml-model");
        response.put("modelVersion", "V2");
        response.put("reasonCodes", List.of("PMML_R1"));
        response.put("contributions", List.of(Map.of("variableCode", "age", "contribution", 20)));
        return jsonMapper.writeValueAsString(response);
    }
}
