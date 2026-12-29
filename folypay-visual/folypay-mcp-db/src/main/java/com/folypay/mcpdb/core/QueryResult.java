package com.folypay.mcpdb.core;

import java.util.List;
import java.util.Map;

/**
 * 只读查询结果
 *
 * @author xiongdun
 * @since 2026/12/29
 */
public record QueryResult(
    String datasource,
    List<String> columns,
    List<Map<String, Object>> rows,
    int rowCount,
    boolean truncated,
    List<String> maskedColumns
) {
}
