package com.folypay.mcpdb.core;

import net.sf.jsqlparser.JSQLParserException;
import net.sf.jsqlparser.parser.CCJSqlParserUtil;
import net.sf.jsqlparser.statement.Statement;
import net.sf.jsqlparser.statement.Statements;
import net.sf.jsqlparser.statement.select.Select;

import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 只读 SQL 守卫，基于 JSqlParser 与词法双重建校验
 *
 * @author xiongdun
 * @since 2026/12/29
 */
public class SqlGuard {

    private static final Set<String> FORBIDDEN_FUNCTIONS = Set.of(
        "sleep", "benchmark", "load_file", "get_lock", "release_lock", "is_free_lock", "is_used_lock",
        "master_pos_wait", "source_pos_wait", "wait_for_executed_gtid_set", "sys_exec", "sys_eval"
    );

    private static final Pattern FUNCTION_CALL = Pattern.compile("\\b([a-z_][a-z0-9_]*)\\s*\\(");
    private static final Pattern INTO_FILE = Pattern.compile("\\binto\\s+(outfile|dumpfile)\\b");
    private static final Pattern LOCKING_READ = Pattern.compile("\\b(for\\s+(update|share)|lock\\s+in\\s+share\\s+mode)\\b");
    private static final Pattern PROCEDURE_ANALYSE = Pattern.compile("\\bprocedure\\s+analyse\\b");

    /**
     * 校验 SQL 是否为单条只读查询
     *
     * @param sql 原始 SQL
     * @author xiongdun
     * @since 2026/12/29
     */
    public void validate(String sql) {
        if (sql == null || sql.isBlank()) {
            throw new SqlValidationException("SQL 不能为空");
        }
        String sanitized = normalize(sql);
        if (INTO_FILE.matcher(sanitized).find()) {
            throw new SqlValidationException("不允许使用 INTO OUTFILE 或 INTO DUMPFILE");
        }
        if (LOCKING_READ.matcher(sanitized).find()) {
            throw new SqlValidationException("不允许使用加锁查询");
        }
        if (PROCEDURE_ANALYSE.matcher(sanitized).find()) {
            throw new SqlValidationException("不允许使用 PROCEDURE ANALYSE");
        }
        Matcher matcher = FUNCTION_CALL.matcher(sanitized);
        while (matcher.find()) {
            String function = matcher.group(1);
            if (FORBIDDEN_FUNCTIONS.contains(function)) {
                throw new SqlValidationException("不允许调用函数: " + function);
            }
        }
        Statements statements;
        try {
            statements = CCJSqlParserUtil.parseStatements(sql);
        } catch (JSQLParserException e) {
            throw new SqlValidationException("SQL 解析失败: " + rootMessage(e));
        }
        if (statements.size() != 1) {
            throw new SqlValidationException("只允许单条 SQL 语句");
        }
        Statement statement = statements.get(0);
        if (!(statement instanceof Select select)) {
            throw new SqlValidationException("只允许 SELECT 或 WITH 只读查询语句");
        }
        if (select.getForUpdate() != null || select.getForMode() != null || select.getForClause() != null) {
            throw new SqlValidationException("不允许使用加锁查询");
        }
    }

    /**
     * 去除注释与字符串字面量并归一化空白，避免词法检查被绕过或误判
     *
     * @param sql 原始 SQL
     * @return 归一化后的 SQL
     * @author xiongdun
     * @since 2026/12/29
     */
    private String normalize(String sql) {
        StringBuilder out = new StringBuilder(sql.length());
        int length = sql.length();
        for (int i = 0; i < length; i++) {
            char c = sql.charAt(i);
            char next = i + 1 < length ? sql.charAt(i + 1) : '\0';
            if (c == '\'' || c == '"') {
                i = skipQuoted(sql, i, c);
                out.append(' ');
            } else if (c == '`') {
                int end = sql.indexOf('`', i + 1);
                if (end < 0) {
                    out.append(sql.substring(i + 1));
                    break;
                }
                out.append(sql, i + 1, end);
                i = end;
            } else if (c == '-' && next == '-' && (i + 2 >= length || Character.isWhitespace(sql.charAt(i + 2)))) {
                i = skipLine(sql, i);
                out.append(' ');
            } else if (c == '#') {
                i = skipLine(sql, i);
                out.append(' ');
            } else if (c == '/' && next == '*') {
                int end = sql.indexOf("*/", i + 2);
                i = end < 0 ? length - 1 : end + 1;
                out.append(' ');
            } else {
                out.append(c);
            }
        }
        return out.toString().toLowerCase(Locale.ROOT).replaceAll("\\s+", " ").trim();
    }

    /**
     * 跳转到引号字符串结束位置
     *
     * @param sql    SQL
     * @param start  起始引号下标
     * @param quote  引号字符
     * @return 结束引号下标
     * @author xiongdun
     * @since 2026/12/29
     */
    private int skipQuoted(String sql, int start, char quote) {
        int length = sql.length();
        for (int i = start + 1; i < length; i++) {
            char c = sql.charAt(i);
            if (c == '\\' && i + 1 < length) {
                i++;
            } else if (c == quote) {
                if (i + 1 < length && sql.charAt(i + 1) == quote) {
                    i++;
                } else {
                    return i;
                }
            }
        }
        return length - 1;
    }

    /**
     * 跳转到行注释结束位置
     *
     * @param sql   SQL
     * @param start 起始下标
     * @return 行尾下标
     * @author xiongdun
     * @since 2026/12/29
     */
    private int skipLine(String sql, int start) {
        int newline = sql.indexOf('\n', start);
        return newline < 0 ? sql.length() - 1 : newline;
    }

    /**
     * 获取异常根因信息
     *
     * @param e 异常
     * @return 根因信息
     * @author xiongdun
     * @since 2026/12/29
     */
    private String rootMessage(Throwable e) {
        Throwable current = e;
        while (current.getCause() != null && current.getCause() != current) {
            current = current.getCause();
        }
        String message = current.getMessage();
        if (message == null) {
            return current.getClass().getSimpleName();
        }
        int newline = message.indexOf('\n');
        return newline < 0 ? message : message.substring(0, newline);
    }
}
