package com.folypay.mcpdb.nacos;

import com.alibaba.nacos.api.ai.AiService;
import com.alibaba.nacos.api.ai.constant.AiConstants;
import com.alibaba.nacos.api.ai.model.mcp.McpCapability;
import com.alibaba.nacos.api.ai.model.mcp.McpEndpointSpec;
import com.alibaba.nacos.api.ai.model.mcp.McpServerBasicInfo;
import com.alibaba.nacos.api.ai.model.mcp.McpTool;
import com.alibaba.nacos.api.ai.model.mcp.McpToolSpecification;
import com.alibaba.nacos.api.ai.model.mcp.SecurityScheme;
import com.alibaba.nacos.api.exception.NacosException;
import com.folypay.mcpdb.config.ApiKeyAuthFilter;
import com.folypay.mcpdb.config.McpDbProperties;
import io.modelcontextprotocol.server.McpServerFeatures;
import io.modelcontextprotocol.spec.McpSchema;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * McpNacosRegistrar 单元测试
 *
 * @author xiongdun
 * @since 2026/12/29
 */
@DisplayName("Nacos MCP 自动注册")
class McpNacosRegistrarTest {

    private McpDbProperties properties;
    private AiService aiService;
    private List<McpServerFeatures.SyncToolSpecification> tools;

    @BeforeEach
    void setUp() {
        properties = new McpDbProperties();
        McpDbProperties.Nacos nacos = properties.getNacos();
        nacos.setEnabled(true);
        nacos.setServerAddr("127.0.0.1:8848");
        nacos.setUsername("nacos");
        nacos.setPassword("nacos");
        nacos.setNamespace("test-ns");
        nacos.setServerName("folypay-mcp-db");
        nacos.setVersion("1.2.0");
        nacos.setAdvertiseAddress("149.232.136.182");
        nacos.setAdvertisePort(9290);

        aiService = mock(AiService.class);
        McpSchema.Tool tool = McpSchema.Tool.builder()
            .name("query")
            .description("执行只读查询")
            .inputSchema(Map.of("type", "object", "properties", Map.of("sql", Map.of("type", "string"))))
            .build();
        tools = List.of(new McpServerFeatures.SyncToolSpecification(tool, null));
    }

    private McpNacosRegistrar registrar(AiService service) {
        return new McpNacosRegistrar(properties, tools) {
            @Override
            protected AiService createAiService(McpDbProperties.Nacos nacos) {
                return service;
            }
        };
    }

    @Test
    @DisplayName("启动后发布 MCP 服务规格并注册 DIRECT 端点")
    void shouldReleaseServerAndRegisterEndpoint() throws Exception {
        when(aiService.releaseMcpServer(any(McpServerBasicInfo.class), any(McpToolSpecification.class), any(McpEndpointSpec.class))).thenReturn("mcp-id-1");
        McpNacosRegistrar registrar = registrar(aiService);

        registrar.register();

        ArgumentCaptor<McpServerBasicInfo> infoCaptor = ArgumentCaptor.forClass(McpServerBasicInfo.class);
        ArgumentCaptor<McpToolSpecification> toolCaptor = ArgumentCaptor.forClass(McpToolSpecification.class);
        ArgumentCaptor<McpEndpointSpec> endpointCaptor = ArgumentCaptor.forClass(McpEndpointSpec.class);
        verify(aiService).releaseMcpServer(infoCaptor.capture(), toolCaptor.capture(), endpointCaptor.capture());
        verify(aiService).registerMcpServerEndpoint("folypay-mcp-db", "149.232.136.182", 9290, "1.2.0");

        McpServerBasicInfo info = infoCaptor.getValue();
        assertEquals("folypay-mcp-db", info.getName());
        assertEquals(AiConstants.Mcp.MCP_PROTOCOL_STREAMABLE, info.getProtocol());
        assertEquals("1.2.0", info.getVersion());
        assertTrue(info.isEnabled());
        assertTrue(info.getCapabilities().contains(McpCapability.TOOL));
        assertNotNull(info.getVersionDetail());
        assertEquals("1.2.0", info.getVersionDetail().getVersion());
        assertEquals(Boolean.TRUE, info.getVersionDetail().getIs_latest());
        assertNotNull(info.getVersionDetail().getRelease_date());
        assertNotNull(info.getDescription());

        McpToolSpecification toolSpec = toolCaptor.getValue();
        assertEquals(1, toolSpec.getTools().size());
        McpTool nacosTool = toolSpec.getTools().get(0);
        assertEquals("query", nacosTool.getName());
        assertEquals("执行只读查询", nacosTool.getDescription());
        assertEquals("object", nacosTool.getInputSchema().get("type"));
        assertEquals(1, toolSpec.getSecuritySchemes().size());
        SecurityScheme scheme = toolSpec.getSecuritySchemes().get(0);
        assertEquals("apiKey", scheme.getType());
        assertEquals("header", scheme.getIn());
        assertEquals(ApiKeyAuthFilter.API_KEY_HEADER, scheme.getName());

        McpEndpointSpec endpointSpec = endpointCaptor.getValue();
        assertEquals(AiConstants.Mcp.MCP_ENDPOINT_TYPE_DIRECT, endpointSpec.getType());
        assertEquals("149.232.136.182", endpointSpec.getData().get("address"));
        assertEquals("9290", endpointSpec.getData().get("port"));
    }

    @Test
    @DisplayName("关闭注册开关时不创建客户端")
    void shouldSkipWhenDisabled() throws Exception {
        properties.getNacos().setEnabled(false);

        registrar(aiService).register();

        verify(aiService, never()).releaseMcpServer(any(McpServerBasicInfo.class), any(McpToolSpecification.class), any(McpEndpointSpec.class));
        verify(aiService, never()).registerMcpServerEndpoint(anyString(), anyString(), anyInt(), anyString());
    }

    @Test
    @DisplayName("发布失败不抛出异常且关闭客户端")
    void shouldNotFailApplicationWhenReleaseFails() throws Exception {
        when(aiService.releaseMcpServer(any(McpServerBasicInfo.class), any(McpToolSpecification.class), any(McpEndpointSpec.class))).thenThrow(new NacosException(500, "nacos down"));
        McpNacosRegistrar registrar = registrar(aiService);

        registrar.register();

        verify(aiService).shutdown();
        verify(aiService, never()).registerMcpServerEndpoint(anyString(), anyString(), anyInt(), anyString());
    }

    @Test
    @DisplayName("端点注册失败时保留已发布规格并允许停止时清理客户端")
    void shouldRetainReleasedServerWhenEndpointRegistrationFails() throws Exception {
        when(aiService.releaseMcpServer(any(McpServerBasicInfo.class), any(McpToolSpecification.class), any(McpEndpointSpec.class))).thenReturn("mcp-id-2");
        org.mockito.Mockito.doThrow(new NacosException(500, "endpoint fail"))
            .when(aiService).registerMcpServerEndpoint(anyString(), anyString(), anyInt(), anyString());
        McpNacosRegistrar registrar = registrar(aiService);

        registrar.register();
        registrar.deregister();

        verify(aiService, never()).deregisterMcpServerEndpoint(anyString(), anyString(), anyInt());
        verify(aiService).shutdown();
    }

    @Test
    @DisplayName("服务停止时注销端点并关闭客户端")
    void shouldDeregisterEndpointAndShutdown() throws Exception {
        when(aiService.releaseMcpServer(any(McpServerBasicInfo.class), any(McpToolSpecification.class), any(McpEndpointSpec.class))).thenReturn("mcp-id-3");
        McpNacosRegistrar registrar = registrar(aiService);

        registrar.register();
        registrar.deregister();

        verify(aiService).deregisterMcpServerEndpoint("folypay-mcp-db", "149.232.136.182", 9290);
        verify(aiService).shutdown();
    }

    @Test
    @DisplayName("未注册时停止不调用 Nacos")
    void shouldDoNothingOnDeregisterWhenNotRegistered() throws Exception {
        registrar(aiService).deregister();

        verify(aiService, never()).deregisterMcpServerEndpoint(anyString(), anyString(), anyInt());
        verify(aiService, never()).shutdown();
    }

    @Test
    @DisplayName("构造的服务信息与端点规格符合 Nacos 取值约束")
    void shouldBuildServerInfoAndEndpointSpec() {
        McpNacosRegistrar registrar = registrar(aiService);

        McpServerBasicInfo info = registrar.buildServerInfo(properties.getNacos());
        McpEndpointSpec endpointSpec = registrar.buildEndpointSpec("10.0.0.1", 8080);

        assertEquals("folypay-mcp-db", info.getName());
        assertEquals(AiConstants.Mcp.MCP_PROTOCOL_STREAMABLE, info.getProtocol());
        assertFalse(info.getCapabilities().isEmpty());
        assertEquals(AiConstants.Mcp.MCP_ENDPOINT_TYPE_DIRECT, endpointSpec.getType());
        assertEquals(Map.of("address", "10.0.0.1", "port", "8080"), endpointSpec.getData());
    }
}
