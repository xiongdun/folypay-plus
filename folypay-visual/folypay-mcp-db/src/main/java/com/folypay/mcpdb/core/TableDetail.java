package com.folypay.mcpdb.core;

import java.util.List;

/**
 * 表结构详情
 *
 * @author xiongdun
 * @since 2026/12/29
 */
public record TableDetail(
    String datasource,
    String table,
    String comment,
    List<ColumnInfo> columns,
    List<IndexInfo> indexes
) {
}
