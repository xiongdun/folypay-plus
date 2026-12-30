package com.folypay.mcpdb.core;

import com.folypay.mcpdb.config.McpDbProperties;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;

import java.sql.Blob;
import java.sql.Clob;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.SQLException;
import java.sql.SQLTimeoutException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * 数据库只读查询服务
 *
 * @author xiongdun
 * @since 2026/12/29
 */
public class DbQueryService {

    /**
     * 单次查询返回行数硬上限
     */
    public static final int HARD_MAX_ROWS = 200;

    /**
     * 单次查询超时硬上限（秒）
     */
    public static final int HARD_MAX_TIMEOUT_SECONDS = 10;

    /**
     * 元数据查询最大返回条数
     */
    public static final int METADATA_LIMIT = 500;

    private static final Pattern TABLE_NAME_PATTERN = Pattern.compile("^[A-Za-z0-9_$]+$");

    private final McpDataSourceRegistry registry;
    private final SqlGuard sqlGuard;
    private final DataMasker dataMasker;
    private final QueryAuditLogger auditLogger;
    private final McpDbProperties properties;

    /**
     * 构造查询服务
     *
     * @param registry    数据源注册表
     * @param sqlGuard    SQL 守卫
     * @param dataMasker  脱敏器
     * @param auditLogger 审计日志
     * @param properties  配置
     * @author xiongdun
     * @since 2026/12/29
     */
    public DbQueryService(McpDataSourceRegistry registry, SqlGuard sqlGuard, DataMasker dataMasker,
                          QueryAuditLogger auditLogger, McpDbProperties properties) {
        this.registry = registry;
        this.sqlGuard = sqlGuard;
        this.dataMasker = dataMasker;
        this.auditLogger = auditLogger;
        this.properties = properties;
    }

    /**
     * 列出所有数据源
     *
     * @return 数据源信息
     * @author xiongdun
     * @since 2026/12/29
     */
    public List<DatasourceInfo> listDatasources() {
        long start = System.nanoTime();
        List<DatasourceInfo> datasources = registry.datasources();
        auditLogger.success("list_datasources", "", "datasources", elapsedMillis(start), datasources.size(), false, 0);
        return datasources;
    }

    /**
     * 列出指定数据源的表
     *
     * @param datasource 数据源名称
     * @param keyword    表名或注释关键字
     * @return 表列表
     * @author xiongdun
     * @since 2026/12/29
     */
    public TableListResult listTables(String datasource, String keyword) {
        long start = System.nanoTime();
        McpDataSourceRegistry.Entry entry;
        try {
            entry = registry.require(datasource);
        } catch (RuntimeException e) {
            auditLogger.rejected("list_tables", datasource, keyword, elapsedMillis(start), e.getMessage());
            throw e;
        }
        String detail = keyword == null ? "tables" : "tables:" + keyword;
        try {
            StringBuilder sql = new StringBuilder()
                .append("SELECT table_name AS tableName, table_comment AS tableComment ")
                .append("FROM information_schema.tables ")
                .append("WHERE table_schema = ? AND table_type = 'BASE TABLE'");
            List<Object> args = new ArrayList<>();
            args.add(entry.info().database());
            if (keyword != null && !keyword.isBlank()) {
                sql.append(" AND (table_name LIKE ? OR table_comment LIKE ?)");
                String like = "%" + keyword.trim() + "%";
                args.add(like);
                args.add(like);
            }
            sql.append(" ORDER BY table_name LIMIT ").append(METADATA_LIMIT + 1);
            JdbcTemplate jdbcTemplate = entry.jdbcTemplate();
            List<TableInfo> rows = jdbcTemplate.query(sql.toString(), ps -> {
                for (int i = 0; i < args.size(); i++) {
                    ps.setObject(i + 1, args.get(i));
                }
            }, (rs, rowNum) -> new TableInfo(rs.getString("tableName"), rs.getString("tableComment")));
            boolean truncated = rows.size() > METADATA_LIMIT;
            List<TableInfo> tables = truncated ? new ArrayList<>(rows.subList(0, METADATA_LIMIT)) : rows;
            auditLogger.success("list_tables", entry.info().name(), detail, elapsedMillis(start), tables.size(), truncated, 0);
            return new TableListResult(entry.info().name(), tables, truncated);
        } catch (DataAccessException e) {
            auditLogger.failed("list_tables", entry.info().name(), detail, elapsedMillis(start), e.getMessage());
            throw new IllegalArgumentException("查询表列表失败: " + e.getMessage(), e);
        }
    }

    /**
     * 查看表结构
     *
     * @param datasource 数据源名称
     * @param table      表名
     * @return 表结构详情
     * @author xiongdun
     * @since 2026/12/29
     */
    public TableDetail describeTable(String datasource, String table) {
        long start = System.nanoTime();
        McpDataSourceRegistry.Entry entry;
        try {
            entry = registry.require(datasource);
            if (table == null || !TABLE_NAME_PATTERN.matcher(table.trim()).matches()) {
                throw new IllegalArgumentException("表名不合法: " + table);
            }
        } catch (RuntimeException e) {
            auditLogger.rejected("describe_table", datasource, table, elapsedMillis(start), e.getMessage());
            throw e;
        }
        String tableName = table.trim();
        String database = entry.info().database();
        try {
            JdbcTemplate jdbcTemplate = entry.jdbcTemplate();
            List<ColumnInfo> columns = jdbcTemplate.query(
                "SELECT column_name, column_type, is_nullable, column_key, column_default, extra, column_comment "
                    + "FROM information_schema.columns WHERE table_schema = ? AND table_name = ? ORDER BY ordinal_position",
                ps -> {
                    ps.setString(1, database);
                    ps.setString(2, tableName);
                },
                (rs, rowNum) -> new ColumnInfo(
                    rs.getString("column_name"),
                    rs.getString("column_type"),
                    "YES".equalsIgnoreCase(rs.getString("is_nullable")),
                    rs.getString("column_key"),
                    rs.getString("column_default"),
                    rs.getString("extra"),
                    rs.getString("column_comment")
                ));
            if (columns.isEmpty()) {
                throw new IllegalArgumentException("表不存在或无权限访问: " + tableName);
            }
            List<String> comments = jdbcTemplate.query(
                "SELECT table_comment FROM information_schema.tables WHERE table_schema = ? AND table_name = ?",
                ps -> {
                    ps.setString(1, database);
                    ps.setString(2, tableName);
                },
                (rs, rowNum) -> rs.getString("table_comment"));
            String comment = comments.isEmpty() ? null : comments.get(0);
            List<IndexInfo> indexes = loadIndexes(jdbcTemplate, database, tableName);
            auditLogger.success("describe_table", entry.info().name(), tableName, elapsedMillis(start), columns.size(), false, 0);
            return new TableDetail(entry.info().name(), tableName, comment, columns, indexes);
        } catch (DataAccessException e) {
            auditLogger.failed("describe_table", entry.info().name(), tableName, elapsedMillis(start), e.getMessage());
            throw new IllegalArgumentException("查询表结构失败: " + e.getMessage(), e);
        } catch (IllegalArgumentException e) {
            auditLogger.rejected("describe_table", entry.info().name(), tableName, elapsedMillis(start), e.getMessage());
            throw e;
        }
    }

    /**
     * 执行单条只读查询
     *
     * @param datasource 数据源名称
     * @param sql        只读 SQL
     * @param maxRows    请求返回行数，可空
     * @return 查询结果
     * @author xiongdun
     * @since 2026/12/29
     */
    public QueryResult query(String datasource, String sql, Integer maxRows) {
        long start = System.nanoTime();
        McpDataSourceRegistry.Entry entry;
        try {
            entry = registry.require(datasource);
        } catch (RuntimeException e) {
            auditLogger.rejected("query", datasource, sql, elapsedMillis(start), e.getMessage());
            throw e;
        }
        try {
            sqlGuard.validate(sql);
        } catch (SqlValidationException e) {
            auditLogger.rejected("query", entry.info().name(), sql, elapsedMillis(start), e.getMessage());
            throw new IllegalArgumentException(e.getMessage(), e);
        }
        int effectiveMaxRows;
        try {
            effectiveMaxRows = resolveMaxRows(maxRows);
        } catch (IllegalArgumentException e) {
            auditLogger.rejected("query", entry.info().name(), sql, elapsedMillis(start), e.getMessage());
            throw e;
        }
        int timeoutSeconds = resolveTimeoutSeconds();
        int maxCellLength = Math.max(1, properties.getQuery().getMaxCellLength());
        try (Connection connection = entry.dataSource().getConnection()) {
            connection.setReadOnly(true);
            try (Statement statement = connection.createStatement()) {
                statement.setMaxRows(effectiveMaxRows + 1);
                statement.setQueryTimeout(timeoutSeconds);
                statement.setFetchSize(Math.min(effectiveMaxRows + 1, 500));
                try (ResultSet rs = statement.executeQuery(sql)) {
                    ResultSetMetaData meta = rs.getMetaData();
                    int columnCount = meta.getColumnCount();
                    List<String> columns = new ArrayList<>(columnCount);
                    List<String> sourceLabels = new ArrayList<>(columnCount);
                    Set<String> maskedColumns = new LinkedHashSet<>();
                    for (int i = 1; i <= columnCount; i++) {
                        String label = meta.getColumnLabel(i);
                        if (label == null || label.isBlank()) {
                            label = meta.getColumnName(i);
                        }
                        sourceLabels.add(label);
                        columns.add(uniqueLabel(columns, label));
                        if (dataMasker.strategyFor(label).isPresent()) {
                            maskedColumns.add(label);
                        }
                    }
                    List<Map<String, Object>> rows = new ArrayList<>();
                    boolean truncated = false;
                    while (rs.next()) {
                        if (rows.size() >= effectiveMaxRows) {
                            truncated = true;
                            break;
                        }
                        Map<String, Object> row = new LinkedHashMap<>();
                        for (int i = 1; i <= columnCount; i++) {
                            Object raw = readValue(rs, i);
                            Object value = formatCell(sourceLabels.get(i - 1), raw, maxCellLength);
                            row.put(columns.get(i - 1), value);
                        }
                        rows.add(row);
                    }
                    auditLogger.success("query", entry.info().name(), sql, elapsedMillis(start), rows.size(), truncated, maskedColumns.size());
                    return new QueryResult(entry.info().name(), columns, rows, rows.size(), truncated, new ArrayList<>(maskedColumns));
                }
            }
        } catch (SQLTimeoutException e) {
            String reason = "查询超时（超过 " + timeoutSeconds + " 秒）";
            auditLogger.failed("query", entry.info().name(), sql, elapsedMillis(start), reason);
            throw new IllegalArgumentException(reason, e);
        } catch (SQLException e) {
            auditLogger.failed("query", entry.info().name(), sql, elapsedMillis(start), e.getMessage());
            throw new IllegalArgumentException("查询执行失败: " + e.getMessage(), e);
        }
    }

    /**
     * 加载表索引信息
     *
     * @param jdbcTemplate JdbcTemplate
     * @param database     库名
     * @param tableName    表名
     * @return 索引列表
     * @author xiongdun
     * @since 2026/12/29
     */
    private List<IndexInfo> loadIndexes(JdbcTemplate jdbcTemplate, String database, String tableName) {
        List<Map<String, Object>> rows = jdbcTemplate.query(
            "SELECT index_name, non_unique, column_name FROM information_schema.statistics "
                + "WHERE table_schema = ? AND table_name = ? ORDER BY index_name, seq_in_index",
            ps -> {
                ps.setString(1, database);
                ps.setString(2, tableName);
            },
            (rs, rowNum) -> Map.of(
                "name", rs.getString("index_name"),
                "unique", rs.getInt("non_unique") == 0,
                "column", rs.getString("column_name")
            ));
        Map<String, List<String>> indexColumns = new LinkedHashMap<>();
        Map<String, Boolean> indexUnique = new LinkedHashMap<>();
        for (Map<String, Object> row : rows) {
            String name = (String) row.get("name");
            indexColumns.computeIfAbsent(name, key -> new ArrayList<>()).add((String) row.get("column"));
            indexUnique.putIfAbsent(name, (Boolean) row.get("unique"));
        }
        List<IndexInfo> indexes = new ArrayList<>(indexColumns.size());
        indexColumns.forEach((name, columns) -> indexes.add(new IndexInfo(name, Boolean.TRUE.equals(indexUnique.get(name)), columns)));
        return indexes;
    }

    /**
     * 计算生效的最大返回行数
     *
     * @param requested 请求值
     * @return 生效行数
     * @author xiongdun
     * @since 2026/12/29
     */
    private int resolveMaxRows(Integer requested) {
        int configured = Math.min(Math.max(1, properties.getQuery().getMaxRows()), HARD_MAX_ROWS);
        if (requested == null) {
            return configured;
        }
        if (requested <= 0) {
            throw new IllegalArgumentException("maxRows 必须大于 0");
        }
        return Math.min(requested, configured);
    }

    /**
     * 计算生效的查询超时时间
     *
     * @return 超时秒数
     * @author xiongdun
     * @since 2026/12/29
     */
    private int resolveTimeoutSeconds() {
        return Math.min(Math.max(1, properties.getQuery().getTimeoutSeconds()), HARD_MAX_TIMEOUT_SECONDS);
    }

    /**
     * 读取单元格原始值并转换为可序列化对象
     *
     * @param rs    结果集
     * @param index 列下标
     * @return 原始值
     * @author xiongdun
     * @since 2026/12/29
     */
    private Object readValue(ResultSet rs, int index) throws SQLException {
        Object value = rs.getObject(index);
        if (value == null) {
            return null;
        }
        if (value instanceof byte[] bytes) {
            return "<binary " + bytes.length + " bytes>";
        }
        if (value instanceof Blob blob) {
            return "<blob " + blob.length() + " bytes>";
        }
        if (value instanceof Clob clob) {
            return "<clob " + clob.length() + " chars>";
        }
        if (value instanceof Number || value instanceof Boolean || value instanceof String) {
            return value;
        }
        return String.valueOf(value);
    }

    /**
     * 对单元格脱敏并按长度截断
     *
     * @param column        列名
     * @param raw           原始值
     * @param maxCellLength 最大字符长度
     * @return 处理后的值
     * @author xiongdun
     * @since 2026/12/29
     */
    private Object formatCell(String column, Object raw, int maxCellLength) {
        Object masked = dataMasker.mask(column, raw);
        if (masked instanceof String text && text.length() > maxCellLength) {
            return text.substring(0, maxCellLength) + "...[truncated]";
        }
        return masked;
    }

    /**
     * 生成不重复的结果列名
     *
     * @param existing 已有列名
     * @param label    当前列名
     * @return 唯一列名
     * @author xiongdun
     * @since 2026/12/29
     */
    private String uniqueLabel(List<String> existing, String label) {
        if (!existing.contains(label)) {
            return label;
        }
        int suffix = 2;
        while (existing.contains(label + "#" + suffix)) {
            suffix++;
        }
        return label + "#" + suffix;
    }

    /**
     * 计算耗时毫秒
     *
     * @param startNanos 起始纳秒
     * @return 耗时毫秒
     * @author xiongdun
     * @since 2026/12/29
     */
    private long elapsedMillis(long startNanos) {
        return (System.nanoTime() - startNanos) / 1_000_000;
    }
}
