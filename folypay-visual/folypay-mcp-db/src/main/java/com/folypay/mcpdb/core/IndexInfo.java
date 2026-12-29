package com.folypay.mcpdb.core;

import java.util.List;

/**
 * 表索引信息
 *
 * @author xiongdun
 * @since 2026/12/29
 */
public record IndexInfo(String name, boolean unique, List<String> columns) {
}
