package com.folypay.mcpdb.config;

import com.folypay.mcpdb.McpDbApplication;
import com.folypay.mcpdb.nacos.McpNacosRegistrar;
import com.folypay.mcpdb.ops.McpOpsTools;
import io.modelcontextprotocol.server.McpServerFeatures;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.NoSuchBeanDefinitionException;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * MCP 数据库服务上下文集成测试（运维工具关闭）
 *
 * @author xiongdun
 * @since 2026/12/29
 */
@SpringBootTest(classes = McpDbApplication.class, webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
    properties = {
        "folypay.mcp.api-key=test-key",
        "folypay.mcp.db.enabled=false",
        "folypay.mcp.nacos.enabled=false",
        "spring.cloud.nacos.discovery.enabled=false"
    })
@DisplayName("MCP 数据库服务上下文（运维关闭）")
class McpDbContextIntegrationTest {

    @Autowired
    private McpNacosRegistrar mcpNacosRegistrar;

    @Autowired
    private ApplicationContext applicationContext;

    @Autowired
    private ObjectProvider<List<McpServerFeatures.SyncToolSpecification>> toolSpecifications;

    @Test
    @DisplayName("关闭运维工具时只暴露 4 个数据库查询工具")
    @SuppressWarnings("unchecked")
    void shouldExposeOnlyDatabaseToolsWhenOpsDisabled() {
        List<McpServerFeatures.SyncToolSpecification> all =
            McpDbConfiguration.aggregateToolSpecifications(toolSpecifications);
        List<String> allNames = all.stream().map(specification -> specification.tool().name()).toList();

        assertEquals(4, allNames.size());
        assertTrue(allNames.containsAll(List.of("list_datasources", "list_tables", "describe_table", "query")));
        assertFalse(allNames.contains("deploy_service"));
        assertFalse(applicationContext.containsBean("mcpOpsTools"));
        assertThrows(NoSuchBeanDefinitionException.class, () -> applicationContext.getBean(McpOpsTools.class));

        List<McpServerFeatures.SyncToolSpecification> nacosTools =
            (List<McpServerFeatures.SyncToolSpecification>) ReflectionTestUtils.getField(
                mcpNacosRegistrar, "toolSpecifications");
        assertEquals(4, nacosTools.size());
    }
}
