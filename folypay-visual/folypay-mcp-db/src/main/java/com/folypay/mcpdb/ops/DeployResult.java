package com.folypay.mcpdb.ops;

/**
 * 服务发布结果
 *
 * @param service         服务名
 * @param success         是否发布成功
 * @param exitCode        命令退出码
 * @param timedOut        是否超时
 * @param summary         结果摘要
 * @param output          输出尾部
 * @param outputTruncated 输出是否被截断
 * @param durationMs      耗时毫秒
 * @author xiongdun
 * @since 2026/12/29
 */
public record DeployResult(String service, boolean success, int exitCode, boolean timedOut, String summary,
                           String output, boolean outputTruncated, long durationMs) {
}
