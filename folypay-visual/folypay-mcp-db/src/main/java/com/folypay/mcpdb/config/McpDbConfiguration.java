package com.folypay.mcpdb.config;

import com.folypay.mcpdb.core.DataMasker;
import com.folypay.mcpdb.core.DbQueryService;
import com.folypay.mcpdb.core.McpDataSourceRegistry;
import com.folypay.mcpdb.core.McpDbTools;
import com.folypay.mcpdb.core.QueryAuditLogger;
import com.folypay.mcpdb.core.SqlGuard;
import com.folypay.mcpdb.nacos.McpNacosRegistrar;
import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import io.modelcontextprotocol.server.McpServerFeatures;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * MCP 数据库查询服务配置
 *
 * @author xiongdun
 * @since 2026/12/29
 */
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(McpDbProperties.class)
public class McpDbConfiguration {

    private static final Set<String> NACOS_DATABASE_TOOL_NAMES = Set.of(
        "list_datasources", "list_tables", "describe_table", "query");

    /**
     * API Key 鉴权过滤器
     *
     * @param properties 配置
     * @return 过滤器
     * @author xiongdun
     * @since 2026/12/29
     */
    @Bean
    public ApiKeyAuthFilter apiKeyAuthFilter(McpDbProperties properties) {
        return new ApiKeyAuthFilter(properties.getApiKey());
    }

    /**
     * 注册 API Key 过滤器到 MCP 端点
     *
     * @param filter 鉴权过滤器
     * @return 过滤器注册
     * @author xiongdun
     * @since 2026/12/29
     */
    @Bean
    public FilterRegistrationBean<ApiKeyAuthFilter> apiKeyAuthFilterRegistration(ApiKeyAuthFilter filter) {
        FilterRegistrationBean<ApiKeyAuthFilter> registration = new FilterRegistrationBean<>(filter);
        registration.addUrlPatterns("/mcp", "/mcp/*");
        registration.setOrder(Ordered.HIGHEST_PRECEDENCE);
        return registration;
    }

    /**
     * SQL 守卫
     *
     * @return SQL 守卫
     * @author xiongdun
     * @since 2026/12/29
     */
    @Bean
    public SqlGuard sqlGuard() {
        return new SqlGuard();
    }

    /**
     * 数据脱敏器
     *
     * @param properties 配置
     * @return 脱敏器
     * @author xiongdun
     * @since 2026/12/29
     */
    @Bean
    public DataMasker dataMasker(McpDbProperties properties) {
        return new DataMasker(properties.getMask().getExtraRules());
    }

    /**
     * 审计日志
     *
     * @return 审计日志
     * @author xiongdun
     * @since 2026/12/29
     */
    @Bean
    public QueryAuditLogger queryAuditLogger() {
        return new QueryAuditLogger();
    }

    /**
     * 只读数据源注册表
     *
     * @param properties 配置
     * @return 数据源注册表
     * @author xiongdun
     * @since 2026/12/29
     */
    @Bean(destroyMethod = "close")
    public McpDataSourceRegistry mcpDataSourceRegistry(McpDbProperties properties) {
        McpDbProperties.Db db = properties.getDb();
        if (!db.isEnabled()) {
            return McpDataSourceRegistry.empty();
        }
        if (isBlank(db.getHost()) || isBlank(db.getUsername()) || isBlank(db.getPassword())) {
            throw new IllegalStateException("数据库连接配置未完成，请设置 MCP_DB_HOST、MCP_DB_USERNAME、MCP_DB_PASSWORD，或设置 MCP_DB_ENABLED=false 关闭数据库访问");
        }
        if (db.getDatasources().isEmpty()) {
            throw new IllegalStateException("未配置 folypay.mcp.db.datasources 数据源");
        }
        int poolSize = Math.max(1, db.getPoolSize());
        int timeoutSeconds = Math.min(Math.max(1, properties.getQuery().getTimeoutSeconds()), DbQueryService.HARD_MAX_TIMEOUT_SECONDS);
        Map<String, McpDataSourceRegistry.Entry> entries = new LinkedHashMap<>();
        db.getDatasources().forEach((name, datasource) -> {
            if (isBlank(datasource.getDatabase())) {
                throw new IllegalStateException("数据源 " + name + " 未配置数据库名");
            }
            HikariDataSource dataSource = new HikariDataSource(buildHikariConfig(name, db, datasource, poolSize));
            JdbcTemplate jdbcTemplate = createJdbcTemplate(dataSource, timeoutSeconds);
            entries.put(name, new McpDataSourceRegistry.Entry(
                new com.folypay.mcpdb.core.DatasourceInfo(name, datasource.getDatabase(), datasource.getDescription()),
                dataSource, jdbcTemplate));
        });
        return new McpDataSourceRegistry(entries);
    }

    /**
     * 构造单个数据源的只读连接池配置
     *
     * @param name       数据源名称
     * @param db         数据库公共配置
     * @param datasource 数据源配置
     * @param poolSize   连接池大小
     * @return Hikari 配置
     * @author xiongdun
     * @since 2026/12/29
     */
    HikariConfig buildHikariConfig(String name, McpDbProperties.Db db, McpDbProperties.Datasource datasource, int poolSize) {
        String jdbcUrl = "jdbc:mysql://" + db.getHost() + ":" + db.getPort() + "/" + datasource.getDatabase()
            + "?useUnicode=true&characterEncoding=utf8&zeroDateTimeBehavior=convertToNull&useSSL=true"
            + "&serverTimezone=GMT%2B8&allowPublicKeyRetrieval=true";
        HikariConfig config = new HikariConfig();
        config.setJdbcUrl(jdbcUrl);
        config.setUsername(db.getUsername());
        config.setPassword(db.getPassword());
        config.setReadOnly(true);
        config.setAutoCommit(true);
        config.setMaximumPoolSize(poolSize);
        config.setMinimumIdle(1);
        config.setConnectionTimeout(10_000);
        config.setValidationTimeout(5_000);
        config.setPoolName("mcp-db-" + name);
        return config;
    }

    /**
     * 创建元数据查询用 JdbcTemplate
     *
     * @param dataSource     数据源
     * @param timeoutSeconds 查询超时秒数
     * @return JdbcTemplate
     * @author xiongdun
     * @since 2026/12/29
     */
    JdbcTemplate createJdbcTemplate(javax.sql.DataSource dataSource, int timeoutSeconds) {
        JdbcTemplate jdbcTemplate = new JdbcTemplate(dataSource);
        jdbcTemplate.setQueryTimeout(timeoutSeconds);
        jdbcTemplate.setMaxRows(DbQueryService.METADATA_LIMIT + 1);
        return jdbcTemplate;
    }

    /**
     * 数据库查询服务
     *
     * @param registry    数据源注册表
     * @param sqlGuard    SQL 守卫
     * @param dataMasker  脱敏器
     * @param auditLogger 审计日志
     * @param properties  配置
     * @return 查询服务
     * @author xiongdun
     * @since 2026/12/29
     */
    @Bean
    public DbQueryService dbQueryService(McpDataSourceRegistry registry, SqlGuard sqlGuard, DataMasker dataMasker,
                                         QueryAuditLogger auditLogger, McpDbProperties properties) {
        return new DbQueryService(registry, sqlGuard, dataMasker, auditLogger, properties);
    }

    /**
     * MCP 数据库查询工具
     *
     * @param dbQueryService 查询服务
     * @return MCP 工具
     * @author xiongdun
     * @since 2026/12/29
     */
    @Bean
    public McpDbTools mcpDbTools(DbQueryService dbQueryService) {
        return new McpDbTools(dbQueryService);
    }

    /**
     * Nacos MCP 注册器
     *
     * @param properties         配置
     * @param toolSpecifications MCP 工具规格
     * @return 注册器
     * @author xiongdun
     * @since 2026/12/29
     */
    @Bean
    public McpNacosRegistrar mcpNacosRegistrar(McpDbProperties properties,
                                               ObjectProvider<List<McpServerFeatures.SyncToolSpecification>> toolSpecifications) {
        return new McpNacosRegistrar(properties, nacosToolSpecifications(toolSpecifications));
    }

    /**
     * 聚合 Spring AI 暴露的全部 MCP 工具规格并按工具名去重
     *
     * @param toolSpecifications MCP 工具规格 Bean
     * @return 去重后的工具规格
     * @author xiongdun
     * @since 2026/12/29
     */
    static List<McpServerFeatures.SyncToolSpecification> aggregateToolSpecifications(
        ObjectProvider<List<McpServerFeatures.SyncToolSpecification>> toolSpecifications) {
        return toolSpecifications.stream()
            .flatMap(List::stream)
            .collect(Collectors.toMap(specification -> specification.tool().name(), specification -> specification,
                (existing, duplicate) -> existing, LinkedHashMap::new))
            .values().stream().toList();
    }

    /**
     * 聚合 Nacos 注册所需的数据库查询工具规格
     *
     * @param toolSpecifications MCP 工具规格 Bean
     * @return 仅包含数据库查询工具的工具规格
     * @author xiongdun
     * @since 2026/12/29
     */
    static List<McpServerFeatures.SyncToolSpecification> nacosToolSpecifications(
        ObjectProvider<List<McpServerFeatures.SyncToolSpecification>> toolSpecifications) {
        return filterNacosToolSpecifications(aggregateToolSpecifications(toolSpecifications));
    }

    /**
     * 过滤出发布到 Nacos 的数据库查询工具
     *
     * @param toolSpecifications 全部工具规格
     * @return 数据库查询工具规格
     * @author xiongdun
     * @since 2026/12/29
     */
    static List<McpServerFeatures.SyncToolSpecification> filterNacosToolSpecifications(
        List<McpServerFeatures.SyncToolSpecification> toolSpecifications) {
        return toolSpecifications.stream()
            .filter(specification -> NACOS_DATABASE_TOOL_NAMES.contains(specification.tool().name()))
            .toList();
    }

    /**
     * 判断字符串是否为空
     *
     * @param value 字符串
     * @return 是否为空
     * @author xiongdun
     * @since 2026/12/29
     */
    private boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
