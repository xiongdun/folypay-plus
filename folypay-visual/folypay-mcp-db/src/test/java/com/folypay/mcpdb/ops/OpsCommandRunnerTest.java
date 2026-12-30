package com.folypay.mcpdb.ops;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * OpsCommandRunner 单元测试
 *
 * @author xiongdun
 * @since 2026/12/29
 */
@DisplayName("运维命令执行")
class OpsCommandRunnerTest {

    private final OpsCommandRunner runner = new OpsCommandRunner();

    @Test
    @DisplayName("成功命令返回退出码与输出")
    void shouldRunCommandSuccessfully() {
        CommandResult result = runner.run(List.of("sh", "-c", "printf hello"), 5, 100);

        assertTrue(result.success());
        assertEquals(0, result.exitCode());
        assertEquals("hello", result.output());
        assertFalse(result.outputTruncated());
        assertFalse(result.timedOut());
    }

    @Test
    @DisplayName("非零退出码返回失败结果和输出")
    void shouldReturnFailureForNonZeroExit() {
        CommandResult result = runner.run(List.of("sh", "-c", "echo err; exit 3"), 5, 100);

        assertFalse(result.success());
        assertEquals(3, result.exitCode());
        assertTrue(result.output().contains("err"));
    }

    @Test
    @DisplayName("超时命令被终止并标记超时")
    void shouldTerminateTimeoutCommand() {
        CommandResult result = runner.run(List.of("sleep", "5"), 1, 100);

        assertFalse(result.success());
        assertTrue(result.timedOut());
        assertEquals(-1, result.exitCode());
        assertTrue(result.durationMs() < 4500);
    }

    @Test
    @DisplayName("输出超过上限时保留尾部并标记截断")
    void shouldTruncateOutputToTail() {
        CommandResult result = runner.run(List.of("sh", "-c", "printf abcdef"), 5, 4);

        assertEquals("cdef", result.output());
        assertTrue(result.outputTruncated());
    }

    @Test
    @DisplayName("命令不存在时抛出执行异常")
    void shouldFailWhenCommandMissing() {
        OpsExecutionException ex = assertThrows(OpsExecutionException.class,
            () -> runner.run(List.of("folypay-command-not-exists"), 5, 100));

        assertTrue(ex.getMessage().contains("命令启动失败"));
    }
}
