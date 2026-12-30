package com.folypay.mcpdb.core;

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
 * QueryAuditLogger 单元测试
 *
 * @author xiongdun
 * @since 2026/12/29
 */
@DisplayName("查询审计日志")
class QueryAuditLoggerTest {

    private final QueryAuditLogger auditLogger = new QueryAuditLogger();
    private Logger logger;
    private Level previousLevel;
    private ListAppender<ILoggingEvent> appender;

    @BeforeEach
    void setUp() {
        logger = (Logger) LoggerFactory.getLogger(QueryAuditLogger.AUDIT_LOGGER_NAME);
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
    @DisplayName("成功查询写入包含数据源、SQL、耗时与行数的审计日志")
    void shouldLogSuccess() {
        auditLogger.success("query", "credit", "SELECT id FROM credit_order\nWHERE id = 1",
            25L, 3, true, 1);

        assertEquals(1, appender.list.size());
        String message = appender.list.get(0).getFormattedMessage();
        assertTrue(message.contains("event=success"));
        assertTrue(message.contains("tool=query"));
        assertTrue(message.contains("datasource=credit"));
        assertTrue(message.contains("durationMs=25"));
        assertTrue(message.contains("rowCount=3"));
        assertTrue(message.contains("truncated=true"));
        assertTrue(message.contains("maskedColumns=1"));
        assertTrue(message.contains("SELECT id FROM credit_order WHERE id = 1"));
    }

    @Test
    @DisplayName("拒绝请求写入拒绝原因且不包含结果数据")
    void shouldLogRejected() {
        auditLogger.rejected("query", "mall", "UPDATE mall_order SET status = 'PAID'",
            5L, "只允许 SELECT 或 WITH 只读查询语句");

        assertEquals(1, appender.list.size());
        String message = appender.list.get(0).getFormattedMessage();
        assertTrue(message.contains("event=rejected"));
        assertTrue(message.contains("reason=\"只允许 SELECT 或 WITH 只读查询语句\""));
        assertTrue(message.contains("durationMs=5"));
    }

    @Test
    @DisplayName("失败请求写入失败原因")
    void shouldLogFailed() {
        auditLogger.failed("query", "risk", "SELECT * FROM risk_decision", 10_000L, "查询超时（超过 10 秒）");

        assertEquals(1, appender.list.size());
        String message = appender.list.get(0).getFormattedMessage();
        assertTrue(message.contains("event=failed"));
        assertTrue(message.contains("查询超时"));
    }

    @Test
    @DisplayName("超长上下文被截断避免日志膨胀")
    void shouldTruncateLongDetail() {
        String longSql = "SELECT " + "a,".repeat(3000) + "1 FROM t";
        auditLogger.success("query", "system", longSql, 1L, 0, false, 0);

        String message = appender.list.get(0).getFormattedMessage();
        assertTrue(message.contains("...[truncated]"));
        assertTrue(message.length() < 3000);
        assertFalse(message.contains(longSql));
    }
}
