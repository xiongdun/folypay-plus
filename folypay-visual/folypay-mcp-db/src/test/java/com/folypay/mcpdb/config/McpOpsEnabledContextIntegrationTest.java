package com.folypay.mcpdb.config;

import com.folypay.mcpdb.McpDbApplication;
import com.folypay.mcpdb.nacos.McpNacosRegistrar;
import com.folypay.mcpdb.ops.McpOpsTools;
import io.modelcontextprotocol.server.McpServerFeatures;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * MCP 运维工具启用上下文集成测试
 *
 * @author xiongdun
 * @since 2026/12/29
 */
@SpringBootTest(classes = McpDbApplication.class, webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
    properties = {
        "folypay.mcp.api-key=test-key",
        "folypay.mcp.db.enabled=false",
        "folypay.mcp.nacos.enabled=false",
        "spring.cloud.nacos.discovery.enabled=false",
        "folypay.mcp.ops.enabled=true",
        "folypay.mcp.ops.services=folypay-mall"
    })
@DisplayName("MCP 数据库服务上下文（运维启用）")
class McpOpsEnabledContextIntegrationTest {

    @Autowired
    private McpOpsTools mcpOpsTools;

    @Autowired
    private McpNacosRegistrar mcpNacosRegistrar;

    @Autowired
    private ObjectProvider<List<McpServerFeatures.SyncToolSpecification>> toolSpecifications;

    @Test
    @DisplayName("启用运维工具时暴露 4 个查询工具与 6 个运维工具，Nacos 仍只含查询工具")
    @SuppressWarnings("unchecked")
    void shouldExposeOpsToolsButKeepNacosDatabaseOnly() {
        assertNotNull(mcpOpsTools);
        List<McpServerFeatures.SyncToolSpecification> all =
            McpDbConfiguration.aggregateToolSpecifications(toolSpecifications);
        List<String> allNames = all.stream().map(specification -> specification.tool().name()).toList();

        assertEquals(10, allNames.size());
        assertTrue(allNames.containsAll(List.of(
            "list_datasources", "list_tables", "describe_table", "query",
            "list_services", "service_status", "tail_logs", "search_logs", "restart_service", "deploy_service")));

        List<McpServerFeatures.SyncToolSpecification> nacosTools =
            (List<McpServerFeatures.SyncToolSpecification>) ReflectionTestUtils.getField(
                mcpNacosRegistrar, "toolSpecifications");
        List<String> nacosNames = nacosTools.stream().map(specification -> specification.tool().name()).toList();
        assertEquals(4, nacosNames.size());
        assertTrue(nacosNames.containsAll(List.of("list_datasources", "list_tables", "describe_table", "query")));
    }
}
