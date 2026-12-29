package com.folypay.mcpdb.core;

import com.folypay.mcpdb.config.McpDbProperties;
import org.h2.jdbcx.JdbcDataSource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 使用本地 H2（MySQL 模式）验证查询工具端到端行为
 *
 * @author xiongdun
 * @since 2026/12/29
 */
@DisplayName("数据库查询工具 H2 集成")
class DbQueryH2IntegrationTest {

    private McpDbTools tools;

    @BeforeEach
    void setUp() {
        JdbcDataSource dataSource = new JdbcDataSource();
        dataSource.setURL("jdbc:h2:mem:mcpdb;MODE=MySQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1");
        dataSource.setUser("sa");
        dataSource.setPassword("");
        JdbcTemplate jdbcTemplate = new JdbcTemplate(dataSource);
        jdbcTemplate.execute("DROP TABLE IF EXISTS customer");
        jdbcTemplate.execute("CREATE TABLE customer (id BIGINT PRIMARY KEY, mobile_phone VARCHAR(20), real_name VARCHAR(20), amount DECIMAL(10,2))");
        jdbcTemplate.execute("INSERT INTO customer(id, mobile_phone, real_name, amount) VALUES (1, '13800138000', '张三', 100.50)");
        jdbcTemplate.execute("INSERT INTO customer(id, mobile_phone, real_name, amount) VALUES (2, '13900139000', '李四', 200.00)");
        jdbcTemplate.execute("INSERT INTO customer(id, mobile_phone, real_name, amount) VALUES (3, '13700137000', '王五', 300.00)");

        Map<String, McpDataSourceRegistry.Entry> entries = new LinkedHashMap<>();
        entries.put("system", new McpDataSourceRegistry.Entry(
            new DatasourceInfo("system", "testdb", "测试库"), dataSource, jdbcTemplate));
        McpDbProperties properties = new McpDbProperties();
        DbQueryService queryService = new DbQueryService(new McpDataSourceRegistry(entries),
            new SqlGuard(), new DataMasker(Map.of()), new QueryAuditLogger(), properties);
        tools = new McpDbTools(queryService);
    }

    @Test
    @DisplayName("只读查询返回脱敏结果并按 maxRows 截断")
    void shouldQueryAndMaskRows() {
        QueryResult result = tools.query("system",
            "SELECT id, mobile_phone, real_name, amount FROM customer ORDER BY id", 2);

        assertEquals("system", result.datasource());
        assertEquals(List.of("id", "mobile_phone", "real_name", "amount"), result.columns());
        assertEquals(2, result.rowCount());
        assertTrue(result.truncated());
        assertTrue(result.maskedColumns().containsAll(List.of("mobile_phone", "real_name")));
        assertEquals("138****8000", result.rows().get(0).get("mobile_phone"));
        assertTrue(String.valueOf(result.rows().get(0).get("real_name")).contains("*"));
        assertEquals(1L, ((Number) result.rows().get(0).get("id")).longValue());
    }

    @Test
    @DisplayName("写操作被拒绝且不影响数据")
    void shouldRejectWriteStatement() {
        McpDbTools current = tools;

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
            () -> current.query("system", "DELETE FROM customer", null));

        assertTrue(ex.getMessage().contains("只允许"));
        QueryResult after = tools.query("system", "SELECT COUNT(*) AS total FROM customer", null);
        assertEquals(3L, ((Number) after.rows().get(0).get("total")).longValue());
    }

    @Test
    @DisplayName("列出数据源返回配置信息")
    void shouldListDatasources() {
        List<DatasourceInfo> datasources = tools.listDatasources();

        assertEquals(1, datasources.size());
        assertEquals("system", datasources.get(0).name());
        assertEquals("testdb", datasources.get(0).database());
    }
}
