package com.folypay.mcpdb.ops;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * 外部命令执行器
 *
 * @author xiongdun
 * @since 2026/12/29
 */
public class OpsCommandRunner {

    /**
     * 执行命令，使用参数数组直接调用，不经过 shell
     *
     * @param command         命令及参数
     * @param timeoutSeconds  超时秒数
     * @param maxOutputChars  最大返回字符数，超出时保留尾部
     * @return 命令执行结果
     * @author xiongdun
     * @since 2026/12/29
     */
    public CommandResult run(List<String> command, int timeoutSeconds, int maxOutputChars) {
        if (command == null || command.isEmpty()) {
            throw new OpsExecutionException("命令不能为空");
        }
        long start = System.nanoTime();
        Process process;
        try {
            process = new ProcessBuilder(command).redirectErrorStream(true).start();
        } catch (IOException e) {
            throw new OpsExecutionException("命令启动失败: " + command.get(0) + ": " + e.getMessage(), e);
        }
        try {
            process.getOutputStream().close();
        } catch (IOException ignored) {
            // 命令不读取标准输入时关闭失败不影响执行
        }
        OutputCollector collector = new OutputCollector(Math.max(1, maxOutputChars));
        Thread reader = new Thread(() -> readOutput(process, collector), "ops-command-reader");
        reader.setDaemon(true);
        reader.start();

        boolean finished;
        try {
            finished = process.waitFor(Math.max(1, timeoutSeconds), TimeUnit.SECONDS);
            if (!finished) {
                process.destroy();
                if (!process.waitFor(2, TimeUnit.SECONDS)) {
                    process.destroyForcibly();
                }
            }
            reader.join(2000);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            process.destroyForcibly();
            throw new OpsExecutionException("命令执行被中断", e);
        }

        int exitCode = finished ? process.exitValue() : -1;
        return new CommandResult(exitCode, !finished, collector.output(), collector.truncated(), elapsedMillis(start));
    }

    /**
     * 读取命令输出
     *
     * @param process   进程
     * @param collector 输出收集器
     * @author xiongdun
     * @since 2026/12/29
     */
    private void readOutput(Process process, OutputCollector collector) {
        try (BufferedReader reader = new BufferedReader(
            new InputStreamReader(process.getInputStream(), StandardCharsets.UTF_8))) {
            char[] buffer = new char[4096];
            int read;
            while ((read = reader.read(buffer)) != -1) {
                collector.append(buffer, read);
            }
        } catch (IOException ignored) {
            // 进程被终止或输出流关闭时结束读取
        }
    }

    /**
     * 计算耗时毫秒
     *
     * @param start 开始时间纳秒
     * @return 耗时毫秒
     * @author xiongdun
     * @since 2026/12/29
     */
    private long elapsedMillis(long start) {
        return (System.nanoTime() - start) / 1_000_000L;
    }

    /**
     * 限制长度的尾部输出收集器
     *
     * @author xiongdun
     * @since 2026/12/29
     */
    private static final class OutputCollector {

        private final int maxChars;
        private final StringBuilder buffer = new StringBuilder();
        private boolean truncated;

        private OutputCollector(int maxChars) {
            this.maxChars = maxChars;
        }

        private synchronized void append(char[] chars, int length) {
            buffer.append(chars, 0, length);
            if (buffer.length() > maxChars) {
                truncated = true;
                buffer.delete(0, buffer.length() - maxChars);
            }
        }

        private synchronized String output() {
            return buffer.toString();
        }

        private synchronized boolean truncated() {
            return truncated;
        }
    }
}
