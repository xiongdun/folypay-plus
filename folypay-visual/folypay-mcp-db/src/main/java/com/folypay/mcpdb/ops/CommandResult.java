package com.folypay.mcpdb.ops;

/**
 * 外部命令执行结果
 *
 * @param exitCode       退出码，超时或无法获取时为 -1
 * @param timedOut       是否执行超时
 * @param output         合并后的输出内容（尾部截断后）
 * @param outputTruncated 输出是否被截断
 * @param durationMs     执行耗时毫秒
 * @author xiongdun
 * @since 2026/12/29
 */
public record CommandResult(int exitCode, boolean timedOut, String output, boolean outputTruncated, long durationMs) {

    /**
     * 命令是否成功执行
     *
     * @return 未超时且退出码为 0
     * @author xiongdun
     * @since 2026/12/29
     */
    public boolean success() {
        return !timedOut && exitCode == 0;
    }
}
