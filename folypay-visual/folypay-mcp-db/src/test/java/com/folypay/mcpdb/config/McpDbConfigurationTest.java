package com.folypay.mcpdb.config;

import com.folypay.mcpdb.core.DbQueryService;
import com.folypay.mcpdb.core.McpDataSourceRegistry;
import com.zaxxer.hikari.HikariConfig;
import io.modelcontextprotocol.server.McpServerFeatures;
import io.modelcontextprotocol.spec.McpSchema;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.JdbcTemplate;

import javax.sql.DataSource;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;

/**
 * McpDbConfiguration 单元测试
 *
 * @author xiongdun
 * @since 2026/12/29
 */
@DisplayName("MCP 数据库配置")
class McpDbConfigurationTest {

    private final McpDbConfiguration configuration = new McpDbConfiguration();

    @Test
    @DisplayName("配置默认值符合安全上限")
    void shouldHaveSafeDefaults() {
        McpDbProperties properties = new McpDbProperties();

        assertEquals(200, properties.getQuery().getMaxRows());
        assertEquals(10, properties.getQuery().getTimeoutSeconds());
        assertEquals(4096, properties.getQuery().getMaxCellLength());
        assertEquals(3306, properties.getDb().getPort());
        assertEquals(3, properties.getDb().getPoolSize());
        assertTrue(properties.getDb().isEnabled());
        assertTrue(properties.getNacos().isEnabled());
    }

    @Test
    @DisplayName("四个业务库连接池都是只读且连接参数来自公共配置")
    void shouldBuildReadOnlyDatasourceConfigs() {
        McpDbProperties.Db db = new McpDbProperties.Db();
        db.setHost("db.local");
        db.setPort(3307);
        db.setUsername("readonly_user");
        db.setPassword("readonly_pass");
        db.setPoolSize(3);

        Map<String, String> databases = Map.of(
            "system", "polypay_plus_system",
            "credit", "polypay_plus_credit",
            "risk", "polypay_plus_risk",
            "mall", "polypay_plus_mall");
        List<String> names = List.of("system", "credit", "risk", "mall");

        for (String name : names) {
            McpDbProperties.Datasource datasource = new McpDbProperties.Datasource();
            datasource.setDatabase(databases.get(name));
            datasource.setDescription(name + "库");

            HikariConfig config = configuration.buildHikariConfig(name, db, datasource, Math.max(1, db.getPoolSize()));

            assertEquals("jdbc:mysql://db.local:3307/" + databases.get(name) + "?useUnicode=true&characterEncoding=utf8"
                + "&zeroDateTimeBehavior=convertToNull&useSSL=true&serverTimezone=GMT%2B8&allowPublicKeyRetrieval=true",
                config.getJdbcUrl());
            assertEquals("readonly_user", config.getUsername());
            assertEquals("readonly_pass", config.getPassword());
            assertTrue(config.isReadOnly());
            assertTrue(config.isAutoCommit());
            assertEquals(3, config.getMaximumPoolSize());
            assertEquals(1, config.getMinimumIdle());
            assertEquals(10_000, config.getConnectionTimeout());
            assertEquals(5_000, config.getValidationTimeout());
            assertEquals("mcp-db-" + name, config.getPoolName());
        }
    }

    @Test
    @DisplayName("元数据 JdbcTemplate 设置超时与最大行数")
    void shouldCreateMetadataJdbcTemplate() {
        JdbcTemplate jdbcTemplate = configuration.createJdbcTemplate(mock(DataSource.class), 10);

        assertEquals(10, jdbcTemplate.getQueryTimeout());
        assertEquals(DbQueryService.METADATA_LIMIT + 1, jdbcTemplate.getMaxRows());
    }

    @Test
    @DisplayName("关闭数据库开关时返回空注册表")
    void shouldReturnEmptyRegistryWhenDisabled() {
        McpDbProperties properties = new McpDbProperties();
        properties.getDb().setEnabled(false);

        McpDataSourceRegistry registry = configuration.mcpDataSourceRegistry(properties);

        assertTrue(registry.datasources().isEmpty());
    }

    @Test
    @DisplayName("缺少数据库账号时启动失败")
    void shouldFailFastWhenCredentialsMissing() {
        McpDbProperties properties = new McpDbProperties();
        properties.getDb().setHost("db.local");
        properties.getDb().setUsername("");

        IllegalStateException ex = assertThrows(IllegalStateException.class,
            () -> configuration.mcpDataSourceRegistry(properties));

        assertTrue(ex.getMessage().contains("MCP_DB_USERNAME"));
    }

    @Test
    @DisplayName("未配置数据源时启动失败")
    void shouldFailFastWhenNoDatasources() {
        McpDbProperties properties = new McpDbProperties();
        properties.getDb().setHost("db.local");
        properties.getDb().setUsername("ro");
        properties.getDb().setPassword("pw");

        IllegalStateException ex = assertThrows(IllegalStateException.class,
            () -> configuration.mcpDataSourceRegistry(properties));

        assertTrue(ex.getMessage().contains("datasources"));
    }

    @Test
    @DisplayName("聚合所有工具规格 Bean 并按工具名去重")
    void shouldAggregateAllToolSpecificationBeans() {
        try (AnnotationConfigApplicationContext context =
                 new AnnotationConfigApplicationContext(ToolSpecificationTestConfig.class)) {
            ToolNames holder = context.getBean(ToolNames.class);

            assertEquals(3, holder.names().size());
            assertTrue(holder.names().containsAll(List.of("query", "list_tables", "list_datasources")));
        }
    }

    @Test
    @DisplayName("Nacos 工具规格只保留四个数据库查询工具")
    void shouldFilterNacosToolSpecifications() {
        List<McpServerFeatures.SyncToolSpecification> allSpecifications = List.of(
            syncToolSpec("list_datasources"),
            syncToolSpec("list_tables"),
            syncToolSpec("describe_table"),
            syncToolSpec("query"),
            syncToolSpec("list_services"),
            syncToolSpec("service_status"),
            syncToolSpec("tail_logs"),
            syncToolSpec("search_logs"),
            syncToolSpec("restart_service"),
            syncToolSpec("deploy_service"));

        List<McpServerFeatures.SyncToolSpecification> filtered =
            McpDbConfiguration.filterNacosToolSpecifications(allSpecifications);

        assertEquals(List.of("list_datasources", "list_tables", "describe_table", "query"),
            filtered.stream().map(specification -> specification.tool().name()).toList());
    }

    private static McpServerFeatures.SyncToolSpecification syncToolSpec(String name) {
        McpSchema.Tool tool = McpSchema.Tool.builder()
            .name(name)
            .inputSchema(Map.of("type", "object"))
            .build();
        return new McpServerFeatures.SyncToolSpecification(tool, null);
    }

    record ToolNames(List<String> names) {
    }

    @Configuration(proxyBeanMethods = false)
    static class ToolSpecificationTestConfig {

        @Bean
        List<McpServerFeatures.SyncToolSpecification> syncTools() {
            return List.of(toolSpecification("query"));
        }

        @Bean
        List<McpServerFeatures.SyncToolSpecification> toolSpecs() {
            return List.of(toolSpecification("query"), toolSpecification("list_tables"),
                toolSpecification("list_datasources"));
        }

        @Bean
        ToolNames toolNames(ObjectProvider<List<McpServerFeatures.SyncToolSpecification>> toolSpecifications) {
            return new ToolNames(McpDbConfiguration.aggregateToolSpecifications(toolSpecifications).stream()
                .map(specification -> specification.tool().name())
                .toList());
        }

        private static McpServerFeatures.SyncToolSpecification toolSpecification(String name) {
            McpSchema.Tool tool = McpSchema.Tool.builder()
                .name(name)
                .inputSchema(Map.of("type", "object"))
                .build();
            return new McpServerFeatures.SyncToolSpecification(tool, null);
        }
    }
}
