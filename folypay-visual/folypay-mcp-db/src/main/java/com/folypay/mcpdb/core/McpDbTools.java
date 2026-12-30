package com.folypay.mcpdb.core;

import lombok.RequiredArgsConstructor;
import org.springframework.ai.mcp.annotation.McpTool;
import org.springframework.ai.mcp.annotation.McpToolParam;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * 数据库只读查询 MCP 工具
 *
 * @author xiongdun
 * @since 2026/12/29
 */
@Component
@RequiredArgsConstructor
public class McpDbTools {

    private final DbQueryService dbQueryService;

    /**
     * 列出可用数据源
     *
     * @return 数据源信息
     * @author xiongdun
     * @since 2026/12/29
     */
    @McpTool(name = "list_datasources", description = "列出可查询的数据库数据源名称、对应数据库名和业务说明。查询前先调用它确认 datasource 参数。")
    public List<DatasourceInfo> listDatasources() {
        return dbQueryService.listDatasources();
    }

    /**
     * 列出指定数据源的表
     *
     * @param datasource 数据源名称
     * @param keyword    可选关键字
     * @return 表列表
     * @author xiongdun
     * @since 2026/12/29
     */
    @McpTool(name = "list_tables", description = "列出指定数据源中的表名和表注释，可按表名或注释关键字过滤。")
    public TableListResult listTables(
        @McpToolParam(description = "数据源名称：system、credit、risk、mall") String datasource,
        @McpToolParam(description = "可选：表名或表注释关键字", required = false) String keyword) {
        return dbQueryService.listTables(datasource, keyword);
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
    @McpTool(name = "describe_table", description = "查看指定表的字段名、类型、可空性、注释、默认值和索引。")
    public TableDetail describeTable(
        @McpToolParam(description = "数据源名称：system、credit、risk、mall") String datasource,
        @McpToolParam(description = "表名") String table) {
        return dbQueryService.describeTable(datasource, table);
    }

    /**
     * 执行只读查询
     *
     * @param datasource 数据源名称
     * @param sql        只读 SQL
     * @param maxRows    可选最大返回行数
     * @return 查询结果
     * @author xiongdun
     * @since 2026/12/29
     */
    @McpTool(name = "query", description = "在指定数据源执行单条只读 SELECT 或 WITH 查询，返回列名、结果行与是否截断。自动限制最大行数、查询超时并对敏感列脱敏，禁止任何写操作。")
    public QueryResult query(
        @McpToolParam(description = "数据源名称：system、credit、risk、mall") String datasource,
        @McpToolParam(description = "单条只读 SELECT 或 WITH 查询语句") String sql,
        @McpToolParam(description = "可选：最大返回行数，默认 200，最大 200", required = false) Integer maxRows) {
        return dbQueryService.query(datasource, sql, maxRows);
    }
}
