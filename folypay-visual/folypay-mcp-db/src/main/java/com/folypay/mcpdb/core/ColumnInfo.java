package com.folypay.mcpdb.core;

/**
 * 表字段信息
 *
 * @author xiongdun
 * @since 2026/12/29
 */
public record ColumnInfo(
    String name,
    String type,
    boolean nullable,
    String key,
    String defaultValue,
    String extra,
    String comment
) {
}
