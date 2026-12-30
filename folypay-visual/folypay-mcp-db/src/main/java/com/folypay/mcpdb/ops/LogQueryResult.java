package com.folypay.mcpdb.ops;

/**
 * 日志查询结果
 *
 * @param service   服务名
 * @param file      日志文件名
 * @param lines     返回的日志行
 * @param truncated 是否被截断
 * @author xiongdun
 * @since 2026/12/29
 */
public record LogQueryResult(String service, String file, java.util.List<String> lines, boolean truncated) {
}
