package com.folypay.mcpdb.ops;

import com.folypay.mcpdb.config.McpDbProperties;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * OpsLogReader 单元测试
 *
 * @author xiongdun
 * @since 2026/12/29
 */
@DisplayName("运维日志查询")
class OpsLogReaderTest {

    @TempDir
    Path tempDir;

    private McpDbProperties properties;
    private OpsLogReader reader;
    private Path logDir;

    @BeforeEach
    void setUp() throws IOException {
        properties = new McpDbProperties();
        properties.getOps().setEnabled(true);
        properties.getOps().setLogRoot(tempDir.toString());
        OpsServiceWhitelist whitelist = new OpsServiceWhitelist(List.of("folypay-mall"));
        reader = new OpsLogReader(properties, whitelist);
        logDir = Files.createDirectories(tempDir.resolve("mall/logs/folypay-mall"));
    }

    @Test
    @DisplayName("返回最近日志行并在超过行数上限时截断")
    void shouldTailLogsWithLineLimit() throws IOException {
        Files.writeString(logDir.resolve("console.log"), "line1\nline2\nline3\nline4\nline5\n");
        properties.getOps().setLogMaxLines(3);

        LogQueryResult result = reader.tailLogs("folypay-mall", null, 10);

        assertEquals("folypay-mall", result.service());
        assertEquals("console.log", result.file());
        assertEquals(List.of("line3", "line4", "line5"), result.lines());
        assertTrue(result.truncated());
    }

    @Test
    @DisplayName("日志超过字符上限时保留尾部并截断")
    void shouldTailLogsWithCharLimit() throws IOException {
        Files.writeString(logDir.resolve("console.log"), "1234567890\nabcdefghij\n");
        properties.getOps().setLogMaxChars(15);

        LogQueryResult result = reader.tailLogs("folypay-mall", null, 2);

        assertEquals(List.of("abcdefghij"), result.lines());
        assertTrue(result.truncated());
    }

    @Test
    @DisplayName("日志中的 Authorization、password 与 JSON token 被脱敏")
    void shouldMaskCredentialsInLogs() throws IOException {
        Files.writeString(logDir.resolve("console.log"),
            "Authorization: Bearer topsecret\npassword=secret123\n{\"token\":\"tok123\"}\n");

        LogQueryResult result = reader.tailLogs("folypay-mall", null, 10);
        String joined = String.join("\n", result.lines());

        assertFalse(joined.contains("topsecret"));
        assertFalse(joined.contains("secret123"));
        assertFalse(joined.contains("tok123"));
        assertTrue(joined.contains("Authorization: ***"));
        assertTrue(joined.contains("password=***"));
        assertTrue(joined.contains("\"token\":\"***\""));
    }

    @Test
    @DisplayName("按关键字和时间范围检索日志")
    void shouldSearchLogsByKeywordAndTimeRange() throws IOException {
        String recentTimestamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"));
        Files.writeString(logDir.resolve("console.log"),
            "2020-01-01 00:00:00 ERROR old keyword\n"
                + recentTimestamp + " ERROR recent keyword\n");
        Files.writeString(logDir.resolve("error.log"), recentTimestamp + " ERROR file keyword\n");

        LogQueryResult result = reader.searchLogs("folypay-mall", "keyword", 30, 50, "console.log");

        assertEquals(1, result.lines().size());
        assertTrue(result.lines().get(0).contains("recent keyword"));
        assertEquals("console.log", result.file());
    }

    @Test
    @DisplayName("检索结果超过最大匹配数时截断")
    void shouldTruncateSearchMatches() throws IOException {
        String recentTimestamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"));
        Files.writeString(logDir.resolve("console.log"),
            recentTimestamp + " ERROR one\n"
                + recentTimestamp + " ERROR two\n"
                + recentTimestamp + " ERROR three\n");

        LogQueryResult result = reader.searchLogs("folypay-mall", "ERROR", 30, 2, null);

        assertEquals(2, result.lines().size());
        assertTrue(result.truncated());
    }

    @Test
    @DisplayName("非法日志文件名与越界路径被拒绝")
    void shouldRejectUnsafeLogFile() {
        OpsRejectedException traversal = assertThrows(OpsRejectedException.class,
            () -> reader.tailLogs("folypay-mall", "../secret.log", 10));
        assertTrue(traversal.getMessage().contains("不支持的日志文件"));

        OpsRejectedException absolute = assertThrows(OpsRejectedException.class,
            () -> reader.tailLogs("folypay-mall", "/etc/passwd", 10));
        assertTrue(absolute.getMessage().contains("不支持的日志文件"));

        OpsRejectedException keyword = assertThrows(OpsRejectedException.class,
            () -> reader.searchLogs("folypay-mall", " ", 30, 50, "console.log"));
        assertTrue(keyword.getMessage().contains("关键字不能为空"));
    }

    @Test
    @DisplayName("日志根目录不存在时返回明确错误")
    void shouldRejectMissingLogRoot() {
        properties.getOps().setLogRoot(tempDir.resolve("not-exists").toString());

        OpsRejectedException ex = assertThrows(OpsRejectedException.class,
            () -> reader.tailLogs("folypay-mall", null, 10));

        assertTrue(ex.getMessage().contains("日志根目录不存在"));
    }

    @Test
    @DisplayName("日志文件不存在时返回明确错误")
    void shouldFailWhenLogFileMissing() {
        OpsExecutionException ex = assertThrows(OpsExecutionException.class,
            () -> reader.tailLogs("folypay-mall", "error.log", 10));

        assertTrue(ex.getMessage().contains("日志文件不存在"));
    }
}
