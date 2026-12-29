package com.folypay.mcpdb.core;

import java.util.List;

/**
 * 表列表结果
 *
 * @author xiongdun
 * @since 2026/12/29
 */
public record TableListResult(String datasource, List<TableInfo> tables, boolean truncated) {
}
