package com.folypay.mcpdb.ops;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * 运维工具审计日志
 *
 * @author xiongdun
 * @since 2026/12/29
 */
public class OpsAuditLogger {

    /**
     * 审计日志 logger 名称
     */
    public static final String AUDIT_LOGGER_NAME = "MCP_OPS_AUDIT";

    private static final Logger AUDIT = LoggerFactory.getLogger(AUDIT_LOGGER_NAME);

    private static final int MAX_DETAIL_LENGTH = 1000;

    /**
     * 记录成功调用
     *
     * @param tool       工具名
     * @param service    服务名
     * @param detail     参数摘要
     * @param durationMs 耗时毫秒
     * @param summary    结果摘要
     * @author xiongdun
     * @since 2026/12/29
     */
    public void success(String tool, String service, String detail, long durationMs, String summary) {
        AUDIT.info("event=success tool={} service={} detail=\"{}\" durationMs={} summary=\"{}\"",
            safe(tool), safe(service), safe(detail), durationMs, safe(summary));
    }

    /**
     * 记录被拒绝调用
     *
     * @param tool       工具名
     * @param service    服务名
     * @param detail     参数摘要
     * @param durationMs 耗时毫秒
     * @param reason     拒绝原因
     * @author xiongdun
     * @since 2026/12/29
     */
    public void rejected(String tool, String service, String detail, long durationMs, String reason) {
        AUDIT.warn("event=rejected tool={} service={} detail=\"{}\" durationMs={} reason=\"{}\"",
            safe(tool), safe(service), safe(detail), durationMs, safe(reason));
    }

    /**
     * 记录执行失败调用
     *
     * @param tool       工具名
     * @param service    服务名
     * @param detail     参数摘要
     * @param durationMs 耗时毫秒
     * @param reason     失败原因
     * @author xiongdun
     * @since 2026/12/29
     */
    public void failed(String tool, String service, String detail, long durationMs, String reason) {
        AUDIT.error("event=failed tool={} service={} detail=\"{}\" durationMs={} reason=\"{}\"",
            safe(tool), safe(service), safe(detail), durationMs, safe(reason));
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
