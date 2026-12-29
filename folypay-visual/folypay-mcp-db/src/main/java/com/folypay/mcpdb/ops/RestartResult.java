package com.folypay.mcpdb.ops;

/**
 * 服务重启结果
 *
 * @param service    服务名
 * @param success    是否重启成功
 * @param exitCode   命令退出码
 * @param timedOut   是否超时
 * @param summary    结果摘要
 * @param output     命令输出摘要
 * @param durationMs 耗时毫秒
 * @author xiongdun
 * @since 2026/12/29
 */
public record RestartResult(String service, boolean success, int exitCode, boolean timedOut, String summary,
                            String output, long durationMs) {
}
