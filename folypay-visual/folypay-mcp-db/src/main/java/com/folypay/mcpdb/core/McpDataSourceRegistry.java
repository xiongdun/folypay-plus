package com.folypay.mcpdb.core;

import com.zaxxer.hikari.HikariDataSource;
import org.springframework.jdbc.core.JdbcTemplate;

import javax.sql.DataSource;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * MCP 数据库只读数据源注册表
 *
 * @author xiongdun
 * @since 2026/12/29
 */
public class McpDataSourceRegistry implements AutoCloseable {

    /**
     * 数据源条目
     *
     * @author xiongdun
     * @since 2026/12/29
     */
    public record Entry(DatasourceInfo info, DataSource dataSource, JdbcTemplate jdbcTemplate) {
    }

    private final Map<String, Entry> entries;

    /**
     * 构造注册表
     *
     * @param entries 数据源条目，key 为数据源名称
     * @author xiongdun
     * @since 2026/12/29
     */
    public McpDataSourceRegistry(Map<String, Entry> entries) {
        this.entries = entries;
    }

    /**
     * 空注册表
     *
     * @return 空注册表
     * @author xiongdun
     * @since 2026/12/29
     */
    public static McpDataSourceRegistry empty() {
        return new McpDataSourceRegistry(Map.of());
    }

    /**
     * 列出所有数据源信息
     *
     * @return 数据源信息列表
     * @author xiongdun
     * @since 2026/12/29
     */
    public List<DatasourceInfo> datasources() {
        return entries.values().stream().map(Entry::info).toList();
    }

    /**
     * 获取指定数据源，不存在时抛出明确错误
     *
     * @param name 数据源名称
     * @return 数据源条目
     * @author xiongdun
     * @since 2026/12/29
     */
    public Entry require(String name) {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("数据源名称不能为空，可选: " + availableNames());
        }
        Entry entry = entries.get(name.trim());
        if (entry == null) {
            throw new IllegalArgumentException("未知数据源: " + name + "，可选: " + availableNames());
        }
        return entry;
    }

    /**
     * 可用数据源名称
     *
     * @return 数据源名称集合
     * @author xiongdun
     * @since 2026/12/29
     */
    private Set<String> availableNames() {
        return entries.keySet().stream().collect(Collectors.toCollection(java.util.LinkedHashSet::new));
    }

    /**
     * 关闭所有连接池
     *
     * @author xiongdun
     * @since 2026/12/29
     */
    @Override
    public void close() {
        entries.values().forEach(entry -> {
            if (entry.dataSource() instanceof HikariDataSource hikariDataSource) {
                hikariDataSource.close();
            }
        });
    }
}
