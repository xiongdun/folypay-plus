package com.folypay.mcpdb.core;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * MCP 数据库查询审计日志
 *
 * @author xiongdun
 * @since 2026/12/29
 */
public class QueryAuditLogger {

    /**
     * 审计日志 logger 名称
     */
    public static final String AUDIT_LOGGER_NAME = "MCP_DB_AUDIT";

    private static final Logger AUDIT = LoggerFactory.getLogger(AUDIT_LOGGER_NAME);

    private static final int MAX_DETAIL_LENGTH = 2000;

    /**
     * 记录成功调用
     *
     * @param tool          工具名
     * @param datasource    数据源
     * @param detail        SQL 或表名
     * @param durationMs    耗时毫秒
     * @param rowCount      结果行数
     * @param truncated     是否截断
     * @param maskedColumns 脱敏列数
     * @author xiongdun
     * @since 2026/12/29
     */
    public void success(String tool, String datasource, String detail, long durationMs, int rowCount,
                        boolean truncated, int maskedColumns) {
        AUDIT.info("event=success tool={} datasource={} detail=\"{}\" durationMs={} rowCount={} truncated={} maskedColumns={}",
            safe(tool), safe(datasource), safe(detail), durationMs, rowCount, truncated, maskedColumns);
    }

    /**
     * 记录被拒绝调用
     *
     * @param tool       工具名
     * @param datasource 数据源
     * @param detail     SQL 或表名
     * @param durationMs 耗时毫秒
     * @param reason     拒绝原因
     * @author xiongdun
     * @since 2026/12/29
     */
    public void rejected(String tool, String datasource, String detail, long durationMs, String reason) {
        AUDIT.warn("event=rejected tool={} datasource={} detail=\"{}\" durationMs={} reason=\"{}\"",
            safe(tool), safe(datasource), safe(detail), durationMs, safe(reason));
    }

    /**
     * 记录执行失败调用
     *
     * @param tool       工具名
     * @param datasource 数据源
     * @param detail     SQL 或表名
     * @param durationMs 耗时毫秒
     * @param reason     失败原因
     * @author xiongdun
     * @since 2026/12/29
     */
    public void failed(String tool, String datasource, String detail, long durationMs, String reason) {
        AUDIT.error("event=failed tool={} datasource={} detail=\"{}\" durationMs={} reason=\"{}\"",
            safe(tool), safe(datasource), safe(detail), durationMs, safe(reason));
    }

    /**
     * 清理日志内容中的换行并限制长度
     *
     * @param value 原始内容
     * @return 可安全输出的内容
     * @author xiongdun
     * @since 2026/12/29
     */
    private String safe(String value) {
        if (value == null) {
            return "";
        }
        String sanitized = value.replace('\n', ' ').replace('\r', ' ').replace('\t', ' ').replace('"', '\'');
        if (sanitized.length() <= MAX_DETAIL_LENGTH) {
            return sanitized;
        }
        return sanitized.substring(0, MAX_DETAIL_LENGTH) + "...[truncated]";
    }
}
