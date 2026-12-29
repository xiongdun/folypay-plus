package com.folypay.mcpdb.ops;

import java.util.regex.Pattern;

/**
 * 日志凭证脱敏工具
 *
 * @author xiongdun
 * @since 2026/12/29
 */
public final class OpsLogMasker {

    private static final Pattern KV_SECRET = Pattern.compile(
        "(?i)\\b(password|passwd|pwd|token|access[-_]?token|refresh[-_]?token|secret|api[-_]?key|apikey"
            + "|authorization|proxy-authorization)\\b(\\s*[:=]\\s*)(?:Bearer\\s+)?[^\\s,;\"']+");

    private static final Pattern JSON_SECRET = Pattern.compile(
        "(?i)(\"(?:password|passwd|pwd|token|access_token|refresh_token|secret|api_key|apikey|authorization)\""
            + "\\s*:\\s*)\"[^\"]*\"");

    private OpsLogMasker() {
    }

    /**
     * 脱敏日志行中的明显凭证
     *
     * @param line 原始日志行
     * @return 脱敏后的日志行
     * @author xiongdun
     * @since 2026/12/29
     */
    public static String mask(String line) {
        if (line == null) {
            return null;
        }
        String masked = KV_SECRET.matcher(line).replaceAll("$1$2***");
        return JSON_SECRET.matcher(masked).replaceAll("$1\"***\"");
    }
}
