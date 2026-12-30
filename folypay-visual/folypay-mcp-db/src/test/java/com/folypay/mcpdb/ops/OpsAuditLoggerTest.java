package com.folypay.mcpdb.ops;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * OpsAuditLogger 单元测试
 *
 * @author xiongdun
 * @since 2026/12/29
 */
@DisplayName("运维审计日志")
class OpsAuditLoggerTest {

    private final OpsAuditLogger auditLogger = new OpsAuditLogger();
    private Logger logger;
    private Level previousLevel;
    private ListAppender<ILoggingEvent> appender;

    @BeforeEach
    void setUp() {
        logger = (Logger) LoggerFactory.getLogger(OpsAuditLogger.AUDIT_LOGGER_NAME);
        previousLevel = logger.getLevel();
        logger.setLevel(Level.INFO);
        appender = new ListAppender<>();
        appender.start();
        logger.addAppender(appender);
    }

    @AfterEach
    void tearDown() {
        logger.detachAppender(appender);
        logger.setLevel(previousLevel);
    }

    @Test
    @DisplayName("成功调用写入工具、服务、耗时与摘要")
    void shouldLogSuccess() {
        auditLogger.success("tail_logs", "folypay-mall", "file=console.log lines=20", 18L, "lines=20 truncated=false");

        assertEquals(1, appender.list.size());
        String message = appender.list.get(0).getFormattedMessage();
        assertTrue(message.contains("event=success"));
        assertTrue(message.contains("tool=tail_logs"));
        assertTrue(message.contains("service=folypay-mall"));
        assertTrue(message.contains("durationMs=18"));
        assertTrue(message.contains("lines=20 truncated=false"));
    }

    @Test
    @DisplayName("拒绝调用写入原因且不包含日志正文")
    void shouldLogRejected() {
        auditLogger.rejected("deploy_service", "folypay-mall", "expectedCommit=abc", 2L,
            "测试机代码目录存在未提交修改，拒绝发布");

        assertEquals(1, appender.list.size());
        String message = appender.list.get(0).getFormattedMessage();
        assertTrue(message.contains("event=rejected"));
        assertTrue(message.contains("reason=\"测试机代码目录存在未提交修改，拒绝发布\""));
        assertFalse(message.contains("Authorization"));
    }

    @Test
    @DisplayName("失败调用写入失败摘要")
    void shouldLogFailed() {
        auditLogger.failed("deploy_service", "folypay-mall", "expectedCommit=", 1000L, "发布失败（退出码 7）");

        assertEquals(1, appender.list.size());
        String message = appender.list.get(0).getFormattedMessage();
        assertTrue(message.contains("event=failed"));
        assertTrue(message.contains("发布失败"));
    }

    @Test
    @DisplayName("超长参数被截断避免审计日志膨胀")
    void shouldTruncateLongDetail() {
        String longDetail = "keyword=" + "x".repeat(3000);
        auditLogger.success("search_logs", "folypay-mall", longDetail, 1L, "matches=1");

        String message = appender.list.get(0).getFormattedMessage();
        assertTrue(message.contains("...[truncated]"));
        assertTrue(message.length() < 3000);
        assertFalse(message.contains(longDetail));
    }
}
