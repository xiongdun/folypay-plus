package com.folypay.mcpdb.core;

import com.folypay.mcpdb.config.McpDbProperties;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.PreparedStatementSetter;
import org.springframework.jdbc.core.RowMapper;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.SQLException;
import java.sql.SQLTimeoutException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * DbQueryService 单元测试
 *
 * @author xiongdun
 * @since 2026/12/29
 */
@DisplayName("数据库只读查询服务")
class DbQueryServiceTest {

    private DataSource dataSource;
    private Connection connection;
    private Statement statement;
    private ResultSet resultSet;
    private ResultSetMetaData metaData;
    private JdbcTemplate jdbcTemplate;
    private QueryAuditLogger auditLogger;
    private McpDbProperties properties;
    private DbQueryService service;

    @BeforeEach
    void setUp() throws Exception {
        dataSource = mock(DataSource.class);
        connection = mock(Connection.class);
        statement = mock(Statement.class);
        resultSet = mock(ResultSet.class);
        metaData = mock(ResultSetMetaData.class);
        jdbcTemplate = mock(JdbcTemplate.class);
        auditLogger = mock(QueryAuditLogger.class);
        when(dataSource.getConnection()).thenReturn(connection);
        when(connection.createStatement()).thenReturn(statement);
        when(statement.executeQuery(anyString())).thenReturn(resultSet);
        when(resultSet.getMetaData()).thenReturn(metaData);

        properties = new McpDbProperties();
        Map<String, McpDataSourceRegistry.Entry> entries = new LinkedHashMap<>();
        entries.put("system", new McpDataSourceRegistry.Entry(
            new DatasourceInfo("system", "polypay_system", "系统库"), dataSource, jdbcTemplate));
        service = new DbQueryService(new McpDataSourceRegistry(entries), new SqlGuard(),
            new DataMasker(Map.of()), auditLogger, properties);
    }

    @Test
    @DisplayName("列出数据源返回注册表中的信息并记录审计")
    void shouldListDatasources() {
        List<DatasourceInfo> datasources = service.listDatasources();

        assertEquals(1, datasources.size());
        assertEquals("system", datasources.get(0).name());
        assertEquals("polypay_system", datasources.get(0).database());
        verify(auditLogger).success(eq("list_datasources"), eq(""), eq("datasources"), anyLong(), eq(1), eq(false), eq(0));
    }

    @Test
    @DisplayName("查询结果按列名脱敏并设置只读与行数超时限制")
    void shouldMaskSensitiveColumnsAndApplyLimits() throws Exception {
        when(metaData.getColumnCount()).thenReturn(3);
        when(metaData.getColumnLabel(1)).thenReturn("id");
        when(metaData.getColumnLabel(2)).thenReturn("mobile_phone");
        when(metaData.getColumnLabel(3)).thenReturn("note");
        when(resultSet.next()).thenReturn(true, true, false);
        when(resultSet.getObject(1)).thenReturn(1L, 2L);
        when(resultSet.getObject(2)).thenReturn("13800138000", "13900139000");
        when(resultSet.getObject(3)).thenReturn("ok", null);

        QueryResult result = service.query("system", "SELECT id, mobile_phone, note FROM t", null);

        assertEquals(List.of("id", "mobile_phone", "note"), result.columns());
        assertEquals(2, result.rowCount());
        assertFalse(result.truncated());
        assertEquals(List.of("mobile_phone"), result.maskedColumns());
        assertEquals(1L, result.rows().get(0).get("id"));
        assertEquals("138****8000", result.rows().get(0).get("mobile_phone"));
        assertEquals("ok", result.rows().get(0).get("note"));
        assertNull(result.rows().get(1).get("note"));
        verify(connection).setReadOnly(true);
        verify(statement).setMaxRows(DbQueryService.HARD_MAX_ROWS + 1);
        verify(statement).setQueryTimeout(DbQueryService.HARD_MAX_TIMEOUT_SECONDS);
    }

    @Test
    @DisplayName("返回结果超过 maxRows 时截断并标记 truncated")
    void shouldTruncateWhenRowsExceedMaxRows() throws Exception {
        properties.getQuery().setMaxRows(1);
        when(metaData.getColumnCount()).thenReturn(1);
        when(metaData.getColumnLabel(1)).thenReturn("name");
        when(resultSet.next()).thenReturn(true, true, false);
        when(resultSet.getObject(1)).thenReturn("a", "b");

        QueryResult result = service.query("system", "SELECT name FROM t", null);

        assertEquals(1, result.rowCount());
        assertTrue(result.truncated());
        assertEquals("a", result.rows().get(0).get("name"));
        verify(statement).setMaxRows(2);
    }

    @Test
    @DisplayName("请求行数与配置超时均被硬上限钳制")
    void shouldClampMaxRowsAndTimeoutToHardLimits() throws Exception {
        properties.getQuery().setTimeoutSeconds(60);
        when(metaData.getColumnCount()).thenReturn(1);
        when(metaData.getColumnLabel(1)).thenReturn("name");
        when(resultSet.next()).thenReturn(true, false);
        when(resultSet.getObject(1)).thenReturn("a");

        QueryResult result = service.query("system", "SELECT name FROM t", 999);

        assertEquals(1, result.rowCount());
        assertFalse(result.truncated());
        verify(statement).setMaxRows(DbQueryService.HARD_MAX_ROWS + 1);
        verify(statement).setQueryTimeout(DbQueryService.HARD_MAX_TIMEOUT_SECONDS);
    }

    @Test
    @DisplayName("请求 maxRows 小于配置时按请求值限制")
    void shouldUseRequestedMaxRowsWhenSmallerThanConfigured() throws Exception {
        when(metaData.getColumnCount()).thenReturn(1);
        when(metaData.getColumnLabel(1)).thenReturn("name");
        when(resultSet.next()).thenReturn(true, false);
        when(resultSet.getObject(1)).thenReturn("a");

        QueryResult result = service.query("system", "SELECT name FROM t", 50);

        assertEquals(1, result.rowCount());
        verify(statement).setMaxRows(51);
    }

    @Test
    @DisplayName("maxRows 非正数被拒绝并记录审计")
    void shouldRejectNonPositiveMaxRows() {
        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
            () -> service.query("system", "SELECT 1", 0));

        assertTrue(ex.getMessage().contains("maxRows"));
        verify(auditLogger).rejected(eq("query"), eq("system"), eq("SELECT 1"), anyLong(), contains("maxRows"));
    }

    @Test
    @DisplayName("只读守卫拒绝写操作且不执行 SQL")
    void shouldRejectNonSelectSql() throws Exception {
        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
            () -> service.query("system", "DELETE FROM sys_user", null));

        assertTrue(ex.getMessage().contains("只允许"));
        verify(auditLogger).rejected(eq("query"), eq("system"), eq("DELETE FROM sys_user"), anyLong(), anyString());
        verify(statement, never()).executeQuery(anyString());
    }

    @Test
    @DisplayName("未知数据源被拒绝并提示可选值")
    void shouldRejectUnknownDatasource() {
        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
            () -> service.query("nope", "SELECT 1", null));

        assertTrue(ex.getMessage().contains("未知数据源"));
        assertTrue(ex.getMessage().contains("system"));
        verify(auditLogger).rejected(eq("query"), eq("nope"), eq("SELECT 1"), anyLong(), contains("未知数据源"));
    }

    @Test
    @DisplayName("重复列名保持结果映射不覆盖")
    void shouldDisambiguateDuplicateColumnLabels() throws Exception {
        when(metaData.getColumnCount()).thenReturn(2);
        when(metaData.getColumnLabel(1)).thenReturn("id");
        when(metaData.getColumnLabel(2)).thenReturn("id");
        when(resultSet.next()).thenReturn(true, false);
        when(resultSet.getObject(1)).thenReturn("1");
        when(resultSet.getObject(2)).thenReturn("2");

        QueryResult result = service.query("system", "SELECT a.id, b.id FROM a JOIN b", null);

        assertEquals(List.of("id", "id#2"), result.columns());
        assertEquals("1", result.rows().get(0).get("id"));
        assertEquals("2", result.rows().get(0).get("id#2"));
    }

    @Test
    @DisplayName("查询超时转换为明确提示并记录失败审计")
    void shouldReportTimeout() throws Exception {
        when(statement.executeQuery(anyString())).thenThrow(new SQLTimeoutException("timeout"));

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
            () -> service.query("system", "SELECT * FROM slow_table", null));

        assertTrue(ex.getMessage().contains("查询超时"));
        verify(auditLogger).failed(eq("query"), eq("system"), eq("SELECT * FROM slow_table"), anyLong(), contains("查询超时"));
    }

    @Test
    @DisplayName("SQL 执行异常转换为查询执行失败")
    void shouldReportSqlException() throws Exception {
        when(statement.executeQuery(anyString())).thenThrow(new SQLException("boom"));

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
            () -> service.query("system", "SELECT * FROM broken_table", null));

        assertTrue(ex.getMessage().contains("查询执行失败"));
        assertTrue(ex.getMessage().contains("boom"));
        verify(auditLogger).failed(eq("query"), eq("system"), eq("SELECT * FROM broken_table"), anyLong(), contains("boom"));
    }

    @Test
    @DisplayName("超长单元格被截断避免结果膨胀")
    void shouldTruncateLongCell() throws Exception {
        properties.getQuery().setMaxCellLength(5);
        when(metaData.getColumnCount()).thenReturn(1);
        when(metaData.getColumnLabel(1)).thenReturn("note");
        when(resultSet.next()).thenReturn(true, false);
        when(resultSet.getObject(1)).thenReturn("abcdefgh");

        QueryResult result = service.query("system", "SELECT note FROM t", null);

        assertEquals("abcde...[truncated]", result.rows().get(0).get("note"));
    }

    @Test
    @DisplayName("二进制列以长度摘要展示")
    void shouldSummarizeBinary() throws Exception {
        when(metaData.getColumnCount()).thenReturn(1);
        when(metaData.getColumnLabel(1)).thenReturn("payload");
        when(resultSet.next()).thenReturn(true, false);
        when(resultSet.getObject(1)).thenReturn(new byte[]{1, 2, 3});

        QueryResult result = service.query("system", "SELECT payload FROM t", null);

        assertEquals("<binary 3 bytes>", result.rows().get(0).get("payload"));
    }

    @Test
    @DisplayName("列出表时支持关键字并返回列表面板")
    @SuppressWarnings({"unchecked", "rawtypes"})
    void shouldListTables() throws Exception {
        List<Object> rows = new ArrayList<>();
        rows.add(new TableInfo("sys_user", "用户表"));
        when(jdbcTemplate.query(anyString(), any(PreparedStatementSetter.class), any(RowMapper.class)))
            .thenReturn(rows);

        TableListResult result = service.listTables("system", "user");

        assertEquals("system", result.datasource());
        assertEquals(1, result.tables().size());
        assertEquals("sys_user", result.tables().get(0).name());
        assertEquals("用户表", result.tables().get(0).comment());
        assertFalse(result.truncated());
        verify(auditLogger).success(eq("list_tables"), eq("system"), eq("tables:user"), anyLong(), eq(1), eq(false), eq(0));
    }

    @Test
    @DisplayName("列出表时未知数据源被拒绝")
    void shouldRejectListTablesForUnknownDatasource() {
        assertThrows(IllegalArgumentException.class, () -> service.listTables("nope", null));

        verify(auditLogger).rejected(eq("list_tables"), eq("nope"), eq(null), anyLong(), contains("未知数据源"));
    }

    @Test
    @DisplayName("查看表结构返回字段、注释和聚合索引")
    @SuppressWarnings({"unchecked", "rawtypes"})
    void shouldDescribeTable() throws Exception {
        List<Object> columnRows = new ArrayList<>();
        columnRows.add(new ColumnInfo("id", "bigint", false, "PRI", null, "auto_increment", "主键"));
        List<Object> commentRows = new ArrayList<>();
        commentRows.add("用户表");
        List<Object> indexRows = new ArrayList<>();
        indexRows.add(new LinkedHashMap<>(Map.of("name", "PRIMARY", "unique", true, "column", "id")));
        indexRows.add(new LinkedHashMap<>(Map.of("name", "PRIMARY", "unique", true, "column", "tenant_id")));
        indexRows.add(new LinkedHashMap<>(Map.of("name", "idx_mobile", "unique", false, "column", "mobile")));
        when(jdbcTemplate.query(anyString(), any(PreparedStatementSetter.class), any(RowMapper.class)))
            .thenReturn(columnRows).thenReturn(commentRows).thenReturn(indexRows);

        TableDetail detail = service.describeTable("system", "sys_user");

        assertEquals("system", detail.datasource());
        assertEquals("sys_user", detail.table());
        assertEquals("用户表", detail.comment());
        assertEquals(1, detail.columns().size());
        assertEquals("id", detail.columns().get(0).name());
        assertFalse(detail.columns().get(0).nullable());
        assertEquals(2, detail.indexes().size());
        assertEquals("PRIMARY", detail.indexes().get(0).name());
        assertTrue(detail.indexes().get(0).unique());
        assertEquals(List.of("id", "tenant_id"), detail.indexes().get(0).columns());
        assertEquals("idx_mobile", detail.indexes().get(1).name());
        assertFalse(detail.indexes().get(1).unique());
    }

    @Test
    @DisplayName("查看表结构时表不存在被拒绝")
    @SuppressWarnings({"unchecked", "rawtypes"})
    void shouldRejectDescribeMissingTable() throws Exception {
        when(jdbcTemplate.query(anyString(), any(PreparedStatementSetter.class), any(RowMapper.class)))
            .thenReturn(new ArrayList<>());

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
            () -> service.describeTable("system", "not_exists"));

        assertTrue(ex.getMessage().contains("表不存在或无权限访问"));
        verify(auditLogger).rejected(eq("describe_table"), eq("system"), eq("not_exists"), anyLong(), contains("表不存在"));
    }

    @Test
    @DisplayName("查看表结构拒绝非法表名")
    void shouldRejectInvalidTableName() {
        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
            () -> service.describeTable("system", "sys_user; DROP TABLE x"));

        assertTrue(ex.getMessage().contains("表名不合法"));
        verify(auditLogger).rejected(eq("describe_table"), eq("system"), eq("sys_user; DROP TABLE x"),
            anyLong(), contains("表名不合法"));
    }
}
