package com.folypay.mcpdb.config;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Configuration;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 运维配置绑定测试
 *
 * @author xiongdun
 * @since 2026/12/29
 */
@DisplayName("MCP 运维配置")
class McpOpsPropertiesTest {

    private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
        .withUserConfiguration(PropertiesConfig.class);

    @Test
    @DisplayName("运维配置默认关闭并使用安全默认值")
    void shouldUseSafeDefaults() {
        contextRunner.run(context -> {
            McpDbProperties properties = context.getBean(McpDbProperties.class);
            McpDbProperties.Ops ops = properties.getOps();

            assertFalse(ops.isEnabled());
            assertEquals("/host/folypay", ops.getLogRoot());
            assertEquals("/workspace/folypay-plus", ops.getRepoDir());
            assertEquals("dev", ops.getBranch());
            assertTrue(ops.getServices().isEmpty());
            assertEquals(30, ops.getCommandTimeoutSeconds());
            assertEquals(10, ops.getLogTimeoutSeconds());
            assertEquals(200, ops.getLogMaxLines());
            assertEquals(20000, ops.getLogMaxChars());
            assertEquals(1800, ops.getDeployTimeoutSeconds());
            assertEquals(20000, ops.getDeployOutputMaxChars());
        });
    }

    @Test
    @DisplayName("运维配置可以从环境属性绑定")
    void shouldBindOpsProperties() {
        contextRunner.withPropertyValues(
                "folypay.mcp.ops.enabled=true",
                "folypay.mcp.ops.log-root=/logs",
                "folypay.mcp.ops.repo-dir=/repo",
                "folypay.mcp.ops.branch=main",
                "folypay.mcp.ops.services=folypay-mall, folypay-credit",
                "folypay.mcp.ops.command-timeout-seconds=15",
                "folypay.mcp.ops.log-timeout-seconds=8",
                "folypay.mcp.ops.log-max-lines=100",
                "folypay.mcp.ops.log-max-chars=10000",
                "folypay.mcp.ops.deploy-timeout-seconds=900",
                "folypay.mcp.ops.deploy-output-max-chars=12000")
            .run(context -> {
                McpDbProperties properties = context.getBean(McpDbProperties.class);
                McpDbProperties.Ops ops = properties.getOps();

                assertTrue(ops.isEnabled());
                assertEquals("/logs", ops.getLogRoot());
                assertEquals("/repo", ops.getRepoDir());
                assertEquals("main", ops.getBranch());
                assertEquals(List.of("folypay-mall", "folypay-credit"), ops.getServices());
                assertEquals(15, ops.getCommandTimeoutSeconds());
                assertEquals(8, ops.getLogTimeoutSeconds());
                assertEquals(100, ops.getLogMaxLines());
                assertEquals(10000, ops.getLogMaxChars());
                assertEquals(900, ops.getDeployTimeoutSeconds());
                assertEquals(12000, ops.getDeployOutputMaxChars());
            });
    }

    @Configuration(proxyBeanMethods = false)
    @EnableConfigurationProperties(McpDbProperties.class)
    static class PropertiesConfig {
    }
}
