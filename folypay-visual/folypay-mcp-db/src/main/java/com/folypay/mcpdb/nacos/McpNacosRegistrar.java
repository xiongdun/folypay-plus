package com.folypay.mcpdb.nacos;

import com.alibaba.nacos.api.PropertyKeyConst;
import com.alibaba.nacos.api.ai.AiService;
import com.alibaba.nacos.api.ai.constant.AiConstants;
import com.alibaba.nacos.api.ai.model.mcp.McpCapability;
import com.alibaba.nacos.api.ai.model.mcp.McpEndpointSpec;
import com.alibaba.nacos.api.ai.model.mcp.McpServerBasicInfo;
import com.alibaba.nacos.api.ai.model.mcp.McpTool;
import com.alibaba.nacos.api.ai.model.mcp.McpToolSpecification;
import com.alibaba.nacos.api.ai.model.mcp.SecurityScheme;
import com.alibaba.nacos.api.ai.model.mcp.registry.ServerVersionDetail;
import com.alibaba.nacos.client.ai.NacosAiService;
import com.folypay.mcpdb.config.ApiKeyAuthFilter;
import com.folypay.mcpdb.config.McpDbProperties;
import io.modelcontextprotocol.server.McpServerFeatures;
import io.modelcontextprotocol.spec.McpSchema;
import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Properties;

/**
 * Nacos MCP 服务注册器
 *
 * @author xiongdun
 * @since 2026/12/29
 */
public class McpNacosRegistrar {

    private static final Logger log = LoggerFactory.getLogger(McpNacosRegistrar.class);

    private static final String SERVER_DESCRIPTION = "folypay-plus 测试环境数据库只读查询 MCP 服务，支持查询 system、credit、risk、mall 四个业务库的表结构并执行只读 SELECT/WITH 查询。";

    private final McpDbProperties properties;
    private final List<McpServerFeatures.SyncToolSpecification> toolSpecifications;

    private volatile AiService aiService;
    private volatile String registeredName;
    private volatile String registeredAddress;
    private volatile int registeredPort;
    private volatile boolean endpointRegistered;

    /**
     * 构造注册器
     *
     * @param properties         配置
     * @param toolSpecifications Spring AI 暴露的 MCP 工具规格
     * @author xiongdun
     * @since 2026/12/29
     */
    public McpNacosRegistrar(McpDbProperties properties, List<McpServerFeatures.SyncToolSpecification> toolSpecifications) {
        this.properties = properties;
        this.toolSpecifications = toolSpecifications;
    }

    /**
     * 服务启动完成后注册到 Nacos MCP Registry
     *
     * @author xiongdun
     * @since 2026/12/29
     */
    @EventListener(ApplicationReadyEvent.class)
    public void register() {
        McpDbProperties.Nacos nacos = properties.getNacos();
        if (!nacos.isEnabled()) {
            log.info("Nacos MCP 注册已关闭");
            return;
        }
        AiService service = null;
        try {
            service = createAiService(nacos);
            McpServerBasicInfo serverInfo = buildServerInfo(nacos);
            McpToolSpecification toolSpecification = buildToolSpecification();
            McpEndpointSpec endpointSpec = buildEndpointSpec(nacos.getAdvertiseAddress(), nacos.getAdvertisePort());
            String serverId = service.releaseMcpServer(serverInfo, toolSpecification, endpointSpec);
            this.aiService = service;
            this.registeredName = nacos.getServerName();
            this.registeredAddress = nacos.getAdvertiseAddress();
            this.registeredPort = nacos.getAdvertisePort();
            try {
                service.registerMcpServerEndpoint(nacos.getServerName(), nacos.getAdvertiseAddress(),
                    nacos.getAdvertisePort(), nacos.getVersion());
                this.endpointRegistered = true;
            } catch (Exception e) {
                log.warn("Nacos MCP 端点注册失败，服务规格已发布: {}", e.getMessage());
            }
            log.info("Nacos MCP 注册成功: name={}, id={}, address={}, port={}, tools={}",
                nacos.getServerName(), serverId, nacos.getAdvertiseAddress(), nacos.getAdvertisePort(),
                toolSpecification.getTools().size());
        } catch (Exception e) {
            if (service != null) {
                try {
                    service.shutdown();
                } catch (Exception shutdownError) {
                    log.debug("关闭 Nacos AI 客户端失败: {}", shutdownError.getMessage());
                }
            }
            log.error("Nacos MCP 注册失败，MCP 服务仍继续提供能力: {}", e.getMessage(), e);
        }
    }

    /**
     * 服务停止时注销 MCP 端点
     *
     * @author xiongdun
     * @since 2026/12/29
     */
    @PreDestroy
    public void deregister() {
        AiService service = this.aiService;
        if (service == null) {
            return;
        }
        try {
            if (endpointRegistered && registeredName != null) {
                service.deregisterMcpServerEndpoint(registeredName, registeredAddress, registeredPort);
            }
        } catch (Exception e) {
            log.warn("Nacos MCP 端点注销失败: {}", e.getMessage());
        } finally {
            try {
                service.shutdown();
            } catch (Exception e) {
                log.debug("关闭 Nacos AI 客户端失败: {}", e.getMessage());
            }
            this.aiService = null;
            this.endpointRegistered = false;
        }
    }

    /**
     * 创建 Nacos AI 客户端
     *
     * @param nacos Nacos 配置
     * @return AI 客户端
     * @throws Exception 创建失败
     * @author xiongdun
     * @since 2026/12/29
     */
    protected AiService createAiService(McpDbProperties.Nacos nacos) throws Exception {
        Properties clientProperties = new Properties();
        clientProperties.put(PropertyKeyConst.SERVER_ADDR, nacos.getServerAddr());
        clientProperties.put(PropertyKeyConst.NAMESPACE, nacos.getNamespace());
        if (nacos.getUsername() != null && !nacos.getUsername().isBlank()) {
            clientProperties.put(PropertyKeyConst.USERNAME, nacos.getUsername());
            clientProperties.put(PropertyKeyConst.PASSWORD, nacos.getPassword() == null ? "" : nacos.getPassword());
        }
        return new NacosAiService(clientProperties);
    }

    /**
     * 构造 MCP 服务基本信息
     *
     * @param nacos Nacos 配置
     * @return 服务基本信息
     * @author xiongdun
     * @since 2026/12/29
     */
    McpServerBasicInfo buildServerInfo(McpDbProperties.Nacos nacos) {
        McpServerBasicInfo info = new McpServerBasicInfo();
        info.setName(nacos.getServerName());
        info.setProtocol(AiConstants.Mcp.MCP_PROTOCOL_STREAMABLE);
        info.setDescription(SERVER_DESCRIPTION);
        info.setVersion(nacos.getVersion());
        info.setEnabled(true);
        info.setCapabilities(List.of(McpCapability.TOOL));
        ServerVersionDetail versionDetail = new ServerVersionDetail();
        versionDetail.setVersion(nacos.getVersion());
        versionDetail.setIs_latest(Boolean.TRUE);
        versionDetail.setRelease_date(LocalDate.now().toString());
        info.setVersionDetail(versionDetail);
        return info;
    }

    /**
     * 构造 MCP 工具规格
     *
     * @return 工具规格
     * @author xiongdun
     * @since 2026/12/29
     */
    McpToolSpecification buildToolSpecification() {
        List<McpTool> tools = toolSpecifications.stream().map(specification -> {
            McpSchema.Tool source = specification.tool();
            McpTool tool = new McpTool();
            tool.setName(source.name());
            tool.setDescription(source.description());
            tool.setInputSchema(source.inputSchema());
            return tool;
        }).toList();
        McpToolSpecification toolSpecification = new McpToolSpecification();
        toolSpecification.setTools(tools);
        SecurityScheme securityScheme = new SecurityScheme();
        securityScheme.setId("apiKey");
        securityScheme.setType("apiKey");
        securityScheme.setScheme("apiKey");
        securityScheme.setIn("header");
        securityScheme.setName(ApiKeyAuthFilter.API_KEY_HEADER);
        toolSpecification.setSecuritySchemes(List.of(securityScheme));
        return toolSpecification;
    }

    /**
     * 构造 MCP 端点规格
     *
     * @param address 地址
     * @param port    端口
     * @return 端点规格
     * @author xiongdun
     * @since 2026/12/29
     */
    McpEndpointSpec buildEndpointSpec(String address, int port) {
        McpEndpointSpec endpointSpec = new McpEndpointSpec();
        endpointSpec.setType(AiConstants.Mcp.MCP_ENDPOINT_TYPE_DIRECT);
        endpointSpec.setData(Map.of("address", address, "port", String.valueOf(port)));
        return endpointSpec;
    }
}
